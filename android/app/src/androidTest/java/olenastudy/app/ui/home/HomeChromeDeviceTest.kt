package olenastudy.app.ui.home

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.core.view.WindowCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import olenastudy.app.CollectionsTestActivity
import olenastudy.app.data.settings.ThemeMode
import olenastudy.app.domain.profile.ProfileInfo
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.onboarding.PaperSystemBars
import olenastudy.app.ui.screens.HomeDiscoveryInvitation
import olenastudy.app.ui.screens.ProfileScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs

/** Fixtures na Activity de teste existente, sem iniciar conta ou gravar preferências da pessoa. */
@RunWith(AndroidJUnit4::class)
class HomeChromeDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<CollectionsTestActivity>()

    private fun save(name: String, bitmap: Bitmap) {
        val dir = File(compose.activity.getExternalFilesDir(null), "home-chrome-review").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun trail(name: String): Int {
        val bitmap = compose.onNodeWithTag("discovery-trail").captureToImage().asAndroidBitmap()
        save(name, bitmap)
        var darkPixels = 0
        // A Olena fica a uma distância fixa do fim da trilha, qualquer que seja a altura dela.
        for (y in (bitmap.height - bitmap.width * 181 / 310) until (bitmap.height - bitmap.width * 76 / 310)) {
            for (x in (bitmap.width * 166 / 310) until (bitmap.width * 271 / 310)) {
                val pixel = bitmap.getPixel(x, y)
                if (android.graphics.Color.red(pixel) < 95 && android.graphics.Color.green(pixel) < 95 && android.graphics.Color.blue(pixel) < 95) darkPixels++
            }
        }
        return darkPixels
    }

    @Test fun entrada_revela_olena_e_reinicia_ao_voltar() {
        compose.mainClock.autoAdvance = false
        val replay = mutableIntStateOf(0)
        compose.setContent {
            OlenaTheme(darkTheme = false, reduceMotion = false) {
                Box(Modifier.fillMaxSize().background(OlenaTheme.colors.page)) {
                    HomeDiscoveryInvitation(null, Modifier.fillMaxSize(), entranceKey = replay.intValue)
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
        val before = trail("motion-00")
        compose.mainClock.advanceTimeBy(350)
        trail("motion-350")
        compose.mainClock.advanceTimeBy(400)
        trail("motion-750")
        compose.mainClock.advanceTimeBy(450)
        trail("motion-1200")
        compose.mainClock.advanceTimeBy(1200)
        val after = trail("motion-final")
        assertTrue("A personagem precisa aparecer depois da trilha e dos discos", after > before + 50)
        compose.runOnIdle { replay.intValue++ }
        compose.mainClock.advanceTimeByFrame()
        val restarting = trail("motion-reentry")
        assertTrue("Voltar ao Espaço deve reiniciar a entrada", restarting < after / 2)
        compose.mainClock.advanceTimeBy(2400)
        assertTrue(trail("motion-reentry-final") > restarting + 50)
    }

    @Test fun reduzir_movimento_mostra_tudo_imediatamente() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            OlenaTheme(darkTheme = false, reduceMotion = true) {
                Box(Modifier.fillMaxSize().background(OlenaTheme.colors.page)) {
                    HomeDiscoveryInvitation(null, Modifier.fillMaxSize())
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
        val initial = trail("reduced-initial")
        assertTrue("Reduzir movimento nunca pode esconder a personagem", initial > 50)
        compose.mainClock.advanceTimeBy(2400)
        assertEquals(initial, trail("reduced-final"))
    }

    @Test @Suppress("DEPRECATION") fun perfil_cobre_status_bar_e_mantem_icones_legiveis() {
        data class Fixture(val cover: String, val dark: Boolean, val scrolled: Boolean, val lightIcons: Boolean)
        val fixture = mutableStateOf(Fixture("helena", false, false, false))
        compose.runOnUiThread { compose.activity.enableEdgeToEdge() }
        compose.setContent {
            val item = fixture.value
            OlenaTheme(darkTheme = item.dark, reduceMotion = true) {
                PaperSystemBars(item.dark)
                key(item) {
                    ProfileScreen(ThemeMode.System, look = ProfileLook(coverId = item.cover),
                        info = ProfileInfo(name = "Perfil de teste", username = "exemplo"),
                        scrollState = rememberScrollState(if (item.scrolled) 100000 else 0))
                }
            }
        }
        val cases = listOf(
            Fixture("helena", false, false, false), Fixture("trans", false, false, true),
            Fixture("helena", false, true, true), Fixture("helena", true, true, false),
        )
        cases.forEachIndexed { index, item ->
            compose.runOnIdle { fixture.value = item }
            compose.waitUntil(6000) {
                WindowCompat.getInsetsController(compose.activity.window, compose.activity.window.decorView).isAppearanceLightStatusBars == item.lightIcons
            }
            compose.waitForIdle()
            compose.runOnIdle {
                assertEquals(android.graphics.Color.TRANSPARENT, compose.activity.window.statusBarColor)
                assertFalse(compose.activity.window.isStatusBarContrastEnforced)
            }
            if (!item.scrolled) {
                val cover = compose.onNodeWithTag("profile-cover").fetchSemanticsNode().boundsInWindow
                val name = compose.onNodeWithTag("profile-name").fetchSemanticsNode().boundsInWindow
                val inset = ViewCompat.getRootWindowInsets(compose.activity.window.decorView)?.getInsets(WindowInsetsCompat.Type.statusBars())?.top ?: 0
                assertTrue("A capa deve continuar atrás da barra do Android", cover.top <= 1f)
                assertTrue("Nome precisa ficar abaixo da área do relógio", name.top >= inset)
                val settings = compose.onNodeWithContentDescription(compose.activity.getString(olenastudy.app.R.string.profile_settings))
                    .fetchSemanticsNode().boundsInWindow
                assertTrue("O nome não pode ficar embaixo das configurações", name.right <= settings.left)
            }
            val screenshot = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            // O SystemUI compõe os ícones fora do relógio do Compose e pode terminar um quadro depois.
            screenshot.recycle()
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            SystemClock.sleep(350)
            val settled = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            val pixels = settled.copy(Bitmap.Config.ARGB_8888, false)
            val top = ViewCompat.getRootWindowInsets(compose.activity.window.decorView)?.getInsets(WindowInsetsCompat.Type.statusBars())?.top ?: 1
            var readablePixels = 0
            for (py in 0 until top.coerceAtMost(pixels.height)) for (px in 12 until (pixels.width / 4)) {
                val color = pixels.getPixel(px, py)
                val r = android.graphics.Color.red(color)
                val g = android.graphics.Color.green(color)
                val b = android.graphics.Color.blue(color)
                if (if (item.lightIcons) r < 100 && g < 100 && b < 100 else r > 180 && g > 180 && b > 180) readablePixels++
            }
            assertTrue("Os pixels do relógio devem acompanhar a aparência configurada da barra", readablePixels > 50)
            if (item.scrolled) {
                val backdrop = pixels.getPixel((pixels.width * .42f).toInt(), (top * .6f).toInt())
                val expected = if (item.dark) android.graphics.Color.rgb(32, 29, 38) else android.graphics.Color.WHITE
                assertTrue("Depois da rolagem, a barra deve continuar o fundo da toolbar",
                    abs(android.graphics.Color.red(backdrop) - android.graphics.Color.red(expected)) < 8 &&
                        abs(android.graphics.Color.green(backdrop) - android.graphics.Color.green(expected)) < 8 &&
                        abs(android.graphics.Color.blue(backdrop) - android.graphics.Color.blue(expected)) < 8)
            }
            save("profile-$index-${item.cover}-${item.dark}-${item.scrolled}", settled)
            pixels.recycle()
            settled.recycle()
        }
    }
}
