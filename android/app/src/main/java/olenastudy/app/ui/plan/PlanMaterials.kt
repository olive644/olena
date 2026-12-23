package olenastudy.app.ui.plan

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.profileAction

/** Os dois caminhos para anexar: a galeria do aparelho ou os arquivos. */
internal class MaterialPickers(val gallery: () -> Unit, val files: () -> Unit)

@Composable
internal fun rememberMaterialPickers(onPicked: (Uri) -> Unit): MaterialPickers {
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) onPicked(uri) }
    val files = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) onPicked(uri) }
    return MaterialPickers(
        gallery = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        files = { files.launch(MaterialTypes) },
    )
}

/** O modal "Adicionar material". */
@Composable
internal fun ColumnScope.MaterialSources(pickers: MaterialPickers, onPick: () -> Unit) {
    val colors = OlenaTheme.colors
    Text("Adicionar material", Modifier.fillMaxWidth().padding(bottom = 16.dp).semantics { heading() }, color = colors.text,
        textAlign = TextAlign.Center, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 20.sp)
    listOf(Triple("Galeria", "Fotos do quadro, do caderno ou do livro", true), Triple("Arquivos", "PDFs e textos guardados no aparelho", false))
        .forEachIndexed { index, (name, help, gallery) ->
            Row(
                Modifier.fillMaxWidth().enter(index + 1).profileAction { onPick(); if (gallery) pickers.gallery() else pickers.files() }
                    .semantics(mergeDescendants = true) {}.padding(horizontal = 6.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Canvas(Modifier.size(52.dp)) { if (gallery) galleryGlyph() else filesGlyph() }
                Spacer(Modifier.width(18.dp))
                Column {
                    Text(name, color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    Text(help, color = colors.muted, fontFamily = ManropeFamily, fontSize = 13.sp)
                }
            }
        }
}

private fun DrawScope.cut(color: Color, vararg p: Float) {
    val u = size.width / 40f
    drawPath(Path().apply {
        moveTo(p[0] * u, p[1] * u)
        for (i in 2 until p.size step 2) lineTo(p[i] * u, p[i + 1] * u)
        close()
    }, color)
}

/** Galeria: duas fotos sobrepostas, com sol e montanhas (fúcsia). */
private fun DrawScope.galleryGlyph() {
    cut(Color(0xFF86198F), 10f, 3f, 38f, 7f, 34f, 33f, 6f, 29f)
    cut(Color(0xFFD946EF), 2f, 9f, 32f, 7f, 34f, 36f, 4f, 38f)
    cut(Color(0xFFF0A6FA), 2f, 9f, 32f, 7f, 3f, 22f)
    cut(Color(0xFFFFF4DA), 6f, 12f, 29f, 11f, 30f, 32f, 7f, 33f)
    cut(Color(0xFFFFC928), 21f, 14f, 24f, 13.5f, 26f, 16f, 25.5f, 19f, 22.5f, 19.8f, 20f, 17.5f)
    cut(Color(0xFFA21CAF), 7f, 33f, 16f, 19f, 24f, 32.3f)
    cut(Color(0xFFC026D3), 16f, 32.6f, 24f, 23f, 30f, 32f)
}

/** Arquivos: a pasta aberta com as folhas saindo (azul-céu). */
private fun DrawScope.filesGlyph() {
    cut(Color(0xFF075985), 3f, 7f, 16f, 6f, 20f, 11f, 36f, 11f, 35f, 36f, 4f, 35f)
    cut(Color(0xFFFFF4DA), 9f, 9f, 27f, 4f, 32f, 26f, 13f, 30f)
    cut(Color(0xFFEBD7A8), 27f, 4f, 28.5f, 10f, 33f, 9f)
    cut(Color(0xFF0EA5E9), 13f, 12.5f, 25f, 9.5f, 25.6f, 12f, 13.6f, 15f)
    cut(Color(0xFF0EA5E9), 14.2f, 17.5f, 26.2f, 14.5f, 26.8f, 17f, 14.8f, 20f)
    cut(Color(0xFF0EA5E9), 2f, 19f, 38f, 17f, 34f, 37f, 5f, 37f)
    cut(Color(0xFF7DD3FC), 2f, 19f, 38f, 17f, 8f, 29f)
}
