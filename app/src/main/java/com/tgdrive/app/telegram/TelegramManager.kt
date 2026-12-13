package com.tgdrive.app.telegram

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Base64
import com.tgdrive.app.security.SecureStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.io.File
import java.security.SecureRandom
import java.util.concurrent.CopyOnWriteArrayList

sealed interface AuthState {
    data object Starting : AuthState
    data object NeedCredentials : AuthState
    data object WaitPhone : AuthState
    data object WaitCode : AuthState
    data class WaitPassword(val hint: String) : AuthState
    data object Ready : AuthState
    data object LoggingOut : AuthState
    data class Unsupported(val what: String) : AuthState
}

/** The private channel where TG Drive keeps your files. */
sealed interface StorageState {
    data object Unknown : StorageState
    data object NotCreated : StorageState
    data object Creating : StorageState
    data class Ready(val title: String, val chatId: Long = 0L) : StorageState
}

/** A place where TG Drive can keep files: Saved Messages or one of your channels. */
data class StorageChoice(val chatId: Long, val title: String, val kind: Kind) {
    enum class Kind { SAVED, CHANNEL }
}

/**
 * Owns the one TDLib client and turns TDLib's login steps into a simple [AuthState].
 * The phone number, code and password are only ever typed into the app and passed straight to TDLib;
 * none of them is stored by this class.
 */
class TelegramManager(private val context: Context) {
    private val store = SecureStore(context)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _auth = MutableStateFlow<AuthState>(AuthState.Starting)
    val auth: StateFlow<AuthState> = _auth.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _userName = MutableStateFlow<String?>(null)
    val userName: StateFlow<String?> = _userName.asStateFlow()

    private val _storage = MutableStateFlow<StorageState>(StorageState.Unknown)
    val storage: StateFlow<StorageState> = _storage.asStateFlow()

    private val _avatarPath = MutableStateFlow<String?>(null)
    /** Path of your Telegram profile picture on this phone, or null if you have none. */
    val avatarPath: StateFlow<String?> = _avatarPath.asStateFlow()

    private val _choices = MutableStateFlow<List<StorageChoice>>(emptyList())
    val choices: StateFlow<List<StorageChoice>> = _choices.asStateFlow()

    private val _choicesLoading = MutableStateFlow(false)
    val choicesLoading: StateFlow<Boolean> = _choicesLoading.asStateFlow()

    @Volatile private var myId = 0L

    private val updateListeners = CopyOnWriteArrayList<(TdApi.Object) -> Unit>()

    @Volatile private var client: Client? = null
    @Volatile private var restartAfterClose = false
    @Volatile private var forgetCredentialsAfterClose = false

    fun start() {
        if (client != null) return
        if (loadCredentials() == null) {
            _auth.value = AuthState.NeedCredentials
        } else {
            startClient()
        }
    }

    fun saveCredentials(credentials: ApiCredentials) {
        store.putString(KEY_API_ID, credentials.apiId.toString())
        store.putString(KEY_API_HASH, credentials.apiHash)
        _error.value = null
        _auth.value = AuthState.Starting
        startClient()
    }

    fun submitPhone(raw: String) {
        val phone = PhoneNumbers.normalize(raw)
        if (phone == null) {
            _error.value = "Write the number in international format, starting with + and the country code (for example +8801XXXXXXXXX)."
            return
        }
        _error.value = null
        send(TdApi.SetAuthenticationPhoneNumber(phone, null))
    }

    fun submitCode(code: String) {
        _error.value = null
        send(TdApi.CheckAuthenticationCode(code.trim()))
    }

    fun submitPassword(password: String) {
        _error.value = null
        send(TdApi.CheckAuthenticationPassword(password))
    }

    /** Creates the private channel (no public link) that will hold your files. */
    fun createStorageChannel() {
        if (_storage.value is StorageState.Creating) return
        _error.value = null
        _storage.value = StorageState.Creating
        val query = TdApi.CreateNewSupergroupChat()
        query.title = STORAGE_TITLE
        query.isChannel = true
        query.description = "Private storage for TG Drive. Do not delete this channel."
        client?.send(query, Client.ResultHandler { result ->
            if (result is TdApi.Chat) {
                store.putString(KEY_STORAGE, result.id.toString())
                _storage.value = StorageState.Ready(result.title, result.id)
            } else {
                _storage.value = StorageState.NotCreated
                if (result is TdApi.Error) _error.value = friendlyError(result)
            }
        })
    }

    /** After login: check that the channel we created earlier still exists. */
    private fun loadStorage() {
        val id = store.getString(KEY_STORAGE)?.toLongOrNull()
        if (id == null) {
            _storage.value = StorageState.NotCreated
            return
        }
        client?.send(TdApi.GetChat(id), Client.ResultHandler { result ->
            if (result is TdApi.Chat) {
                _storage.value = StorageState.Ready(storageTitle(result), result.id)
            } else {
                store.remove(KEY_STORAGE)
                _storage.value = StorageState.NotCreated
            }
        })
    }

    fun logOut() {
        _error.value = null
        store.remove(KEY_STORAGE)
        restartAfterClose = true
        _auth.value = AuthState.LoggingOut
        send(TdApi.LogOut())
    }

    /** Lets the user type a different api_id / api_hash (for example after a typo). */
    fun changeCredentials() {
        _error.value = null
        val current = client
        if (current == null) {
            forgetCredentials()
        } else {
            forgetCredentialsAfterClose = true
            _auth.value = AuthState.Starting
            send(TdApi.Close())
        }
    }

    private fun startClient() {
        try {
            Client.execute(TdApi.SetLogVerbosityLevel(1))
            client = Client.create({ obj -> onUpdate(obj) }, null, null)
        } catch (t: Throwable) {
            _error.value = "Telegram library could not start: ${t.message}"
            _auth.value = AuthState.Unsupported("library")
        }
    }

    /** Lets other parts of the app (like uploads) see every TDLib update. */
    fun addUpdateListener(listener: (TdApi.Object) -> Unit) {
        updateListeners.add(listener)
    }

    /** The id of the private storage channel, or null if it is not set up. */
    fun storageChatId(): Long? =
        (_storage.value as? StorageState.Ready)?.let { store.getString(KEY_STORAGE)?.toLongOrNull() }

    /** Sends any TDLib request. [onResult] gets the answer object or a [TdApi.Error]. */
    fun request(query: TdApi.Function<*>, onResult: (TdApi.Object) -> Unit) {
        val current = client
        if (current == null) {
            onResult(TdApi.Error(500, "Not connected to Telegram"))
            return
        }
        current.send(query, Client.ResultHandler { result -> onResult(result) })
    }

    /** Sends a local file to a chat as an unchanged document. [onResult] gets the Message or an Error. */
    fun sendDocument(chatId: Long, path: String, caption: String? = null, onResult: (TdApi.Object) -> Unit) {
        val document = TdApi.InputDocument(TdApi.InputFileLocal(path), null, true)
        val query = TdApi.SendMessage()
        query.chatId = chatId
        val formatted = caption?.let { TdApi.FormattedText(it, emptyArray<TdApi.TextEntity>()) }
        query.inputMessageContent = TdApi.InputMessageDocument(document, formatted)
        val current = client
        if (current == null) {
            onResult(TdApi.Error(500, "Not connected to Telegram"))
            return
        }
        current.send(query, Client.ResultHandler { result -> onResult(result) })
    }

    private fun onUpdate(obj: TdApi.Object) {
        if (obj is TdApi.UpdateAuthorizationState) handleAuth(obj.authorizationState)
        // Changing your Telegram profile picture shows up here by itself.
        if (obj is TdApi.UpdateUser && obj.user.id == myId && myId != 0L) updateAvatar(obj.user)
        for (listener in updateListeners) {
            try {
                listener(obj)
            } catch (e: Exception) {
                // a faulty listener must not break TDLib's update thread
            }
        }
    }

    private fun handleAuth(state: TdApi.AuthorizationState) {
        when (state) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> sendParameters()
            is TdApi.AuthorizationStateWaitPhoneNumber -> _auth.value = AuthState.WaitPhone
            is TdApi.AuthorizationStateWaitCode -> _auth.value = AuthState.WaitCode
            is TdApi.AuthorizationStateWaitPassword ->
                _auth.value = AuthState.WaitPassword(state.passwordHint ?: "")
            is TdApi.AuthorizationStateReady -> {
                _error.value = null
                _auth.value = AuthState.Ready
                loadMe()
                loadStorage()
            }
            is TdApi.AuthorizationStateLoggingOut -> _auth.value = AuthState.LoggingOut
            is TdApi.AuthorizationStateClosing -> Unit
            is TdApi.AuthorizationStateClosed -> onClosed()
            else -> _auth.value = AuthState.Unsupported(state.javaClass.simpleName)
        }
    }

    private fun sendParameters() {
        val credentials = loadCredentials()
        if (credentials == null) {
            _auth.value = AuthState.NeedCredentials
            return
        }
        val params = TdApi.SetTdlibParameters()
        params.databaseDirectory = File(context.filesDir, "tdlib/db").absolutePath
        params.filesDirectory = File(context.filesDir, "tdlib/files").absolutePath
        params.databaseEncryptionKey = databaseKey()
        params.useFileDatabase = true
        params.useChatInfoDatabase = true
        params.useMessageDatabase = true
        params.useSecretChats = false
        params.apiId = credentials.apiId
        params.apiHash = credentials.apiHash
        params.systemLanguageCode = "en"
        params.deviceModel = Build.MODEL ?: "Android"
        params.systemVersion = Build.VERSION.RELEASE ?: "?"
        params.applicationVersion = "TG Drive"
        send(params)
    }

    private fun onClosed() {
        client = null
        _userName.value = null
        _avatarPath.value = null
        myId = 0L
        _storage.value = StorageState.Unknown
        when {
            forgetCredentialsAfterClose -> {
                forgetCredentialsAfterClose = false
                forgetCredentials()
            }
            restartAfterClose -> {
                restartAfterClose = false
                _auth.value = AuthState.Starting
                // Start the new client outside TDLib's own callback thread.
                mainHandler.post { startClient() }
            }
        }
    }

    private fun forgetCredentials() {
        store.remove(KEY_API_ID)
        store.remove(KEY_API_HASH)
        _auth.value = AuthState.NeedCredentials
    }

    private fun updateAvatar(user: TdApi.User) {
        val file = user.profilePhoto?.small
        if (file == null) {
            _avatarPath.value = null
            return
        }
        val local = file.local
        if (local != null && local.isDownloadingCompleted && !local.path.isNullOrEmpty()) {
            _avatarPath.value = local.path
            return
        }
        client?.send(TdApi.DownloadFile(file.id, 1, 0, 0, true), Client.ResultHandler { result ->
            if (result is TdApi.File) {
                val l = result.local
                if (l != null && l.isDownloadingCompleted && !l.path.isNullOrEmpty()) _avatarPath.value = l.path
            }
        })
    }

    private fun storageTitle(chat: TdApi.Chat): String =
        if (chat.id == myId && myId != 0L) "Saved Messages" else chat.title

    /** Makes [choice] the place where files are uploaded to and listed from. */
    fun selectStorage(choice: StorageChoice) {
        store.putString(KEY_STORAGE, choice.chatId.toString())
        _storage.value = StorageState.Ready(choice.title, choice.chatId)
    }

    /**
     * Finds the places you can keep files in: Saved Messages and the channels you own or manage
     * (you can post in those). The list is for the picker on the Home page.
     */
    fun loadChoices() {
        val c = client ?: return
        if (_choicesLoading.value) return
        _choicesLoading.value = true
        c.send(TdApi.LoadChats(null, 200), Client.ResultHandler { _ ->
            // "All chats are loaded" comes back as an error; the list below is fine either way.
            c.send(TdApi.GetChats(null, 200), Client.ResultHandler { r ->
                if (r !is TdApi.Chats) {
                    _choicesLoading.value = false
                    return@ResultHandler
                }
                val ids = r.chatIds ?: LongArray(0)
                if (ids.isEmpty()) {
                    _choices.value = emptyList()
                    _choicesLoading.value = false
                    return@ResultHandler
                }
                val found = java.util.concurrent.ConcurrentLinkedQueue<StorageChoice>()
                val pending = java.util.concurrent.atomic.AtomicInteger(ids.size)
                fun oneDone() {
                    if (pending.decrementAndGet() == 0) {
                        val list = found.toList().sortedWith(
                            compareBy({ it.kind != StorageChoice.Kind.SAVED }, { it.title.lowercase() }),
                        )
                        _choices.value = list
                        _choicesLoading.value = false
                    }
                }
                for (id in ids) {
                    c.send(TdApi.GetChat(id), Client.ResultHandler { chatResult ->
                        val chat = chatResult as? TdApi.Chat
                        val type = chat?.type
                        when {
                            chat == null -> oneDone()
                            type is TdApi.ChatTypePrivate && type.userId == myId && myId != 0L -> {
                                found.add(StorageChoice(chat.id, "Saved Messages", StorageChoice.Kind.SAVED))
                                oneDone()
                            }
                            type is TdApi.ChatTypeSupergroup && type.isChannel -> {
                                c.send(TdApi.GetSupergroup(type.supergroupId), Client.ResultHandler { sg ->
                                    val status = (sg as? TdApi.Supergroup)?.status
                                    if (status is TdApi.ChatMemberStatusCreator || status is TdApi.ChatMemberStatusAdministrator) {
                                        found.add(StorageChoice(chat.id, chat.title, StorageChoice.Kind.CHANNEL))
                                    }
                                    oneDone()
                                })
                            }
                            else -> oneDone()
                        }
                    })
                }
            })
        })
    }

    private fun loadMe() {
        send(TdApi.GetMe()) { result ->
            if (result is TdApi.User) {
                myId = result.id
                updateAvatar(result)
                val name = listOf(result.firstName, result.lastName)
                    .filter { !it.isNullOrBlank() }
                    .joinToString(" ")
                _userName.value = name.ifBlank { "your Telegram account" }
            }
        }
    }

    private fun send(query: TdApi.Function<*>, onOk: (TdApi.Object) -> Unit = {}) {
        client?.send(query, Client.ResultHandler { result ->
            if (result is TdApi.Error) {
                _error.value = friendlyError(result)
            } else {
                onOk(result)
            }
        })
    }

    private fun friendlyError(e: TdApi.Error): String {
        val m = e.message ?: ""
        return when {
            "PHONE_NUMBER_INVALID" in m -> "Telegram does not accept that phone number. Check the country code."
            "PHONE_CODE_INVALID" in m || "PHONE_CODE_EMPTY" in m -> "That code is wrong. Check it and try again."
            "PHONE_CODE_EXPIRED" in m -> "The code expired. Use \"Change API credentials\" or restart the app to ask for a new one."
            "PASSWORD_HASH_INVALID" in m -> "Wrong 2-step password."
            "API_ID_INVALID" in m -> "Telegram does not accept this api_id / api_hash pair. Re-enter them."
            "FLOOD" in m -> "Too many attempts. Wait a while and try again."
            else -> "Telegram says: $m"
        }
    }

    private fun loadCredentials(): ApiCredentials? {
        val id = store.getString(KEY_API_ID)?.toIntOrNull() ?: return null
        val hash = store.getString(KEY_API_HASH) ?: return null
        return ApiCredentials(id, hash)
    }

    /** A random key, created once, that TDLib uses to encrypt its local database. */
    private fun databaseKey(): ByteArray {
        store.getString(KEY_DB)?.let { return Base64.decode(it, Base64.NO_WRAP) }
        val key = ByteArray(32).also { SecureRandom().nextBytes(it) }
        store.putString(KEY_DB, Base64.encodeToString(key, Base64.NO_WRAP))
        return key
    }

    private companion object {
        const val KEY_API_ID = "api_id"
        const val KEY_API_HASH = "api_hash"
        const val KEY_DB = "db_key"
        const val KEY_STORAGE = "storage_chat_id"
        const val STORAGE_TITLE = "TG Drive Storage"
    }
}
