package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.data.achievements.AchievementCollection
import olenastudy.app.data.arcana.ArcanaCollection
import olenastudy.app.domain.profile.ConnectionsState
import olenastudy.app.domain.profile.ProfileInfo
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.domain.profile.SocialPerson
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperDecoration
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Synthetic data matching the owner's web screenshots. No account, contact, network or writes.
 * Profile uses the real production wrappers and compact header, at the collapsed position.
 * Dialog uses the real production layout (including its search prefix) and scroll container.
 */
@RunWith(Parameterized::class)
class ProfileFriendsParityTest(private val width: Int, private val dark: Boolean, private val scale: Float) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "width={0}_dark={1}_font={2}")
        fun scenarios(): List<Array<Any>> = listOf(360, 411).flatMap { width ->
            listOf(false, true).flatMap { dark -> listOf(1f, 2f).map { arrayOf<Any>(width, dark, it) } }
        }
    }
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(
        screenWidth = width * 2, screenHeight = 1512,
        density = com.android.resources.Density.XHIGH, xdpi = 320, ydpi = 320, softButtons = false,
    ))

    private val cards = listOf("major-17", "major-19", "wands-03")
    private val earned = listOf("rounds-50", "general-agenda", "days-7")
    private val samplePeople = listOf(
        SocialPerson("ana.exemplo", "Ana Exemplo", "leo", followsYou = true),
        SocialPerson("beto.exemplo", "Beto Exemplo", "andreyna", followsYou = true),
    )

    private fun render(content: @androidx.compose.runtime.Composable () -> Unit) = paparazzi.snapshot {
        val density = LocalDensity.current.density
        CompositionLocalProvider(LocalDensity provides Density(density, scale)) {
            OlenaTheme(darkTheme = dark, reduceMotion = true, highlightSelections = true) { content() }
        }
    }

    @Test fun profile_three_favorites_collapsed() = render {
        Box(Modifier.fillMaxSize().background(OlenaTheme.colors.page)) {
          PaperDecoration()
          Box(Modifier.fillMaxSize().profilePageCanvas()) {
            // Normal font matches the owner's top view; enlarged font inspects the scroll end.
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState(if (scale > 1f) 100_000 else 0))) {
                Spacer(Modifier.height(compactProfileHeaderMinHeight(scale)))
                ProfileHighlights(
                    AchievementCollection(earned = earned.associateWith { 1_760_000_000_000L }, storedFavorites = earned),
                    ArcanaCollection(earned = cards.associateWith { 1_760_000_000_000L }, storedFavorites = cards),
                    187, 45, 78, 10, {}, {}, onOpenArcana = {}, onInspectArcana = {},
                )
            }
            CompactProfileHeader(ProfileInfo(name = "oliver", username = "oliver644"), ProfileLook(avatarId = "jairo"), {},
                labels = ProfileShareLabel.forAccountUsername("oliver644"))
          }
        }
    }

    private fun friends(bottom: Boolean) = render {
        Box(Modifier.fillMaxSize().background(Color(0xFF17151C))) {
            SocialDialogSurfaceScrolled("Encontre seus amigos", "Fechar", {}, Modifier.padding(horizontal = 19.dp, vertical = 40.dp),
                scroll = rememberScrollState(if (bottom) 100_000 else 0)) {
                ConnectionDirectoryLayout(directory = { FriendsContent("", {}, null, {}, {}, ownAvatarId = "jairo") }) {
                    ConnectionsContent(ConnectionKind.Followers, {}, {}, ConnectionsState.Loaded(samplePeople))
                }
            }
        }
    }
    @Test fun friends_top() = friends(false)
    @Test fun friends_bottom() = friends(true)

    @Test fun profile_sync_failure_is_visible() = render {
        Box(Modifier.fillMaxSize().background(OlenaTheme.colors.page)) {
            Column(Modifier.padding(top = compactProfileHeaderMinHeight(scale) + 12.dp).verticalScroll(rememberScrollState())) {
                ProfileSyncNotice("Sem conexão. Tente novamente quando estiver online.", "Tentar novamente", {})
            }
            CompactProfileHeader(ProfileInfo(name = "oliver", username = "oliver644"), ProfileLook(avatarId = "jairo"), {},
                labels = ProfileShareLabel.forAccountUsername("oliver644"))
        }
    }
}
