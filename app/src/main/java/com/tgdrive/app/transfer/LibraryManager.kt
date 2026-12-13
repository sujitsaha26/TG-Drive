package com.tgdrive.app.transfer

import android.content.Context
import android.net.Uri
import com.tgdrive.app.telegram.TelegramManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.drinkless.tdlib.TdApi
import java.io.File

/** One file that lives in the private storage channel. */
data class LibraryItem(
    val messageId: Long,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val dateSeconds: Int,
    val fileId: Int,
    /** Where the downloaded copy is on this phone, or null if it is only in the cloud. */
    val localPath: String?,
    /** 0..1 while downloading, otherwise null. */
    val progress: Float?,
    val error: String?,
)

/**
 * Lists what is in the storage channel and downloads files on request. Downloads are kept in the
 * app's private storage; "Save to phone" copies one to a place you choose.
 */
class LibraryManager(
    private val context: Context,
    private val telegram: TelegramManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _items = MutableStateFlow<List<LibraryItem>>(emptyList())
    val items: StateFlow<List<LibraryItem>> = _items.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    init {
        telegram.addUpdateListener { obj -> onUpdate(obj) }
    }

    fun clearNotice() {
        _notice.value = null
    }

    fun setNotice(text: String) {
        _notice.value = text
    }

    /** Reads the whole channel history, newest first. */
    fun refresh() {
        val chatId = telegram.storageChatId()
        if (chatId == null) {
            _notice.value = "The storage channel is not set up yet."
            return
        }
        if (_loading.value) return
        _loading.value = true
        _notice.value = null
        loadPage(chatId, 0L, emptyList(), page = 0, emptyRetries = 0)
    }

    // TDLib may return fewer messages than asked for (and the very first call can even be empty
    // while it is still syncing), so only repeated empty answers mean "no more history".
    private fun loadPage(chatId: Long, fromId: Long, found: List<LibraryItem>, page: Int, emptyRetries: Int) {
        telegram.request(TdApi.GetChatHistory(chatId, fromId, 0, 100, false)) { result ->
            when (result) {
                is TdApi.Messages -> {
                    val messages = result.messages ?: emptyArray()
                    if (messages.isEmpty()) {
                        if (page == 0 && emptyRetries < 2) {
                            scope.launch {
                                delay(700)
                                loadPage(chatId, fromId, found, page, emptyRetries + 1)
                            }
                        } else {
                            finishLoading(found)
                        }
                    } else if (page >= MAX_PAGES) {
                        finishLoading(found + messages.mapNotNull(::toItem))
                    } else {
                        loadPage(
                            chatId,
                            messages.last().id,
                            found + messages.mapNotNull(::toItem),
                            page + 1,
                            0,
                        )
                    }
                }
                is TdApi.Error -> {
                    _loading.value = false
                    _notice.value = "Could not read the channel: ${result.message}"
                }
                else -> _loading.value = false
            }
        }
    }

    private fun finishLoading(found: List<LibraryItem>) {
        _items.value = found
        _loading.value = false
    }

    fun download(item: LibraryItem) {
        TransferService.ensureRunning(context)
        setItem(item.fileId) { it.copy(progress = 0f, error = null) }
        telegram.request(TdApi.DownloadFile(item.fileId, 16, 0, 0, false)) { result ->
            if (result is TdApi.Error) {
                setItem(item.fileId) { it.copy(progress = null, error = result.message ?: "Download failed") }
            }
        }
    }

    fun cancelDownload(item: LibraryItem) {
        telegram.request(TdApi.CancelDownloadFile(item.fileId, false)) { }
        setItem(item.fileId) { it.copy(progress = null) }
    }

    /** Deletes only the copy on this phone. The file stays in your Telegram channel. */
    fun removeFromPhone(item: LibraryItem) {
        telegram.request(TdApi.DeleteFile(item.fileId)) { result ->
            if (result is TdApi.Error) {
                setItem(item.fileId) { it.copy(error = result.message ?: "Could not remove the copy") }
            } else {
                setItem(item.fileId) { it.copy(localPath = null, progress = null, error = null) }
            }
        }
    }

    /** Copies the downloaded file to a location picked with the system "save as" screen. */
    fun saveTo(item: LibraryItem, destination: Uri) {
        val path = item.localPath
        if (path == null) {
            _notice.value = "Download the file first."
            return
        }
        scope.launch {
            try {
                val source = File(path)
                if (!source.exists()) {
                    _notice.value = "The downloaded copy is gone. Download it again."
                    return@launch
                }
                val output = context.contentResolver.openOutputStream(destination)
                if (output == null) {
                    _notice.value = "Could not write to that location."
                    return@launch
                }
                output.use { out -> source.inputStream().use { it.copyTo(out, 256 * 1024) } }
                _notice.value = "Saved ${item.name}."
            } catch (e: Exception) {
                _notice.value = "Could not save: ${e.message}"
            }
        }
    }

    private fun onUpdate(obj: TdApi.Object) {
        when (obj) {
            is TdApi.UpdateFile -> {
                val file = obj.file
                _items.update { list ->
                    if (list.none { it.fileId == file.id }) {
                        list
                    } else {
                        list.map { item -> if (item.fileId == file.id) applyFileUpdate(item, file) else item }
                    }
                }
            }
            is TdApi.UpdateMessageSendSucceeded -> {
                // A file you just uploaded shows up in the list without a refresh.
                val message = obj.message
                if (message.chatId == telegram.storageChatId()) {
                    val item = toItem(message) ?: return
                    _items.update { list ->
                        if (list.any { it.messageId == item.messageId }) list else listOf(item) + list
                    }
                }
            }
        }
    }

    private fun applyFileUpdate(item: LibraryItem, file: TdApi.File): LibraryItem {
        val local = file.local ?: return item
        val total = maxOf(file.size, file.expectedSize)
        return when {
            local.isDownloadingCompleted && !local.path.isNullOrEmpty() ->
                item.copy(localPath = local.path, progress = null, error = null)
            local.isDownloadingActive && total > 0 ->
                item.copy(progress = (local.downloadedSize.toFloat() / total).coerceIn(0f, 1f))
            else -> item
        }
    }

    private fun toItem(message: TdApi.Message): LibraryItem? {
        val document = (message.content as? TdApi.MessageDocument)?.document ?: return null
        val file = document.document
        val local = file.local
        val downloaded = local != null && local.isDownloadingCompleted && !local.path.isNullOrEmpty()
        return LibraryItem(
            messageId = message.id,
            name = (document.fileName ?: "").ifBlank { "file" },
            mimeType = document.mimeType ?: "",
            sizeBytes = maxOf(file.size, file.expectedSize),
            dateSeconds = message.date,
            fileId = file.id,
            localPath = if (downloaded) local!!.path else null,
            progress = null,
            error = null,
        )
    }

    private fun setItem(fileId: Int, change: (LibraryItem) -> LibraryItem) {
        _items.update { list -> list.map { if (it.fileId == fileId) change(it) else it } }
    }

    private companion object {
        /** 100 files per page, so this allows 20,000 files. */
        const val MAX_PAGES = 200
    }
}
