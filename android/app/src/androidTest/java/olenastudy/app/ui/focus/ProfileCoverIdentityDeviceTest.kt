package olenastudy.app.ui.focus

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import olenastudy.app.CollectionsTestActivity
import olenastudy.app.domain.profile.ProfileInfo
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.data.account.PracticeXpEntry
import olenastudy.app.domain.profile.AvatarComposition
import olenastudy.app.data.achievements.PracticeSubject
import olenastudy.app.ui.screens.PracticeXpState
import olenastudy.app.ui.screens.PracticesContent
import olenastudy.app.ui.screens.CoverCard
import olenastudy.app.ui.screens.ProfileCustomizerContent
import olenastudy.app.ui.screens.ProfileShareLabel
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/**
 * Cabeçalho do Perfil no celular, de cima para baixo e centralizado: nome em letras de papel, personagem terminando na
 * borda de baixo da capa, @ e etiquetas. Antes o avatar ficava à esquerda, o nome abaixo da capa e o @ dividia a linha
 * com as etiquetas.
 * A personalização abre em tela cheia, com categorias só de ícone.
 */
@RunWith(AndroidJUnit4::class)
class ProfileCoverIdentityDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<CollectionsTestActivity>()

    @Test fun identidade_centralizada_e_capa_logo_acima_das_etiquetas() {
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                OlenaTheme(darkTheme = false, reduceMotion = true) {
                    Box(Modifier.widthIn(max = 411.dp)) {
                        CoverCard(
                            look = ProfileLook(), info = ProfileInfo(name = "Pessoa de exemplo", username = "exemplo", pronouns = "ela/dela"),
                            streaks = emptyList(), onAvatar = {}, onCover = {}, onEdit = {}, onFriends = {}, onQr = {}, onConnections = {},
                            labels = listOf(ProfileShareLabel.BetaTester),
                            practiceSubject = PracticeSubject.English,
                        )
                    }
                }
            }
        }
        // A largura real depende do aparelho (o Galaxy S20 FE mede 360 dp com o zoom de tela padrão).
        val center = compose.onNodeWithTag("profile-cover").getBoundsInRoot().let { (it.left.value + it.right.value) / 2f }
        fun centerOf(tag: String) = compose.onNodeWithTag(tag).getBoundsInRoot().let { (it.left.value + it.right.value) / 2f }
        listOf("profile-name", "profile-avatar", "profile-username").forEach { tag ->
            val x = centerOf(tag)
            assertTrue("$tag centralizado em $x, esperado $center", abs(x - center) <= 2f)
        }
        val cover = compose.onNodeWithTag("profile-cover").getBoundsInRoot()
        val avatar = compose.onNodeWithTag("profile-avatar").getBoundsInRoot()
        val name = compose.onNodeWithTag("profile-name").getBoundsInRoot()
        val username = compose.onNodeWithTag("profile-username").getBoundsInRoot()
        val tags = compose.onNodeWithTag("profile-tags").getBoundsInRoot()
        assertTrue("nome em cima do personagem", name.bottom.value <= avatar.top.value && name.top.value >= cover.top.value)
        assertTrue("personagem termina na borda de baixo da capa", abs(avatar.bottom.value - cover.bottom.value) <= 1f)
        val gap = username.top.value - cover.bottom.value
        assertTrue("@ logo abaixo do personagem, espaço de $gap dp", gap in 0f..16f)
        assertTrue("etiquetas abaixo do @", tags.top.value >= username.bottom.value)
        val coverEdit = compose.onNodeWithTag("profile-cover-edit").getBoundsInRoot()
        assertTrue("lápis do header no canto direito de baixo da capa", abs(coverEdit.bottom.value - cover.bottom.value) <= 8f && abs(coverEdit.right.value - cover.right.value) <= 8f)
        val edit = compose.onNodeWithTag("profile-edit").getBoundsInRoot()
        assertTrue("lápis de editar na linha do @", edit.left.value >= username.right.value - 1f && edit.top.value < username.bottom.value && edit.bottom.value > username.top.value)
        val friend = compose.onNodeWithTag("profile-add-friend").getBoundsInRoot()
        val qr = compose.onNodeWithTag("profile-qr").getBoundsInRoot()
        val counts = compose.onNodeWithTag("profile-counts").getBoundsInRoot()
        assertTrue("QR no fim da linha do Adicionar amigo", abs(qr.right.value - counts.right.value) <= 1f && abs(qr.top.value - friend.top.value) <= 1f && friend.right.value < qr.left.value)
        val practice = compose.onNodeWithTag("profile-practice").getBoundsInRoot()
        assertTrue("Prática abre a linha das contagens", abs(practice.left.value - counts.left.value) <= 1f)
        // O nome aparece em letras de papel, mas o texto acessível continua com o nome inteiro.
        compose.onNodeWithContentDescription("Pessoa de exemplo").assertExists()
        compose.onNodeWithContentDescription("Praticando. Mais praticada: Inglês. Abrir Práticas").assertExists()
    }

    @Test fun personalizacao_em_tela_com_categorias_so_de_icones() {
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                OlenaTheme(darkTheme = false, reduceMotion = true) {
                    ProfileCustomizerContent(ProfileLook(), {}, {}, {}, avatar = AvatarComposition.Default, onAvatarChange = {})
                }
            }
        }
        // Sem abas de texto (Avatares, Headers, Fundo do perfil, Molduras): seis categorias só com ícone e nome acessível,
        // sem a de fundo do perfil, que saiu do app.
        listOf("Avatares", "Headers", "Fundo do perfil", "Molduras", "Olhos").forEach { compose.onNodeWithText(it).assertDoesNotExist() }
        listOf("Tom de pele", "Cabelo", "Expressões", "Roupas", "Acessórios", "Headers").forEach {
            compose.onNodeWithContentDescription(it).assertExists()
        }
        compose.onNodeWithContentDescription("Expressões").performClick()
        compose.onNodeWithTag("avatar-options-Expression").assertExists()
        compose.onNodeWithContentDescription("Rindo").performClick()
        compose.onNodeWithContentDescription("Fundo do perfil").assertDoesNotExist()
    }

    @Test fun praticas_da_maior_para_a_menor_com_compartilhar() {
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                OlenaTheme(darkTheme = false, reduceMotion = true) {
                    PracticesContent(
                        PracticeXpState.Ready(listOf(PracticeXpEntry(PracticeSubject.English, 80, 3), PracticeXpEntry(PracticeSubject.Mathematics, 50, 2))),
                        onDismiss = {}, name = "Pessoa", username = "exemplo", look = ProfileLook(),
                    )
                }
            }
        }
        val english = compose.onNodeWithTag("practice-English").getBoundsInRoot()
        val math = compose.onNodeWithTag("practice-Mathematics").getBoundsInRoot()
        assertTrue("Maior XP em cima", english.bottom.value <= math.top.value)
        compose.onNodeWithContentDescription("1. Inglês: 80 XP em 3 rodadas").assertExists()
        compose.onNodeWithTag("practices-share").assertIsEnabled()
        // Compartilhar abre a mesma tela do cartão do perfil: prévia do PNG e a folha com as redes, Salvar e Mais.
        compose.onNodeWithTag("practices-share").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("share-card-image").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("share-sheet").assertExists()
        compose.onNodeWithContentDescription("Cartão de Práticas de Pessoa").assertExists()
    }

    @Test fun cartao_de_praticas_gera_imagem_no_desenho_do_cartao() {
        val entries = listOf(PracticeXpEntry(PracticeSubject.English, 80, 3), PracticeXpEntry(PracticeSubject.Mathematics, 50, 2))
        val bitmap = olenastudy.app.ui.screens.PracticeCardPng.render(compose.activity, "Pessoa de exemplo", "exemplo", ProfileLook(), entries)
        assertTrue("Largura do cartão do perfil", bitmap.width == 720 && bitmap.height > 700)
        java.io.File(compose.activity.getExternalFilesDir(null), "praticas-teste.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
