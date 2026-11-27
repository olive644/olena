package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.domain.profile.ProfileStreak
import olenastudy.app.domain.profile.StreakKind
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test

class ProfileStreakScreenshotTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false, screenHeight = 700))
    @Test fun light() = render(false)
    @Test fun dark() = render(true)
    private fun render(dark: Boolean) = paparazzi.snapshot {
        OlenaTheme(darkTheme = dark) {
            Column(Modifier.fillMaxSize().background(OlenaTheme.colors.surface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                ProfileStreakBadges(emptyList())
                ProfileStreakBadges(listOf(ProfileStreak(StreakKind.Timer, 12)))
                ProfileStreakBadges(listOf(ProfileStreak(StreakKind.Pomodoro, 3)))
                ProfileStreakBadges(listOf(ProfileStreak(StreakKind.Timer, 2), ProfileStreak(StreakKind.Pomodoro, 3)))
                // Fixture futura, sem criar atividade ou desbloqueio no app.
                ProfileStreakBadges(StreakKind.entries.map { ProfileStreak(it, 5) })
            }
        }
    }
}
