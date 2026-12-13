package com.tgdrive.app.transfer

import org.junit.Assert.assertEquals
import org.junit.Test

class CategoriesTest {
    private fun item(name: String, mime: String = "", date: Int = 0, size: Long = 0, id: Long = 1) = LibraryItem(
        messageId = id,
        name = name,
        mimeType = mime,
        sizeBytes = size,
        dateSeconds = date,
        fileId = id.toInt(),
        localPath = null,
        progress = null,
        error = null,
    )

    @Test
    fun extensionDecidesCategory() {
        assertEquals(FileCategory.PHOTOS, Categories.of("a.JPG", "application/octet-stream"))
        assertEquals(FileCategory.VIDEOS, Categories.of("movie.mkv", ""))
        assertEquals(FileCategory.AUDIO, Categories.of("song.flac", ""))
        assertEquals(FileCategory.DOCUMENTS, Categories.of("report.pdf", ""))
        assertEquals(FileCategory.ARCHIVES, Categories.of("backup.7z", ""))
    }

    @Test
    fun mimeTypeIsUsedWhenExtensionIsUnknown() {
        assertEquals(FileCategory.PHOTOS, Categories.of("noext", "image/png"))
        assertEquals(FileCategory.VIDEOS, Categories.of("clip", "video/mp4"))
        assertEquals(FileCategory.OTHER, Categories.of("data.bin", "application/octet-stream"))
    }

    @Test
    fun categoryFilterAndSearchWork() {
        val items = listOf(
            item("Holiday Photo.jpg", id = 1),
            item("holiday notes.txt", id = 2),
            item("song.mp3", id = 3),
        )
        val photos = LibraryFilter.apply(items, FileCategory.PHOTOS, "", SortBy.NAME)
        assertEquals(listOf(1L), photos.map { it.messageId })

        val search = LibraryFilter.apply(items, FileCategory.ALL, "HOLIDAY", SortBy.NAME)
        assertEquals(listOf(2L, 1L), search.map { it.messageId })

        val both = LibraryFilter.apply(items, FileCategory.ALL, "holiday photo", SortBy.NAME)
        assertEquals(listOf(1L), both.map { it.messageId })
    }

    @Test
    fun sortingWorks() {
        val items = listOf(
            item("b", date = 20, size = 5, id = 1),
            item("a", date = 30, size = 50, id = 2),
            item("c", date = 10, size = 500, id = 3),
        )
        assertEquals(listOf(2L, 1L, 3L), LibraryFilter.apply(items, FileCategory.ALL, "", SortBy.NEWEST).map { it.messageId })
        assertEquals(listOf(3L, 1L, 2L), LibraryFilter.apply(items, FileCategory.ALL, "", SortBy.OLDEST).map { it.messageId })
        assertEquals(listOf(2L, 1L, 3L), LibraryFilter.apply(items, FileCategory.ALL, "", SortBy.NAME).map { it.messageId })
        assertEquals(listOf(3L, 2L, 1L), LibraryFilter.apply(items, FileCategory.ALL, "", SortBy.SIZE).map { it.messageId })
    }
}

class UserListFilterTest {
    private fun item(id: Long, name: String = "f$id.txt") = LibraryItem(
        messageId = id, name = name, mimeType = "", sizeBytes = 1, dateSeconds = id.toInt(),
        fileId = id.toInt(), localPath = null, progress = null, error = null,
    )

    private val all = listOf(item(1), item(2), item(3))

    @Test
    fun favoritesOnlyKeepsStarredFiles() {
        val r = LibraryFilter.apply(all, FileCategory.ALL, "", SortBy.NEWEST, favorites = setOf(1L, 3L))
        assertEquals(listOf(3L, 1L), r.map { it.messageId })
    }

    @Test
    fun recentsAreOrderedByWhenTheyWereOpened() {
        val r = LibraryFilter.apply(all, FileCategory.ALL, "", SortBy.NEWEST, recents = listOf(2L, 1L))
        assertEquals(listOf(2L, 1L), r.map { it.messageId })
    }

    @Test
    fun recentListMovesRepeatsToFrontAndIsCapped() {
        assertEquals(listOf(2L, 1L, 3L), RecentList.push(listOf(1L, 2L, 3L), 2L))
        assertEquals(listOf(9L, 1L), RecentList.push(listOf(1L, 2L), 9L, max = 2))
    }
}
