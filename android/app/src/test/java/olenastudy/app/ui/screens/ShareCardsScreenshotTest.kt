package olenastudy.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.data.achievements.AchievementTotals
import olenastudy.app.data.arcana.ArcanaCatalog
import olenastudy.app.domain.chess.Position
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.plan.DrawReason
import olenastudy.app.ui.plan.DrawReasonCard
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class ShareCardsScreenshotTest(private val dark: Boolean) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "dark={0}")
        fun cases(): List<Array<Any>> = listOf(arrayOf<Any>(false), arrayOf<Any>(true))
    }

    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)
    private val day = java.time.ZonedDateTime.of(2026, 12, 23, 12, 0, 0, 0, java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun achievements(vararg ids: String) = paparazzi.snapshot {
        val context = LocalContext.current
        val cards = remember {
            val all = requireNotNull(AchievementTotals.load(context)).achievements
            ids.map { id -> all.first { it.id == id }.let { ShareImages.achievement(context, it, loadAchievementArt(context, it, full = true), "Ana Beatriz", day).asImageBitmap() } }
        }
        Column { cards.chunked(2).forEach { pair -> Row { pair.forEach { Image(it, null, Modifier.width(196.dp)) } } } }
    }

    @Test fun conquistas() = achievements("general-streak-gold", "chess-mates-60", "general-notebooks-silver", "general-explorer")

    @Test fun cartas() = paparazzi.snapshot {
        val context = LocalContext.current
        val cards = remember { ArcanaCatalog.load(context).let { listOf(it[0], it[17], it[30], it[60]) }.map { ShareImages.arcana(context, it, loadArcanaArt(context, it, full = true), "Ana Beatriz", day).asImageBitmap() } }
        Column { cards.chunked(2).forEach { pair -> Row { pair.forEach { Image(it, null, Modifier.width(196.dp)) } } } }
    }

    @Test fun motivos_do_empate() = paparazzi.snapshot {
        OlenaTheme(darkTheme = dark) {
            Column(Modifier.fillMaxSize().background(OlenaTheme.colors.page).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DrawReasonCard(DrawReason.Stalemate, Position.fromFen("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1").board)
                DrawReasonCard(DrawReason.Insufficient, Position.fromFen("7k/8/5B2/8/3K4/8/8/8 b - - 0 1").board)
                DrawReasonCard(DrawReason.Repetition, Position.start().board)
            }
        }
    }
}
