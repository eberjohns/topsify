package com.downtify.player.data.parse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SongNameParserTest {

    @Test
    fun parsesVivekMervinFolderWithHyphen() {
        val result = SongNameParser.parseFileName(
            fileName = "Vivek - Mervin, Anirudh Ravichander, Mervin Solomon - Guleba.mp3",
            topFolderName = "Vivek - Mervin"
        )
        assertEquals(
            listOf("Vivek - Mervin", "Anirudh Ravichander", "Mervin Solomon"),
            result.artists
        )
        assertEquals("Guleba", result.title)
    }

    @Test
    fun parsesTitleContainingHyphen() {
        val result = SongNameParser.parseFileName(
            fileName = "A, B - Arabic Kuthu - Halamithi Habibo (From Beast).mp3",
            topFolderName = "A"
        )
        assertEquals(listOf("A", "B"), result.artists)
        assertEquals("Arabic Kuthu - Halamithi Habibo (From Beast)", result.title)
    }

    @Test
    fun parsesNonAsciiNames() {
        val result = SongNameParser.parseFileName(
            fileName = "Salim–Sulaiman, Tōžé - “Nāma”.mp3",
            topFolderName = "Salim–Sulaiman"
        )
        assertEquals(listOf("Salim–Sulaiman", "Tōžé"), result.artists)
        assertEquals("“Nāma”", result.title)
    }

    @Test
    fun parsesEmbeddedArtistsWithSemicolonSpace() {
        val artists = SongNameParser.parseEmbeddedArtists(
            "Vivek - Mervin; Anirudh Ravichander; Mervin Solomon"
        )
        assertEquals(
            listOf("Vivek - Mervin", "Anirudh Ravichander", "Mervin Solomon"),
            artists
        )
    }

    @Test
    fun parsesTrackNumbers() {
        assertEquals(1, SongNameParser.parseTrackNumber("1/4"))
        assertEquals(12, SongNameParser.parseTrackNumber("12"))
        assertNull(SongNameParser.parseTrackNumber(null))
    }
}
