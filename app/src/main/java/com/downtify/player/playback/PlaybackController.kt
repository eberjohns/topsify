package com.downtify.player.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.downtify.player.data.SavedPlaybackState
import com.downtify.player.data.SettingsStore
import com.downtify.player.data.db.DowntifyDao
import com.downtify.player.data.db.PlayEntity
import com.downtify.player.data.db.SongEntity
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class QueueItem(
    val songId: String,
    val title: String,
    val artist: String,
    val coverPath: String?
)

data class PlaybackUiState(
    val currentSongId: String? = null,
    val currentIndex: Int = -1,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val coverPath: String? = null,
    val lrcPath: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val queue: List<QueueItem> = emptyList(),
    val sleepTimerRemainingMs: Long? = null,
    val playbackSpeed: Float = 1.0f,
    val audioSessionId: Int = 0,
    val errorMessage: String? = null
)

class PlaybackController(
    context: Context,
    private val dao: DowntifyDao,
    private val settings: SettingsStore
) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null

    private var pendingPlayAction: ((MediaController) -> Unit)? = null
    private var pendingRestoreRootPath: String? = null
    private var originalOrderItems: List<MediaItem> = emptyList()
    private var shuffleEnabled: Boolean = false
    private var lastRootPath: String? = null
    private var restoreAttempted = false
    private var lastRecordedPlayId: String? = null
    private var currentPlayRowId: Long? = null
    private var currentPlayDurationMs: Long = 0L

    init {
        val token = SessionToken(
            appContext,
            ComponentName(appContext, DowntifyPlaybackService::class.java)
        )
        val future = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                val mc = runCatching { future.get() }.getOrNull() ?: return@addListener
                controller = mc
                attachListener(mc)
                syncFromPlayer(mc)
                pendingPlayAction?.let { action ->
                    pendingPlayAction = null
                    action(mc)
                } ?: pendingRestoreRootPath?.let { path ->
                    restoreIfNeeded(path)
                }
            },
            MoreExecutors.directExecutor()
        )
    }

    fun restoreIfNeeded(rootFolderPath: String) {
        lastRootPath = rootFolderPath
        pendingRestoreRootPath = rootFolderPath
        if (restoreAttempted) return
        val mc = controller ?: return
        if (mc.mediaItemCount > 0) {
            restoreAttempted = true
            return
        }
        restoreAttempted = true
        scope.launch {
            val saved = settings.getSavedPlaybackState() ?: return@launch
            if (saved.queueSongIds.isEmpty()) return@launch
            val songsById = dao.getSongsByIds(saved.queueSongIds).associateBy { it.id }
            val restoredSongs = saved.queueSongIds.mapNotNull { songsById[it] }
            if (restoredSongs.isEmpty()) return@launch

            val mediaItems = restoredSongs.map { buildMediaItem(it, rootFolderPath) }
            originalOrderItems = mediaItems
            shuffleEnabled = saved.shuffleEnabled
            val startIndex = saved.currentIndex.coerceIn(0, mediaItems.lastIndex)
            mc.repeatMode = saved.repeatMode
            mc.setMediaItems(mediaItems, startIndex, saved.positionMs.coerceAtLeast(0L))
            mc.prepare()
            syncFromPlayer(mc)
        }
    }

    private fun attachListener(player: Player) {
        controller?.let { mc ->
            val sessionId = mc.sessionExtras.getInt("audio_session_id", 0)
            if (sessionId != 0) {
                _uiState.update { it.copy(audioSessionId = sessionId) }
            }
        }
        player.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                syncFromPlayer(player)
                if (player.isPlaying) {
                    val currentId = player.currentMediaItem?.mediaId
                    if (currentId != null && currentId != lastRecordedPlayId) {
                        val prevRowId = currentPlayRowId
                        val prevDur = currentPlayDurationMs
                        if (prevRowId != null && prevDur > 0L) {
                            scope.launch { dao.updatePlayDuration(prevRowId, prevDur) }
                        }
                        lastRecordedPlayId = currentId
                        currentPlayDurationMs = 0L
                        scope.launch {
                            currentPlayRowId = dao.recordPlay(
                                PlayEntity(songId = currentId, playedAt = System.currentTimeMillis())
                            )
                        }
                    }
                } else {
                    val rowId = currentPlayRowId
                    val dur = currentPlayDurationMs
                    if (rowId != null && dur > 0L) {
                        scope.launch { dao.updatePlayDuration(rowId, dur) }
                    }
                }
                if (events.containsAny(
                        Player.EVENT_MEDIA_ITEM_TRANSITION,
                        Player.EVENT_IS_PLAYING_CHANGED,
                        Player.EVENT_REPEAT_MODE_CHANGED
                    )
                ) {
                    persistState(player)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                _uiState.update {
                    it.copy(errorMessage = "Could not play track (${error.errorCodeName})")
                }
            }
        })
    }

    private fun syncFromPlayer(player: Player) {
        val item = player.currentMediaItem
        val meta = item?.mediaMetadata
        val coverPath = meta?.extras?.getString(EXTRA_COVER_PATH)
        val lrcPath = meta?.extras?.getString(EXTRA_LRC_PATH)
        val duration = player.duration.takeIf { it > 0L } ?: 0L
        val position = player.currentPosition.coerceAtLeast(0L)

        val queue = (0 until player.mediaItemCount).map { idx ->
            val mi = player.getMediaItemAt(idx)
            val m = mi.mediaMetadata
            QueueItem(
                songId = mi.mediaId,
                title = m.title?.toString().orEmpty(),
                artist = m.artist?.toString().orEmpty(),
                coverPath = m.extras?.getString(EXTRA_COVER_PATH)
            )
        }

        val sessionId = controller?.sessionExtras?.getInt("audio_session_id", 0) ?: 0
        _uiState.update {
            it.copy(
                currentSongId = item?.mediaId,
                currentIndex = player.currentMediaItemIndex,
                title = meta?.title?.toString().orEmpty(),
                artist = meta?.artist?.toString().orEmpty(),
                album = meta?.albumTitle?.toString().orEmpty(),
                coverPath = coverPath,
                lrcPath = lrcPath,
                isPlaying = player.isPlaying,
                positionMs = position,
                durationMs = duration,
                hasNext = player.hasNextMediaItem(),
                hasPrevious = player.hasPreviousMediaItem() || position > 3_000L,
                shuffleEnabled = shuffleEnabled,
                repeatMode = player.repeatMode,
                queue = queue,
                playbackSpeed = player.playbackParameters.speed,
                audioSessionId = if (sessionId != 0) sessionId else it.audioSessionId
            )
        }

        if (player.isPlaying) {
            startProgressPolling(player)
        } else {
            progressJob?.cancel()
            progressJob = null
        }
    }

    private fun startProgressPolling(player: Player) {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch {
            var tick = 0
            while (isActive && player.isPlaying) {
                _uiState.update {
                    it.copy(
                        positionMs = player.currentPosition.coerceAtLeast(0L),
                        durationMs = player.duration.takeIf { d -> d > 0L } ?: it.durationMs
                    )
                }
                currentPlayDurationMs += 250L
                tick++
                if (tick % 20 == 0) {
                    persistState(player)
                    val rowId = currentPlayRowId
                    val dur = currentPlayDurationMs
                    if (rowId != null && dur > 0L) {
                        dao.updatePlayDuration(rowId, dur)
                    }
                }
                delay(250L)
            }
        }
    }

    private fun persistState(player: Player) {
        val count = player.mediaItemCount
        if (count == 0) return
        val ids = (0 until count).map { player.getMediaItemAt(it).mediaId }
        val state = SavedPlaybackState(
            queueSongIds = ids,
            currentIndex = player.currentMediaItemIndex.coerceAtLeast(0),
            positionMs = player.currentPosition.coerceAtLeast(0L),
            shuffleEnabled = shuffleEnabled,
            repeatMode = player.repeatMode
        )
        scope.launch {
            settings.savePlaybackState(state)
        }
    }

    fun playSongs(
        songs: List<SongEntity>,
        startIndex: Int,
        rootFolderPath: String,
        shuffled: Boolean = false
    ) {
        if (songs.isEmpty() || startIndex !in songs.indices) return
        lastRootPath = rootFolderPath
        val items = songs.map { buildMediaItem(it, rootFolderPath) }
        originalOrderItems = items
        shuffleEnabled = shuffled

        val (queueToPlay, playIndex) = if (shuffled) {
            val current = items[startIndex]
            val rest = items.toMutableList().apply { removeAt(startIndex) }.shuffled()
            listOf(current) + rest to 0
        } else {
            items to startIndex
        }

        val action: (MediaController) -> Unit = { mc ->
            mc.setMediaItems(queueToPlay, playIndex, 0L)
            mc.prepare()
            mc.play()
        }

        val mc = controller
        if (mc != null) {
            action(mc)
        } else {
            pendingPlayAction = action
        }
    }

    fun playNext(song: SongEntity, rootFolderPath: String) {
        lastRootPath = rootFolderPath
        val mc = controller ?: return
        val item = buildMediaItem(song, rootFolderPath)
        if (mc.mediaItemCount == 0) {
            playSongs(listOf(song), 0, rootFolderPath)
            return
        }
        val insertIndex = (mc.currentMediaItemIndex + 1).coerceAtMost(mc.mediaItemCount)
        mc.addMediaItem(insertIndex, item)
        if (originalOrderItems.none { it.mediaId == item.mediaId }) {
            originalOrderItems = originalOrderItems + item
        }
        syncFromPlayer(mc)
    }

    fun addToQueue(song: SongEntity, rootFolderPath: String) {
        lastRootPath = rootFolderPath
        val mc = controller ?: return
        val item = buildMediaItem(song, rootFolderPath)
        if (mc.mediaItemCount == 0) {
            playSongs(listOf(song), 0, rootFolderPath)
            return
        }
        mc.addMediaItem(item)
        if (originalOrderItems.none { it.mediaId == item.mediaId }) {
            originalOrderItems = originalOrderItems + item
        }
        syncFromPlayer(mc)
    }

    fun removeFromQueue(index: Int) {
        val mc = controller ?: return
        if (index !in 0 until mc.mediaItemCount) return
        if (mc.mediaItemCount == 1) return
        mc.removeMediaItem(index)
        syncFromPlayer(mc)
        persistState(mc)
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val mc = controller ?: return
        if (fromIndex !in 0 until mc.mediaItemCount || toIndex !in 0 until mc.mediaItemCount) return
        if (fromIndex == toIndex) return
        mc.moveMediaItem(fromIndex, toIndex)
        syncFromPlayer(mc)
        persistState(mc)
    }

    fun playQueueIndex(index: Int) {
        val mc = controller ?: return
        if (index !in 0 until mc.mediaItemCount) return
        mc.seekTo(index, 0L)
        mc.play()
    }

    fun toggleShuffle() {
        val mc = controller ?: return
        if (mc.mediaItemCount <= 1) {
            shuffleEnabled = !shuffleEnabled
            syncFromPlayer(mc)
            return
        }

        val currentIdx = mc.currentMediaItemIndex
        val currentItem = mc.currentMediaItem ?: return
        shuffleEnabled = !shuffleEnabled

        if (shuffleEnabled) {
            val allItems = (0 until mc.mediaItemCount).map { mc.getMediaItemAt(it) }
            if (originalOrderItems.isEmpty()) {
                originalOrderItems = allItems
            }
            val rest = allItems.toMutableList().apply {
                if (currentIdx in indices) removeAt(currentIdx)
            }.shuffled()
            if (currentIdx > 0) mc.removeMediaItems(0, currentIdx)
            if (mc.mediaItemCount > 1) mc.removeMediaItems(1, mc.mediaItemCount)
            mc.addMediaItems(rest)
        } else {
            val base = originalOrderItems.ifEmpty {
                (0 until mc.mediaItemCount).map { mc.getMediaItemAt(it) }
            }
            val targetIdx = base.indexOfFirst { it.mediaId == currentItem.mediaId }
            if (targetIdx >= 0) {
                val before = base.subList(0, targetIdx)
                val after = base.subList(targetIdx + 1, base.size)
                if (currentIdx > 0) mc.removeMediaItems(0, currentIdx)
                if (mc.mediaItemCount > 1) mc.removeMediaItems(1, mc.mediaItemCount)
                if (before.isNotEmpty()) mc.addMediaItems(0, before)
                if (after.isNotEmpty()) mc.addMediaItems(after)
            }
        }
        syncFromPlayer(mc)
        persistState(mc)
    }

    fun cycleRepeatMode() {
        val mc = controller ?: return
        mc.repeatMode = when (mc.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        syncFromPlayer(mc)
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        if (minutes == null || minutes <= 0) {
            _uiState.update { it.copy(sleepTimerRemainingMs = null) }
            return
        }
        val totalMs = minutes * 60_000L
        _uiState.update { it.copy(sleepTimerRemainingMs = totalMs) }
        sleepTimerJob = scope.launch {
            var remaining = totalMs
            while (isActive && remaining > 0L) {
                delay(1_000L)
                remaining = (remaining - 1_000L).coerceAtLeast(0L)
                _uiState.update { it.copy(sleepTimerRemainingMs = remaining) }
            }
            if (isActive && remaining == 0L) {
                controller?.pause()
                _uiState.update { it.copy(sleepTimerRemainingMs = null) }
            }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val mc = controller ?: return
        mc.setPlaybackSpeed(speed)
        _uiState.update { it.copy(playbackSpeed = speed) }
    }

    fun togglePlayPause() {
        val mc = controller ?: return
        if (mc.isPlaying) mc.pause() else mc.play()
    }

    fun seekTo(positionMs: Long) {
        val mc = controller ?: return
        mc.seekTo(positionMs.coerceAtLeast(0L))
        _uiState.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }

    fun skipNext() {
        val mc = controller ?: return
        if (mc.hasNextMediaItem()) {
            mc.seekToNextMediaItem()
            mc.play()
        }
    }

    fun skipPrevious() {
        val mc = controller ?: return
        if (mc.currentPosition > 3_000L) {
            mc.seekTo(0L)
        } else if (mc.hasPreviousMediaItem()) {
            mc.seekToPreviousMediaItem()
            mc.play()
        } else {
            mc.seekTo(0L)
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun release() {
        controller?.let { persistState(it) }
        progressJob?.cancel()
        sleepTimerJob?.cancel()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
    }

    private fun buildMediaItem(song: SongEntity, rootFolderPath: String): MediaItem {
        val file = File(rootFolderPath, song.id)
        val extras = Bundle().apply {
            if (song.coverPath != null) putString(EXTRA_COVER_PATH, song.coverPath)
            if (song.lrcPath != null) putString(EXTRA_LRC_PATH, song.lrcPath)
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.primaryArtist)
            .setAlbumTitle(song.album)
            .setArtworkUri(song.coverPath?.let { Uri.fromFile(File(it)) })
            .setExtras(extras)
            .build()

        return MediaItem.Builder()
            .setMediaId(song.id)
            .setUri(Uri.fromFile(file))
            .setMediaMetadata(metadata)
            .build()
    }

    companion object {
        private const val EXTRA_COVER_PATH = "cover_path"
        private const val EXTRA_LRC_PATH = "lrc_path"
    }
}
