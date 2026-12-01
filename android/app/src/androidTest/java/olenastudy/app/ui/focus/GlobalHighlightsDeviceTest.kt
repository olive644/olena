package olenastudy.app.ui.focus

import android.graphics.Bitmap
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import olenastudy.app.MainActivity
import olenastudy.app.R
import olenastudy.app.data.focus.FocusMode
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.domain.focus.Pomodoro
import olenastudy.app.domain.focus.PomodoroConfig
import olenastudy.app.domain.focus.StopwatchState
import olenastudy.app.domain.focus.FocusRecord
import java.time.LocalDate
import java.time.ZoneId
import olenastudy.app.focus.timerNotificationArt
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.screens.FocusActions
import olenastudy.app.ui.screens.FocusContent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Preferência só na composição de teste; não muda a configuração salva nem a sessão do usuário. */
@RunWith(AndroidJUnit4::class)
class GlobalHighlightsDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun highlights_are_opt_in_light() = check(dark = false)
    @Test fun highlights_are_opt_in_dark() = check(dark = true)

    @Test fun zero_today_is_wilted_even_with_a_session_just_before_local_midnight() {
        val midnight = LocalDate.of(2026, 11, 27).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val snapshot = FocusSnapshot(Pomodoro.initial(), PomodoroConfig(), FocusMode.Timer, StopwatchState(), listOf(FocusRecord(midnight - 60_000, 15)))
        compose.activity.runOnUiThread {
            compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            compose.activity.setContent {
                OlenaTheme(darkTheme = false, reduceMotion = true) {
                    FocusContent(snapshot, midnight + 60_000, FocusActions(), animateEntrance = false)
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.focus_rose_wilted)).assertIsDisplayed()
        compose.onNodeWithText("0/60", substring = true).assertIsDisplayed()
    }

    private fun check(dark: Boolean) {
        val highlight = mutableStateOf(false)
        val requester = FocusRequester()
        val paperSource = MutableInteractionSource()
        lateinit var inputMode: InputModeManager
        var yellow = 0
        val snapshot = FocusSnapshot(Pomodoro.initial(), PomodoroConfig(), FocusMode.Pomodoro, StopwatchState(), emptyList())
        compose.activity.runOnUiThread {
            compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            compose.activity.setContent {
                OlenaTheme(darkTheme = dark, reduceMotion = true, highlightSelections = highlight.value) {
                    inputMode = LocalInputModeManager.current
                    yellow = OlenaTheme.colors.yellow.toArgb()
                    Column(Modifier.fillMaxSize().background(OlenaTheme.colors.page)) {
                        Box(Modifier.size(64.dp).testTag("foundation").clickable {}) {
                            Image(painterResource(R.drawable.art_arrow_next), null, Modifier.size(44.dp, 52.dp))
                        }
                        IconButton(onClick = {}, modifier = Modifier.size(64.dp).testTag("material")) {
                            Image(painterResource(R.drawable.art_arrow_next), null, Modifier.size(44.dp, 52.dp))
                        }
                        PaperButton("Controle", {}, Modifier.testTag("paper").focusRequester(requester), interactionSource = paperSource, pressFeedback = false)
                        Box(Modifier.height(460.dp)) { FocusContent(snapshot, 1_000_000, FocusActions(), animateEntrance = false) }
                    }
                }
            }
        }
        compose.waitForIdle()
        fun image(node: SemanticsNodeInteraction) = node.captureToImage().asAndroidBitmap()
        val controls = listOf(
            "foundation" to compose.onNodeWithTag("foundation"),
            "material" to compose.onNodeWithTag("material"),
            "mode-arrow" to compose.onNodeWithContentDescription(compose.activity.getString(R.string.focus_mode_next)),
        )
        for ((name, node) in controls) {
            val baseline = image(node)
            node.performTouchInput { down(center) }
            compose.mainClock.advanceTimeBy(200)
            SystemClock.sleep(180)
            assertTrue("Desligado: pressionar não pode pintar nenhum quadro", baseline.sameAs(image(node)))
            node.performTouchInput { up() }
            compose.runOnIdle { highlight.value = true }
            node.performTouchInput { down(center) }
            // O carrossel está em uma área rolável: aguarda também o atraso de indicação de toque.
            compose.mainClock.advanceTimeBy(200)
            SystemClock.sleep(220)
            assertFalse("Realce só aparece após ativação explícita: $name", baseline.sameAs(image(node)))
            compose.runOnIdle { highlight.value = false }
            assertTrue("Desligar remove até um realce que já estava pressionado", baseline.sameAs(image(node)))
            node.performTouchInput { up() }
        }
        compose.runOnIdle { inputMode.requestInputMode(InputMode.Keyboard) }
        compose.waitForIdle()
        compose.runOnIdle { requester.requestFocus() }
        val paper = compose.onNodeWithTag("paper").assertIsFocused()
        fun yellowPixels(bitmap: Bitmap): Int {
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            return pixels.count { it == yellow }
        }
        assertTrue("Sem sublinhado colorido quando desligado", yellowPixels(image(paper)) == 0)
        compose.runOnIdle { highlight.value = true }
        assertTrue("Sublinhado de papel só com opção ligada", yellowPixels(image(paper)) > 20)
        compose.runOnIdle { highlight.value = false }
        assertTrue(yellowPixels(image(paper)) == 0)
        compose.runOnIdle { inputMode.requestInputMode(InputMode.Touch) }
        val context = compose.activity
        assertFalse("Notificação também distingue rosa viva e murcha", timerNotificationArt(context, false).sameAs(timerNotificationArt(context, true)))
    }
}
