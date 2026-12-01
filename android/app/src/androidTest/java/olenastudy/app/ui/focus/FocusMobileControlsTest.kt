package olenastudy.app.ui.focus

import androidx.activity.compose.setContent
import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.concurrent.atomic.AtomicInteger
import olenastudy.app.MainActivity
import olenastudy.app.R
import olenastudy.app.data.focus.FocusMode
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.domain.focus.FocusRecord
import olenastudy.app.domain.focus.Pomodoro
import olenastudy.app.domain.focus.PomodoroConfig
import olenastudy.app.domain.focus.StopwatchState
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.PageHeader
import olenastudy.app.ui.PaperNavigationBar
import olenastudy.app.ui.navigation.AppDestination
import olenastudy.app.ui.screens.FocusActions
import olenastudy.app.ui.screens.FocusContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Usa retratos e callbacks isolados. Nunca conclui uma sessão real nem grava na conta. */
@RunWith(AndroidJUnit4::class)
class FocusMobileControlsTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val now = 1_000_000L

    private fun check(width: Int, dark: Boolean, fontScale: Float = 1f) {
        val initial = FocusSnapshot(Pomodoro.initial(), PomodoroConfig(), FocusMode.Timer, StopwatchState(), emptyList())
        val cases = listOf(
            initial,
            initial.copy(stopwatch = StopwatchState(running = true, startedAtMs = now, accumulatedMs = 30_000)),
            initial.copy(stopwatch = StopwatchState(accumulatedMs = 30_000)),
            initial.copy(stopwatch = StopwatchState(accumulatedMs = 60_000), records = listOf(FocusRecord(now - 60_000, 45, "timer"))),
        )
        val current = mutableStateOf(initial)
        val finishes = AtomicInteger()
        var pixelDensity = 1f
        val config = Configuration(compose.activity.resources.configuration).apply { screenWidthDp = width }
        compose.activity.runOnUiThread {
        compose.activity.setContent {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                pixelDensity = constraints.maxWidth.toFloat() / width
                CompositionLocalProvider(
                    LocalConfiguration provides config,
                    LocalDensity provides Density(pixelDensity, fontScale),
                ) {
                    OlenaTheme(darkTheme = dark, reduceMotion = true) {
                        Column(Modifier.height(640.dp).background(OlenaTheme.colors.page)) {
                            PageHeader(Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                            Column(Modifier.weight(1f)) {
                                FocusContent(current.value, now, FocusActions(onStopwatchFinish = { finishes.incrementAndGet() }), animateEntrance = false)
                            }
                            PaperNavigationBar(current = AppDestination.Focus, onSelect = {})
                        }
                    }
                }
            }
        }
        }
        compose.waitForIdle()
        val context = compose.activity
        val finishText = context.getString(R.string.focus_finish_pomodoro)
        cases.forEach { snapshot ->
            compose.runOnIdle { current.value = snapshot }
            compose.waitForIdle()
            compose.onAllNodesWithText(finishText).assertCountEquals(1)
            val finish = compose.onNodeWithText(finishText).performScrollTo().assertIsDisplayed()
            val bounds = finish.fetchSemanticsNode().boundsInRoot
            assertEquals((width - 40) * pixelDensity, bounds.width, 2f)
            assertTrue("Alvo de conclusão mantém pelo menos 48dp", bounds.height >= 48 * pixelDensity - 1)
            val elapsed = snapshot.stopwatch.elapsedAt(now)
            val primary = context.getString(if (snapshot.stopwatch.running) R.string.focus_pause else if (elapsed > 0) R.string.focus_resume else R.string.focus_start)
            val primaryBounds = compose.onNodeWithText(primary).fetchSemanticsNode().boundsInRoot
            assertTrue("Conclusão tem linha própria abaixo do controle principal", bounds.top >= primaryBounds.bottom)
            if (elapsed == 0L) {
                finish.assertIsNotEnabled()
                assertEquals(0, finishes.get())
            } else {
                finish.assertIsEnabled()
                val before = finishes.get()
                finish.performClick()
                compose.runOnIdle { assertEquals(before + 1, finishes.get()) }
            }
        }
    }

    @Test fun stopwatch_360_light() = check(360, false)
    @Test fun stopwatch_360_dark() = check(360, true)
    @Test fun stopwatch_411_light() = check(411, false)
    @Test fun stopwatch_411_dark() = check(411, true)
    @Test fun stopwatch_360_large_font() = check(360, true, fontScale = 1.3f)
}
