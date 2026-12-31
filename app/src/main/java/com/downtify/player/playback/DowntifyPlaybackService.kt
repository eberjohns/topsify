package com.downtify.player.playback

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.downtify.player.data.SettingsStore
import com.downtify.player.data.db.DowntifyDatabase
import com.downtify.player.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

class DowntifyPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var consecutiveErrors = 0
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    consecutiveErrors = 0
                }
            }

            override fun onEvents(player: Player, events: Player.Events) {
                if (events.containsAny(
                        Player.EVENT_MEDIA_ITEM_TRANSITION,
                        Player.EVENT_IS_PLAYING_CHANGED,
                        Player.EVENT_MEDIA_METADATA_CHANGED
                    )
                ) {
                    val item = player.currentMediaItem
                    val meta = item?.mediaMetadata
                    TopsifyWidgetProvider.updateAllWidgets(
                        context = this@DowntifyPlaybackService,
                        title = meta?.title?.toString().orEmpty(),
                        artist = meta?.artist?.toString().orEmpty(),
                        coverPath = meta?.extras?.getString("cover_path"),
                        isPlaying = player.isPlaying
                    )
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                mediaSession?.setSessionExtras(
                    Bundle().apply { putInt("audio_session_id", audioSessionId) }
                )
            }

            override fun onPlayerError(error: PlaybackException) {
                consecutiveErrors++
                val total = player.mediaItemCount
                if (total > 0 && consecutiveErrors < total && player.hasNextMediaItem()) {
                    player.seekToNextMediaItem()
                    player.prepare()
                    player.play()
                } else {
                    consecutiveErrors = 0
                    player.stop()
                }
            }
        })

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .build()
        mediaSession?.setSessionExtras(
            Bundle().apply { putInt("audio_session_id", player.audioSessionId) }
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val player = mediaSession?.player
        if (player != null && action != null && action.startsWith("com.downtify.player.widget.")) {
            if (player.mediaItemCount == 0) {
                serviceScope.launch {
                    restoreQueueFromDisk(player)
                    handleWidgetAction(player, action)
                }
            } else {
                handleWidgetAction(player, action)
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun handleWidgetAction(player: Player, action: String) {
        when (action) {
            TopsifyWidgetProvider.ACTION_PLAY_PAUSE -> {
                if (player.isPlaying) player.pause() else if (player.mediaItemCount > 0) player.play()
            }
            TopsifyWidgetProvider.ACTION_NEXT -> if (player.hasNextMediaItem()) {
                player.seekToNextMediaItem()
                player.play()
            }
            TopsifyWidgetProvider.ACTION_PREV -> {
                if (player.currentPosition > 3_000L) {
                    player.seekTo(0L)
                } else if (player.hasPreviousMediaItem()) {
                    player.seekToPreviousMediaItem()
                    player.play()
                } else {
                    player.seekTo(0L)
                }
            }
        }
    }

    private suspend fun restoreQueueFromDisk(player: Player) {
        val settings = SettingsStore(applicationContext)
        val rootPath = settings.musicFolderPath.first() ?: return
        val saved = settings.getSavedPlaybackState() ?: return
        if (saved.queueSongIds.isEmpty()) return
        val dao = DowntifyDatabase.getInstance(applicationContext).dao()
        val songsById = dao.getSongsByIds(saved.queueSongIds).associateBy { it.id }
        val restored = saved.queueSongIds.mapNotNull { songsById[it] }
        if (restored.isEmpty()) return

        val items = restored.map { song ->
            val extras = Bundle().apply {
                if (song.coverPath != null) putString("cover_path", song.coverPath)
                if (song.lrcPath != null) putString("lrc_path", song.lrcPath)
            }
            MediaItem.Builder()
                .setMediaId(song.id)
                .setUri(Uri.fromFile(File(rootPath, song.id)))
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(song.title)
                        .setArtist(song.primaryArtist)
                        .setAlbumTitle(song.album)
                        .setArtworkUri(song.coverPath?.let { Uri.fromFile(File(it)) })
                        .setExtras(extras)
                        .build()
                )
                .build()
        }
        val startIdx = saved.currentIndex.coerceIn(0, items.lastIndex)
        player.repeatMode = saved.repeatMode
        player.setMediaItems(items, startIdx, saved.positionMs.coerceAtLeast(0L))
        player.prepare()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }
}
