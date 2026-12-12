package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import olenastudy.app.data.account.SupportConversation
import olenastudy.app.data.account.SupportFeed
import olenastudy.app.data.account.SupportMessage
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class SupportConversationComponentTest(private val width: Int, private val dark: Boolean) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{0}dp_dark={1}")
        fun cases(): List<Array<Any>> = listOf(360, 840).flatMap { width -> listOf(false, true).map { arrayOf<Any>(width, it) } }
    }
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = width * 2, screenHeight = 1800, density = Density.XHIGH, softButtons = false))
    @Test fun conversation() = render(closedAt = null)

    @Test fun closed() = render(closedAt = 1800000120000)

    @Test fun unopened() = render(closedAt = null, opened = false)

    private fun render(closedAt: Long?, opened: Boolean = true) {
        val conversation = SupportConversation("a".repeat(64), listOf(
            SupportMessage("12345678-1234-1234-1234-123456789abc", "Não estou conseguindo abrir minha prova.", 1800000000000, false),
            SupportMessage("12345678-1234-1234-1234-123456789abd", "Olá! Pode me dizer qual prova você está tentando abrir?", 1800000060000, true),
        ) + listOfNotNull(closedAt?.let { SupportMessage("12345678-1234-1234-1234-123456789abe", "Atendimento encerrado pelo usuário.", it, false, true) }), closedAt)
        val feed = SupportFeed(conversation.takeIf { opened }, true, false)
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark, reduceMotion = true) {
                Column(Modifier.fillMaxSize().background(OlenaTheme.colors.page).padding(20.dp)) {
                    SupportConversationBody(feed, "ENEM 2022, segundo dia.", false, null, null, Modifier.weight(1f), {}, {}, {}, {})
                }
            }
        }
    }
}
