package olenastudy.app.focus

import olenastudy.app.olenaStyle
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import olenastudy.app.R
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.domain.focus.FocusPhase
import olenastudy.app.domain.focus.PomodoroState
import olenastudy.app.olenaApp
import olenastudy.app.ui.screens.TomatoStages
import olenastudy.app.ui.screens.formatClock

internal const val BALLOON_CHANNEL_ID = "focus_balloon"
internal const val ACTION_TOGGLE = "olenastudy.app.focus.BALLOON_TOGGLE"

internal fun ensureBalloonChannel(context: Context) {
    val channel = NotificationChannel(BALLOON_CHANNEL_ID, context.getString(R.string.focus_balloon_channel_name), NotificationManager.IMPORTANCE_LOW)
    context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
}

/**
 * Pausar/Play da notificação. Um só PendingIntent para o botão: age no MESMO controlador (sessão e histórico
 * únicos); sem som, que continua só na tela do Foco.
 */
internal fun balloonTogglePendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
    context, 1,
    Intent(context, BalloonActionReceiver::class.java).setAction(ACTION_TOGGLE),
    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
)

/** Botão Pausar/Play da notificação: age no MESMO controlador, então a tela e o balão acompanham. */
class BalloonActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TOGGLE) return
        context.olenaApp.focusController.togglePomodoro()
    }
}

/** Tomate estático do estágio. A minhoca fica em outro ImageView, animado pelo próprio sistema. */
internal object BalloonArt {
    fun bitmap(context: Context, stage: Int, widthPx: Int): Bitmap {
        val heightPx = (widthPx * 430f / 454f).toInt()
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        ContextCompat.getDrawable(context, TomatoStages[stage.coerceIn(0, TomatoStages.lastIndex)])?.apply {
            setBounds(0, 0, widthPx, heightPx)
            draw(canvas)
        }
        return bitmap
    }
}

private fun phaseTitle(context: Context, phase: FocusPhase): String = context.getString(
    when (phase) {
        FocusPhase.Focus -> R.string.focus_phase_focus
        FocusPhase.ShortBreak -> R.string.focus_phase_short_break
        FocusPhase.LongBreak -> R.string.focus_phase_long_break
    },
)

/**
 * Conteúdo da notificação: imagem tomate+minhoca, fase e contador, e UM botão que alterna Pausar/Play ao lado.
 * Correndo: o sistema desenha a contagem regressiva (Chronometer), sem reatualizar a notificação a cada segundo.
 */
internal fun balloonRemoteViews(
    context: Context,
    pomodoro: PomodoroState,
    nowMs: Long,
    art: Bitmap?,
    // Nulo só na prévia de imagem (Paparazzi não tem PendingIntent real); no app é sempre o PendingIntent do botão.
    toggle: PendingIntent? = balloonTogglePendingIntent(context),
    // O serviço passa a preferência combinada com a escala de animação do sistema.
    // Sem esse valor, manter a arte estática, inclusive na primeira notificação.
    reduceMotion: Boolean = true,
): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.notification_balloon)
    if (art != null) views.setImageViewBitmap(R.id.balloon_image, art)
    // AnimatedImageDrawable inicia no host do RemoteViews. Nenhum notify por quadro.
    // API 26/27 e Reduzir movimento conservam a mesma arte em repouso.
    views.setImageViewResource(R.id.balloon_worm, if (reduceMotion) R.drawable.notification_worm_still else R.drawable.notification_worm_motion)
    views.setTextViewText(R.id.balloon_title, phaseTitle(context, pomodoro.phase))
    val deadline = pomodoro.deadlineMs
    if (pomodoro.running && deadline != null) {
        views.setViewVisibility(R.id.balloon_chronometer, View.VISIBLE)
        views.setViewVisibility(R.id.balloon_clock, View.GONE)
        views.setChronometer(R.id.balloon_chronometer, SystemClock.elapsedRealtime() + (deadline - nowMs), null, true)
        views.setChronometerCountDown(R.id.balloon_chronometer, true)
    } else {
        views.setViewVisibility(R.id.balloon_chronometer, View.GONE)
        views.setViewVisibility(R.id.balloon_clock, View.VISIBLE)
        val remaining = formatClock(pomodoro.remainingAt(nowMs))
        views.setTextViewText(R.id.balloon_clock, remaining)
        views.setContentDescription(R.id.balloon_clock, context.getString(R.string.focus_balloon_paused, remaining))
    }
    views.setImageViewResource(R.id.balloon_toggle, if (pomodoro.running) R.drawable.art_notification_pausar else R.drawable.art_notification_play)
    // Play é o rótulo visual; o leitor de tela mantém a ação explícita de continuar a sessão.
    views.setContentDescription(R.id.balloon_toggle, context.getString(if (pomodoro.running) R.string.focus_pause else R.string.focus_resume))
    if (toggle != null) views.setOnClickPendingIntent(R.id.balloon_toggle, toggle)
    return views
}

internal fun focusNotificationBuilder(context: Context, channelId: String): NotificationCompat.Builder {
    val open = PendingIntent.getActivity(context, 0, openFocusIntent(context), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    return NotificationCompat.Builder(context, channelId)
        // Favicon monocromático compartilhado por todas as notificações do app.
        .setSmallIcon(R.drawable.ic_stat_olena)
        .olenaStyle(context)
        .setContentIntent(open)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        .setSilent(true)
        .setCategory(NotificationCompat.CATEGORY_STATUS)
        .setPriority(NotificationCompat.PRIORITY_LOW)
}

internal fun buildBalloonNotification(
    context: Context,
    snapshot: FocusSnapshot?,
    nowMs: Long,
    art: Bitmap?,
    reduceMotion: Boolean = true,
): Notification {
    val builder = focusNotificationBuilder(context, BALLOON_CHANNEL_ID)
    val pomodoro = snapshot?.pomodoro
        ?: return builder.setContentTitle(context.getString(R.string.focus_mode_pomodoro))
            .setContentText(context.getString(R.string.focus_balloon_notification_text)).build()
    val views = balloonRemoteViews(context, pomodoro, nowMs, art, reduceMotion = reduceMotion)
    return builder
        .setContentTitle(phaseTitle(context, pomodoro.phase))
        .setContentText(context.getString(R.string.focus_balloon_notification_text))
        .setStyle(NotificationCompat.DecoratedCustomViewStyle())
        .setCustomContentView(views)
        .setCustomBigContentView(views)
        .build()
}
