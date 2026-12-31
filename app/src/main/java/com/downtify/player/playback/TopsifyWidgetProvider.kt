package com.downtify.player.playback

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.widget.RemoteViews
import com.downtify.player.R
import com.downtify.player.ui.MainActivity

class TopsifyWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            val views = buildRemoteViews(
                context = context,
                title = lastTitle,
                artist = lastArtist,
                coverPath = lastCoverPath,
                isPlaying = lastIsPlaying
            )
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "com.downtify.player.widget.PLAY_PAUSE"
        const val ACTION_NEXT = "com.downtify.player.widget.NEXT"
        const val ACTION_PREV = "com.downtify.player.widget.PREV"

        @Volatile private var lastTitle: String = "Topsify"
        @Volatile private var lastArtist: String = "Tap to open"
        @Volatile private var lastCoverPath: String? = null
        @Volatile private var lastIsPlaying: Boolean = false

        fun updateAllWidgets(
            context: Context,
            title: String,
            artist: String,
            coverPath: String?,
            isPlaying: Boolean
        ) {
            lastTitle = title.ifBlank { "Topsify" }
            lastArtist = artist.ifBlank { "Tap to open" }
            lastCoverPath = coverPath
            lastIsPlaying = isPlaying

            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, TopsifyWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return

            val views = buildRemoteViews(
                context = context,
                title = lastTitle,
                artist = lastArtist,
                coverPath = lastCoverPath,
                isPlaying = lastIsPlaying
            )
            for (id in ids) {
                manager.updateAppWidget(id, views)
            }
        }

        private fun buildRemoteViews(
            context: Context,
            title: String,
            artist: String,
            coverPath: String?,
            isPlaying: Boolean
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_topsify)
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_artist, artist)
            views.setImageViewResource(
                R.id.widget_play_pause,
                if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
            )

            val bmp = coverPath?.let { path ->
                runCatching {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                    BitmapFactory.decodeFile(path, opts)
                }.getOrNull()
            }
            if (bmp != null) {
                views.setImageViewBitmap(R.id.widget_cover, bmp)
            } else {
                views.setImageViewResource(R.id.widget_cover, R.mipmap.ic_launcher)
            }

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            views.setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(
                    context,
                    0,
                    openAppIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

            views.setOnClickPendingIntent(
                R.id.widget_prev,
                servicePendingIntent(context, ACTION_PREV, 1)
            )
            views.setOnClickPendingIntent(
                R.id.widget_play_pause,
                servicePendingIntent(context, ACTION_PLAY_PAUSE, 2)
            )
            views.setOnClickPendingIntent(
                R.id.widget_next,
                servicePendingIntent(context, ACTION_NEXT, 3)
            )

            return views
        }

        private fun servicePendingIntent(context: Context, action: String, reqCode: Int): PendingIntent {
            val intent = Intent(context, DowntifyPlaybackService::class.java).apply {
                this.action = action
            }
            return PendingIntent.getForegroundService(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
