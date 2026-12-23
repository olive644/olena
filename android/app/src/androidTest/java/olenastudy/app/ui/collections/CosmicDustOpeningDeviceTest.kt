package olenastudy.app.ui.collections

import android.graphics.Bitmap
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import olenastudy.app.CollectionsTestActivity
import olenastudy.app.data.arcana.ArcanaCatalog
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.math.CosmicDustOpening
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Abertura da Poeira cósmica com toque real: quatro toques, virar por toque e por arraste, guardar. Dados só em memória. */
@RunWith(AndroidJUnit4::class)
class CosmicDustOpeningDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<CollectionsTestActivity>()
    private var revealed = 0
    private var closed = 0

    private fun open(ids: List<String>, dark: Boolean = false) {
        val catalog = ArcanaCatalog.load(compose.activity).associateBy { it.id }
        compose.activity.runOnUiThread {
            compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            compose.activity.setContent {
                OlenaTheme(darkTheme = dark, reduceMotion = true) {
                    CosmicDustOpening(ids.mapNotNull { catalog[it] }, stardust = 0, startIndex = 0, arcane = false, onReveal = { revealed++; true }, onClose = { closed++ })
                }
            }
        }
    }

    private fun shot(name: String) {
        compose.waitForIdle()
        val image = compose.onNodeWithTag("cosmic-dust-opening").captureToImage().asAndroidBitmap()
        val dir = File(compose.activity.getExternalFilesDir(null), "cosmic").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun four_taps_then_flip_by_tap_and_drag_then_store() {
        open(listOf("cups-03", "major-05"))
        compose.onNodeWithText("Toque para revelar a raridade").assertIsDisplayed()
        shot("1-dust")
        repeat(4) { i -> compose.onNodeWithContentDescription("Revelar raridade, toque ${i + 1} de 4").performClick() }
        compose.onNodeWithTag("cosmic-card-back").assertIsDisplayed()
        shot("2-back")
        compose.onNodeWithTag("cosmic-card-back").performClick()
        compose.onNodeWithTag("cosmic-card-front").assertIsDisplayed()
        compose.onNodeWithText("Comum · Lembrança descoberta").assertIsDisplayed()
        shot("3-front")
        compose.onNodeWithText("Próxima carta").performClick()
        compose.onNodeWithTag("cosmic-card-back").performTouchInput { swipeLeft() }
        compose.onNodeWithText("Épica · Lembrança descoberta").assertIsDisplayed()
        shot("4-epic")
        compose.onNodeWithText("Guardar cartas").performClick()
        compose.waitForIdle()
        assertEquals(2, revealed)
        assertEquals(1, closed)
    }

    @Test fun close_x_closes_and_dark_theme_keeps_the_scene() {
        open(listOf("major-17"), dark = true)
        shot("5-dark")
        compose.onNodeWithContentDescription("Fechar cartas").performClick()
        compose.waitForIdle()
        assertEquals(1, closed)
        assertEquals(0, revealed)
    }
}
