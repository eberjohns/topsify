package com.downtify.player.data.parse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ArtistJsonParserTest {

    @Test
    fun handlesMissingFieldsAndUnknownKeys() {
        val raw = """{"name": "Test", "extra_field": 123}"""
        val parsed = ArtistJsonParser.parse(raw)
        assertNotNull(parsed)
        assertEquals("Test", parsed?.name)
        assertEquals("", parsed?.bio)
        assertTrue(parsed?.relatedArtists?.isEmpty() == true)
    }

    @Test
    fun returnsNullOnInvalidJson() {
        assertNull(ArtistJsonParser.parse("{not valid"))
    }

    @Test
    fun parsesSampleAgamJsonIfPresent() {
        val sample = File("../samples/Agam.json")
        if (!sample.exists()) return
        val parsed = ArtistJsonParser.parse(sample.readText())
        assertNotNull(parsed)
        assertEquals("Agam", parsed?.name)
        assertEquals("Rock", parsed?.genre)
        assertTrue(parsed?.relatedArtists?.contains("A.R. Rahman") == true)
    }
}
