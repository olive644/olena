package olenastudy.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.min
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import olenastudy.app.R

/** A mesma curva da subida da Olena no site (olena-cover-rise). */
private val RiseEasing = CubicBezierEasing(0.2f, 0.7f, 0.2f, 1f)

/**
 * Abertura do app: continua o splash do sistema (amarelo com o lettering no mesmo lugar), mostra o
 * fundo facetado e a Olena do rodapé do site subindo de baixo. Para quem vai cair na tela de entrada,
 * as palavras sobem até virar o nome no topo dela enquanto o amarelo some; para quem já está na conta,
 * tudo só desaparece. [reduceMotion] é nulo enquanto as preferências carregam; se elas não chegarem,
 * a abertura sai sozinha para não prender o app.
 */
@Composable
fun OpeningOverlay(reduceMotion: Boolean?) {
    var visible by rememberSaveable { mutableStateOf(true) }
    if (!visible) {
        SideEffect { OpeningState.covering = false }
        return
    }
    val rise = remember { Animatable(0f) }
    val morph = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }

    LaunchedEffect(reduceMotion) {
        when (reduceMotion) {
            null -> delay(2_000)
            true -> {
                rise.snapTo(1f)
                delay(900)
            }
            false -> {
                rise.animateTo(1f, tween(durationMillis = 800, delayMillis = 150, easing = RiseEasing))
                delay(500)
                // A conta pode ainda estar sendo restaurada: espera um pouco pela tela de entrada.
                val toEntry = withTimeoutOrNull(900) { snapshotFlow { OpeningState.entryShown }.first { it } } != null
                if (toEntry) morph.animateTo(1f, tween(750, easing = FastOutSlowInEasing)) else fade.animateTo(0f, tween(260))
            }
        }
        OpeningState.covering = false
        visible = false
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = fade.value }
            .pointerInput(Unit) { detectTapGestures {} }
            .clearAndSetSemantics { contentDescription = "OlenaStudy" },
    ) {
        val olenaWidth = min(maxWidth * 0.78f, 420.dp)
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - morph.value }) {
            Image(painterResource(R.drawable.splash_facets), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            // Como no rodapé do site: entra de fora da tela e para com 34% abaixo da borda.
            Image(
                painterResource(R.drawable.art_onb_footer),
                null,
                Modifier
                    .align(Alignment.BottomCenter)
                    .size(olenaWidth)
                    .graphicsLayer { translationY = size.height * (1f - 0.66f * rise.value * (1f - morph.value)) },
            )
        }
        val density = LocalDensity.current
        val headerY = with(density) { WindowInsets.statusBars.getTop(this).toDp() } + HeaderTop
        val headerX = (maxWidth - OlenaWord.headerWidth - HeaderWordGap - StudyWord.headerWidth) / 2
        val splashX = maxWidth / 2 - 144.dp
        val splashY = maxHeight / 2 - 144.dp
        val progress = morph.value
        listOf(OlenaWord to headerX, StudyWord to headerX + OlenaWord.headerWidth + HeaderWordGap).forEach { (word, endX) ->
            Image(
                painterResource(word.art),
                null,
                Modifier
                    .offset(lerp(splashX + word.x.dp, endX, progress), lerp(splashY + word.y.dp, headerY, progress))
                    .size(lerp(word.width.dp, word.headerWidth, progress), lerp(word.height.dp, HeaderWordHeight, progress)),
            )
        }
    }
}
