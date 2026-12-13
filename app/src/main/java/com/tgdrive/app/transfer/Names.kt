package com.tgdrive.app.transfer

import java.util.Locale

/** Makes a file name safe to use on the phone's storage while keeping it readable. */
fun safeFileName(name: String): String {
    val cleaned = name
        .map { c -> if (c in "\\/:*?\"<>|" || c.isISOControl()) '_' else c }
        .joinToString("")
        .trim()
        .trim('.')
    if (cleaned.isEmpty()) return "file"
    if (cleaned.length <= 120) return cleaned
    // Too long: keep the end so the extension survives.
    return cleaned.takeLast(120)
}

/** "photo.JPG" -> "jpg", "archive" -> "". */
fun fileExtension(name: String): String {
    val dot = name.lastIndexOf('.')
    if (dot < 0 || dot == name.lastIndex) return ""
    return name.substring(dot + 1).lowercase(Locale.ROOT)
}

/** 1536 -> "1.5 KB". Uses 1000-based units like most phones do. */
fun formatBytes(bytes: Long): String {
    if (bytes < 1000) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unit = -1
    while (value >= 1000 && unit < units.lastIndex) {
        value /= 1000
        unit++
    }
    val text = if (value >= 100) String.format(Locale.US, "%.0f", value) else String.format(Locale.US, "%.1f", value)
    return "$text ${units[unit]}"
}
