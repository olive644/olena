package olenastudy.app.ui.focus

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import olenastudy.app.MainActivity
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.FocusRose
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Renderização real no aparelho; conteúdo isolado não grava preferências nem sessões da pessoa. */
@RunWith(AndroidJUnit4::class)
class FocusRoseMotionTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun frame(name: String): Bitmap {
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val dir = File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "focus-rose-review").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return bitmap
    }

    private fun motion(dark: Boolean, reduce: Boolean) {
        val progress = mutableStateOf(0.0)
        val wilted = mutableStateOf(false)
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                OlenaTheme(darkTheme = dark) {
                    CompositionLocalProvider(LocalReduceMotion provides reduce) {
                        Box(Modifier.fillMaxSize().background(OlenaTheme.colors.page), contentAlignment = Alignment.Center) {
                            FocusRose(progress.value, wilted.value, Modifier.width(220.dp))
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        val prefix = "dark${dark}_reduce$reduce"
        val before = frame("${prefix}_before")
        compose.runOnIdle { progress.value = 1.0; wilted.value = true }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        val first = frame("${prefix}_first")
        compose.mainClock.advanceTimeBy(350)
        val middle = frame("${prefix}_350ms")
        compose.mainClock.advanceTimeBy(450)
        val end = frame("${prefix}_800ms")
        assertFalse("A rosa deve mudar de estado", before.sameAs(end))
        if (reduce) {
            assertTrue("Movimento reduzido deve chegar ao estado final sem interpolar", first.sameAs(end))
            assertTrue(middle.sameAs(end))
        } else {
            assertFalse("Deve existir interpolação antes do meio", first.sameAs(middle))
            assertFalse("A transformação ainda avança após 350 ms", middle.sameAs(end))
        }
    }

    @Test fun light_transition() = motion(dark = false, reduce = false)
    @Test fun dark_transition() = motion(dark = true, reduce = false)
    @Test fun light_reduce_motion() = motion(dark = false, reduce = true)
    @Test fun dark_reduce_motion() = motion(dark = true, reduce = true)
}
