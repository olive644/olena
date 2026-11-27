package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import olenastudy.app.data.achievements.AchievementCollection
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test

private fun achievementConfig(widthDp: Int, heightDp: Int) =
    DeviceConfig.PIXEL_5.copy(screenWidth = widthDp * 3, screenHeight = heightDp * 3, xdpi = 480, ydpi = 480, density = Density.XXHIGH, softButtons = false)

/**
 * Galeria e inspeção de Conquistas nas larguras de 360, 411 e 840 dp, nos dois temas. As conquistas "obtidas" abaixo
 * são DADOS DE TESTE só para ver o estado colorido, o contador e as favoritas; o app usa AchievementCollection.Empty.
 */
abstract class AchievementsParityBase(widthDp: Int, heightDp: Int) {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = achievementConfig(widthDp, heightDp))

    private val fixture = AchievementCollection(
        earned = mapOf("rounds-1" to 1_760_000_000_000L, "rounds-5" to null, "correct-1" to 1_750_000_000_000L, "general-streak-bronze" to 1_740_000_000_000L),
        progress = mapOf("rounds-10" to 7, "correct-10" to 4),
        storedFavorites = listOf("rounds-5", "general-streak-bronze"),
    )

    protected fun shot(dark: Boolean, collection: AchievementCollection = AchievementCollection.Empty, selected: String? = null) {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) {
                Box(Modifier.fillMaxSize().background(if (dark) Color(0xFF0E0C12) else Color(0xFFE9E2D2))) {
                    AchievementsContent(
                        onDismiss = {},
                        collection = collection,
                        onFavoritesChange = if (collection === AchievementCollection.Empty) null else ({ _ -> }),
                        initialSelected = selected,
                    )
                }
            }
        }
    }

    protected fun owned() = fixture
}

class AchievementsParity360Test : AchievementsParityBase(360, 780) {
    @Test fun galeria_bloqueada_claro() = shot(false)
    @Test fun galeria_bloqueada_escuro() = shot(true)
    @Test fun galeria_com_obtidas_claro() = shot(false, owned())
    @Test fun inspecao_bloqueada_com_progresso_claro() = shot(false, owned(), selected = "rounds-10")
    @Test fun inspecao_obtida_escuro() = shot(true, owned(), selected = "rounds-5")
    @Test fun inspecao_geral_obtida_claro() = shot(false, owned(), selected = "general-streak-bronze")
}

class AchievementsParity411Test : AchievementsParityBase(411, 890) {
    @Test fun galeria_bloqueada_claro() = shot(false)
    @Test fun galeria_com_obtidas_escuro() = shot(true, owned())
    @Test fun inspecao_obtida_claro() = shot(false, owned(), selected = "correct-1")
}

class AchievementsParityTabletTest : AchievementsParityBase(840, 1180) {
    @Test fun galeria_bloqueada_claro() = shot(false)
    @Test fun galeria_com_obtidas_escuro() = shot(true, owned())
    @Test fun inspecao_obtida_claro() = shot(false, owned(), selected = "rounds-5")
}
