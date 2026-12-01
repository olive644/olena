package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.domain.profile.ConnectionsState
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.domain.profile.ProfileShare
import olenastudy.app.domain.profile.SocialPerson
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test

/** Imagens dos diálogos sociais e do menu lateral (gradlew recordPaparazziDebug). Diálogos reais não aparecem no Paparazzi, então usa o conteúdo. */
class SocialScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false, screenHeight = 2400))

    private fun dialog(dark: Boolean, title: String, highlights: Boolean = false, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark, highlightSelections = highlights) {
                Box(Modifier.fillMaxSize().background(Color(0xFF17151C))) {
                    SocialDialogSurface(title, "Fechar amigos", {}, Modifier.padding(horizontal = 19.dp, vertical = 40.dp), content)
                }
            }
        }
    }

    private fun friends(dark: Boolean) = dialog(dark, "Encontre seus amigos") {
        // Como o diálogo real sem conta: busca desativada.
        FriendsContent("", {}, "Entre na conta para adicionar amigos.", {}, {}, searchEnabled = false)
    }

    /** Sem conta (padrão do app hoje): a lista é desconhecida, não vazia. */
    private fun connections(dark: Boolean) = dialog(dark, "Encontre seus amigos") { ConnectionsContent(ConnectionKind.Followers, {}, {}) }

    /** Dados FICTÍCIOS só para desenhar o estado; o app não tem fonte real de seguidores. */
    private val sample = listOf(
        SocialPerson("ana.exemplo", "Ana Exemplo", "alice", followsYou = true),
        SocialPerson("beto_exemplo", "Beto Exemplo", "oliver", followed = true),
    )

    private fun loaded(dark: Boolean, kind: ConnectionKind, state: ConnectionsState, highlights: Boolean = false) =
        dialog(dark, "Encontre seus amigos", highlights) { ConnectionsContent(kind, {}, {}, state) }

    private fun card(dark: Boolean, username: String) = dialog(dark, "Compartilhar perfil") {
        ShareCardContent("Seu perfil", username, ProfileLook(), ProfileShare.link(username), "Link copiado.", {}, {}, {})
    }

    @Test fun amigos_claro() = friends(false)
    @Test fun amigos_escuro() = friends(true)
    @Test fun seguidores_claro() = connections(false)
    @Test fun seguidores_escuro() = connections(true)
    @Test fun seguidores_lista_vazia_real_claro() = loaded(false, ConnectionKind.Followers, ConnectionsState.Loaded(emptyList()))
    @Test fun seguidores_lista_vazia_real_escuro() = loaded(true, ConnectionKind.Following, ConnectionsState.Loaded(emptyList()))
    @Test fun seguidores_falha_claro() = loaded(false, ConnectionKind.Followers, ConnectionsState.Failed)
    @Test fun seguidores_pessoas_claro() = loaded(false, ConnectionKind.Followers, ConnectionsState.Loaded(sample, hasMore = true))
    @Test fun seguindo_pessoas_escuro() = loaded(true, ConnectionKind.Following, ConnectionsState.Loaded(sample))
    @Test fun seguidores_realce_ligado_claro() = loaded(false, ConnectionKind.Followers, ConnectionsState.SignedOut, highlights = true)
    @Test fun cartao_claro() = card(false, "oliver644")
    @Test fun cartao_escuro() = card(true, "")
}
