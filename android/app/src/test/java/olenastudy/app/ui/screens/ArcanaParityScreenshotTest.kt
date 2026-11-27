package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import olenastudy.app.data.arcana.ArcanaCollection
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test

/** Medidas de aparelho em dp x 3 (480 dpi): celular de 360 e 411 dp e tablet de 840 dp. */
private fun config(widthDp: Int, heightDp: Int) =
    DeviceConfig.PIXEL_5.copy(screenWidth = widthDp * 3, screenHeight = heightDp * 3, xdpi = 480, ydpi = 480, density = Density.XXHIGH, softButtons = false)

/**
 * Galeria e inspeção do Arcano nas larguras de 360, 411 e 840 dp, nos dois temas. As cartas "obtidas" abaixo são
 * DADOS DE TESTE só para ver o estado colorido e as favoritas; o app em si usa ArcanaCollection.Empty (nada obtido).
 */
abstract class ArcanaParityBase(widthDp: Int, heightDp: Int) {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = config(widthDp, heightDp))

    private val fixture = ArcanaCollection(
        earned = mapOf("major-00" to 1_700_000_000_000L, "major-01" to null, "major-17" to 1_760_000_000_000L, "cups-01" to 1_750_000_000_000L),
        storedFavorites = listOf("major-17", "major-00"),
    )

    protected fun shot(dark: Boolean, collection: ArcanaCollection = ArcanaCollection.Empty, firstItem: Int = 0, selected: String? = null) {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) {
                Box(Modifier.fillMaxSize().background(if (dark) Color(0xFF0E0C12) else Color(0xFFE9E2D2))) {
                    ArcanaContent(
                        onDismiss = {},
                        listState = LazyListState(firstVisibleItemIndex = firstItem),
                        collection = collection,
                        onFavoritesChange = if (collection === ArcanaCollection.Empty) null else ({ _ -> }),
                        initialSelected = selected,
                    )
                }
            }
        }
    }

    protected fun owned() = fixture
}

class ArcanaParity360Test : ArcanaParityBase(360, 780) {
    @Test fun galeria_vazia_claro() = shot(false)
    @Test fun galeria_vazia_escuro() = shot(true)
    @Test fun galeria_com_obtidas_claro() = shot(false, owned())
    @Test fun inspecao_nao_obtida_claro() = shot(false, selected = "major-01")
    @Test fun inspecao_obtida_escuro() = shot(true, owned(), selected = "major-17")
}

class ArcanaParity411Test : ArcanaParityBase(411, 890) {
    @Test fun galeria_vazia_claro() = shot(false)
    @Test fun galeria_com_obtidas_escuro() = shot(true, owned())
    @Test fun inspecao_obtida_claro() = shot(false, owned(), selected = "major-00")
}

class ArcanaParityTabletTest : ArcanaParityBase(840, 1180) {
    @Test fun galeria_vazia_claro() = shot(false)
    @Test fun galeria_com_obtidas_escuro() = shot(true, owned())
    @Test fun inspecao_obtida_claro() = shot(false, owned(), selected = "major-17")
}
