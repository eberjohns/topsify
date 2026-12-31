package com.downtify.player.data.scan

import com.downtify.player.data.db.SongEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DuplicateDetectorTest {

    @Test
    fun hidesDuplicateOnlyWhenFileNameAndSizeMatch() {
        val songs = listOf(
            song(id = "Artist/Avatharam/A - Song.mp3", size = 5_000_000L),
            song(id = "Artist/Avatharam (Original Motion Picture Soundtrack)/A - Song.mp3", size = 5_000_000L),
            song(id = "Artist/Other/A - Song.mp3", size = 4_000_000L)
        )

        val marked = DuplicateDetector.markDuplicates(songs)
        assertFalse(marked[0].isDuplicate)
        assertTrue(marked[1].isDuplicate)
        assertFalse(marked[2].isDuplicate)
        assertEquals(2, marked.count { !it.isDuplicate })
    }

    private fun song(id: String, size: Long) = SongEntity(
        id = id,
        title = "Song",
        album = "Album",
        primaryArtist = "Artist",
        trackNumber = 1,
        durationMs = 180_000L,
        sizeBytes = size,
        lastModifiedMs = 1_000L,
        addedAt = 1_000L,
        lrcPath = null,
        coverPath = null
    )
}
