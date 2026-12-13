package com.tgdrive.app.transfer

/** What a part of a split file says about itself (stored in the message caption in Telegram). */
data class PartInfo(
    val sha256: String,
    val totalBytes: Long,
    /** 1-based position of this part. */
    val index: Int,
    val total: Int,
    val originalName: String,
)

/**
 * Files over the Telegram limit are cut into numbered parts and uploaded one after another.
 * Each part carries the whole file's checksum, so the app can put them back together later and check
 * that the result is exactly the original.
 */
object SplitLogic {
    /** 1900 MiB, safely under Telegram's 2000 MiB limit for a single file. */
    const val PART_SIZE: Long = 1900L * 1024 * 1024

    private const val PREFIX = "tgdrive-split|v1|"

    fun needsSplit(sizeBytes: Long): Boolean = sizeBytes > PART_SIZE

    fun partCount(sizeBytes: Long): Int = ((sizeBytes + PART_SIZE - 1) / PART_SIZE).toInt()

    fun partName(safeName: String, index: Int, total: Int): String =
        "%s.part%03dof%03d".format(safeName, index, total)

    fun caption(info: PartInfo): String =
        PREFIX + listOf(info.sha256, info.totalBytes, info.index, info.total, info.originalName).joinToString("|")

    fun parseCaption(text: String?): PartInfo? {
        if (text == null || !text.startsWith(PREFIX)) return null
        val fields = text.removePrefix(PREFIX).split("|", limit = 5)
        if (fields.size != 5) return null
        val sha = fields[0]
        val totalBytes = fields[1].toLongOrNull() ?: return null
        val index = fields[2].toIntOrNull() ?: return null
        val total = fields[3].toIntOrNull() ?: return null
        val name = fields[4]
        if (sha.length != 64 || total < 2 || index !in 1..total || totalBytes <= 0 || name.isBlank()) return null
        return PartInfo(sha, totalBytes, index, total, name)
    }

    /**
     * Replaces the parts of each split file with one entry (its [LibraryItem.parts] hold the parts, in order).
     * Everything else passes through. The result is newest first.
     */
    fun group(items: List<LibraryItem>): List<LibraryItem> {
        val singles = items.filter { it.part == null }
        val groups = items.filter { it.part != null }.groupBy {
            val p = it.part!!
            Triple(p.sha256, p.originalName, p.total)
        }
        val merged = groups.values.map { list ->
            val sorted = list.sortedBy { it.part!!.index }.distinctBy { it.part!!.index }
            val first = sorted.first()
            val info = first.part!!
            val missing = info.total - sorted.size
            LibraryItem(
                messageId = first.messageId,
                name = info.originalName,
                mimeType = first.mimeType,
                sizeBytes = info.totalBytes,
                dateSeconds = sorted.maxOf { it.dateSeconds },
                fileId = first.fileId,
                localPath = null,
                progress = null,
                error = if (missing > 0) "$missing of ${info.total} parts are missing in the channel." else null,
                parts = sorted,
            )
        }
        return (singles + merged).sortedByDescending { it.dateSeconds }
    }
}
