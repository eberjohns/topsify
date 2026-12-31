package com.downtify.player.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface DowntifyDao {

    @Query("SELECT COUNT(*) FROM songs WHERE isMissing = 0 AND isDuplicate = 0")
    fun observeVisibleSongCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM songs WHERE isMissing = 0 AND isDuplicate = 0")
    suspend fun getVisibleSongCount(): Int

    @Query("SELECT * FROM songs WHERE isMissing = 0 AND isDuplicate = 0 ORDER BY title COLLATE NOCASE ASC")
    fun observeVisibleSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs")
    suspend fun getAllSongs(): List<SongEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSongs(songs: List<SongEntity>)

    @Query("UPDATE songs SET isMissing = 1 WHERE id IN (:ids)")
    suspend fun markSongsMissing(ids: List<String>)

    @Query("DELETE FROM song_artists WHERE songId IN (:songIds)")
    suspend fun deleteSongArtistsForSongs(songIds: List<String>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSongArtists(entries: List<SongArtistEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertArtists(artists: List<ArtistEntity>)

    @Query("DELETE FROM playlist_entries WHERE playlistId IN (SELECT id FROM playlists WHERE source = 'M3U')")
    suspend fun deleteM3uPlaylistEntries()

    @Query("DELETE FROM playlists WHERE source = 'M3U'")
    suspend fun deleteM3uPlaylists()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylists(playlists: List<PlaylistEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistEntries(entries: List<PlaylistEntryEntity>)

    @Transaction
    suspend fun replaceM3uPlaylists(
        playlists: List<PlaylistEntity>,
        entries: List<PlaylistEntryEntity>
    ) {
        deleteM3uPlaylistEntries()
        deleteM3uPlaylists()
        if (playlists.isNotEmpty()) insertPlaylists(playlists)
        if (entries.isNotEmpty()) insertPlaylistEntries(entries)
    }

    @Transaction
    suspend fun replaceSongArtists(songIds: List<String>, entries: List<SongArtistEntity>) {
        songIds.chunked(500).forEach { chunk ->
            deleteSongArtistsForSongs(chunk)
        }
        if (entries.isNotEmpty()) {
            insertSongArtists(entries)
        }
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLike(like: LikeEntity)

    @Query("SELECT * FROM likes")
    suspend fun getAllLikes(): List<LikeEntity>
}
