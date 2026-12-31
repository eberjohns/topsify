package com.downtify.player.playback

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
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
                isPlaying = lastIsPlaying,
                progressPermille = lastProgressPermille
            )
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "com.downtify.player.widget.PLAY_PAUSE"
        const val ACTION_NEXT = "com.downtify.player.widget.NEXT"
        const val ACTION_PREV = "com.downtify.player.widget.PREV"

        @Volatile private var lastTitle: String = "Topsify"
        @Volatile private var lastArtist: String = "Tap Play to resume"
        @Volatile private var lastCoverPath: String? = null
        @Volatile private var lastIsPlaying: Boolean = false
        @Volatile private var lastProgressPermille: Int = 0

        fun updateAllWidgets(
            context: Context,
            title: String,
            artist: String,
            coverPath: String?,
            isPlaying: Boolean,
            progressPermille: Int = lastProgressPermille
        ) {
            lastTitle = title.ifBlank { "Topsify" }
            lastArtist = artist.ifBlank { "Tap Play to resume" }
            lastCoverPath = coverPath
            lastIsPlaying = isPlaying
            lastProgressPermille = progressPermille.coerceIn(0, 1000)

            runCatching {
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
                    isPlaying = lastIsPlaying,
                    progressPermille = lastProgressPermille
                )
                for (id in ids) {
                    manager.updateAppWidget(id, views)
                }
            }
        }

        private fun buildRemoteViews(
            context: Context,
            title: String,
            artist: String,
            coverPath: String?,
            isPlaying: Boolean,
            progressPermille: Int
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_topsify)
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_artist, artist)
            views.setImageViewResource(
                R.id.widget_play_pause,
                if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
            )
            views.setProgressBar(R.id.widget_progress, 1000, progressPermille, false)

            val bmp = decodeSmallCover(coverPath)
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

        private fun decodeSmallCover(coverPath: String?): Bitmap? {
            if (coverPath.isNullOrBlank()) return null
            return runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(coverPath, bounds)
                var sample = 1
                while (bounds.outWidth / sample > 256 || bounds.outHeight / sample > 256) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val decoded = BitmapFactory.decodeFile(coverPath, opts) ?: return@runCatching null
                val scaled = Bitmap.createScaledBitmap(decoded, 128, 128, true)
                if (scaled != decoded) decoded.recycle()
                scaled
            }.getOrNull()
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
