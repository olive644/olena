package olenastudy.app.ui.focus

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.SystemClock
import android.view.View
import android.widget.Chronometer
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.TextView
import androidx.activity.compose.setContent
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.viewinterop.AndroidView
import androidx.test.ext.junit.runners.AndroidJUnit4
import olenastudy.app.MainActivity
import olenastudy.app.R
import olenastudy.app.domain.focus.StopwatchState
import olenastudy.app.focus.buildTimerNotification
import olenastudy.app.focus.timerNotificationArt
import olenastudy.app.focus.timerRemoteViews
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Exercita o RemoteViews real sem iniciar/pausar um contador do usuário. */
@RunWith(AndroidJUnit4::class)
class TimerNotificationDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun timer_counts_up_and_switches_to_paused_play_without_a_balloon() {
        val context = compose.activity
        val now = 1_000_000L
        val running = StopwatchState(running = true, startedAtMs = now - 5_000, accumulatedMs = 60_000)
        val art = timerNotificationArt(context)
        lateinit var content: View
        compose.activity.runOnUiThread { compose.activity.setContent {
            AndroidView(factory = {
                FrameLayout(it).apply {
                    content = timerRemoteViews(it, running, now, art).apply(it, this)
                    addView(content)
                }
            })
        } }
        compose.runOnIdle {
            val clock = content.findViewById<Chronometer>(R.id.balloon_chronometer)
            assertFalse(clock.isCountDown)
            assertEquals(View.VISIBLE, clock.visibility)
            assertTrue(kotlin.math.abs(SystemClock.elapsedRealtime() - clock.base - 65_000) < 2_000)
            assertEquals(View.GONE, content.findViewById<View>(R.id.balloon_worm).visibility)
            assertEquals(context.getString(R.string.focus_mode_timer), content.findViewById<TextView>(R.id.balloon_title).text)
            val button = content.findViewById<ImageButton>(R.id.balloon_toggle)
            assertTrue("Ação conectada ao PendingIntent real", button.hasOnClickListeners())
            assertEquals(context.getString(R.string.focus_pause), button.contentDescription)
            button.isPressed = true
            assertEquals(Color.TRANSPARENT, (button.background as ColorDrawable).color)
            timerRemoteViews(context, StopwatchState(accumulatedMs = 65_000), now, art).reapply(context, content)
            assertEquals(View.GONE, clock.visibility)
            assertEquals("00:01:05", content.findViewById<TextView>(R.id.balloon_clock).text)
            assertEquals(context.getString(R.string.focus_resume), button.contentDescription)
            val notification = buildTimerNotification(context, running, now, art)
            assertEquals(R.drawable.ic_stat_olena, notification.smallIcon.resId)
        }
    }
}
