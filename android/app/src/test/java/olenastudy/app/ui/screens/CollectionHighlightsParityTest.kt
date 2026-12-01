package olenastudy.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.data.achievements.AchievementCollection
import olenastudy.app.data.arcana.ArcanaCollection
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test

/** Dados sintéticos em memória: nenhum desbloqueio, conta ou gravação real. */
class CollectionHighlightsParityTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false))
    private fun shot(dark: Boolean, earned: Boolean) = paparazzi.snapshot {
        OlenaTheme(darkTheme = dark, reduceMotion = true) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                ArcanaHighlightsRow(
                    collection = if (earned) ArcanaCollection(
                        earned = mapOf("major-17" to 1_760_000_000_000L), storedFavorites = listOf("major-17"),
                    ) else ArcanaCollection.Empty,
                    onInspect = {}, onChooseEmpty = {},
                )
                AchievementHighlightsRow(
                    collection = if (earned) AchievementCollection(
                        earned = mapOf("general-streak-bronze" to 1_760_000_000_000L),
                        storedFavorites = listOf("general-streak-bronze"),
                    ) else AchievementCollection.Empty,
                    onInspect = {}, onChooseEmpty = {},
                )
            }
        }
    }
    @Test fun destaques_obtidos_claro() = shot(false, true)
    @Test fun destaques_obtidos_escuro() = shot(true, true)
    @Test fun destaques_vazios_claro() = shot(false, false)
    @Test fun destaques_vazios_escuro() = shot(true, false)
}
