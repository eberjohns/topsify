package com.downtify.player.data.parse

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class ArtistMetadata(
    val name: String = "",
    val bio: String = "",
    val genre: String = "",
    @SerialName("related_artists")
    val relatedArtists: List<String> = emptyList()
)

object ArtistJsonParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun parse(rawJson: String): ArtistMetadata? {
        return runCatching {
            json.decodeFromString<ArtistMetadata>(rawJson)
        }.getOrNull()
    }
}
