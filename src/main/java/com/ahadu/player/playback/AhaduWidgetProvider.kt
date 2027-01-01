package com.ahadu.player.playback

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.ahadu.player.MainActivity
import com.ahadu.player.R
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Home screen widget showing the current track with play/pause, next, and
 * previous controls. Playback state is stored in SharedPreferences by
 * [PlaybackService] so the widget updates immediately without binding a session.
 */
@UnstableApi
class AhaduWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, buildViews(context))
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action !in setOf(ACTION_TOGGLE, ACTION_NEXT, ACTION_PREVIOUS)) return

        val appContext = context.applicationContext
        val pendingResult = goAsync()
        val finished = AtomicBoolean(false)
        val mainHandler = Handler(Looper.getMainLooper())
        val controllerFuture = MediaController.Builder(
            appContext,
            SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java)),
        ).buildAsync()
        val timeout = Runnable {
            if (finished.compareAndSet(false, true)) {
                runCatching { MediaController.releaseFuture(controllerFuture) }
                runCatching { pendingResult.finish() }
            }
        }
        mainHandler.postDelayed(timeout, CONTROLLER_TIMEOUT_MS)
        controllerFuture.addListener({
            if (!finished.compareAndSet(false, true)) return@addListener
            mainHandler.removeCallbacks(timeout)
            try {
                val controller = runCatching { controllerFuture.get() }.getOrNull()
                if (controller != null && controller.isConnected) {
                    when (action) {
                        ACTION_TOGGLE -> {
                            if (controller.playbackState == Player.STATE_IDLE) {
                                controller.prepare()
                            }
                            if (controller.playWhenReady) controller.pause() else controller.play()
                        }
                        ACTION_NEXT -> controller.seekToNextMediaItem()
                        ACTION_PREVIOUS -> controller.seekToPreviousMediaItem()
                    }
                }
            } finally {
                MediaController.releaseFuture(controllerFuture)
                runCatching { pendingResult.finish() }
            }
        }, ContextCompat.getMainExecutor(appContext))
    }

    companion object {
        const val ACTION_TOGGLE = "com.ahadu.player.WIDGET_TOGGLE"
        const val ACTION_NEXT = "com.ahadu.player.WIDGET_NEXT"
        const val ACTION_PREVIOUS = "com.ahadu.player.WIDGET_PREVIOUS"

        private const val CONTROLLER_TIMEOUT_MS = 10_000L
        private const val STATE_PREFS = "ahadu_widget_state"
        private const val KEY_TITLE = "title"
        private const val KEY_SUBTITLE = "subtitle"
        private const val KEY_PLAYING = "playing"

        fun updateState(context: Context, title: String?, subtitle: String?, isPlaying: Boolean) {
            context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_TITLE, title?.takeIf { it.isNotBlank() } ?: "Nothing playing")
                .putString(KEY_SUBTITLE, subtitle?.takeIf { it.isNotBlank() } ?: "Ahadu Media Player")
                .putBoolean(KEY_PLAYING, isPlaying)
                .apply()
            updateAll(context)
        }

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, AhaduWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val views = buildViews(context)
            ids.forEach { id -> manager.updateAppWidget(id, views) }
        }

        private fun buildViews(context: Context): RemoteViews {
            val prefs = context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
            val title = prefs.getString(KEY_TITLE, null) ?: "Nothing playing"
            val subtitle = prefs.getString(KEY_SUBTITLE, null) ?: "Ahadu Media Player"
            val playing = prefs.getBoolean(KEY_PLAYING, false)
            return RemoteViews(context.packageName, R.layout.ahadu_widget).apply {
                setTextViewText(R.id.widget_title, title)
                setTextViewText(R.id.widget_subtitle, subtitle)
                setImageViewResource(
                    R.id.widget_toggle,
                    if (playing) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                )
                setContentDescription(R.id.widget_toggle, if (playing) "Pause" else "Play")
                setOnClickPendingIntent(R.id.widget_root, openApp(context))
                setOnClickPendingIntent(R.id.widget_toggle, actionIntent(context, ACTION_TOGGLE, 1))
                setOnClickPendingIntent(R.id.widget_previous, actionIntent(context, ACTION_PREVIOUS, 2))
                setOnClickPendingIntent(R.id.widget_next, actionIntent(context, ACTION_NEXT, 3))
            }
        }

        private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP,
            ),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        private fun actionIntent(context: Context, action: String, requestCode: Int): PendingIntent {
            val intent = Intent(context, AhaduWidgetProvider::class.java).setAction(action)
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
    }
}
