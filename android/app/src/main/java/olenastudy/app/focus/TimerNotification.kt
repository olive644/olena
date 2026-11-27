package olenastudy.app.focus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import olenastudy.app.R
import olenastudy.app.data.ReadState
import olenastudy.app.domain.focus.StopwatchState
import olenastudy.app.olenaApp
import olenastudy.app.ui.screens.formatStopwatch

internal const val TIMER_CHANNEL_ID = "focus_stopwatch"
internal const val ACTION_TIMER_TOGGLE = "olenastudy.app.TIMER_TOGGLE"

internal fun ensureTimerChannel(context: Context) {
    context.getSystemService(NotificationManager::class.java).createNotificationChannel(
        NotificationChannel(TIMER_CHANNEL_ID, context.getString(R.string.focus_timer_channel_name), NotificationManager.IMPORTANCE_LOW),
    )
}

class TimerActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TIMER_TOGGLE) return
        val controller = context.olenaApp.focusController
        val snapshot = (controller.state.value as? ReadState.Ready)?.value
        // Um PendingIntent antigo não pode iniciar outra sessão depois de encerrar ou mudar de modo.
        if (TimerNotificationPolicy.active(snapshot)) controller.toggleStopwatch()
    }
}

internal fun timerTogglePendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
    context, 23, Intent(context, TimerActionReceiver::class.java).setAction(ACTION_TIMER_TOGGLE),
    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
)

internal fun timerChronometerBase(state: StopwatchState, nowMs: Long, uptimeMs: Long): Long =
    uptimeMs - state.elapsedAt(nowMs)

internal fun timerNotificationArt(context: Context): Bitmap = Bitmap.createBitmap(168, 168, Bitmap.Config.ARGB_8888).also { bitmap ->
    val dark = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    ContextCompat.getDrawable(context, if (dark) R.drawable.art_rose_bloom_dark else R.drawable.art_rose_bloom)?.apply {
        val scale = minOf(168f / intrinsicWidth, 168f / intrinsicHeight)
        val width = (intrinsicWidth * scale).toInt()
        val height = (intrinsicHeight * scale).toInt()
        val left = (168 - width) / 2
        val top = (168 - height) / 2
        setBounds(left, top, left + width, top + height)
        draw(Canvas(bitmap))
    }
}

internal fun timerRemoteViews(
    context: Context,
    state: StopwatchState,
    nowMs: Long,
    art: Bitmap?,
    toggle: PendingIntent? = timerTogglePendingIntent(context),
): RemoteViews = RemoteViews(context.packageName, R.layout.notification_balloon).apply {
    setViewVisibility(R.id.balloon_worm, View.GONE)
    if (art != null) setImageViewBitmap(R.id.balloon_image, art)
    setTextViewText(R.id.balloon_title, context.getString(R.string.focus_mode_timer))
    setViewVisibility(R.id.balloon_chronometer, if (state.running) View.VISIBLE else View.GONE)
    setViewVisibility(R.id.balloon_clock, if (state.running) View.GONE else View.VISIBLE)
    if (state.running) {
        setChronometerCountDown(R.id.balloon_chronometer, false)
        setChronometer(R.id.balloon_chronometer, timerChronometerBase(state, nowMs, SystemClock.elapsedRealtime()), null, true)
    } else {
        val elapsed = formatStopwatch(state.elapsedAt(nowMs))
        setTextViewText(R.id.balloon_clock, elapsed)
        setContentDescription(R.id.balloon_clock, context.getString(R.string.focus_balloon_paused, elapsed))
    }
    setImageViewResource(R.id.balloon_toggle, if (state.running) R.drawable.art_notification_pausar else R.drawable.art_notification_play)
    setContentDescription(R.id.balloon_toggle, context.getString(if (state.running) R.string.focus_pause else R.string.focus_resume))
    if (toggle != null) setOnClickPendingIntent(R.id.balloon_toggle, toggle)
}

internal fun buildTimerNotification(context: Context, state: StopwatchState, nowMs: Long, art: Bitmap?): Notification {
    val views = timerRemoteViews(context, state, nowMs, art)
    return focusNotificationBuilder(context, TIMER_CHANNEL_ID)
        .setContentTitle(context.getString(R.string.focus_mode_timer))
        .setContentText(context.getString(if (state.running) R.string.focus_timer_running else R.string.focus_timer_paused))
        .setStyle(NotificationCompat.DecoratedCustomViewStyle())
        .setCustomContentView(views)
        .setCustomBigContentView(views)
        .build()
}
