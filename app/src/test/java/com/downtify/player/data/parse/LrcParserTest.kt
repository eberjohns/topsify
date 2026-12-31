package com.downtify.player.data.parse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LrcParserTest {

    @Test
    fun parsesMultipleStampsPerLineAndSorts() {
        val lrc = """
            [ar:Test Artist]
            [ti:Test Song]
            [00:10.00][01:05.50] Chorus line
            [00:20.00] Verse line
        """.trimIndent()

        val doc = LrcParser.parse(lrc)
        assertTrue(doc is LrcDocument.Synced)
        val lines = (doc as LrcDocument.Synced).lines
        assertEquals(3, lines.size)
        assertEquals(10_000L, lines[0].timeMs)
        assertEquals("Chorus line", lines[0].text)
        assertEquals(20_000L, lines[1].timeMs)
        assertEquals("Verse line", lines[1].text)
        assertEquals(65_500L, lines[2].timeMs)
        assertEquals("Chorus line", lines[2].text)
    }

    @Test
    fun honoursPositiveOffsetShowingLyricsEarlier() {
        val lrc = """
            [offset:500]
            [00:05.00] Line one
            [00:00.20] Clamped to zero
        """.trimIndent()

        val doc = LrcParser.parse(lrc) as LrcDocument.Synced
        assertEquals(0L, doc.lines[0].timeMs)
        assertEquals(4_500L, doc.lines[1].timeMs)
    }

    @Test
    fun fallsBackToPlainTextWhenNoTimestamps() {
        val lrc = """
            [ar:Someone]
            First line
            Second line
        """.trimIndent()

        val doc = LrcParser.parse(lrc)
        assertTrue(doc is LrcDocument.PlainText)
        assertEquals(listOf("First line", "Second line"), (doc as LrcDocument.PlainText).lines)
    }

    @Test
    fun parsesSampleGulebaLrcIfPresent() {
        val sample = File("../samples/Vivek - Mervin/Gulaebaghavali (Original Motion Picture Soundtrack)/Vivek - Mervin, Anirudh Ravichander, Mervin Solomon - Guleba.lrc")
        if (!sample.exists()) return
        val doc = LrcParser.parse(sample.readText())
        assertTrue(doc is LrcDocument.Synced)
        val synced = doc as LrcDocument.Synced
        assertTrue(synced.lines.size > 50)
        assertEquals(6_060L, synced.lines.first().timeMs)
    }
}
