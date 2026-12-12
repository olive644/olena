package olenastudy.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import olenastudy.app.R

/** O que a abertura e a tela de entrada precisam saber uma da outra. */
object OpeningState {
    /** A tela de entrada está montada por baixo: a abertura leva as letras até o topo dela. */
    var entryShown by mutableStateOf(false)

    /** A abertura ainda cobre a tela: a tela de entrada espera para mostrar o próprio nome. */
    var covering by mutableStateOf(true)
}

/** Onde cada palavra fica no quadro de 288 do lettering da abertura (saída de export-splash-lettering.mjs). */
internal class WordBox(val x: Int, val y: Int, val width: Int, val height: Int, val art: Int) {
    /** Largura da palavra no topo da tela de entrada, onde as duas têm [HeaderWordHeight]. */
    val headerWidth get() = HeaderWordHeight * (width.toFloat() / height)
}

internal val OlenaWord = WordBox(63, 89, 162, 55, R.drawable.splash_word_olena)
internal val StudyWord = WordBox(64, 143, 162, 56, R.drawable.splash_word_study)
internal val HeaderWordHeight = 34.dp
internal val HeaderWordGap = 4.dp
internal val HeaderTop = 20.dp

/** "OLENASTUDY" numa linha só, no topo da tela de entrada. */
@Composable
fun OlenaWordmark(modifier: Modifier = Modifier) {
    Row(modifier.clearAndSetSemantics { contentDescription = "OlenaStudy" }, horizontalArrangement = Arrangement.spacedBy(HeaderWordGap)) {
        listOf(OlenaWord, StudyWord).forEach { Image(painterResource(it.art), null, Modifier.size(it.headerWidth, HeaderWordHeight)) }
    }
}
