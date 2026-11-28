package olenastudy.app.ui.screens

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.data.achievements.AchievementCollection
import olenastudy.app.data.arcana.ArcanaCollection
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test

/** Relógio virtual do renderer: efeitos ligados/reduzidos; não comprova áudio ou aparelho. */
class CollectionEffectsParityTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false))
    private fun arcana(reduce: Boolean) = paparazzi.gif(start = 0, end = 1_400, fps = 4) {
        OlenaTheme(darkTheme = false, reduceMotion = reduce) {
            ArcanaContent(onDismiss = {}, collection = ArcanaCollection(
                earned = mapOf("major-17" to 1_760_000_000_000L), storedFavorites = listOf("major-17"),
            ), initialSelected = "major-17", onFavoritesChange = {})
        }
    }
    private fun achievement(reduce: Boolean) = paparazzi.gif(start = 0, end = 1_400, fps = 4) {
        OlenaTheme(darkTheme = false, reduceMotion = reduce) {
            AchievementsContent(onDismiss = {}, collection = AchievementCollection(
                earned = mapOf("rounds-100" to 1_760_000_000_000L), storedFavorites = listOf("rounds-100"),
            ), initialSelected = "rounds-100", onFavoritesChange = {})
        }
    }
    @Test fun arcano_movimento_ligado() = arcana(false)
    @Test fun arcano_movimento_reduzido() = arcana(true)
    @Test fun conquista_movimento_ligado() = achievement(false)
    @Test fun conquista_movimento_reduzido() = achievement(true)
}
