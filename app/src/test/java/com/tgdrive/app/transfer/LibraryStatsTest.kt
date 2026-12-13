package com.tgdrive.app.transfer

import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryStatsTest {
    private fun item(name: String, size: Long, local: String? = null, id: Long = name.hashCode().toLong()) = LibraryItem(
        messageId = id,
        name = name,
        mimeType = "",
        sizeBytes = size,
        dateSeconds = 0,
        fileId = 1,
        localPath = local,
        progress = null,
        error = null,
    )

    @Test
    fun emptyLibraryHasZeroEverywhere() {
        val stats = LibraryStats.compute(emptyList())
        assertEquals(0, stats.totalFiles)
        assertEquals(0L, stats.totalBytes)
        assertEquals(6, stats.byCategory.size)
        assertEquals(0, stats.byCategory.sumOf { it.count })
    }

    @Test
    fun countsAndSizesAreGroupedByCategory() {
        val stats = LibraryStats.compute(
            listOf(
                item("a.jpg", 100),
                item("b.png", 50),
                item("c.mp4", 1000, local = "/x/c.mp4"),
                item("d.zip", 10),
            ),
        )
        assertEquals(4, stats.totalFiles)
        assertEquals(1160L, stats.totalBytes)
        assertEquals(1, stats.onPhoneFiles)
        assertEquals(1000L, stats.onPhoneBytes)
        val photos = stats.byCategory.first { it.category == FileCategory.PHOTOS }
        assertEquals(2, photos.count)
        assertEquals(150L, photos.bytes)
        assertEquals(1, stats.byCategory.first { it.category == FileCategory.ARCHIVES }.count)
    }

    @Test
    fun unknownSizeCountsAsZero() {
        val stats = LibraryStats.compute(listOf(item("a.pdf", -1)))
        assertEquals(1, stats.totalFiles)
        assertEquals(0L, stats.totalBytes)
    }

    @Test
    fun allIsNeverACategoryEntry() {
        val stats = LibraryStats.compute(emptyList())
        assertEquals(false, stats.byCategory.any { it.category == FileCategory.ALL })
    }
}
