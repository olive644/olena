package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.domain.profile.AvatarCatalog
import olenastudy.app.domain.profile.AvatarComposition
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test

/** Prova visual do editor do avatar por peças: aba Avatar da personalização, claro e escuro, no tamanho de um celular. */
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

    /** Só o editor, abrindo na categoria pedida (0 roupas, 1 pele, 2 cabelo, 3 olhos, 4 sobrancelhas, 5 nariz, 6 boca, 7 acessórios). */
    private fun part(index: Int) =
        paparazzi.snapshot {
            OlenaTheme(darkTheme = false) {
                Column(Modifier.fillMaxSize().background(OlenaTheme.colors.page).padding(12.dp).verticalScroll(rememberScrollState())) {
                    AvatarEditor(AvatarComposition(clothes = 1, skin = 3, hair = AvatarCatalog.HIGH_PONYTAIL, eyes = 4, nose = 1), {}, initialPart = index)
                }
            }
        }

    @Test fun categoria_tom_de_pele() = part(1)

    @Test fun categoria_cabelo() = part(2)

    @Test fun categoria_olhos() = part(3)

    @Test fun categoria_nariz() = part(5)

    @Test fun categoria_acessorios() = part(7)
}
