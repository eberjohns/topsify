package com.downtify.player.data.scan

import com.downtify.player.data.db.ArtistEntity
import com.downtify.player.data.db.DowntifyDao
import com.downtify.player.data.db.LikeEntity
import com.downtify.player.data.db.PlaylistEntity
import com.downtify.player.data.db.PlaylistEntryEntity
import com.downtify.player.data.db.PlaylistSource
import com.downtify.player.data.db.SongArtistEntity
import com.downtify.player.data.db.SongEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class RescanPreservesLikesTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun rescanKeepsLikesAndUserPlaylistsEvenWhenFileTemporarilyMissing() = runBlocking {
        val root = tempFolder.newFolder("Downtify")
        val albumDir = File(root, "Agam/Album1").apply { mkdirs() }
        val songFile = File(albumDir, "Agam - Song1.mp3").apply { writeBytes(ByteArray(128)) }

        val dao = FakeDowntifyDao()
        val scanner = LibraryScanner(dao)

        // Initial scan
        val res1 = scanner.scan(root)
        assertTrue(res1 is ScanResult.Success)
        val songId = "Agam/Album1/Agam - Song1.mp3"

        // User likes song and adds to user playlist
        dao.upsertLike(LikeEntity(songId = songId, likedAt = 1000L))
        dao.insertPlaylists(
            listOf(PlaylistEntity("user:1", "Favs", PlaylistSource.USER, null, 1000L))
        )
        dao.insertPlaylistEntries(
            listOf(PlaylistEntryEntity("user:1", songId, 0))
        )

        // File temporarily disappears -> rescan marks missing, keeps likes & user playlist
        songFile.delete()
        scanner.scan(root)
        assertEquals(1, dao.likes.size)
        assertEquals(1, dao.userPlaylists.size)
        assertEquals(1, dao.userEntries.size)
        assertTrue(dao.songs[songId]?.isMissing == true)

        // File returns -> rescan restores song and still keeps likes & user playlist
        songFile.writeBytes(ByteArray(128))
        scanner.scan(root)
        assertEquals(1, dao.likes.size)
        assertEquals(1, dao.userEntries.size)
        assertTrue(dao.songs[songId]?.isMissing == false)
    }

    private class FakeDowntifyDao : DowntifyDao {
        val songs = linkedMapOf<String, SongEntity>()
        val likes = linkedMapOf<String, LikeEntity>()
        val playlists = linkedMapOf<String, PlaylistEntity>()
        val entries = mutableListOf<PlaylistEntryEntity>()

        val userPlaylists get() = playlists.values.filter { it.source == PlaylistSource.USER }
        val userEntries get() = entries.filter { playlists[it.playlistId]?.source == PlaylistSource.USER }

        override suspend fun getAllSongs(): List<SongEntity> = songs.values.toList()
        override suspend fun getSongsByIds(ids: List<String>): List<SongEntity> =
            ids.mapNotNull { songs[it] }.filter { !it.isMissing }
        override suspend fun upsertSongs(songs: List<SongEntity>) {
            songs.forEach { this.songs[it.id] = it }
        }

        override suspend fun markSongsMissing(ids: List<String>) {
            ids.forEach { id -> songs[id]?.let { songs[id] = it.copy(isMissing = true) } }
        }

        override suspend fun deleteSongArtistsForSongs(songIds: List<String>) {}
        override suspend fun insertSongArtists(entries: List<SongArtistEntity>) {}
        override suspend fun upsertArtists(artists: List<ArtistEntity>) {}
        override suspend fun deleteM3uPlaylistEntries() {
            val m3uIds = playlists.values.filter { it.source == PlaylistSource.M3U }.map { it.id }.toSet()
            entries.removeAll { it.playlistId in m3uIds }
        }

        override suspend fun deleteM3uPlaylists() {
            val m3uIds = playlists.values.filter { it.source == PlaylistSource.M3U }.map { it.id }
            m3uIds.forEach { playlists.remove(it) }
        }

        override suspend fun insertPlaylists(playlists: List<PlaylistEntity>) {
            playlists.forEach { this.playlists[it.id] = it }
        }

        override suspend fun insertPlaylistEntries(entries: List<PlaylistEntryEntity>) {
            this.entries.addAll(entries)
        }

        override suspend fun upsertLike(like: LikeEntity) {
            likes[like.songId] = like
        }

        override suspend fun deleteLike(songId: String) {
            likes.remove(songId)
        }

        override suspend fun getAllLikes(): List<LikeEntity> = likes.values.toList()
        override suspend fun renamePlaylist(playlistId: String, newName: String) {}
        override suspend fun deleteAllEntriesForPlaylist(playlistId: String) {
            entries.removeAll { it.playlistId == playlistId }
        }

        override suspend fun deletePlaylistById(playlistId: String) {
            playlists.remove(playlistId)
        }

        override suspend fun getPlaylistSongIds(playlistId: String): List<String> =
            entries.filter { it.playlistId == playlistId }.sortedBy { it.position }.map { it.songId }

        override suspend fun recordPlay(play: com.downtify.player.data.db.PlayEntity): Long = 1L
        override suspend fun updatePlayDuration(playId: Long, durationPlayedMs: Long) {}
        override fun observeTotalPlaysCount() = emptyFlow<Int>()
        override fun observeTotalPlayedMs() = emptyFlow<Long>()
        override fun observeTopPlayedSongs(limit: Int) = emptyFlow<List<com.downtify.player.data.db.TopSongStat>>()
        override fun observeTopPlayedArtists(limit: Int) = emptyFlow<List<com.downtify.player.data.db.TopArtistStat>>()
        override suspend fun getPlayHistoryExportRows() = emptyList<com.downtify.player.data.db.PlayHistoryExportRow>()
        override fun observeRecentlyPlayedSongs(limit: Int) = emptyFlow<List<SongEntity>>()
        override suspend fun getAllUserPlaylists(): List<PlaylistEntity> = userPlaylists
        override suspend fun deleteAllUserPlaylistEntries() {}
        override suspend fun deleteAllUserPlaylists() {}
        override suspend fun deleteAllLikes() { likes.clear() }
        override suspend fun insertLikes(likes: List<LikeEntity>) {
            likes.forEach { this.likes[it.songId] = it }
        }

        override fun observeVisibleSongCount(): Flow<Int> = emptyFlow()
        override suspend fun getVisibleSongCount(): Int = songs.values.count { !it.isMissing && !it.isDuplicate }
        override fun observeVisibleSongs(): Flow<List<SongEntity>> = emptyFlow()
        override fun observeVisibleSongsByArtist(): Flow<List<SongEntity>> = emptyFlow()
        override fun observeVisibleSongsByAdded(): Flow<List<SongEntity>> = emptyFlow()
        override fun observeAlbums() = emptyFlow<List<com.downtify.player.data.db.AlbumSummary>>()
        override fun observeAlbumSongs(album: String, primaryArtist: String) = emptyFlow<List<SongEntity>>()
        override fun observeArtists() = emptyFlow<List<com.downtify.player.data.db.ArtistSummary>>()
        override fun observeArtist(name: String) = emptyFlow<ArtistEntity?>()
        override fun observeArtistSongs(artistName: String) = emptyFlow<List<SongEntity>>()
        override fun observeLibraryArtistNames() = emptyFlow<List<String>>()
        override fun observePlaylists() = emptyFlow<List<com.downtify.player.data.db.PlaylistSummary>>()
        override fun observeAllPlaylistTrackCovers() = emptyFlow<List<com.downtify.player.data.db.PlaylistTrackCover>>()
        override fun observePlaylist(id: String) = emptyFlow<PlaylistEntity?>()
        override fun observePlaylistSongs(playlistId: String) = emptyFlow<List<SongEntity>>()
        override fun searchSongs(query: String) = emptyFlow<List<SongEntity>>()
        override fun observeLikedSongIds() = emptyFlow<List<String>>()
        override fun observeLikedSongCount() = emptyFlow<Int>()
        override fun observeLikedSongs() = emptyFlow<List<SongEntity>>()
    }
}
