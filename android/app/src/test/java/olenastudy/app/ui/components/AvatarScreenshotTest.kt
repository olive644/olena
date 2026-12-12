package olenastudy.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.domain.profile.AvatarCatalog
import olenastudy.app.domain.profile.AvatarComposition
import olenastudy.app.domain.profile.AvatarFraming
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test

/**
 * Prova visual do avatar montado por peças: padrão, variações de pele, cabelo (inclusive rabo alto e sem cabelo),
 * roupa, e os dois enquadramentos. A referência visual é `previews/avatar-editor`.
 */
class AvatarScreenshotTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false))

    private val samples =
        listOf(
            AvatarComposition.Default,
            AvatarComposition(clothes = 1, skin = 3, hair = 6, eyes = 4, brows = 2, nose = 1, mouth = 1, accessory = 0),
            AvatarComposition(clothes = 2, skin = 17, hair = AvatarCatalog.HIGH_PONYTAIL, eyes = 9, brows = 4, nose = 3, mouth = 0),
            AvatarComposition(clothes = 3, skin = 10, hair = AvatarCatalog.NO_HAIR, eyes = 2, brows = 0, nose = 4, mouth = 1),
            AvatarComposition(clothes = 4, skin = 4, hair = 8, eyes = 6, brows = 5, nose = 2, mouth = 1),
            AvatarComposition(clothes = 5, skin = 14, hair = 20, eyes = 15, brows = 3, nose = 0, mouth = 0),
        )

    /** Cabelos de tela larga, roupas de Natal e acessórios novos, com as expressões novas. */
    private val newPieces =
        listOf(
            AvatarComposition(clothes = 24, skin = 1, hair = 36, mouth = 10, brows = 3, nose = 1, accessory = 3),
            AvatarComposition(clothes = 23, skin = 5, hair = 37, mouth = 11, brows = 5, nose = 1, accessory = 4),
            AvatarComposition(clothes = 14, skin = 8, hair = 34, accessory = 5),
            AvatarComposition(clothes = 18, skin = 2, hair = 35, mouth = 11, brows = 5, nose = 1, accessory = 2),
            AvatarComposition(clothes = 17, skin = 9, hair = 26, accessory = 0),
            AvatarComposition(clothes = 21, skin = 3, hair = 27, accessory = 0),
            AvatarComposition(clothes = 6, skin = 0, hair = 36, accessory = 0),
            AvatarComposition(clothes = 10, skin = 6, hair = 3, accessory = 0),
            AvatarComposition(clothes = 15, skin = 12, hair = 37, accessory = 3),
        )

    @Composable
    private fun NewGrid(framing: AvatarFraming, dark: Boolean) {
        OlenaTheme(darkTheme = dark) {
            Column(
                Modifier.fillMaxSize().background(OlenaTheme.colors.page).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                newPieces.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { avatar -> AvatarView(avatar, Modifier.weight(1f), framing) }
                    }
                }
            }
        }
    }

    @Test fun pecas_novas_busto_claro() = paparazzi.snapshot { NewGrid(AvatarFraming.Bust, false) }

    @Test fun pecas_novas_busto_escuro() = paparazzi.snapshot { NewGrid(AvatarFraming.Bust, true) }

    @Test fun pecas_novas_cabeca_claro() = paparazzi.snapshot { NewGrid(AvatarFraming.Head, false) }

    @Composable
    private fun Grid(framing: AvatarFraming) {
        OlenaTheme(darkTheme = false) {
            Column(
                Modifier.fillMaxSize().background(OlenaTheme.colors.page).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                samples.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { avatar -> AvatarView(avatar, Modifier.weight(1f), framing) }
                    }
                }
            }
        }
    }

    @Test fun busto_variados() = paparazzi.snapshot { Grid(AvatarFraming.Bust) }

    @Test fun cabeca_variados() = paparazzi.snapshot { Grid(AvatarFraming.Head) }

    @Test fun todos_os_tons_de_pele() =
        paparazzi.snapshot {
            OlenaTheme(darkTheme = false) {
                Column(Modifier.fillMaxSize().background(OlenaTheme.colors.page).padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (0 until AvatarCatalog.SKINS).toList().chunked(6).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { skin ->
                                AvatarView(AvatarComposition(skin = skin, hair = 0), Modifier.weight(1f), AvatarFraming.Head)
                            }
                        }
                    }
                }
            }
        }
}
