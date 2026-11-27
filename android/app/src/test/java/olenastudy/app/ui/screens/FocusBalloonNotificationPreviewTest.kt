package olenastudy.app.ui.screens

import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Chronometer
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.NightMode
import olenastudy.app.domain.focus.FocusPhase
import olenastudy.app.domain.focus.Pomodoro
import olenastudy.app.domain.focus.PomodoroState
import olenastudy.app.focus.BalloonArt
import olenastudy.app.focus.BalloonPolicy
import olenastudy.app.focus.balloonRemoteViews
import olenastudy.app.R
import org.junit.Rule
import org.junit.Test

/**
 * PRÉVIA da notificação do Pomodoro (não é teste funcional): renderiza o RemoteViews REAL do serviço
 * (balloonRemoteViews) com tomate+minhoca à esquerda, fase e contador no meio e o botão que alterna
 * Pausar/Continuar à direita, em 3 momentos (início, meio e fim). Em cada cartão, o primeiro e o segundo estão
 * "correndo" (contagem regressiva do sistema, que o layoutlib não anima: pode aparecer 00:00) e o terceiro "pausado"
 * (tempo parado). O cromo da notificação (ícone pequeno, nome do app) é do sistema e não aparece aqui.
 * Para renderizar: recordPaparazziDebug --tests "*FocusBalloonNotificationPreview*".
 */
abstract class FocusBalloonNotificationPreviewBase(night: Boolean) {
    @get:Rule val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(nightMode = if (night) NightMode.NIGHT else NightMode.NOTNIGHT, softButtons = false),
        theme = if (night) "android:Theme.Material.NoActionBar" else "android:Theme.Material.Light.NoActionBar",
    )

    private val cardColor = if (night) Color.parseColor("#2B2830") else Color.parseColor("#FFFFFF")
    private val pageColor = if (night) Color.parseColor("#101014") else Color.parseColor("#E9E4F0")
    private val now = 1_000_000L

    private fun card(pomodoro: PomodoroState): View {
        val context = paparazzi.context
        val snapshot = olenastudy.app.data.focus.FocusSnapshot(
            pomodoro, olenastudy.app.domain.focus.PomodoroConfig(), olenastudy.app.data.focus.FocusMode.Pomodoro,
            olenastudy.app.domain.focus.StopwatchState(), emptyList(),
        )
        val art = BalloonArt.bitmap(context, BalloonPolicy.tomatoStage(snapshot, now), 168)
        val holder = FrameLayout(context).apply {
            setBackgroundColor(cardColor)
            val pad = (16 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad / 2, pad, pad / 2)
        }
        val content = balloonRemoteViews(context, pomodoro, now, art, toggle = null).apply(context, holder)
        // O layoutlib usa um relógio diferente durante a captura. A prévia congela só o texto;
        // o serviço continua usando o Chronometer real e o mesmo RemoteViews.
        content.findViewById<Chronometer>(R.id.balloon_chronometer).apply {
            stop()
            setOnChronometerTickListener { it.text = formatClock(pomodoro.remainingAt(now)) }
            text = formatClock(pomodoro.remainingAt(now))
        }
        holder.addView(content)
        return holder
    }

    private fun running(remainingMs: Long) =
        Pomodoro.initial().copy(running = true, deadlineMs = now + remainingMs, remainingMs = remainingMs)

    protected fun preview() {
        val column = LinearLayout(paparazzi.context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(pageColor)
            val gap = (8 * resources.displayMetrics.density).toInt()
            setPadding(gap, gap, gap, gap)
        }
        val moments = listOf(
            running(25 * 60_000L),
            running(12 * 60_000L + 30_000L),
            Pomodoro.initial().copy(remainingMs = 90_000L),
        )
        moments.forEach { pomodoro ->
            column.addView(
                card(pomodoro),
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    .apply { bottomMargin = (8 * paparazzi.context.resources.displayMetrics.density).toInt() },
            )
        }
        paparazzi.snapshot(column)
    }
}

class FocusBalloonNotificationPreviewLightTest : FocusBalloonNotificationPreviewBase(night = false) {
    @Test fun notification_preview_light() = preview()
}

class FocusBalloonNotificationPreviewDarkTest : FocusBalloonNotificationPreviewBase(night = true) {
    @Test fun notification_preview_dark() = preview()
}
