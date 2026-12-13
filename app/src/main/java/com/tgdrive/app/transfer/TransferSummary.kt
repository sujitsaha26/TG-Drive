package com.tgdrive.app.transfer

/** What is being transferred right now, used for the notification. */
data class TransferSummary(
    val uploads: Int,
    val downloads: Int,
    /** Average progress of everything active, 0..100, or null when nothing is active. */
    val percent: Int?,
) {
    val active: Int get() = uploads + downloads

    fun describe(): String {
        val parts = mutableListOf<String>()
        if (uploads > 0) parts += "Uploading $uploads ${if (uploads == 1) "file" else "files"}"
        if (downloads > 0) parts += "Downloading $downloads ${if (downloads == 1) "file" else "files"}"
        return parts.joinToString(" · ").ifEmpty { "Finishing up" }
    }

    companion object {
        fun of(uploads: List<UploadItem>, downloads: List<LibraryItem>): TransferSummary {
            val progresses = mutableListOf<Float>()
            var uploading = 0
            for (item in uploads) {
                when (val state = item.state) {
                    UploadState.Preparing -> { uploading++; progresses += 0f }
                    is UploadState.Uploading -> { uploading++; progresses += state.progress }
                    else -> Unit
                }
            }
            var downloading = 0
            for (item in downloads) {
                val progress = item.progress ?: continue
                downloading++
                progresses += progress
            }
            val percent = if (progresses.isEmpty()) null else (progresses.average() * 100).toInt().coerceIn(0, 100)
            return TransferSummary(uploading, downloading, percent)
        }
    }
}
