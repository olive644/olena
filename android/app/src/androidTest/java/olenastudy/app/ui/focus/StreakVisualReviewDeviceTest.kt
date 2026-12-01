package olenastudy.app.ui.focus

import android.graphics.Rect
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import olenastudy.app.CollectionsTestActivity
import olenastudy.app.domain.profile.ProfileStreak
import olenastudy.app.domain.profile.StreakKind
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.ProfileStreakBadges
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StreakVisualReviewDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<CollectionsTestActivity>()
    private val values = mutableStateOf(StreakKind.entries.map { ProfileStreak(it, 60) })

    private fun bottomGroup(dark: Boolean) {
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                val density = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(density, 2f)) {
                    OlenaTheme(darkTheme = dark, reduceMotion = true, highlightSelections = false) {
                        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.BottomEnd) {
                            ProfileStreakBadges(values.value)
                        }
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("Sequências ativas: 4").performClick()
        val detail = compose.onNodeWithTag("profile-streak-detail").assertIsDisplayed().fetchSemanticsNode()
        val screenPosition = detail.positionOnScreen
        val size = detail.boundsInRoot.size
        val visible = Rect()
        compose.runOnIdle { compose.activity.window.decorView.getWindowVisibleDisplayFrame(visible) }
        assertTrue(screenPosition.x >= visible.left - 1)
        assertTrue(screenPosition.y >= visible.top - 1)
        assertTrue(screenPosition.x + size.width <= visible.right + 1)
        assertTrue(screenPosition.y + size.height <= visible.bottom + 1)
        compose.onNodeWithText("Inglês: 60 dias").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Pomodoro: 60 dias").performScrollTo().assertIsDisplayed()
        // Dados expirados removem também a janela de detalhe, sem manter estado antigo.
        compose.runOnIdle { values.value = listOf(ProfileStreak(StreakKind.Timer, 0)) }
        compose.onNodeWithTag("profile-streak-detail").assertDoesNotExist()
        compose.onNodeWithTag("profile-streak-trigger").assertDoesNotExist()
    }

    @Test fun last_line_large_font_light() = bottomGroup(false)
    @Test fun last_line_large_font_dark() = bottomGroup(true)
}
