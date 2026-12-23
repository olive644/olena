package olenastudy.app.ui.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.domain.plan.MockItem
import olenastudy.app.domain.plan.Question
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class SimuladoScreenshotTest(private val dark: Boolean) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "dark={0}")
        fun cases(): List<Array<Any>> = listOf(arrayOf<Any>(false), arrayOf<Any>(true))
    }

    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false))

    private val items = List(13) {
        MockItem(Question("Em uma amostra bacteriana, o material genético está numa região sem membrana. O que isso indica? (${it + 1})",
            "A célula é procariótica", listOf("A célula é eucariótica", "A célula não tem DNA"), "", "Bactérias não têm núcleo."), if (it < 8) 1 else 2)
    }

    private fun shot(phase: MockPhase, page: Int = 0) = paparazzi.snapshot {
        OlenaTheme(darkTheme = dark) {
            Box(Modifier.fillMaxSize().background(OlenaTheme.colors.page)) {
                SimuladoScreen(items, "Célula", "Biologia", "biology", "11 de 12 círculos concluídos", null, {}, { _, _ -> }, {}, phase, page)
            }
        }
    }

    @Test fun gerando() = shot(MockPhase.Building)
    @Test fun capa() = shot(MockPhase.Cover)
    @Test fun questao() = shot(MockPhase.Exam)
    @Test fun fim() = shot(MockPhase.Exam, 13)
    @Test fun resultado() = shot(MockPhase.Result)
}
