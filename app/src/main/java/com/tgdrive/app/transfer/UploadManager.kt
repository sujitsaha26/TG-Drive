package com.tgdrive.app.transfer

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.tgdrive.app.telegram.TelegramManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.drinkless.tdlib.TdApi
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

sealed interface UploadState {
    data object Preparing : UploadState
    data class Uploading(val progress: Float) : UploadState
    data object Done : UploadState
    data class Failed(val message: String) : UploadState
}

/** A big file that is being sent as several parts, one after another. */
private class SplitJob(
    val itemId: Long,
    val chatId: Long,
    val parts: List<File>,
    val sha256: String,
    val totalBytes: Long,
    val name: String,
) {
    var index = 0
    @Volatile var fileId = 0
    var doneBytes = 0L
}

data class UploadItem(
    val id: Long,
    val name: String,
    val sizeBytes: Long,
    val state: UploadState,
)

/**
 * Sends the files you pick to the private storage channel. Each file is first copied into the app's
 * private cache (TDLib needs a real file path), uploaded as an original, untouched document, and the
 * copy is deleted afterwards. Files are copied one at a time; uploads then run in parallel.
 */
class UploadManager(
    private val context: Context,
    private val telegram: TelegramManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queue = Channel<Uri>(Channel.UNLIMITED)
    private val nextId = AtomicLong(1)

    private val _items = MutableStateFlow<List<UploadItem>>(emptyList())
    val items: StateFlow<List<UploadItem>> = _items.asStateFlow()

    private val itemByFileId = ConcurrentHashMap<Int, Long>()
    private val itemByMessageId = ConcurrentHashMap<Long, Long>()
    private val finishedEarly = ConcurrentHashMap<Long, UploadState>()
    private val workDirs = ConcurrentHashMap<Long, File>()
    private val splitJobs = ConcurrentHashMap<Long, SplitJob>()

    init {
        telegram.addUpdateListener { obj -> onUpdate(obj) }
        scope.launch {
            for (uri in queue) {
                try {
                    prepareAndSend(uri)
                } catch (e: Exception) {
                    // One bad file must not stop the rest of the queue.
                }
            }
        }
    }

    fun enqueue(uris: List<Uri>) {
        if (uris.isEmpty()) return
        TransferService.ensureRunning(context)
        uris.forEach { queue.trySend(it) }
    }

    /** Removes finished and failed rows from the list (does not touch anything in Telegram). */
    fun clearFinished() {
        _items.update { list ->
            list.filter { it.state is UploadState.Preparing || it.state is UploadState.Uploading }
        }
    }

    private fun prepareAndSend(uri: Uri) {
        val (name, size) = describe(uri)
        val id = nextId.getAndIncrement()
        _items.update { it + UploadItem(id, name, size, UploadState.Preparing) }

        val chatId = telegram.storageChatId()
        if (chatId == null) {
            fail(id, "The storage channel is not set up yet.")
            return
        }

        val dir = File(context.cacheDir, "uploads/$id").apply { mkdirs() }
        workDirs[id] = dir
        if (size > 0 && dir.usableSpace < size + 50_000_000L) {
            fail(id, "Not enough free space on the phone to prepare this file.")
            return
        }

        if (SplitLogic.needsSplit(size)) {
            splitAndSend(uri, id, name, size, chatId, dir)
            return
        }

        val target = File(dir, safeFileName(name))
        try {
            val input = context.contentResolver.openInputStream(uri)
            if (input == null) {
                fail(id, "Could not open the file.")
                return
            }
            input.use { source -> target.outputStream().use { out -> source.copyTo(out, 256 * 1024) } }
        } catch (e: Exception) {
            fail(id, "Could not read the file: ${e.message}")
            return
        }

        telegram.sendDocument(chatId, target.absolutePath) { result ->
            when (result) {
                is TdApi.Error -> fail(id, result.message ?: "Telegram refused the file.")
                is TdApi.Message -> registerSent(id, result)
                else -> fail(id, "Unexpected answer from Telegram.")
            }
        }
    }

    /**
     * Cuts the file into parts straight from the picked file (so the phone never holds two full copies),
     * working out the checksum on the way, then sends the parts one at a time.
     */
    private fun splitAndSend(uri: Uri, id: Long, name: String, size: Long, chatId: Long, dir: File) {
        val total = SplitLogic.partCount(size)
        val safe = safeFileName(name)
        val digest = MessageDigest.getInstance("SHA-256")
        val parts = ArrayList<File>()
        try {
            val input = context.contentResolver.openInputStream(uri)
            if (input == null) {
                fail(id, "Could not open the file.")
                return
            }
            input.use { source ->
                val buffer = ByteArray(256 * 1024)
                var out: OutputStream? = null
                var remaining = 0L
                var written = 0L
                try {
                    while (true) {
                        val n = source.read(buffer)
                        if (n < 0) break
                        var offset = 0
                        while (offset < n) {
                            if (out == null) {
                                if (parts.size >= total) throw IOException("The file is bigger than it first said.")
                                val file = File(dir, SplitLogic.partName(safe, parts.size + 1, total))
                                parts += file
                                out = file.outputStream().buffered(256 * 1024)
                                remaining = SplitLogic.PART_SIZE
                            }
                            val take = minOf(remaining, (n - offset).toLong()).toInt()
                            out.write(buffer, offset, take)
                            digest.update(buffer, offset, take)
                            offset += take
                            remaining -= take
                            written += take
                            if (remaining == 0L) {
                                out.close()
                                out = null
                            }
                        }
                    }
                } finally {
                    out?.close()
                }
                if (parts.size != total || written != size) throw IOException("The file changed while it was being read.")
            }
        } catch (e: Exception) {
            fail(id, "Could not prepare the file: ${e.message}")
            return
        }

        val sha = digest.digest().joinToString("") { "%02x".format(it) }
        val job = SplitJob(id, chatId, parts, sha, size, name)
        splitJobs[id] = job
        setState(id, UploadState.Uploading(0f))
        sendPart(job)
    }

    private fun sendPart(job: SplitJob) {
        val file = job.parts[job.index]
        val caption = SplitLogic.caption(
            PartInfo(job.sha256, job.totalBytes, job.index + 1, job.parts.size, job.name),
        )
        telegram.sendDocument(job.chatId, file.absolutePath, caption) { result ->
            when (result) {
                is TdApi.Error -> fail(job.itemId, result.message ?: "Telegram refused a part of the file.")
                is TdApi.Message -> registerSent(job.itemId, result)
                else -> fail(job.itemId, "Unexpected answer from Telegram.")
            }
        }
    }

    /** One part is safely in Telegram: free its space and send the next, or finish. */
    private fun advance(job: SplitJob) {
        val sent = job.parts[job.index]
        job.doneBytes += sent.length()
        sent.delete()
        job.index++
        if (job.index >= job.parts.size) {
            finish(job.itemId, UploadState.Done)
        } else {
            setStateIfActive(job.itemId, UploadState.Uploading((job.doneBytes.toFloat() / job.totalBytes).coerceIn(0f, 1f)))
            sendPart(job)
        }
    }

    /** A message's final result arrived. For a split file, "done" only means one more part is done. */
    private fun handleResult(id: Long, state: UploadState) {
        val job = splitJobs[id]
        if (state is UploadState.Done && job != null) advance(job) else finish(id, state)
    }

    private fun registerSent(id: Long, message: TdApi.Message) {
        itemByMessageId[message.id] = id
        val fileId = (message.content as? TdApi.MessageDocument)?.document?.document?.id
        if (fileId != null) {
            itemByFileId[fileId] = id
            splitJobs[id]?.fileId = fileId
        }

        // The result of the upload may already have arrived before we registered the message.
        val early = finishedEarly.remove(message.id)
        if (early != null) {
            handleResult(id, early)
        } else if (splitJobs[id] == null) {
            setState(id, UploadState.Uploading(0f))
        }
    }

    private fun onUpdate(obj: TdApi.Object) {
        when (obj) {
            is TdApi.UpdateFile -> {
                val id = itemByFileId[obj.file.id] ?: return
                val job = splitJobs[id]
                if (job != null) {
                    // Only the part being sent now counts; its progress is added to the parts already done.
                    if (obj.file.id == job.fileId) {
                        val sent = job.doneBytes + (obj.file.remote?.uploadedSize ?: 0L)
                        setStateIfActive(id, UploadState.Uploading((sent.toFloat() / job.totalBytes).coerceIn(0f, 1f)))
                    }
                    return
                }
                val total = maxOf(obj.file.size, obj.file.expectedSize)
                if (total > 0) {
                    val sent = obj.file.remote?.uploadedSize ?: 0L
                    setStateIfActive(id, UploadState.Uploading((sent.toFloat() / total).coerceIn(0f, 1f)))
                }
            }
            is TdApi.UpdateMessageSendSucceeded -> {
                val id = itemByMessageId.remove(obj.oldMessageId)
                if (id != null) handleResult(id, UploadState.Done) else finishedEarly[obj.oldMessageId] = UploadState.Done
            }
            is TdApi.UpdateMessageSendFailed -> {
                val state = UploadState.Failed(obj.error?.message ?: "Upload failed")
                val id = itemByMessageId.remove(obj.oldMessageId)
                if (id != null) finish(id, state) else finishedEarly[obj.oldMessageId] = state
            }
        }
    }

    private fun finish(id: Long, state: UploadState) {
        setState(id, state)
        cleanup(id)
    }

    private fun fail(id: Long, message: String) = finish(id, UploadState.Failed(message))

    private fun cleanup(id: Long) {
        splitJobs.remove(id)
        workDirs.remove(id)?.deleteRecursively()
        itemByFileId.entries.removeIf { it.value == id }
    }

    private fun setState(id: Long, state: UploadState) {
        _items.update { list -> list.map { if (it.id == id) it.copy(state = state) else it } }
    }

    /** Progress updates must not overwrite a finished state that arrived first. */
    private fun setStateIfActive(id: Long, state: UploadState) {
        _items.update { list ->
            list.map {
                if (it.id == id && (it.state is UploadState.Preparing || it.state is UploadState.Uploading)) {
                    it.copy(state = state)
                } else {
                    it
                }
            }
        }
    }

    private fun describe(uri: Uri): Pair<String, Long> {
        var name = "file"
        var size = -1L
        try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)?.let { name = it }
                    if (!cursor.isNull(1)) size = cursor.getLong(1)
                }
            }
        } catch (e: Exception) {
            // keep the defaults
        }
        return name to size
    }
}
