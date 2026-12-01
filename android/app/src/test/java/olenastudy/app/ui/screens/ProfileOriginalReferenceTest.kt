package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.data.achievements.AchievementCollection
import olenastudy.app.data.achievements.AchievementTotals
import olenastudy.app.domain.profile.ProfileInfo
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Synthetic fixture. Uses production components and catalog, without AccountRuntime or network.
 * Two earned entries yield the counter; the badge digits come from their original catalog artwork.
 */
@RunWith(Parameterized::class)
class ProfileOriginalReferenceTest(private val dark: Boolean, private val scale: Float) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "dark={0}_font={1}")
        fun scenarios() = listOf(false, true).flatMap { dark -> listOf(1f, 2f).map { arrayOf<Any>(dark, it) } }
    }
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(
        screenWidth = 720, screenHeight = 1600, density = com.android.resources.Density.XHIGH,
        xdpi = 320, ydpi = 320, softButtons = false,
    ))
    private fun render(collapsed: Boolean) {
        paparazzi.snapshot {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
                OlenaTheme(darkTheme = dark, reduceMotion = true, highlightSelections = false) {
                    val info = ProfileInfo(name = "oliver", username = "oliver644")
                    val look = ProfileLook(avatarId = "jairo", frameId = "nonbinary", coverId = "mathematics", backgroundId = "geometry")
                    val labels = ProfileShareLabel.forAccountUsername(info.username)
                    // Values are fixture inputs only. Production defaults still read the account.
                    val xp = XpDisplay(6, "Nível 6", "132 / 350 XP", 132f / 350f, "Nível 6, 132 / 350 XP")
                    val ids = listOf("general-agenda", "days-7")
                    val collection = AchievementCollection(earned = ids.associateWith { 1760000000000L }, storedFavorites = ids)
                    Box(Modifier.fillMaxSize().background(OlenaTheme.colors.page)) {
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState(if (collapsed) 480 else 0))) {
                            CoverCard(look, info, emptyList(), {}, {}, {}, {}, {}, {}, xp = xp, labels = labels)
                            Spacer(Modifier.height(44.dp))
                            SectionHeader("Conquistas", 30.dp, 6.dp, total = AchievementTotals.total(LocalContext.current), owned = collection.earnedIds.size)
                            Spacer(Modifier.height(20.dp))
                            AchievementHighlightsRow(collection, onInspect = {})
                            Spacer(Modifier.height(300.dp))
                        }
                        CompactProfileHeader(info, look, {}, progress = if (collapsed) 1f else 0f, opaque = collapsed, labels = labels)
                    }
                }
            }
        }
    }
    @Test fun expanded_originals() = render(false)
    @Test fun compact_originals() = render(true)

    @Test fun settings_callback_is_bound_to_the_visible_control() {
        var calls = 0
        var invoked = false
        var accepted = false
        paparazzi.snapshot {
            val view = LocalView.current
            OlenaTheme(darkTheme = dark, reduceMotion = true) {
                Box(Modifier.onGloballyPositioned {
                    if (!invoked) {
                        val button = (view as RootForTest).semanticsOwner
                            .getAllSemanticsNodes(mergingEnabled = true).single {
                                it.config.getOrNull(SemanticsProperties.ContentDescription)?.contains("Configurações") == true
                            }
                        invoked = true
                        accepted = button.config.getOrNull(SemanticsActions.OnClick)?.action?.invoke() == true
                    }
                }) { ProfileSettingsButton({ calls++ }) }
            }
        }
        assertTrue("Visible settings node accepts the semantic action", accepted)
        assertEquals("Settings action reaches its caller once", 1, calls)
    }
}
