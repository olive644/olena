package olenastudy.app.ui.focus

import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import olenastudy.app.MainActivity
import olenastudy.app.domain.profile.ProfileStreak
import olenastudy.app.domain.profile.StreakKind
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.ProfileStreakBadges
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProfileStreakDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Test fun single_group_expansion_and_expiration() {
        val streaks = mutableStateOf(listOf(ProfileStreak(StreakKind.Timer, 1)))
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                OlenaTheme(darkTheme = false, reduceMotion = true) { ProfileStreakBadges(streaks.value) }
            }
        }
        compose.onNodeWithContentDescription("Cronômetro: 1 dia").performClick()
        compose.onNodeWithText("Cronômetro: 1 dia").assertIsDisplayed()
        compose.runOnIdle { streaks.value = listOf(ProfileStreak(StreakKind.Timer, 2), ProfileStreak(StreakKind.Pomodoro, 5)) }
        compose.onNodeWithText("Pomodoro: 5 dias").assertDoesNotExist()
        compose.onNodeWithContentDescription("Sequências ativas: 2").performClick()
        compose.onNodeWithText("Cronômetro: 2 dias").assertIsDisplayed()
        compose.onNodeWithText("Pomodoro: 5 dias").assertIsDisplayed()
        compose.onNodeWithContentDescription("Sequências ativas: 2").performClick()
        compose.onNodeWithText("Pomodoro: 5 dias").assertDoesNotExist()
        compose.runOnIdle { streaks.value = emptyList() }
        compose.onNodeWithContentDescription("Sequências ativas: 2").assertDoesNotExist()
        compose.onNodeWithContentDescription("Cronômetro: 1 dia").assertDoesNotExist()
    }
}
