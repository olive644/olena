package olenastudy.app.ui.screens

import android.graphics.Color
import android.view.View
import android.widget.Chronometer
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.NightMode
import olenastudy.app.R
import olenastudy.app.domain.focus.StopwatchState
import olenastudy.app.focus.timerNotificationArt
import olenastudy.app.focus.timerRemoteViews
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

abstract class FocusTimerNotificationPreviewBase(private val dark: Boolean) {
    @get:Rule val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(nightMode = if (dark) NightMode.NIGHT else NightMode.NOTNIGHT, softButtons = false),
        theme = if (dark) "android:Theme.Material.NoActionBar" else "android:Theme.Material.Light.NoActionBar",
        maxPercentDifference = 0.02,
    )

    protected fun preview() {
        val context = paparazzi.context
        val density = context.resources.displayMetrics.density
        val width = (264 * density).toInt()
        val height = (48 * density).toInt()
        val now = 1_000_000L
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(8, 8, 8, 8)
            setBackgroundColor(if (dark) Color.parseColor("#101014") else Color.parseColor("#E9E4F0"))
        }
        for (running in listOf(true, false)) {
            val state = StopwatchState(running, if (running) now else null, 65_000)
            val holder = FrameLayout(context).apply { setBackgroundColor(if (dark) Color.parseColor("#2B2830") else Color.WHITE) }
            val content = timerRemoteViews(context, state, now, timerNotificationArt(context, wilted = !running), toggle = null).apply(context, holder)
            content.findViewById<Chronometer>(R.id.balloon_chronometer).apply {
                stop()
                setOnChronometerTickListener { it.text = formatStopwatch(state.elapsedAt(now)) }
                text = formatStopwatch(state.elapsedAt(now))
            }
            holder.addView(content)
            holder.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
            holder.layout(0, 0, width, height)
            val button = content.findViewById<ImageButton>(R.id.balloon_toggle)
            assertTrue(button.width >= 48 * density && button.height >= 48 * density)
            assertTrue(button.right <= width)
            assertEquals(context.getString(if (running) R.string.focus_pause else R.string.focus_resume), button.contentDescription)
            assertEquals(View.GONE, content.findViewById<View>(R.id.balloon_worm).visibility)
            column.addView(holder, LinearLayout.LayoutParams(width, height).apply { bottomMargin = 8 })
        }
        paparazzi.snapshot(column)
    }
}

class FocusTimerNotificationPreviewLightTest : FocusTimerNotificationPreviewBase(false) {
    @Test fun timer_running_and_paused_light() = preview()
}

class FocusTimerNotificationPreviewDarkTest : FocusTimerNotificationPreviewBase(true) {
    @Test fun timer_running_and_paused_dark() = preview()
}
