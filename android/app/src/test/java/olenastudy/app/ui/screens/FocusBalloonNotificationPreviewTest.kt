package olenastudy.app.ui.screens

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Chronometer
import android.widget.ImageButton
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
 * Prévia do RemoteViews real, limitada aos 48dp disponíveis no Android 12 recolhido.
 * Exercita nove estágios e os dois estados do botão em claro/escuro e larguras 264/320dp.
 * Não reproduz o cromo nem as particularidades do SystemUI/One UI.
 * Para gravar: recordPaparazziDebug --tests "*FocusBalloonNotificationPreview*".
 */
abstract class FocusBalloonNotificationPreviewBase(night: Boolean) {
    @get:Rule val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(nightMode = if (night) NightMode.NIGHT else NightMode.NOTNIGHT, softButtons = false),
        theme = if (night) "android:Theme.Material.NoActionBar" else "android:Theme.Material.Light.NoActionBar",
        // Layoutlib varia a suavização dos glifos vetoriais entre gravação e verificação
        // (medido: 0,0144%, só no lettering). Fundo e área de toque têm asserts exatos.
        maxPercentDifference = 0.02,
    )

    private val cardColor = if (night) Color.parseColor("#2B2830") else Color.parseColor("#FFFFFF")
    private val pageColor = if (night) Color.parseColor("#101014") else Color.parseColor("#E9E4F0")
    private val now = 1_000_000L

    private fun card(pomodoro: PomodoroState, widthDp: Int): View {
        val context = paparazzi.context
        val snapshot = olenastudy.app.data.focus.FocusSnapshot(
            pomodoro, olenastudy.app.domain.focus.PomodoroConfig(), olenastudy.app.data.focus.FocusMode.Pomodoro,
            olenastudy.app.domain.focus.StopwatchState(), emptyList(),
        )
        val art = BalloonArt.bitmap(context, BalloonPolicy.tomatoStage(snapshot, now), 168)
        val holder = FrameLayout(context).apply {
            setBackgroundColor(cardColor)
            layoutParams = LinearLayout.LayoutParams(
                (widthDp * resources.displayMetrics.density).toInt(),
                (48 * resources.displayMetrics.density).toInt(),
            )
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
        val density = context.resources.displayMetrics.density
        val width = (widthDp * density).toInt()
        val height = (48 * density).toInt()
        holder.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        holder.layout(0, 0, width, height)
        assertEquals(height, content.height)
        val image = content.findViewById<View>(R.id.balloon_image)
        assertTrue("Arte inteira dentro dos 48dp", image.top >= 0 && image.bottom <= height)
        val button = content.findViewById<ImageButton>(R.id.balloon_toggle)
        assertTrue("Alvo acessível de pelo menos 48dp", button.width >= height && button.height >= height)
        assertTrue("Botão não pode escapar horizontalmente", button.right <= width)
        assertEquals(context.getString(if (pomodoro.running) R.string.focus_pause else R.string.focus_resume), button.contentDescription)
        return holder
    }

    protected fun touchFeedback(reduceMotion: Boolean) {
        val context = paparazzi.context
        val holder = FrameLayout(context)
        val views = balloonRemoteViews(
            context, Pomodoro.initial(), now, art = null, toggle = null,
            reduceMotion = reduceMotion,
        )
        val content = views.apply(context, holder)
        val button = content.findViewById<ImageButton>(R.id.balloon_toggle)
        assertTrue("Sem placa em qualquer modo de movimento", button.background is ColorDrawable)
        assertEquals(Color.TRANSPARENT, (button.background as ColorDrawable).color)
        button.isPressed = true
        assertTrue(button.isPressed)
        assertEquals(Color.TRANSPARENT, (button.background as ColorDrawable).color)
        assertEquals(context.getString(R.string.focus_resume), button.contentDescription)
        // Só o estado visual muda aqui. O receptor continua chamando o controlador sem animação/espera.
        button.isPressed = false
        assertTrue(!button.isPressed)
        // Reaplicar o estado real mantém o feedback escolhido e atualiza o nome da ação.
        balloonRemoteViews(
            context, running(60_000L), now, art = null, toggle = null,
            reduceMotion = reduceMotion,
        ).reapply(context, content)
        assertEquals(context.getString(R.string.focus_pause), button.contentDescription)
        assertEquals(Color.TRANSPARENT, (button.background as ColorDrawable).color)
    }

    private fun running(remainingMs: Long) =
        Pomodoro.initial().copy(running = true, deadlineMs = now + remainingMs, remainingMs = remainingMs)

    protected fun preview(widthDp: Int) {
        val column = LinearLayout(paparazzi.context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(pageColor)
            val gap = (8 * resources.displayMetrics.density).toInt()
            setPadding(gap, gap, gap, gap)
        }
        // Duração inicial 25min: intervalos uniformes cobrem as nove artes de estágio.
        val moments = (0..8).map { stage ->
            val remaining = 25 * 60_000L * (8 - stage) / 8
            if (stage % 2 == 0) running(remaining) else Pomodoro.initial().copy(remainingMs = remaining)
        }
        moments.forEach { pomodoro ->
            column.addView(
                card(pomodoro, widthDp),
                LinearLayout.LayoutParams((widthDp * paparazzi.context.resources.displayMetrics.density).toInt(), (48 * paparazzi.context.resources.displayMetrics.density).toInt())
                    .apply { bottomMargin = (8 * paparazzi.context.resources.displayMetrics.density).toInt() },
            )
        }
        paparazzi.snapshot(column)
    }
}

class FocusBalloonNotificationPreviewLightTest : FocusBalloonNotificationPreviewBase(night = false) {
    @Test fun notification_preview_light() = preview(320)
    @Test fun notification_collapsed_narrow_light() = preview(264)
    @Test fun native_touch_feedback_light() = touchFeedback(reduceMotion = false)
    @Test fun reduced_touch_feedback_light() = touchFeedback(reduceMotion = true)
}

class FocusBalloonNotificationPreviewDarkTest : FocusBalloonNotificationPreviewBase(night = true) {
    @Test fun notification_preview_dark() = preview(320)
    @Test fun notification_collapsed_narrow_dark() = preview(264)
    @Test fun native_touch_feedback_dark() = touchFeedback(reduceMotion = false)
    @Test fun reduced_touch_feedback_dark() = touchFeedback(reduceMotion = true)
}
