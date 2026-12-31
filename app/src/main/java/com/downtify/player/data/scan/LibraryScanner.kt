package com.downtify.player.data.scan

import android.media.MediaMetadataRetriever
import com.downtify.player.data.db.ArtistEntity
import com.downtify.player.data.db.DowntifyDao
import com.downtify.player.data.db.PlaylistEntity
import com.downtify.player.data.db.PlaylistEntryEntity
import com.downtify.player.data.db.PlaylistSource
import com.downtify.player.data.db.SongArtistEntity
import com.downtify.player.data.db.SongEntity
import com.downtify.player.data.parse.ArtistJsonParser
import com.downtify.player.data.parse.M3uParser
import com.downtify.player.data.parse.SongNameParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

data class ScanProgress(
    val scannedFiles: Int,
    val totalFiles: Int,
    val phase: String
)

sealed interface ScanResult {
    data class Success(
        val visibleSongs: Int,
        val totalAudioFiles: Int,
        val duplicatesHidden: Int,
        val playlistsImported: Int
    ) : ScanResult

    data object StorageUnavailable : ScanResult
}

object DuplicateDetector {
    fun markDuplicates(songs: List<SongEntity>): List<SongEntity> {
        val seen = HashSet<Pair<String, Long>>()
        return songs.sortedBy { it.id }.map { song ->
            val fileName = song.id.substringAfterLast('/')
            val key = fileName to song.sizeBytes
            val isDup = !seen.add(key)
            if (song.isDuplicate == isDup) song else song.copy(isDuplicate = isDup)
        }
    }
}

class LibraryScanner(private val dao: DowntifyDao) {

    private val audioExtensions = setOf("mp3", "flac", "m4a", "ogg", "opus", "wav", "aac")

    suspend fun scan(
        rootDir: File,
        onProgress: (ScanProgress) -> Unit = {}
    ): ScanResult = withContext(Dispatchers.IO) {
        if (!rootDir.exists() || !rootDir.isDirectory || !rootDir.canRead()) {
            return@withContext ScanResult.StorageUnavailable
        }

        val now = System.currentTimeMillis()
        onProgress(ScanProgress(0, 0, "Finding audio files..."))

        val audioFiles = collectAudioFiles(rootDir)
        val total = audioFiles.size
        val existingById = dao.getAllSongs().associateBy { it.id }

        val scannedSongs = ArrayList<SongEntity>(total)
        val songArtistEntries = mutableListOf<SongArtistEntity>()
        val changedSongIds = mutableListOf<String>()
        val artistFallbackCovers = mutableMapOf<String, String>()

        val retriever = MediaMetadataRetriever()
        try {
            audioFiles.forEachIndexed { index, file ->
                val relPath = relativeUnixPath(rootDir, file)
                val sizeBytes = file.length()
                val lastMod = file.lastModified()
                val topFolder = relPath.substringBefore('/', "")
                val parentDir = file.parentFile
                val albumFolder = parentDir?.name.orEmpty()

                val lrcFile = File(parentDir, "${SongNameParser.stripAudioExtension(file.name)}.lrc")
                val lrcPath = if (lrcFile.exists() && lrcFile.isFile) lrcFile.absolutePath else null
                val coverFile = findCoverInFolder(parentDir)
                val coverPath = coverFile?.absolutePath

                if (coverPath != null && topFolder.isNotEmpty() && !artistFallbackCovers.containsKey(topFolder)) {
                    artistFallbackCovers[topFolder] = coverPath
                }

                val existing = existingById[relPath]
                if (existing != null &&
                    existing.sizeBytes == sizeBytes &&
                    existing.lastModifiedMs == lastMod
                ) {
                    scannedSongs.add(
                        existing.copy(
                            lrcPath = lrcPath,
                            coverPath = coverPath,
                            isMissing = false
                        )
                    )
                } else {
                    val parsedFile = SongNameParser.parseFileName(file.name, topFolder)
                    val tagInfo = extractTags(retriever, file)

                    val title = tagInfo.title?.takeIf { it.isNotBlank() } ?: parsedFile.title
                    val album = tagInfo.album?.takeIf { it.isNotBlank() } ?: albumFolder
                    val artists = tagInfo.artists.ifEmpty { parsedFile.artists }
                    val primaryArtist = topFolder.ifBlank { artists.firstOrNull().orEmpty() }

                    val song = SongEntity(
                        id = relPath,
                        title = title,
                        album = album,
                        primaryArtist = primaryArtist,
                        trackNumber = tagInfo.trackNumber,
                        durationMs = tagInfo.durationMs,
                        sizeBytes = sizeBytes,
                        lastModifiedMs = lastMod,
                        addedAt = existing?.addedAt ?: now,
                        lrcPath = lrcPath,
                        coverPath = coverPath,
                        isMissing = false,
                        isDuplicate = false
                    )
                    scannedSongs.add(song)
                    changedSongIds.add(relPath)
                    artists.forEachIndexed { artistIdx, artistName ->
                        songArtistEntries.add(
                            SongArtistEntity(
                                songId = relPath,
                                artistName = artistName,
                                position = artistIdx
                            )
                        )
                    }
                }

                if (index % 20 == 0 || index == total - 1) {
                    onProgress(ScanProgress(index + 1, total, "Scanning songs..."))
                }
            }
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }

        val finalSongs = DuplicateDetector.markDuplicates(scannedSongs)
        val seenIds = finalSongs.map { it.id }.toSet()
        val missingIds = existingById.keys.filter { it !in seenIds }

        onProgress(ScanProgress(total, total, "Saving library..."))
        finalSongs.chunked(200).forEach { chunk ->
            dao.upsertSongs(chunk)
        }
        if (missingIds.isNotEmpty()) {
            missingIds.chunked(500).forEach { chunk ->
                dao.markSongsMissing(chunk)
            }
        }
        if (changedSongIds.isNotEmpty()) {
            dao.replaceSongArtists(changedSongIds, songArtistEntries)
        }

        onProgress(ScanProgress(total, total, "Loading artists & playlists..."))
        scanArtists(rootDir, artistFallbackCovers)
        val playlistsCount = scanM3uPlaylists(rootDir, seenIds, now)

        val duplicatesHidden = finalSongs.count { it.isDuplicate }
        val visibleCount = finalSongs.count { !it.isDuplicate }

        ScanResult.Success(
            visibleSongs = visibleCount,
            totalAudioFiles = total,
            duplicatesHidden = duplicatesHidden,
            playlistsImported = playlistsCount
        )
    }

    private fun collectAudioFiles(rootDir: File): List<File> {
        val result = mutableListOf<File>()
        val topChildren = rootDir.listFiles() ?: return result
        for (child in topChildren) {
            val name = child.name
            if (name == ".metadata" || name == "Playlists" || name.startsWith(".")) continue
            if (child.isDirectory) {
                walkDirectory(child, result)
            }
        }
        return result
    }

    private fun walkDirectory(dir: File, out: MutableList<File>) {
        val children = dir.listFiles() ?: return
        for (child in children) {
            if (child.isDirectory) {
                walkDirectory(child, out)
            } else if (child.isFile) {
                val ext = child.extension.lowercase()
                if (ext in audioExtensions) {
                    out.add(child)
                }
            }
        }
    }

    private fun findCoverInFolder(folder: File?): File? {
        if (folder == null || !folder.isDirectory) return null
        val candidates = listOf("cover.jpg", "cover.jpeg", "cover.png", "folder.jpg")
        for (name in candidates) {
            val f = File(folder, name)
            if (f.exists() && f.isFile) return f
        }
        return null
    }

    private suspend fun scanArtists(rootDir: File, fallbackCovers: Map<String, String>) {
        val metadataDir = File(rootDir, ".metadata")
        val dataDir = File(metadataDir, "ArtistData")
        val imageDir = File(metadataDir, "ArtistImage")

        val artistNames = mutableSetOf<String>()
        artistNames.addAll(fallbackCovers.keys)
        dataDir.listFiles()?.forEach { file ->
            if (file.isFile && file.extension.equals("json", ignoreCase = true)) {
                artistNames.add(file.nameWithoutExtension)
            }
        }

        val entities = artistNames.map { artistName ->
            val jsonFile = File(dataDir, "$artistName.json")
            val parsed = if (jsonFile.exists() && jsonFile.isFile) {
                runCatching { ArtistJsonParser.parse(jsonFile.readText()) }.getOrNull()
            } else {
                null
            }
            val imageFile = File(imageDir, "$artistName.jpg")
            val imagePath = if (imageFile.exists() && imageFile.isFile) {
                imageFile.absolutePath
            } else {
                fallbackCovers[artistName]
            }
            ArtistEntity(
                name = parsed?.name?.takeIf { it.isNotBlank() } ?: artistName,
                bio = parsed?.bio.orEmpty(),
                genre = parsed?.genre.orEmpty(),
                imagePath = imagePath,
                relatedArtistsJson = Json.encodeToString(parsed?.relatedArtists.orEmpty())
            )
        }

        if (entities.isNotEmpty()) {
            entities.chunked(100).forEach { chunk ->
                dao.upsertArtists(chunk)
            }
        }
    }

    private suspend fun scanM3uPlaylists(
        rootDir: File,
        songIds: Set<String>,
        now: Long
    ): Int {
        val playlistsDir = File(rootDir, "Playlists")
        if (!playlistsDir.exists() || !playlistsDir.isDirectory) {
            dao.replaceM3uPlaylists(emptyList(), emptyList())
            return 0
        }

        val m3uFiles = playlistsDir.listFiles { file ->
            file.isFile && file.extension.equals("m3u", ignoreCase = true)
        }?.sortedBy { it.name.lowercase() }.orEmpty()

        val playlists = mutableListOf<PlaylistEntity>()
        val entries = mutableListOf<PlaylistEntryEntity>()

        for (m3uFile in m3uFiles) {
            val name = m3uFile.nameWithoutExtension
            val playlistId = "m3u:$name"
            val coverCandidates = listOf("$name.jpg", "$name.jpeg", "$name.png")
            val coverPath = coverCandidates
                .map { File(playlistsDir, it) }
                .firstOrNull { it.exists() && it.isFile }
                ?.absolutePath

            playlists.add(
                PlaylistEntity(
                    id = playlistId,
                    name = name,
                    source = PlaylistSource.M3U,
                    coverPath = coverPath,
                    createdAt = now
                )
            )

            val rawEntries = runCatching { M3uParser.parseEntries(m3uFile.readBytes()) }.getOrDefault(emptyList())
            val matchedSongIds = M3uParser.matchEntriesToSongIds(rawEntries, songIds)
            matchedSongIds.forEachIndexed { pos, songId ->
                entries.add(
                    PlaylistEntryEntity(
                        playlistId = playlistId,
                        songId = songId,
                        position = pos
                    )
                )
            }
        }

        dao.replaceM3uPlaylists(playlists, entries)
        return playlists.size
    }

    private data class TagInfo(
        val title: String?,
        val album: String?,
        val artists: List<String>,
        val trackNumber: Int?,
        val durationMs: Long
    )

    private fun extractTags(retriever: MediaMetadataRetriever, file: File): TagInfo {
        return runCatching {
            retriever.setDataSource(file.absolutePath)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            val artistRaw = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            val trackRaw = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L

            TagInfo(
                title = title,
                album = album,
                artists = SongNameParser.parseEmbeddedArtists(artistRaw),
                trackNumber = SongNameParser.parseTrackNumber(trackRaw),
                durationMs = durationMs
            )
        }.getOrElse {
            TagInfo(null, null, emptyList(), null, 0L)
        }
    }

    private fun relativeUnixPath(root: File, file: File): String {
        return file.relativeTo(root).path.replace(File.separatorChar, '/')
    }
}
