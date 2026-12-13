package com.tgdrive.app.transfer

import java.util.Locale

enum class FileCategory(val label: String) {
    ALL("All"),
    PHOTOS("Photos"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    DOCUMENTS("Documents"),
    ARCHIVES("Archives"),
    OTHER("Other"),
}

enum class SortBy(val label: String) {
    NEWEST("Newest first"),
    OLDEST("Oldest first"),
    NAME("Name A-Z"),
    SIZE("Largest first"),
}

object Categories {
    private val photos = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "avif")
    private val videos = setOf("mp4", "mkv", "mov", "avi", "webm", "3gp", "m4v", "flv", "wmv", "ts")
    private val audio = setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus", "wma", "amr")
    private val documents = setOf(
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "rtf", "odt", "ods", "odp",
        "csv", "epub", "md", "json", "xml", "html", "htm",
    )
    private val archives = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz")

    /** The extension decides first (Telegram often labels documents "application/octet-stream"). Never returns ALL. */
    fun of(name: String, mimeType: String): FileCategory {
        val ext = fileExtension(name)
        val mime = mimeType.lowercase(Locale.ROOT)
        return when {
            ext in photos -> FileCategory.PHOTOS
            ext in videos -> FileCategory.VIDEOS
            ext in audio -> FileCategory.AUDIO
            ext in documents -> FileCategory.DOCUMENTS
            ext in archives -> FileCategory.ARCHIVES
            mime.startsWith("image/") -> FileCategory.PHOTOS
            mime.startsWith("video/") -> FileCategory.VIDEOS
            mime.startsWith("audio/") -> FileCategory.AUDIO
            mime.startsWith("text/") || mime == "application/pdf" -> FileCategory.DOCUMENTS
            else -> FileCategory.OTHER
        }
    }
}

object LibraryFilter {
    /** Keeps files of [category] whose name contains every word of [query], then sorts them. */
    fun apply(
        items: List<LibraryItem>,
        category: FileCategory,
        query: String,
        sort: SortBy,
        /** When not null, only these files (starred ones). */
        favorites: Set<Long>? = null,
        /** When not null, only these files, most recently opened first. */
        recents: List<Long>? = null,
    ): List<LibraryItem> {
        val words = query.lowercase(Locale.ROOT).split(' ', '\t').filter { it.isNotBlank() }
        val filtered = items.filter { item ->
            val lowerName = item.name.lowercase(Locale.ROOT)
            (category == FileCategory.ALL || Categories.of(item.name, item.mimeType) == category) &&
                (favorites == null || item.messageId in favorites) &&
                (recents == null || item.messageId in recents) &&
                words.all { lowerName.contains(it) }
        }
        if (recents != null) return filtered.sortedBy { recents.indexOf(it.messageId) }
        return when (sort) {
            SortBy.NEWEST -> filtered.sortedByDescending { it.dateSeconds }
            SortBy.OLDEST -> filtered.sortedBy { it.dateSeconds }
            SortBy.NAME -> filtered.sortedBy { it.name.lowercase(Locale.ROOT) }
            SortBy.SIZE -> filtered.sortedByDescending { it.sizeBytes }
        }
    }
}
