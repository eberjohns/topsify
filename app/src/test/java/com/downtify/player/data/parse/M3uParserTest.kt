package com.downtify.player.data.parse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class M3uParserTest {

    @Test
    fun matchesByLongestPathSuffixAndIgnoresComments() {
        val m3u = """
            #EXTM3U
            #EXTINF:231,Tyaagaraaja, Harmony - Endharo Mahaanubhaavulu
            ../Vidyasagar/Devadoothan (Original Motion Picture Soundtrack)/Tyaagaraaja, Harmony - Endharo Mahaanubhaavulu.mp3
            #EXTINF:200,Artist - Duplicate Name
            ../ArtistB/Album2/SameName.mp3
        """.trimIndent()

        val songIds = listOf(
            "Vidyasagar/Devadoothan (Original Motion Picture Soundtrack)/Tyaagaraaja, Harmony - Endharo Mahaanubhaavulu.mp3",
            "ArtistA/Album1/SameName.mp3",
            "ArtistB/Album2/SameName.mp3"
        )

        val entries = M3uParser.parseEntries(m3u)
        val matched = M3uParser.matchEntriesToSongIds(entries, songIds)
        assertEquals(
            listOf(
                "Vidyasagar/Devadoothan (Original Motion Picture Soundtrack)/Tyaagaraaja, Harmony - Endharo Mahaanubhaavulu.mp3",
                "ArtistB/Album2/SameName.mp3"
            ),
            matched
        )
    }

    @Test
    fun toleratesBadUtf8Bytes() {
        val valid = "../Artist/Album/Song.mp3\n".toByteArray(Charsets.UTF_8)
        val badBytes = byteArrayOf(0xFF.toByte(), 0xFE.toByte(), '\n'.code.toByte()) + valid
        val entries = M3uParser.parseEntries(badBytes)
        assertTrue(entries.contains("../Artist/Album/Song.mp3"))
    }

    @Test
    fun parsesSampleMelodyM3uIfPresent() {
        val sample = File("../samples/Melody.m3u")
        if (!sample.exists()) return
        val entries = M3uParser.parseEntries(sample.readBytes())
        assertTrue(entries.size > 50)
        assertTrue(entries.first().startsWith("../"))
    }
}
