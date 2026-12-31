package com.downtify.player.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class AlbumSummary(
    val album: String,
    val primaryArtist: String,
    val coverPath: String?,
    val songCount: Int
)

data class ArtistSummary(
    val name: String,
    val genre: String,
    val imagePath: String?,
    val songCount: Int
)

data class PlaylistSummary(
    val id: String,
    val name: String,
    val source: PlaylistSource,
    val coverPath: String?,
    val songCount: Int
)

data class PlaylistTrackCover(
    val playlistId: String,
    val coverPath: String
)

data class TopSongStat(
    val songId: String,
    val title: String,
    val primaryArtist: String,
    val coverPath: String?,
    val playCount: Int,
    val totalPlayedMs: Long
)

data class TopArtistStat(
    val artistName: String,
    val playCount: Int,
    val totalPlayedMs: Long
)

data class PlayHistoryExportRow(
    val playedAt: Long,
    val songId: String,
    val title: String,
    val primaryArtist: String,
    val album: String,
    val durationPlayedMs: Long,
    val songDurationMs: Long
)

@Dao
interface DowntifyDao {

    @Query("SELECT COUNT(*) FROM songs WHERE isMissing = 0 AND isDuplicate = 0")
    fun observeVisibleSongCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM songs WHERE isMissing = 0 AND isDuplicate = 0")
    suspend fun getVisibleSongCount(): Int

    @Query("SELECT * FROM songs WHERE isMissing = 0 AND isDuplicate = 0 ORDER BY title COLLATE NOCASE ASC")
    fun observeVisibleSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE isMissing = 0 AND isDuplicate = 0 ORDER BY primaryArtist COLLATE NOCASE ASC, title COLLATE NOCASE ASC")
    fun observeVisibleSongsByArtist(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE isMissing = 0 AND isDuplicate = 0 ORDER BY addedAt DESC, title COLLATE NOCASE ASC")
    fun observeVisibleSongsByAdded(): Flow<List<SongEntity>>

    @Query(
        """
        SELECT album, primaryArtist, MAX(coverPath) AS coverPath, COUNT(*) AS songCount
        FROM songs
        WHERE isMissing = 0 AND isDuplicate = 0
        GROUP BY album, primaryArtist
        ORDER BY album COLLATE NOCASE ASC
        """
    )
    fun observeAlbums(): Flow<List<AlbumSummary>>

    @Query(
        """
        SELECT * FROM songs
        WHERE isMissing = 0 AND isDuplicate = 0 AND album = :album AND primaryArtist = :primaryArtist
        ORDER BY COALESCE(trackNumber, 9999) ASC, title COLLATE NOCASE ASC
        """
    )
    fun observeAlbumSongs(album: String, primaryArtist: String): Flow<List<SongEntity>>

    @Query(
        """
        SELECT sa.artistName AS name,
               COALESCE(a.genre, '') AS genre,
               COALESCE(a.imagePath, MAX(s.coverPath)) AS imagePath,
               COUNT(DISTINCT s.id) AS songCount
        FROM song_artists sa
        INNER JOIN songs s ON s.id = sa.songId
        LEFT JOIN artists a ON a.name = sa.artistName
        WHERE s.isMissing = 0 AND s.isDuplicate = 0
        GROUP BY sa.artistName
        ORDER BY sa.artistName COLLATE NOCASE ASC
        """
    )
    fun observeArtists(): Flow<List<ArtistSummary>>

    @Query("SELECT * FROM artists WHERE name = :name LIMIT 1")
    fun observeArtist(name: String): Flow<ArtistEntity?>

    @Query(
        """
        SELECT DISTINCT s.* FROM songs s
        INNER JOIN song_artists sa ON sa.songId = s.id
        WHERE s.isMissing = 0 AND s.isDuplicate = 0 AND sa.artistName = :artistName
        ORDER BY s.album COLLATE NOCASE ASC, COALESCE(s.trackNumber, 9999) ASC, s.title COLLATE NOCASE ASC
        """
    )
    fun observeArtistSongs(artistName: String): Flow<List<SongEntity>>

    @Query(
        """
        SELECT DISTINCT sa.artistName FROM song_artists sa
        INNER JOIN songs s ON s.id = sa.songId
        WHERE s.isMissing = 0 AND s.isDuplicate = 0
        """
    )
    fun observeLibraryArtistNames(): Flow<List<String>>

    @Query(
        """
        SELECT p.id, p.name, p.source, p.coverPath, COUNT(pe.songId) AS songCount
        FROM playlists p
        LEFT JOIN playlist_entries pe ON pe.playlistId = p.id
        GROUP BY p.id
        ORDER BY CASE WHEN p.source = 'USER' THEN 0 ELSE 1 END, p.name COLLATE NOCASE ASC
        """
    )
    fun observePlaylists(): Flow<List<PlaylistSummary>>

    @Query(
        """
        SELECT pe.playlistId AS playlistId, s.coverPath AS coverPath
        FROM playlist_entries pe
        INNER JOIN songs s ON s.id = pe.songId
        WHERE s.coverPath IS NOT NULL AND s.isMissing = 0
        ORDER BY pe.position ASC
        """
    )
    fun observeAllPlaylistTrackCovers(): Flow<List<PlaylistTrackCover>>

    @Query("SELECT * FROM playlists WHERE id = :id LIMIT 1")
    fun observePlaylist(id: String): Flow<PlaylistEntity?>

    @Query(
        """
        SELECT s.* FROM playlist_entries pe
        INNER JOIN songs s ON s.id = pe.songId
        WHERE pe.playlistId = :playlistId AND s.isMissing = 0
        ORDER BY pe.position ASC
        """
    )
    fun observePlaylistSongs(playlistId: String): Flow<List<SongEntity>>

    @Query(
        """
        SELECT * FROM songs
        WHERE isMissing = 0 AND isDuplicate = 0
          AND (title LIKE '%' || :query || '%'
               OR primaryArtist LIKE '%' || :query || '%'
               OR album LIKE '%' || :query || '%')
        ORDER BY title COLLATE NOCASE ASC
        """
    )
    fun searchSongs(query: String): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs")
    suspend fun getAllSongs(): List<SongEntity>

    @Query("SELECT * FROM songs WHERE id IN (:ids) AND isMissing = 0")
    suspend fun getSongsByIds(ids: List<String>): List<SongEntity>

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

    @Query("DELETE FROM likes WHERE songId = :songId")
    suspend fun deleteLike(songId: String)

    @Query("SELECT songId FROM likes")
    fun observeLikedSongIds(): Flow<List<String>>

    @Query("SELECT COUNT(*) FROM likes l INNER JOIN songs s ON s.id = l.songId WHERE s.isMissing = 0")
    fun observeLikedSongCount(): Flow<Int>

    @Query(
        """
        SELECT s.* FROM likes l
        INNER JOIN songs s ON s.id = l.songId
        WHERE s.isMissing = 0
        ORDER BY l.likedAt DESC
        """
    )
    fun observeLikedSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM likes")
    suspend fun getAllLikes(): List<LikeEntity>

    @Query("UPDATE playlists SET name = :newName WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: String, newName: String)

    @Query("DELETE FROM playlist_entries WHERE playlistId = :playlistId")
    suspend fun deleteAllEntriesForPlaylist(playlistId: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylistById(playlistId: String)

    @Query("SELECT songId FROM playlist_entries WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun getPlaylistSongIds(playlistId: String): List<String>

    @Transaction
    suspend fun replacePlaylistEntries(playlistId: String, songIds: List<String>) {
        deleteAllEntriesForPlaylist(playlistId)
        if (songIds.isNotEmpty()) {
            insertPlaylistEntries(
                songIds.mapIndexed { idx, songId ->
                    PlaylistEntryEntity(playlistId = playlistId, songId = songId, position = idx)
                }
            )
        }
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun recordPlay(play: PlayEntity): Long

    @Query("UPDATE plays SET durationPlayedMs = :durationPlayedMs WHERE id = :playId")
    suspend fun updatePlayDuration(playId: Long, durationPlayedMs: Long)

    @Query("SELECT COUNT(*) FROM plays")
    fun observeTotalPlaysCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(durationPlayedMs), 0) FROM plays")
    fun observeTotalPlayedMs(): Flow<Long>

    @Query(
        """
        SELECT s.id AS songId, s.title, s.primaryArtist, s.coverPath,
               COUNT(p.id) AS playCount, COALESCE(SUM(p.durationPlayedMs), 0) AS totalPlayedMs
        FROM plays p
        INNER JOIN songs s ON s.id = p.songId
        GROUP BY s.id
        ORDER BY playCount DESC, totalPlayedMs DESC
        LIMIT :limit
        """
    )
    fun observeTopPlayedSongs(limit: Int = 10): Flow<List<TopSongStat>>

    @Query(
        """
        SELECT s.primaryArtist AS artistName,
               COUNT(p.id) AS playCount, COALESCE(SUM(p.durationPlayedMs), 0) AS totalPlayedMs
        FROM plays p
        INNER JOIN songs s ON s.id = p.songId
        GROUP BY s.primaryArtist
        ORDER BY playCount DESC, totalPlayedMs DESC
        LIMIT :limit
        """
    )
    fun observeTopPlayedArtists(limit: Int = 10): Flow<List<TopArtistStat>>

    @Query(
        """
        SELECT p.playedAt, p.songId,
               COALESCE(s.title, p.songId) AS title,
               COALESCE(s.primaryArtist, '') AS primaryArtist,
               COALESCE(s.album, '') AS album,
               p.durationPlayedMs,
               COALESCE(s.durationMs, 0) AS songDurationMs
        FROM plays p
        LEFT JOIN songs s ON s.id = p.songId
        ORDER BY p.playedAt DESC
        """
    )
    suspend fun getPlayHistoryExportRows(): List<PlayHistoryExportRow>

    @Query(
        """
        SELECT s.* FROM songs s
        INNER JOIN (
            SELECT songId, MAX(playedAt) AS lastPlayed
            FROM plays
            GROUP BY songId
        ) p ON p.songId = s.id
        WHERE s.isMissing = 0 AND s.isDuplicate = 0
        ORDER BY p.lastPlayed DESC
        LIMIT :limit
        """
    )
    fun observeRecentlyPlayedSongs(limit: Int = 15): Flow<List<SongEntity>>

    @Query("SELECT * FROM playlists WHERE source = 'USER'")
    suspend fun getAllUserPlaylists(): List<PlaylistEntity>

    @Query("DELETE FROM playlist_entries WHERE playlistId IN (SELECT id FROM playlists WHERE source = 'USER')")
    suspend fun deleteAllUserPlaylistEntries()

    @Query("DELETE FROM playlists WHERE source = 'USER'")
    suspend fun deleteAllUserPlaylists()

    @Query("DELETE FROM likes")
    suspend fun deleteAllLikes()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLikes(likes: List<LikeEntity>)

    @Transaction
    suspend fun replaceUserBackupData(
        likes: List<LikeEntity>,
        playlists: List<PlaylistEntity>,
        entries: List<PlaylistEntryEntity>
    ) {
        deleteAllLikes()
        deleteAllUserPlaylistEntries()
        deleteAllUserPlaylists()
        if (likes.isNotEmpty()) insertLikes(likes)
        if (playlists.isNotEmpty()) insertPlaylists(playlists)
        if (entries.isNotEmpty()) insertPlaylistEntries(entries)
    }

    @Transaction
    suspend fun deleteUserPlaylist(playlistId: String) {
        deleteAllEntriesForPlaylist(playlistId)
        deletePlaylistById(playlistId)
    }
}
