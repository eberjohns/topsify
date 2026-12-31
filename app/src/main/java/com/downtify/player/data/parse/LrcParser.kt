package com.downtify.player.data.parse

data class LrcLine(
    val timeMs: Long,
    val text: String
)

sealed interface LrcDocument {
    data class Synced(val lines: List<LrcLine>) : LrcDocument
    data class PlainText(val lines: List<String>) : LrcDocument
}

object LrcParser {
    private val TIME_TAG_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val OFFSET_TAG_REGEX = Regex("""^\[offset:\s*([+-]?\d+)\s*]$""", RegexOption.IGNORE_CASE)
    private val META_TAG_REGEX = Regex("""^\[[a-zA-Z]{1,10}:.*]$""")

    fun parse(content: String): LrcDocument {
        val rawLines = content.lines()
        var offsetMs = 0L
        val synced = mutableListOf<LrcLine>()
        val plain = mutableListOf<String>()

        for (rawLine in rawLines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            val offsetMatch = OFFSET_TAG_REGEX.matchEntire(line)
            if (offsetMatch != null) {
                offsetMs = offsetMatch.groupValues[1].toLongOrNull() ?: 0L
                continue
            }

            val timeMatches = TIME_TAG_REGEX.findAll(line).toList()
            if (timeMatches.isNotEmpty()) {
                val text = TIME_TAG_REGEX.replace(line, "").trim()
                for (match in timeMatches) {
                    val minutes = match.groupValues[1].toLongOrNull() ?: 0L
                    val seconds = match.groupValues[2].toLongOrNull() ?: 0L
                    val fracStr = match.groupValues[3]
                    val millis = when (fracStr.length) {
                        0 -> 0L
                        1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                        2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                        else -> fracStr.take(3).toLongOrNull() ?: 0L
                    }
                    val rawTimeMs = minutes * 60_000L + seconds * 1_000L + millis
                    val adjustedMs = maxOf(0L, rawTimeMs - offsetMs)
                    synced.add(LrcLine(timeMs = adjustedMs, text = text))
                }
            } else if (!META_TAG_REGEX.matches(line)) {
                plain.add(line)
            }
        }

        return if (synced.isNotEmpty()) {
            LrcDocument.Synced(synced.sortedBy { it.timeMs })
        } else {
            LrcDocument.PlainText(plain)
        }
    }
}
