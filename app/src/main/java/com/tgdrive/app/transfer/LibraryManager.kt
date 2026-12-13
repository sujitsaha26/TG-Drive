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
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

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
    /** Set only on one stored piece of a split file: what that piece says about the whole. */
    val part: PartInfo? = null,
    /** For a split file shown as one entry: its pieces in order. Empty for ordinary files. */
    val parts: List<LibraryItem> = emptyList(),
    /** A short status such as "Joining parts" while the app works on the file, otherwise null. */
    val busy: String? = null,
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

    /** Every message of the channel as Telegram has it, before parts of split files are combined. */
    private var raw: List<LibraryItem> = emptyList()

    /** Bumped when the storage place changes, so answers for the old place are ignored. */
    @Volatile private var generation = 0

    /** Download state of each stored piece of a split file, by Telegram file id. */
    private val partState = ConcurrentHashMap<Int, PartDl>()

    /** Which shown (combined) file each piece belongs to: file id -> message id of the combined entry. */
    private val partOwner = ConcurrentHashMap<Int, Long>()
    private val joining = ConcurrentHashMap.newKeySet<Long>()

    private data class PartDl(val size: Long, val downloaded: Long, val done: Boolean, val path: String?)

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
        loadPage(chatId, 0L, emptyList(), page = 0, emptyRetries = 0, gen = generation)
    }

    /** The storage place changed: forget the old list and read the new place. */
    fun switchChat() {
        generation++
        _loading.value = false
        raw = emptyList()
        republish()
        refresh()
    }

    // TDLib may return fewer messages than asked for (and the very first call can even be empty
    // while it is still syncing), so only repeated empty answers mean "no more history".
    private fun loadPage(chatId: Long, fromId: Long, found: List<LibraryItem>, page: Int, emptyRetries: Int, gen: Int) {
        telegram.request(TdApi.GetChatHistory(chatId, fromId, 0, 100, false)) request@{ result ->
            if (gen != generation) return@request
            when (result) {
                is TdApi.Messages -> {
                    val messages = result.messages ?: emptyArray()
                    if (messages.isEmpty()) {
                        if (page == 0 && emptyRetries < 2) {
                            scope.launch {
                                delay(700)
                                loadPage(chatId, fromId, found, page, emptyRetries + 1, gen)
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
                            gen,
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
        raw = found
        republish()
        _loading.value = false
    }

    /** Where the joined copy of a split file lives on this phone. */
    private fun joinedFile(item: LibraryItem) =
        File(context.filesDir, "joined/${item.messageId}/${safeFileName(item.name)}")

    /** Builds the list shown on screen: split files combined, in-progress states kept. */
    private fun republish() {
        val previous = _items.value.associateBy { it.messageId }
        val shown = SplitLogic.group(raw).map { fresh ->
            val base = if (fresh.parts.isNotEmpty()) {
                val joined = joinedFile(fresh)
                fresh.copy(localPath = if (joined.exists() && joined.length() == fresh.sizeBytes) joined.path else null)
            } else {
                fresh
            }
            val old = previous[fresh.messageId]
            if (old != null) base.copy(progress = old.progress, busy = old.busy, error = old.error ?: base.error) else base
        }
        partOwner.clear()
        shown.forEach { m -> m.parts.forEach { partOwner[it.fileId] = m.messageId } }
        _items.value = shown
    }

    private fun setByMessage(messageId: Long, change: (LibraryItem) -> LibraryItem) {
        _items.update { list -> list.map { if (it.messageId == messageId) change(it) else it } }
    }

    fun download(item: LibraryItem) {
        if (item.parts.isNotEmpty()) {
            downloadSplit(item)
            return
        }
        TransferService.ensureRunning(context)
        setItem(item.fileId) { it.copy(progress = 0f, error = null) }
        telegram.request(TdApi.DownloadFile(item.fileId, 16, 0, 0, false)) { result ->
            if (result is TdApi.Error) {
                setItem(item.fileId) { it.copy(progress = null, error = result.message ?: "Download failed") }
            }
        }
    }

    fun cancelDownload(item: LibraryItem) {
        if (item.parts.isNotEmpty()) {
            if (item.busy != null) return // already joining; this is quick and cannot be stopped
            item.parts.forEach { telegram.request(TdApi.CancelDownloadFile(it.fileId, false)) { } }
            setByMessage(item.messageId) { it.copy(progress = null) }
            return
        }
        telegram.request(TdApi.CancelDownloadFile(item.fileId, false)) { }
        setItem(item.fileId) { it.copy(progress = null) }
    }

    /** Removes the file from the Telegram channel for good (every part, for a split file), and the copy on this phone. */
    fun delete(item: LibraryItem) {
        val chatId = telegram.storageChatId() ?: return
        val ids = if (item.parts.isNotEmpty()) item.parts.map { it.messageId } else listOf(item.messageId)
        setByMessage(item.messageId) { it.copy(busy = "Deleting", error = null) }
        telegram.request(TdApi.DeleteMessages(chatId, ids.toLongArray(), true)) { result ->
            if (result is TdApi.Error) {
                setByMessage(item.messageId) {
                    it.copy(busy = null, error = "Could not delete: ${result.message ?: "Telegram refused"}")
                }
            } else {
                if (item.parts.isNotEmpty()) {
                    joinedFile(item).parentFile?.deleteRecursively()
                    item.parts.forEach { telegram.request(TdApi.DeleteFile(it.fileId)) { } }
                } else {
                    telegram.request(TdApi.DeleteFile(item.fileId)) { }
                }
                val gone = ids.toSet()
                raw = raw.filter { it.messageId !in gone }
                republish()
                _notice.value = "Deleted ${item.name}."
            }
        }
    }

    /** Deletes only the copy on this phone. The file stays in your Telegram channel. */
    fun removeFromPhone(item: LibraryItem) {
        if (item.parts.isNotEmpty()) {
            scope.launch {
                joinedFile(item).parentFile?.deleteRecursively()
                item.parts.forEach { telegram.request(TdApi.DeleteFile(it.fileId)) { } }
                setByMessage(item.messageId) { it.copy(localPath = null, progress = null, busy = null, error = null) }
            }
            return
        }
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
                val owner = partOwner[file.id]
                if (owner != null) {
                    noteFile(file)
                    recomputeSplit(owner)
                    return
                }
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
                    if (raw.none { it.messageId == item.messageId }) {
                        raw = listOf(item) + raw
                        republish()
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
        noteFile(file)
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
            part = SplitLogic.parseCaption((message.content as? TdApi.MessageDocument)?.caption?.text),
        )
    }

    private fun noteFile(file: TdApi.File) {
        val local = file.local
        partState[file.id] = PartDl(
            size = maxOf(file.size, file.expectedSize),
            downloaded = local?.downloadedSize ?: 0L,
            done = local != null && local.isDownloadingCompleted && !local.path.isNullOrEmpty(),
            path = local?.path,
        )
    }

    // ---- split files: download every part, join them, check the result ----

    private fun downloadSplit(item: LibraryItem) {
        val info = item.parts.first().part ?: return
        if (item.parts.size != info.total) {
            setByMessage(item.messageId) { it.copy(error = "Some parts of this file are missing in the channel.") }
            return
        }
        val needed = item.sizeBytes + SplitLogic.PART_SIZE
        if (context.filesDir.usableSpace < needed) {
            setByMessage(item.messageId) {
                it.copy(error = "Not enough free space on the phone. About ${formatBytes(needed)} is needed.")
            }
            return
        }
        TransferService.ensureRunning(context)
        setByMessage(item.messageId) { it.copy(progress = 0f, busy = null, error = null) }
        for (part in item.parts) {
            telegram.request(TdApi.DownloadFile(part.fileId, 16, 0, 0, false)) { result ->
                when (result) {
                    is TdApi.File -> {
                        noteFile(result)
                        recomputeSplit(item.messageId)
                    }
                    is TdApi.Error -> setByMessage(item.messageId) {
                        it.copy(progress = null, error = result.message ?: "Download failed")
                    }
                }
            }
        }
    }

    private fun recomputeSplit(owner: Long) {
        val item = _items.value.firstOrNull { it.messageId == owner } ?: return
        if (item.progress == null || item.busy != null) return
        if (item.parts.all { partState[it.fileId]?.done == true }) {
            if (joining.add(owner)) scope.launch { joinParts(item) }
            return
        }
        val total = item.parts.sumOf { it.sizeBytes }.coerceAtLeast(1L)
        val have = item.parts.sumOf { part ->
            val state = partState[part.fileId]
            when {
                state == null -> 0L
                state.done -> part.sizeBytes
                else -> minOf(state.downloaded, part.sizeBytes)
            }
        }
        setByMessage(owner) { it.copy(progress = (have.toFloat() / total).coerceIn(0f, 1f)) }
    }

    /**
     * Writes the parts one after another into a single file, freeing each part as soon as it is copied,
     * and compares the result with the checksum and size recorded when the file was uploaded.
     */
    private fun joinParts(item: LibraryItem) {
        val target = joinedFile(item)
        val temp = File(target.parentFile, target.name + ".tmp")
        try {
            setByMessage(item.messageId) { it.copy(progress = 1f, busy = "Joining parts") }
            val info = item.parts.first().part ?: throw IOException("The parts have no checksum.")
            target.parentFile?.mkdirs()
            val digest = MessageDigest.getInstance("SHA-256")
            temp.outputStream().buffered(256 * 1024).use { out ->
                val buffer = ByteArray(256 * 1024)
                for (part in item.parts) {
                    val path = partState[part.fileId]?.path ?: throw IOException("A downloaded part is missing.")
                    File(path).inputStream().use { source ->
                        while (true) {
                            val n = source.read(buffer)
                            if (n < 0) break
                            out.write(buffer, 0, n)
                            digest.update(buffer, 0, n)
                        }
                    }
                    telegram.request(TdApi.DeleteFile(part.fileId)) { }
                }
            }
            val hex = digest.digest().joinToString("") { "%02x".format(it) }
            if (temp.length() != info.totalBytes || hex != info.sha256) {
                temp.delete()
                setByMessage(item.messageId) {
                    it.copy(
                        progress = null,
                        busy = null,
                        error = "The joined file did not pass the integrity check, so it was not kept. Download it again.",
                    )
                }
                return
            }
            target.delete()
            if (!temp.renameTo(target)) throw IOException("Could not save the joined file.")
            setByMessage(item.messageId) { it.copy(localPath = target.path, progress = null, busy = null, error = null) }
        } catch (e: Exception) {
            temp.delete()
            setByMessage(item.messageId) {
                it.copy(progress = null, busy = null, error = "Could not join the parts: ${e.message}")
            }
        } finally {
            joining.remove(item.messageId)
        }
    }

    private fun setItem(fileId: Int, change: (LibraryItem) -> LibraryItem) {
        _items.update { list -> list.map { if (it.fileId == fileId) change(it) else it } }
    }

    private companion object {
        /** 100 files per page, so this allows 20,000 files. */
        const val MAX_PAGES = 200
    }
}
