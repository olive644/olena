package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.domain.profile.AvatarCatalog
import olenastudy.app.domain.profile.AvatarComposition
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.LocalOwnAvatar
import org.junit.Rule
import org.junit.Test

/** Prova visual da personalização em tela cheia com categorias de ícones, claro e escuro, no tamanho de um celular. */
class AvatarEditorScreenshotTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false))

    private val avatar = AvatarComposition(clothes = 1, skin = 3, hair = 6, eyes = 4, brows = 2, nose = 1, mouth = 1, accessory = 1)

    private fun frame(dark: Boolean, avatar: AvatarComposition = this.avatar) {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) {
                ProfileCustomizerContent(ProfileLook(), {}, {}, {}, avatar = avatar, onAvatarChange = {})
            }
        }
    }

    @Test fun editor_claro() = frame(false)

    @Test fun editor_escuro() = frame(true)

    /**
     * Prévia do perfil no tamanho de computador: o avatar aparece em busto, com a roupa escolhida, como
     * o `.savedavatar` da prévia aprovada. Antes a prévia desenhava só a cabeça e a roupa nunca aparecia.
     */
    @Test fun previa_do_perfil_com_roupa() =
        paparazzi.snapshot {
            OlenaTheme(darkTheme = false) {
                CompositionLocalProvider(LocalOwnAvatar provides avatar.copy(clothes = 2)) {
                    Column(Modifier.background(OlenaTheme.colors.page).padding(24.dp)) {
                        ProfileCosmeticPreview(ProfileLook(frameId = "none"), mobile = false)
                    }
                }
            }
        }

    /** Só a grade de uma categoria do avatar. */
    private fun part(category: CustomizerCategory) =
        paparazzi.snapshot {
            OlenaTheme(darkTheme = false) {
                Column(Modifier.fillMaxSize().background(OlenaTheme.colors.page).padding(12.dp).verticalScroll(rememberScrollState())) {
                    AvatarEditor(AvatarComposition(clothes = 1, skin = 3, hair = AvatarCatalog.HIGH_PONYTAIL, nose = 1), {}, category)
                }
            }
        }

    @Test fun categoria_tom_de_pele() = part(CustomizerCategory.Skin)

    @Test fun categoria_cabelo() = part(CustomizerCategory.Hair)

    /** Expressões: cada miniatura é o rosto com sobrancelhas, nariz e boca da expressão, olhos sempre "De lado". */
    @Test fun categoria_expressoes() = part(CustomizerCategory.Expression)

    @Test fun categoria_acessorios() = part(CustomizerCategory.Accessory)

    @Test fun categoria_roupas() = part(CustomizerCategory.Clothes)
}
