package com.downtify.player.data.parse

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

object M3uParser {

    fun parseEntries(bytes: ByteArray): List<String> {
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPLACE)
            .onUnmappableCharacter(CodingErrorAction.REPLACE)
        val text = decoder.decode(ByteBuffer.wrap(bytes)).toString()
        return parseEntries(text)
    }

    fun parseEntries(text: String): List<String> {
        return text.lines()
            .map { it.trim().trimStart('\uFEFF') }
            .filter { it.isNotEmpty() && !it.startsWith('#') }
    }

    fun matchEntriesToSongIds(
        entries: List<String>,
        songIds: Collection<String>
    ): List<String> {
        if (entries.isEmpty() || songIds.isEmpty()) return emptyList()

        val normalizedSongPairs = songIds.map { id ->
            id to normalizeSegments(id)
        }
        val byFileName = mutableMapOf<String, MutableList<String>>()
        for ((id, segments) in normalizedSongPairs) {
            val fileName = segments.lastOrNull() ?: continue
            byFileName.getOrPut(fileName) { mutableListOf() }.add(id)
        }

        val matched = mutableListOf<String>()
        for (entry in entries) {
            val entrySegments = normalizeSegments(entry)
            if (entrySegments.isEmpty()) continue

            val fileName = entrySegments.last()
            val candidates = byFileName[fileName]
            if (candidates != null && candidates.size == 1 && entrySegments.size == 1) {
                matched.add(candidates.first())
                continue
            }

            var bestId: String? = null
            var bestScore = 0
            for ((songId, songSegments) in normalizedSongPairs) {
                val score = commonSuffixLength(entrySegments, songSegments)
                if (score > bestScore) {
                    bestScore = score
                    bestId = songId
                }
            }

            if (bestId != null && bestScore > 0) {
                matched.add(bestId)
            }
        }
        return matched
    }

    private fun normalizeSegments(path: String): List<String> {
        return path.replace('\\', '/')
            .split('/')
            .filter { it.isNotEmpty() && it != "." && it != ".." }
    }

    private fun commonSuffixLength(a: List<String>, b: List<String>): Int {
        var i = a.size - 1
        var j = b.size - 1
        var count = 0
        while (i >= 0 && j >= 0 && a[i] == b[j]) {
            count++
            i--
            j--
        }
        return count
    }
}
