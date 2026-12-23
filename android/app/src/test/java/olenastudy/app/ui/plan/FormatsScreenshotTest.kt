package olenastudy.app.ui.plan

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.domain.plan.Lessons
import olenastudy.app.domain.plan.PlanStep
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.io.File

@RunWith(Parameterized::class)
class FormatsScreenshotTest(private val dark: Boolean) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "dark={0}")
        fun cases(): List<Array<Any>> = listOf(arrayOf<Any>(false), arrayOf<Any>(true))
    }

    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false))

    private fun show(step: PlanStep, find: (PracticePage) -> Boolean, shown: String? = null) {
        val lessons = Lessons.load("mathematics", "ENEM") { File("src/main/assets", it).readText() }
        val lesson = lessons.getValue("Porcentagem")
        val at = practicePages(listOf(lesson), step, pool = lessons.values.toList()).indexOfFirst(find)
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) { PracticeScreen(listOf(lesson), step, null, {}, {}, start = at, pool = lessons.values.toList(), shown = shown) }
        }
    }

    @Test fun ligar() = show(PlanStep.Reinforce, { it is PracticePage.Match }, shown = "x")
    @Test fun ordenar() = show(PlanStep.Master, { it is PracticePage.Order }, shown = "x")
}
