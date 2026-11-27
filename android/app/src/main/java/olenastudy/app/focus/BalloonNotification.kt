package olenastudy.app.focus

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

/** Tomate (arte estática do estágio) com a minhoca na posição do dial do Foco, sem contador: a imagem da notificação. */
internal object BalloonArt {
    fun bitmap(context: Context, stage: Int, widthPx: Int): Bitmap {
        val heightPx = (widthPx * 430f / 454f).toInt()
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        ContextCompat.getDrawable(context, TomatoStages[stage.coerceIn(0, TomatoStages.lastIndex)])?.apply {
            setBounds(0, 0, widthPx, heightPx)
            draw(canvas)
        }
        // Mesma geometria do PomodoroDial: minhoca com 84% da largura, centrada e 7,6% da largura mais para baixo.
        val wormWidth = (widthPx * .84f).toInt()
        val wormHeight = (wormWidth * 120f / 320f).toInt()
        val left = (widthPx - wormWidth) / 2
        val top = ((heightPx - wormHeight) / 2f + widthPx * .076f).toInt()
        ContextCompat.getDrawable(context, R.drawable.art_pomodoro_worm)?.apply {
            setBounds(left, top, left + wormWidth, top + wormHeight)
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
    // Sem esse valor, manter feedback estático, inclusive na primeira notificação.
    reduceMotion: Boolean = true,
): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.notification_balloon)
    // Background nativo: o próprio SystemUI recebe pressed/hotspot, sem atraso no PendingIntent.
    views.setInt(R.id.balloon_toggle, "setBackgroundResource", if (reduceMotion) {
        R.drawable.notification_paper_action_background
    } else {
        R.drawable.notification_paper_action_ripple
    })
    if (art != null) views.setImageViewBitmap(R.id.balloon_image, art)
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

internal fun buildBalloonNotification(
    context: Context,
    snapshot: FocusSnapshot?,
    nowMs: Long,
    art: Bitmap?,
    reduceMotion: Boolean = true,
): Notification {
    val open = PendingIntent.getActivity(context, 0, openFocusIntent(context), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    val builder = NotificationCompat.Builder(context, BALLOON_CHANNEL_ID)
        // O ícone pequeno segue monocromático; tomate e minhoca coloridos ficam no conteúdo.
        .setSmallIcon(R.drawable.ic_stat_focus)
        .setContentIntent(open)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setCategory(NotificationCompat.CATEGORY_STATUS)
        .setPriority(NotificationCompat.PRIORITY_LOW)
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
