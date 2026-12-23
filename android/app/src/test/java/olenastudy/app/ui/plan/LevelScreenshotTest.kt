package olenastudy.app.ui.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class LevelScreenshotTest(private val dark: Boolean) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "dark={0}")
        fun cases(): List<Array<Any>> = listOf(arrayOf<Any>(false), arrayOf<Any>(true))
    }

    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false))

    private fun shot(content: @androidx.compose.runtime.Composable () -> Unit) = paparazzi.snapshot {
        OlenaTheme(darkTheme = dark) {
            Box(Modifier.fillMaxSize().background(OlenaTheme.colors.page).padding(horizontal = 16.dp)) { content() }
        }
    }

    @Test fun niveis() = shot {
        LevelStep(PlanDraft("mathematics", "ENEM", topics = listOf("Porcentagem", "Regra de três", "Probabilidade"),
            levels = mapOf("Regra de três" to 1, "Probabilidade" to 2)), { _, _ -> }, {}, {})
    }

    @Test fun erro() {
        val lesson = olenastudy.app.domain.plan.Lessons.load("mathematics") { java.io.File("src/main/assets", it).readText() }.getValue("Porcentagem")
        val pages = practicePages(listOf(lesson), olenastudy.app.domain.plan.PlanStep.Practice)
        val at = pages.indexOfFirst { it is PracticePage.Ask }
        val wrong = (pages[at] as PracticePage.Ask).question.wrong.first()
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) { PracticeScreen(listOf(lesson), olenastudy.app.domain.plan.PlanStep.Practice, null, {}, {}, start = at, shown = wrong) }
        }
    }
}
