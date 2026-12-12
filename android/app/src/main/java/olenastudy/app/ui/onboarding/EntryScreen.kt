package olenastudy.app.ui.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import olenastudy.app.R
import olenastudy.app.ui.HeaderTop
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.OlenaWordmark
import olenastudy.app.ui.OpeningState

/** O creme do fundo das artes: a tela é clara nos dois temas, como elas. */
private val EntryPaper = Color(0xFFFDF6EB)
private val EntryPurple = Color(0xFF7433E0)

private val Slides =
    listOf(
        R.drawable.art_entry_1 to "Estude do seu jeito. Um espaço para aprender com a sua cara.",
        R.drawable.art_entry_2 to "Um passo de cada vez. Seu tempo de foco também merece uma pausa.",
        R.drawable.art_entry_3 to "Suas ideias, bem guardadas. Anote, organize e encontre tudo no seu ritmo.",
    )

/** Primeira tela de quem não está numa conta: três artes que passam sozinhas, Entrar e Criar nova conta. */
@Composable
internal fun EntryScreen(onSignIn: () -> Unit, onCreate: () -> Unit) {
    val pager = rememberPagerState { Slides.size }
    val reduced = LocalReduceMotion.current

    DisposableEffect(Unit) {
        OpeningState.entryShown = true
        onDispose { OpeningState.entryShown = false }
    }
    // Fundo claro também no tema escuro, como as artes.
    PaperSystemBars(dark = false)
    LaunchedEffect(pager.settledPage, reduced, OpeningState.covering) {
        if (reduced || OpeningState.covering) return@LaunchedEffect
        delay(4_000)
        pager.animateScrollToPage((pager.settledPage + 1) % Slides.size)
    }

    Column(Modifier.fillMaxSize().background(EntryPaper).statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(HeaderTop))
        OlenaWordmark(Modifier.alpha(if (OpeningState.covering) 0f else 1f))
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { page ->
            val (art, text) = Slides[page]
            Image(painterResource(art), text, Modifier.fillMaxSize().padding(vertical = 8.dp), contentScale = ContentScale.Fit)
        }
        Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(Slides.size) { Box(Modifier.size(9.dp).background(if (it == pager.currentPage) EntryPurple else Color(0xFFD8CCE9), CircleShape)) }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            val colors = AuthColors(dark = false)
            AuthButton(colors, "Entrar", primary = true, onClick = onSignIn)
            Spacer(Modifier.height(14.dp))
            AuthButton(colors, "Criar nova conta", primary = false, onClick = onCreate)
            TermsLine(colors, "Ao usar o app, você aceita os ", Modifier.padding(top = 16.dp, bottom = 8.dp))
        }
    }
}
