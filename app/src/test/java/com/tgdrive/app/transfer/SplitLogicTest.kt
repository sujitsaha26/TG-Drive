package com.tgdrive.app.transfer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SplitLogicTest {
    private val sha = "a".repeat(64)

    private fun single(id: Long, name: String, date: Int = 0) = LibraryItem(
        messageId = id, name = name, mimeType = "", sizeBytes = 10, dateSeconds = date,
        fileId = id.toInt(), localPath = null, progress = null, error = null,
    )

    private fun part(id: Long, index: Int, total: Int, name: String = "big.mkv", date: Int = 0, sha: String = this.sha) =
        LibraryItem(
            messageId = id, name = SplitLogic.partName(name, index, total), mimeType = "", sizeBytes = 100,
            dateSeconds = date, fileId = id.toInt(), localPath = null, progress = null, error = null,
            part = PartInfo(sha, 250, index, total, name),
        )

    @Test
    fun smallFilesAreNotSplit() {
        assertFalse(SplitLogic.needsSplit(SplitLogic.PART_SIZE))
        assertTrue(SplitLogic.needsSplit(SplitLogic.PART_SIZE + 1))
    }

    @Test
    fun partCountRoundsUp() {
        assertEquals(1, SplitLogic.partCount(1))
        assertEquals(1, SplitLogic.partCount(SplitLogic.PART_SIZE))
        assertEquals(2, SplitLogic.partCount(SplitLogic.PART_SIZE + 1))
        // A 4 GB file needs 3 parts of at most 1900 MiB.
        assertEquals(3, SplitLogic.partCount(4_000_000_000L))
    }

    @Test
    fun partsAreNamedInOrder() {
        assertEquals("movie.mkv.part002of003", SplitLogic.partName("movie.mkv", 2, 3))
    }

    @Test
    fun captionRoundTripsEvenWithPipesInTheName() {
        val info = PartInfo(sha, 4_000_000_000L, 2, 3, "a|b|c.zip")
        assertEquals(info, SplitLogic.parseCaption(SplitLogic.caption(info)))
    }

    @Test
    fun foreignOrBrokenCaptionsAreIgnored() {
        assertNull(SplitLogic.parseCaption(null))
        assertNull(SplitLogic.parseCaption("holiday photo"))
        assertNull(SplitLogic.parseCaption("tgdrive-split|v1|short|1|1|2|x"))
        assertNull(SplitLogic.parseCaption("tgdrive-split|v1|$sha|100|5|3|x.bin"))
        assertNotNull(SplitLogic.parseCaption("tgdrive-split|v1|$sha|100|1|3|x.bin"))
    }

    @Test
    fun completePartsBecomeOneFile() {
        val grouped = SplitLogic.group(
            listOf(part(3, 3, 3, date = 5), part(1, 1, 3, date = 5), part(2, 2, 3, date = 5), single(9, "note.txt", date = 1)),
        )
        assertEquals(2, grouped.size)
        val big = grouped.first { it.name == "big.mkv" }
        assertEquals(listOf(1L, 2L, 3L), big.parts.map { it.messageId })
        assertEquals(250L, big.sizeBytes)
        assertEquals(1L, big.messageId)
        assertNull(big.error)
    }

    @Test
    fun missingPartsAreReported() {
        val grouped = SplitLogic.group(listOf(part(1, 1, 3), part(3, 3, 3)))
        assertEquals(1, grouped.size)
        assertEquals("1 of 3 parts are missing in the channel.", grouped[0].error)
    }

    @Test
    fun differentFilesWithTheSameNameStaySeparate() {
        val other = "b".repeat(64)
        val grouped = SplitLogic.group(
            listOf(part(1, 1, 2), part(2, 2, 2), part(3, 1, 2, sha = other), part(4, 2, 2, sha = other)),
        )
        assertEquals(2, grouped.size)
    }

    @Test
    fun resultIsNewestFirst() {
        val grouped = SplitLogic.group(listOf(single(1, "old.txt", date = 1), part(2, 1, 2, date = 9), part(3, 2, 2, date = 9)))
        assertEquals("big.mkv", grouped.first().name)
    }
}
