package com.downtify.player.data.parse

data class ParsedSongName(
    val artists: List<String>,
    val title: String
)

object SongNameParser {

    fun parseFileName(
        fileName: String,
        topFolderName: String
    ): ParsedSongName {
        val baseName = stripAudioExtension(fileName).trim()
        val folder = topFolderName.trim()

        val searchStart = if (
            folder.isNotEmpty() &&
            baseName.startsWith(folder) &&
            (baseName.length == folder.length ||
                baseName[folder.length] == ',' ||
                baseName.startsWith(" - ", startIndex = folder.length))
        ) {
            folder.length
        } else {
            0
        }

        val sepIndex = baseName.indexOf(" - ", startIndex = searchStart)
        if (sepIndex <= 0) {
            val fallbackArtists = if (folder.isNotEmpty()) listOf(folder) else emptyList()
            return ParsedSongName(artists = fallbackArtists, title = baseName)
        }

        val artistsPart = baseName.substring(0, sepIndex).trim()
        val titlePart = baseName.substring(sepIndex + 3).trim()

        val artists = artistsPart
            .split(", ")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        return ParsedSongName(
            artists = artists.ifEmpty { if (folder.isNotEmpty()) listOf(folder) else emptyList() },
            title = titlePart.ifEmpty { baseName }
        )
    }

    fun parseEmbeddedArtists(rawArtistTag: String?): List<String> {
        if (rawArtistTag.isNullOrBlank()) return emptyList()
        return rawArtistTag
            .split("; ")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    fun parseTrackNumber(raw: String?): Int? {
        if (raw.isNullOrBlank()) return null
        val beforeSlash = raw.substringBefore('/').trim()
        return beforeSlash.toIntOrNull()
    }

    fun stripAudioExtension(fileName: String): String {
        val dot = fileName.lastIndexOf('.')
        return if (dot > 0) fileName.substring(0, dot) else fileName
    }
}
