package olenastudy.app.ui.focus

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.View
import android.view.ViewGroup
import android.view.Window
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.rive.runtime.kotlin.RiveAnimationView
import java.io.File
import java.util.Collections
import olenastudy.app.MainActivity
import olenastudy.app.data.focus.FocusMode
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.domain.focus.Pomodoro
import olenastudy.app.domain.focus.PomodoroConfig
import olenastudy.app.domain.focus.StopwatchState
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.FocusActions
import olenastudy.app.ui.screens.FocusWithFloatingWindow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Duas projeções Rive reais, com relógio acelerado para observar as oito mordidas sem esperar 25 min.
 * Não grava sessão/preferência da pessoa, não mede áudio e não substitui o teste de recuperação. */
@RunWith(AndroidJUnit4::class)
class FocusFloatingRiveTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun riveViews(view: View): List<RiveAnimationView> =
        if (view is RiveAnimationView) listOf(view)
        else if (view is ViewGroup) (0 until view.childCount).flatMap { riveViews(view.getChildAt(it)) }
        else emptyList()

    @Test fun two_native_tomatoes_receive_the_same_eight_stages() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val output = File(instrumentation.targetContext.getExternalFilesDir(null), "focus-floating-rive").apply { mkdirs() }
        val start = 1_000_000L
        val now = mutableLongStateOf(start)
        val snapshot = FocusSnapshot(Pomodoro.start(Pomodoro.initial(), start), PomodoroConfig(), FocusMode.Pomodoro, StopwatchState(), emptyList())
        val durations = Collections.synchronizedList(mutableListOf<Long>())
        val listener = Window.OnFrameMetricsAvailableListener { _, frame, _ -> durations += frame.getMetric(FrameMetrics.TOTAL_DURATION) }
        instrumentation.runOnMainSync {
            compose.activity.window.addOnFrameMetricsAvailableListener(listener, Handler(Looper.getMainLooper()))
            compose.activity.setContent {
                OlenaTheme(darkTheme = false) {
                    Box(Modifier.fillMaxSize().background(OlenaTheme.colors.page)) {
                        FocusWithFloatingWindow(snapshot, now.longValue, FocusActions(), initiallyOpen = true)
                    }
                }
            }
        }
        try {
            compose.waitForIdle()
            val observed = StringBuilder("stage,view_count,tags\n")
            for (stage in 0..8) {
                compose.runOnIdle { now.longValue = start + stage * 187_500L }
                compose.waitUntil(timeoutMillis = 10_000) {
                    var tags = emptyList<Any?>()
                    instrumentation.runOnMainSync { tags = riveViews(compose.activity.window.decorView).map { it.tag } }
                    tags.size == 2 && tags.all { it == stage }
                }
                SystemClock.sleep(1_300)
                instrumentation.runOnMainSync {
                    val views = riveViews(compose.activity.window.decorView)
                    assertEquals(2, views.size)
                    assertEquals(listOf(stage, stage), views.map { it.tag })
                    observed.append("$stage,${views.size},${views.joinToString("|") { it.tag.toString() }}\n")
                }
                if (stage == 0 || stage == 4 || stage == 8) {
                    val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
                    File(output, "stage-$stage.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }
            }
            File(output, "stages.csv").writeText(observed.toString())
        } finally {
            instrumentation.runOnMainSync { compose.activity.window.removeOnFrameMetricsAvailableListener(listener) }
            val frames = synchronized(durations) { durations.toList() }
            File(output, "frame-durations-ns.csv").writeText("total_duration_ns\n" + frames.joinToString("\n"))
        }
    }
}
