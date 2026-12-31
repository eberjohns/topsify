package com.downtify.player.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val id: String,
    val title: String,
    val album: String,
    val primaryArtist: String,
    val trackNumber: Int?,
    val durationMs: Long,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val addedAt: Long,
    val lrcPath: String?,
    val coverPath: String?,
    val isMissing: Boolean = false,
    val isDuplicate: Boolean = false
)

@Entity(tableName = "artists")
data class ArtistEntity(
    @PrimaryKey val name: String,
    val bio: String = "",
    val genre: String = "",
    val imagePath: String? = null,
    val relatedArtistsJson: String = "[]"
)

@Entity(
    tableName = "song_artists",
    primaryKeys = ["songId", "artistName"],
    indices = [Index("artistName")]
)
data class SongArtistEntity(
    val songId: String,
    val artistName: String,
    val position: Int
)

enum class PlaylistSource {
    USER,
    M3U
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val source: PlaylistSource,
    val coverPath: String?,
    val createdAt: Long
)

@Entity(
    tableName = "playlist_entries",
    primaryKeys = ["playlistId", "position"],
    indices = [Index("songId")]
)
data class PlaylistEntryEntity(
    val playlistId: String,
    val songId: String,
    val position: Int
)

@Entity(tableName = "likes")
data class LikeEntity(
    @PrimaryKey val songId: String,
    val likedAt: Long
)

@Entity(
    tableName = "plays",
    indices = [Index("songId"), Index("playedAt")]
)
data class PlayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val songId: String,
    val playedAt: Long,
    val durationPlayedMs: Long = 0L
)
