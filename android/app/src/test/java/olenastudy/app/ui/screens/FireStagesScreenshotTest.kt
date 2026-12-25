package olenastudy.app.ui.screens

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import com.android.resources.Density
import java.time.LocalDate
import olenastudy.app.domain.profile.DailyStreak
import olenastudy.app.ui.OlenaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class FireStagesScreenshotTest(private val dark: Boolean) {
    companion object { @JvmStatic @Parameterized.Parameters(name = "dark={0}") fun cases() = listOf(false, true) }
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 822, screenHeight = 1700, density = Density.XHIGH, softButtons = false))
    private val today = LocalDate.of(2026, 12, 23)
    private fun run(days: Int, skip: Set<Int> = emptySet()) = DailyStreak((0 until days + skip.size).filter { it !in skip }.map { today.minusDays(it.toLong()) }.toSet())

    @Test fun todosOsFogosEmTresMomentos() = paparazzi.snapshot {
        OlenaTheme(darkTheme = dark, reduceMotion = true) {
            Column(Modifier.fillMaxSize().background(OlenaTheme.colors.page).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FireStages.all.chunked(3).forEach { line ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        line.forEach { stage ->
                            Row { listOf(.02f, .36f, .7f).forEach { phase ->
                                Canvas(Modifier.size(42.dp, 60.dp)) {
                                    val unit = size.width / 54f
                                    translate(3f * unit, size.height - 58f * unit) { fire(stage, unit, phase) }
                                }
                            } }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 6, 30, 100, 200, 500).forEach { PaperFlame(Modifier.size(22.dp, 28.dp), days = it) }
                }
            }
        }
    }

    @Test fun estanteDosFogos() = paparazzi.snapshot {
        OlenaTheme(darkTheme = dark, reduceMotion = true) {
            Column(Modifier.fillMaxSize().background(OlenaTheme.colors.page).padding(16.dp)) { FireShelf(31, run(31)) }
        }
    }

    @Test fun telaComDescongelar() = paparazzi.snapshot {
        OlenaTheme(darkTheme = dark, reduceMotion = true) {
            Column(Modifier.fillMaxSize().background(OlenaTheme.colors.page)) { PersonalStreak(0, run(12, setOf(0, 1)), today) }
        }
    }

    @Test fun descongelarPassoAPasso() = paparazzi.snapshot {
        val stage = FireStages.of(12)
        fun scene(crack: Float = 3f, burst: Float = 1f, glow: Float = 0f, ember: Float = 1f, climb: Float = 1f, flare: Float = .4f, sparks: Float = 1f) =
            ThawScene(.3f, .3f, crack, 0f, burst, glow, ember, climb, flare, sparks, stage)
        val steps = listOf(
            scene(0f, 0f, 0f, 0f, 0f, 0f, 0f), scene(1f, 0f, .33f, 0f, 0f, 0f, 0f), scene(2f, 0f, .66f, 0f, 0f, 0f, 0f),
            scene(3f, .15f, 1f, 0f, 0f, 0f, 0f), scene(3f, .5f, .5f, 0f, 0f, 0f, 0f), scene(ember = .55f, climb = 0f, flare = 0f, sparks = 0f),
            scene(climb = .12f, flare = 0f, sparks = 0f), scene(climb = .55f, flare = 0f, sparks = 0f), scene(flare = .8f, sparks = .4f), scene(),
        )
        OlenaTheme(darkTheme = dark, reduceMotion = true) {
            Column(Modifier.fillMaxSize().background(OlenaTheme.colors.surface).padding(8.dp)) {
                steps.chunked(2).forEach { line -> Row(Modifier.fillMaxWidth()) { line.forEach { step -> Canvas(Modifier.size(190.dp, 160.dp)) { thawScene(step) } } } }
            }
        }
    }

    @Test fun cartaoCongeladoEAceso() = paparazzi.snapshot {
        OlenaTheme(darkTheme = dark, reduceMotion = true) {
            Column(Modifier.fillMaxSize().background(OlenaTheme.colors.page).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val record = run(12, setOf(1))
                StreakFireSheet(FireScene(record.thaw(today), today, record.rescue(today)), {}, {})
            }
        }
    }

    @Test fun cartaoNovoFogo() = paparazzi.snapshot {
        OlenaTheme(darkTheme = dark, reduceMotion = true) {
            Column(Modifier.fillMaxSize().background(OlenaTheme.colors.page).padding(16.dp)) {
                StreakFireSheet(FireScene(run(30), today, emptySet()), {}, {}, startDone = true)
            }
        }
    }

    @Test fun balaoAlterna() = paparazzi.snapshot {
        OlenaTheme(darkTheme = dark, reduceMotion = true) {
            Column(Modifier.fillMaxSize().background(OlenaTheme.colors.page).padding(30.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                (0..2).forEach { ProfileBubble(BubbleInfo(30, true, 1240, 12_000), first = it) }
                ProfileBubble(BubbleInfo(4, false, 0, 0))
            }
        }
    }

    @Test fun cadaMarcaTemOSeuFogo() {
        assertEquals("Chama", FireStages.of(2).name)
        assertEquals("Faísca", FireStages.of(3).name)
        assertEquals("Faísca", FireStages.of(5).name)
        assertEquals("Fogueira", FireStages.of(6).name)
        assertEquals("Olena eterna", FireStages.of(9_999).name)
        assertEquals(500, FireStages.all.last().days)
        assertEquals(null, FireStages.next(500))
        assertEquals(FireStages.all.size, FireStages.all.map { listOf(it.back, it.middle, it.core) }.toSet().size)
        assertEquals(listOf(BubblePage.Fire), bubblePages(BubbleInfo(3, true, 0, 50)))
        assertEquals(BubblePage.entries.toList(), bubblePages(BubbleInfo(3, true, 400, 100)))
        assertEquals(emptyList<BubblePage>(), bubblePages(BubbleInfo(0, false, 0, 0)))
    }
}
