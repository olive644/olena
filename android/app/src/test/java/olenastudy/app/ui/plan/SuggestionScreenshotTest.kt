package olenastudy.app.ui.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.data.account.SuggestionReason
import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.domain.profile.ProfileTag
import olenastudy.app.domain.profile.ProfileTagColor
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.ProfileAccountLabels
import olenastudy.app.ui.screens.ProfileShareLabel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class SuggestionScreenshotTest(private val dark: Boolean) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "dark={0}")
        fun cases(): List<Array<Any>> = listOf(arrayOf<Any>(false), arrayOf<Any>(true))
    }

    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false))

    private fun show(state: ReportState) = paparazzi.snapshot {
        OlenaTheme(darkTheme = dark) {
            Column(Modifier.fillMaxWidth().background(OlenaTheme.colors.page).padding(18.dp)) { ReportContent(state, {}, {}, {}, {}) }
        }
    }

    @Test fun motivos() = show(ReportState())
    @Test fun sugestao() = show(ReportState(SuggestionReason.Idea, "Podia ter uma estrada só de porcentagem com desconto."))
    @Test fun relatoComErro() = show(ReportState(SuggestionReason.Answer, failure = AccountFailure.Offline))
    @Test fun enviado() = show(ReportState(SuggestionReason.Idea, sent = true))
    @Test fun etiquetas() = paparazzi.snapshot {
        OlenaTheme(darkTheme = dark) {
            Column(Modifier.fillMaxWidth().background(OlenaTheme.colors.page).padding(18.dp)) {
                val tags = ProfileTagColor.entries.map { ProfileTag(it.id.uppercase(), it) } + ProfileTag("MELHOR JOGADOR 26!", ProfileTagColor.Pink)
                ProfileAccountLabels(ProfileShareLabel.of("oliver644", tags))
            }
        }
    }
}
