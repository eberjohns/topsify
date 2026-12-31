package com.downtify.player.data

import com.downtify.player.data.db.DowntifyDao
import com.downtify.player.data.db.LikeEntity
import com.downtify.player.data.db.PlaylistEntity
import com.downtify.player.data.db.PlaylistSource
import java.util.UUID

class LibraryRepository(private val dao: DowntifyDao) {

    suspend fun toggleLike(songId: String, currentlyLiked: Boolean) {
        if (currentlyLiked) {
            dao.deleteLike(songId)
        } else {
            dao.upsertLike(LikeEntity(songId = songId, likedAt = System.currentTimeMillis()))
        }
    }

    suspend fun createUserPlaylist(name: String, initialSongIds: List<String> = emptyList()): String {
        val id = "user:${UUID.randomUUID()}"
        dao.insertPlaylists(
            listOf(
                PlaylistEntity(
                    id = id,
                    name = name.trim(),
                    source = PlaylistSource.USER,
                    coverPath = null,
                    createdAt = System.currentTimeMillis()
                )
            )
        )
        if (initialSongIds.isNotEmpty()) {
            dao.replacePlaylistEntries(id, initialSongIds)
        }
        return id
    }

    suspend fun renameUserPlaylist(playlistId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            dao.renamePlaylist(playlistId, trimmed)
        }
    }

    suspend fun deleteUserPlaylist(playlistId: String) {
        dao.deleteUserPlaylist(playlistId)
    }

    suspend fun addSongsToPlaylist(playlistId: String, songIdsToAdd: List<String>) {
        if (songIdsToAdd.isEmpty()) return
        val existing = dao.getPlaylistSongIds(playlistId)
        val combined = existing + songIdsToAdd.filter { it !in existing }
        dao.replacePlaylistEntries(playlistId, combined)
    }

    suspend fun removeSongFromPlaylist(playlistId: String, position: Int) {
        val existing = dao.getPlaylistSongIds(playlistId).toMutableList()
        if (position in existing.indices) {
            existing.removeAt(position)
            dao.replacePlaylistEntries(playlistId, existing)
        }
    }

    suspend fun reorderPlaylistSongs(playlistId: String, newOrderSongIds: List<String>) {
        dao.replacePlaylistEntries(playlistId, newOrderSongIds)
    }

    suspend fun copyM3uPlaylistToUser(sourcePlaylistId: String, sourceName: String): String {
        val songIds = dao.getPlaylistSongIds(sourcePlaylistId)
        return createUserPlaylist(name = "$sourceName (Copy)", initialSongIds = songIds)
    }
}
