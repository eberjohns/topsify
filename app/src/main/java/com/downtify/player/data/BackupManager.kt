package com.downtify.player.data

import com.downtify.player.data.db.DowntifyDao
import com.downtify.player.data.db.LikeEntity
import com.downtify.player.data.db.PlaylistEntity
import com.downtify.player.data.db.PlaylistEntryEntity
import com.downtify.player.data.db.PlaylistSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class BackupLike(
    val songId: String,
    val likedAt: Long
)

@Serializable
data class BackupPlaylist(
    val id: String,
    val name: String,
    val createdAt: Long,
    val songIds: List<String>
)

@Serializable
data class BackupData(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val likes: List<BackupLike> = emptyList(),
    val playlists: List<BackupPlaylist> = emptyList()
)

object BackupSerializer {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    fun encode(data: BackupData): String = json.encodeToString(data)

    fun decode(raw: String): BackupData? = runCatching {
        json.decodeFromString<BackupData>(raw)
    }.getOrNull()
}

class BackupManager(private val dao: DowntifyDao) {

    fun resolveBackupFile(storageVolumeRoot: File): File {
        val dir = File(storageVolumeRoot, "DowntifyBackup")
        return File(dir, "backup.json")
    }

    suspend fun exportTo(backupFile: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val likes = dao.getAllLikes().map { BackupLike(it.songId, it.likedAt) }
            val userPlaylists = dao.getAllUserPlaylists().map { pl ->
                BackupPlaylist(
                    id = pl.id,
                    name = pl.name,
                    createdAt = pl.createdAt,
                    songIds = dao.getPlaylistSongIds(pl.id)
                )
            }
            val data = BackupData(
                likes = likes,
                playlists = userPlaylists
            )
            backupFile.parentFile?.mkdirs()
            backupFile.writeText(BackupSerializer.encode(data))
            true
        }.getOrDefault(false)
    }

    suspend fun importFrom(backupFile: File): BackupData? = withContext(Dispatchers.IO) {
        if (!backupFile.exists() || !backupFile.isFile) return@withContext null
        val data = runCatching { BackupSerializer.decode(backupFile.readText()) }.getOrNull()
            ?: return@withContext null

        val likeEntities = data.likes.map { LikeEntity(it.songId, it.likedAt) }
        val playlistEntities = data.playlists.map {
            PlaylistEntity(
                id = it.id,
                name = it.name,
                source = PlaylistSource.USER,
                coverPath = null,
                createdAt = it.createdAt
            )
        }
        val entryEntities = data.playlists.flatMap { pl ->
            pl.songIds.mapIndexed { idx, songId ->
                PlaylistEntryEntity(playlistId = pl.id, songId = songId, position = idx)
            }
        }
        dao.replaceUserBackupData(likeEntities, playlistEntities, entryEntities)
        data
    }
}
