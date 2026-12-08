package com.liuyuanjun.sonpick.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import com.liuyuanjun.sonpick.MainActivity
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.service.CarPlaybackSessionBridge
import com.liuyuanjun.sonpick.service.PlaybackSessionState

/**
 * Automotive Home-Screen Music Widget (API 21..36).
 *
 * Displays live track title, artist/album metadata, and 48dp+ transport controls
 * (Previous / Play-Pause / Next) directly on the head-unit launcher home screen.
 * Uses explicit broadcasts so Android 8+/12+ background service restrictions are never violated.
 */
class CarMusicWidgetProvider : AppWidgetProvider() {

  companion object {
    const val ACTION_WIDGET_PLAY_PAUSE = "com.liuyuanjun.sonpick.widget.ACTION_PLAY_PAUSE"
    const val ACTION_WIDGET_NEXT = "com.liuyuanjun.sonpick.widget.ACTION_NEXT"
    const val ACTION_WIDGET_PREV = "com.liuyuanjun.sonpick.widget.ACTION_PREV"

    fun requestUpdate(context: Context?) {
      val appCtx = context?.applicationContext ?: context ?: return
      try {
        val manager = AppWidgetManager.getInstance(appCtx) ?: return
        val component = ComponentName(appCtx, CarMusicWidgetProvider::class.java)
        val ids = manager.getAppWidgetIds(component)
        if (ids == null || ids.isEmpty()) return
        val state = CarPlaybackSessionBridge.latestState.value
        val views = buildRemoteViews(appCtx, state)
        ids.forEach { widgetId ->
          manager.updateAppWidget(widgetId, views)
        }
      } catch (_: Throwable) {
        // Ignore on headless/restricted launcher environments
      }
    }

    internal fun buildRemoteViews(context: Context, state: PlaybackSessionState): RemoteViews {
      val views = RemoteViews(context.packageName, R.layout.widget_car_music)

      val titleText = state.title.ifBlank { context.getString(R.string.app_name) }
      val subtitleText = listOf(state.artist, state.album)
        .filter { it.isNotBlank() }
        .joinToString(" · ")
        .ifBlank { context.getString(R.string.widget_car_default_subtitle) }

      views.setTextViewText(R.id.widget_track_title, titleText)
      views.setTextViewText(R.id.widget_track_subtitle, subtitleText)
      views.setImageViewResource(
        R.id.widget_btn_play_pause,
        if (state.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
      )
      views.setContentDescription(
        R.id.widget_btn_play_pause,
        if (state.isPlaying) context.getString(R.string.widget_action_pause)
        else context.getString(R.string.widget_action_play)
      )

      val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0

      val openAppIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
      val openAppPendingIntent = PendingIntent.getActivity(
        context,
        200,
        openAppIntent,
        pendingFlags
      )
      views.setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent)

      views.setOnClickPendingIntent(
        R.id.widget_btn_prev,
        createActionPendingIntent(context, ACTION_WIDGET_PREV, 201, pendingFlags)
      )
      views.setOnClickPendingIntent(
        R.id.widget_btn_play_pause,
        createActionPendingIntent(context, ACTION_WIDGET_PLAY_PAUSE, 202, pendingFlags)
      )
      views.setOnClickPendingIntent(
        R.id.widget_btn_next,
        createActionPendingIntent(context, ACTION_WIDGET_NEXT, 203, pendingFlags)
      )

      return views
    }

    private fun createActionPendingIntent(
      context: Context,
      action: String,
      requestCode: Int,
      flags: Int
    ): PendingIntent {
      val intent = Intent(context, CarMusicWidgetProvider::class.java).apply {
        this.action = action
      }
      return PendingIntent.getBroadcast(context, requestCode, intent, flags)
    }
  }

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray
  ) {
    val state = CarPlaybackSessionBridge.latestState.value
    val views = buildRemoteViews(context, state)
    appWidgetIds.forEach { widgetId ->
      try {
        appWidgetManager.updateAppWidget(widgetId, views)
      } catch (_: Throwable) {}
    }
  }

  override fun onReceive(context: Context, intent: Intent) {
    super.onReceive(context, intent)
    when (intent.action) {
      ACTION_WIDGET_PLAY_PAUSE -> handleControlAction(context) {
        CarPlaybackSessionBridge.dispatchTogglePlayPause()
      }
      ACTION_WIDGET_NEXT -> handleControlAction(context) {
        CarPlaybackSessionBridge.dispatchNext()
      }
      ACTION_WIDGET_PREV -> handleControlAction(context) {
        CarPlaybackSessionBridge.dispatchPrevious()
      }
    }
  }

  private fun handleControlAction(context: Context, action: () -> Unit) {
    if (CarPlaybackSessionBridge.hasActiveDelegate()) {
      action()
      requestUpdate(context)
    } else {
      try {
        val launchIntent = Intent(context, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        context.startActivity(launchIntent)
      } catch (_: Throwable) {}
    }
  }
}
