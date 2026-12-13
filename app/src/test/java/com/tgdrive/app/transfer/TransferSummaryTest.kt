package com.tgdrive.app.transfer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TransferSummaryTest {
    private fun upload(state: UploadState) = UploadItem(1, "f", 10, state)

    private fun download(progress: Float?) = LibraryItem(
        messageId = 1, name = "f", mimeType = "", sizeBytes = 10, dateSeconds = 0,
        fileId = 1, localPath = null, progress = progress, error = null,
    )

    @Test
    fun nothingActiveGivesNoPercent() {
        val s = TransferSummary.of(listOf(upload(UploadState.Done), upload(UploadState.Failed("x"))), listOf(download(null)))
        assertEquals(0, s.active)
        assertNull(s.percent)
    }

    @Test
    fun countsAndAveragesActiveTransfers() {
        val s = TransferSummary.of(
            listOf(upload(UploadState.Preparing), upload(UploadState.Uploading(0.5f)), upload(UploadState.Done)),
            listOf(download(1f)),
        )
        assertEquals(2, s.uploads)
        assertEquals(1, s.downloads)
        assertEquals(50, s.percent) // (0 + 0.5 + 1) / 3
    }

    @Test
    fun describeUsesSingularAndPlural() {
        assertEquals("Uploading 1 file", TransferSummary(1, 0, 10).describe())
        assertEquals("Uploading 2 files · Downloading 1 file", TransferSummary(2, 1, 10).describe())
    }
}
