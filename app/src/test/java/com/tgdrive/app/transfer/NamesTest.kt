package com.tgdrive.app.transfer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NamesTest {
    @Test
    fun illegalCharactersBecomeUnderscores() {
        assertEquals("a_b_c.txt", safeFileName("a/b:c.txt"))
    }

    @Test
    fun emptyOrDotsFallBack() {
        assertEquals("file", safeFileName("   "))
        assertEquals("file", safeFileName("..."))
    }

    @Test
    fun longNamesKeepTheirExtension() {
        val result = safeFileName("x".repeat(300) + ".mp4")
        assertEquals(120, result.length)
        assertTrue(result.endsWith(".mp4"))
    }

    @Test
    fun extensionIsLowercasedOrEmpty() {
        assertEquals("jpg", fileExtension("photo.JPG"))
        assertEquals("gz", fileExtension("backup.tar.gz"))
        assertEquals("", fileExtension("archive"))
        assertEquals("", fileExtension("ends."))
    }

    @Test
    fun bytesAreFormatted() {
        assertEquals("999 B", formatBytes(999))
        assertEquals("1.5 KB", formatBytes(1_500))
        assertEquals("12.3 MB", formatBytes(12_300_000))
        assertEquals("2.0 GB", formatBytes(2_000_000_000))
    }
}
