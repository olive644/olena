package olenastudy.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle

/** Toda imagem salva na galeria, de qualquer tela, passa por este aviso. */
object SavedNotice {
    var visible by mutableStateOf(false)
}

/** Fica por cima de tudo, inclusive da folha de compartilhar, e só sai no OK. */
@Composable
internal fun SavedNoticeHost() {
    if (!SavedNotice.visible) return
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) { SavedNoticeCard { SavedNotice.visible = false } }
}

@Composable
internal fun SavedNoticeCard(onOk: () -> Unit) {
    val colors = OlenaTheme.colors
    val reduce = LocalReduceMotion.current
    val pop = remember { Animatable(if (reduce) 1f else .6f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(.5f, Spring.StiffnessMediumLow)) }
    StCard(Modifier.widthIn(max = 320.dp).graphicsLayer {
        scaleX = pop.value
        scaleY = pop.value
    }.semantics { liveRegion = LiveRegionMode.Assertive }) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Uma foto recortada com o visto verde.
            Canvas(Modifier.size(84.dp).padding(2.dp)) {
                val u = size.width / 32f
                facet(Color(0xFF0369A1), u, 2f, 5f, 27f, 3f, 29f, 25f, 4f, 27f)
                facet(Color(0xFFBAE6FD), u, 5f, 8f, 24f, 6.5f, 25.5f, 22f, 6.5f, 23.5f)
                facet(Color(0xFFFACC15), u, 19f, 9f, 22f, 11f, 21f, 14f, 18f, 14f, 17f, 11f)
                facet(Color(0xFF0F766E), u, 6.3f, 23.5f, 12f, 14f, 18f, 22.7f)
                facet(Color(0xFF14B8A6), u, 13f, 23f, 19f, 16f, 25.5f, 22f)
                facet(Color(0xFF15803D), u, 24f, 18f, 31f, 22f, 31f, 28f, 25f, 32f, 18f, 28f, 18f, 22f)
                facet(Color(0xFFFFFFFF), u, 20.5f, 24.5f, 23f, 23.5f, 24f, 25.5f, 28f, 21.5f, 29.5f, 23.5f, 24f, 29f)
            }
            Text("Foto salva!", color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 22.sp)
            Text("A imagem foi salva na galeria, em Imagens/OlenaStudy.", color = colors.muted, fontFamily = ManropeFamily,
                fontSize = 15.sp, textAlign = TextAlign.Center)
            PaperButton("OK", onOk, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
        }
    }
}
