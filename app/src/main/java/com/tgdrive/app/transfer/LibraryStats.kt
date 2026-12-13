package com.tgdrive.app.transfer

data class CategoryStat(val category: FileCategory, val count: Int, val bytes: Long)

/** Numbers shown on the Home dashboard. */
data class LibraryStats(
    val totalFiles: Int,
    val totalBytes: Long,
    val onPhoneFiles: Int,
    val onPhoneBytes: Long,
    /** One entry for every category except ALL, in a fixed order (empty ones included). */
    val byCategory: List<CategoryStat>,
) {
    companion object {
        fun compute(items: List<LibraryItem>): LibraryStats {
            val kinds = FileCategory.entries.filter { it != FileCategory.ALL }
            val counts = HashMap<FileCategory, Int>()
            val sizes = HashMap<FileCategory, Long>()
            var total = 0L
            var phoneFiles = 0
            var phoneBytes = 0L
            for (item in items) {
                val size = item.sizeBytes.coerceAtLeast(0L)
                val kind = Categories.of(item.name, item.mimeType)
                counts[kind] = (counts[kind] ?: 0) + 1
                sizes[kind] = (sizes[kind] ?: 0L) + size
                total += size
                if (item.localPath != null) {
                    phoneFiles++
                    phoneBytes += size
                }
            }
            return LibraryStats(
                totalFiles = items.size,
                totalBytes = total,
                onPhoneFiles = phoneFiles,
                onPhoneBytes = phoneBytes,
                byCategory = kinds.map { CategoryStat(it, counts[it] ?: 0, sizes[it] ?: 0L) },
            )
        }
    }
}
