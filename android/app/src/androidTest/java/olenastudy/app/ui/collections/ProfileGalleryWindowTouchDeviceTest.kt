package olenastudy.app.ui.collections

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import olenastudy.app.CollectionsTestActivity
import olenastudy.app.data.arcana.ArcanaCollection
import olenastudy.app.data.achievements.AchievementCollection
import olenastudy.app.data.settings.ThemeMode
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.LocalAccountRuntime
import olenastudy.app.ui.screens.ProfileScreen
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Composicao de producao do Perfil, sem MainActivity, sessao ou gravacao na conta.
 * Abre pela vitrine, fecha pelo centro em tela e repete com toque Compose.
 * Isso cobre o caminho ausente na antiga fixture isolada, mas nao a conta real.
 */
@RunWith(AndroidJUnit4::class)
class ProfileGalleryWindowTouchDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<CollectionsTestActivity>()
    private val automation get() = InstrumentationRegistry.getInstrumentation().uiAutomation

    private fun findClose(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.contentDescription?.toString()?.startsWith("Fechar") == true) return node
        for (i in 0 until node.childCount) findClose(node.getChild(i))?.let { return it }
        return null
    }

    private fun check(title: String, dark: Boolean, fontScale: Float) {
        val closeLabel = if (title == "Arcano") "Fechar" else "Fechar conquista"
        compose.activity.runOnUiThread {
            compose.activity.enableEdgeToEdge()
            compose.activity.setContent {
                val density = LocalDensity.current.density
                CompositionLocalProvider(
                    LocalAccountRuntime provides null,
                    LocalDensity provides Density(density, fontScale),
                ) {
                    OlenaTheme(darkTheme = dark, reduceMotion = true) {
                        val cards = listOf("major-17", "major-19", "wands-03")
                        val badges = listOf("rounds-50", "general-agenda", "days-7")
                        ProfileScreen(
                            themeMode = if (dark) ThemeMode.Dark else ThemeMode.Light,
                            arcanaCollection = ArcanaCollection(cards.associateWith { 1_760_000_000_000L }, cards),
                            achievementCollection = AchievementCollection(
                                earned = badges.associateWith { 1_760_000_000_000L }, storedFavorites = badges,
                            ),
                            onArcanaFavoritesChange = { error("Este teste so pode abrir e fechar") },
                            onAchievementFavoritesChange = { error("Este teste so pode abrir e fechar") },
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
        repeat(2) { route ->
            compose.onNode(hasText(title) and hasClickAction()).performScrollTo()
                .performTouchInput { click() }
            compose.onNodeWithContentDescription(closeLabel).assertIsDisplayed()
            if (title == "Arcano") {
                for (name in listOf("A Estrela", "O Sol", "Três de Paus")) {
                    val layouts = mutableListOf<TextLayoutResult>()
                    compose.onNodeWithText(name, useUnmergedTree = true)
                        .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                    assertFalse("Nome cortado: $name", layouts.single().hasVisualOverflow)
                }
            }
            if (route == 0) {
                automation.waitForIdle(100, 3000)
                val node = findClose(automation.rootInActiveWindow)
                assertNotNull("Fechar ausente na janela ativa", node)
                val bounds = Rect().also { node!!.getBoundsInScreen(it) }
                assertFalse("Fechar com bounds vazios", bounds.isEmpty)
                println("PROFILE_GALLERY_TAP title=$title dark=$dark font=$fontScale bounds=$bounds point=${bounds.centerX()},${bounds.centerY()}")
                automation.executeShellCommand("input tap ${bounds.centerX()} ${bounds.centerY()}").use {
                    java.io.FileInputStream(it.fileDescriptor).bufferedReader().readText()
                }
            } else {
                compose.onNodeWithContentDescription(closeLabel).performTouchInput { click() }
            }
            compose.waitUntil(3000) {
                compose.onAllNodesWithContentDescription(closeLabel).fetchSemanticsNodes().isEmpty()
            }
            compose.onNode(hasText(title) and hasClickAction()).assertIsDisplayed()
        }
    }

    @Test fun arcana_light_100() = check("Arcano", false, 1f)
    @Test fun arcana_dark_100() = check("Arcano", true, 1f)
    @Test fun arcana_light_200() = check("Arcano", false, 2f)
    @Test fun arcana_dark_200() = check("Arcano", true, 2f)
    @Test fun achievements_light_100() = check("Conquistas", false, 1f)
    @Test fun achievements_dark_100() = check("Conquistas", true, 1f)
    @Test fun achievements_light_200() = check("Conquistas", false, 2f)
    @Test fun achievements_dark_200() = check("Conquistas", true, 2f)
}
