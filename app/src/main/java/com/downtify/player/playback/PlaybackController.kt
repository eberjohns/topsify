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

data class PlaybackUiState(
    val currentSongId: String? = null,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val coverPath: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val errorMessage: String? = null
)

class PlaybackController(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var progressJob: Job? = null

    private var pendingPlayAction: ((MediaController) -> Unit)? = null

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
                }
            },
            MoreExecutors.directExecutor()
        )
    }

    private fun attachListener(player: Player) {
        player.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                syncFromPlayer(player)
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
        val duration = player.duration.takeIf { it > 0L } ?: 0L
        val position = player.currentPosition.coerceAtLeast(0L)

        _uiState.update {
            it.copy(
                currentSongId = item?.mediaId,
                title = meta?.title?.toString().orEmpty(),
                artist = meta?.artist?.toString().orEmpty(),
                album = meta?.albumTitle?.toString().orEmpty(),
                coverPath = coverPath,
                isPlaying = player.isPlaying,
                positionMs = position,
                durationMs = duration,
                hasNext = player.hasNextMediaItem(),
                hasPrevious = player.hasPreviousMediaItem() || position > 3_000L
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
            while (isActive && player.isPlaying) {
                _uiState.update {
                    it.copy(
                        positionMs = player.currentPosition.coerceAtLeast(0L),
                        durationMs = player.duration.takeIf { d -> d > 0L } ?: it.durationMs
                    )
                }
                delay(250L)
            }
        }
    }

    fun playSongs(songs: List<SongEntity>, startIndex: Int, rootFolderPath: String) {
        if (songs.isEmpty() || startIndex !in songs.indices) return
        val mediaItems = songs.map { song ->
            val file = File(rootFolderPath, song.id)
            val extras = Bundle().apply {
                if (song.coverPath != null) {
                    putString(EXTRA_COVER_PATH, song.coverPath)
                }
            }
            val metadata = MediaMetadata.Builder()
                .setTitle(song.title)
                .setArtist(song.primaryArtist)
                .setAlbumTitle(song.album)
                .setArtworkUri(song.coverPath?.let { Uri.fromFile(File(it)) })
                .setExtras(extras)
                .build()

            MediaItem.Builder()
                .setMediaId(song.id)
                .setUri(Uri.fromFile(file))
                .setMediaMetadata(metadata)
                .build()
        }

        val action: (MediaController) -> Unit = { mc ->
            mc.setMediaItems(mediaItems, startIndex, 0L)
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
        progressJob?.cancel()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
    }

    companion object {
        private const val EXTRA_COVER_PATH = "cover_path"
    }
}
