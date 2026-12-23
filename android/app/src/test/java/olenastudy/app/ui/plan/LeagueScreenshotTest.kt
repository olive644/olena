package olenastudy.app.ui.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.data.account.LeagueEntry
import olenastudy.app.data.account.LeagueMove
import olenastudy.app.data.account.LeagueResult
import olenastudy.app.data.account.OlenaLeague
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.PaperNavigationBar
import olenastudy.app.ui.navigation.AppDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class LeagueScreenshotTest(private val dark: Boolean) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "dark={0}")
        fun cases(): List<Array<Any>> = listOf(arrayOf<Any>(false), arrayOf<Any>(true))
    }

    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false, screenHeight = 3400))

    private val names = listOf("Ana", "Bruno", "Caio", "Duda", "Eva", "Felipe", "Gabi", "Hugo", "Iara", "João")
    private fun league(count: Int, mine: Int, tier: Int = 2) = OlenaLeague(
        tier, 270_000_000L, 3, if (tier > 1) 8 else 0,
        names.take(count).mapIndexed { i, name -> LeagueEntry(i + 1, name.lowercase().replace("ã", "a"), name, (count - i) * 70L) }, mine, (count - mine + 1) * 70L, null,
    )

    private fun shot(height: Int, league: OlenaLeague, own: String) = paparazzi.snapshot {
        OlenaTheme(darkTheme = dark) {
            Column(Modifier.background(OlenaTheme.colors.page).size(393.dp, height.dp)) {
                Box(Modifier.weight(1f)) { LeagueContent(LeagueState.Ready(league), own, null, now = 0L) }
                PaperNavigationBar(current = AppDestination.Ranking, onSelect = {})
            }
        }
    }

    @Test fun salaCheia() = shot(1230, league(10, 5), "eva")
    @Test fun salaPequena() = shot(1130, league(2, 1, tier = 7), "ana")

    @Test fun desceu() = paparazzi.snapshot { OlenaTheme(darkTheme = dark) { Box(Modifier.background(OlenaTheme.colors.soft).size(340.dp, 420.dp)) { LeagueResultCard(LeagueResult(1, 3, 9, LeagueMove.Down)) {} } } }

    @Test fun textos() {
        assertEquals("Você está em 5º. Faltam 141 de XP para a zona de promoção.", standing(league(10, 5)))
        assertTrue(standing(league(10, 2)).endsWith("na zona de promoção."))
        assertTrue(standing(league(10, 9)).endsWith("na zona de rebaixamento."))
        assertEquals(listOf("3d 3h", "1h 0m", "1m", "0m"), listOf(270_000_000L, 3_600_000L, 5L, -5L).map(::leagueCountdown))
    }
}
