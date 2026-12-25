package olenastudy.app.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import olenastudy.app.ui.HeaderTop
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.OlenaWordmark
import olenastudy.app.ui.OpeningState

/** Primeira tela de quem não está numa conta: quatro páginas com o que o app tem, que passam sozinhas, Entrar e Criar nova conta. */
@Composable
internal fun EntryScreen(onSignIn: () -> Unit, onCreate: () -> Unit) {
    val pager = rememberPagerState { EntrySlide.entries.size }
    val reduced = LocalReduceMotion.current

    DisposableEffect(Unit) {
        OpeningState.entryShown = true
        onDispose { OpeningState.entryShown = false }
    }
    // Fundo claro também no tema escuro.
    PaperSystemBars(dark = false)
    LaunchedEffect(pager.settledPage, reduced, OpeningState.covering) {
        if (reduced || OpeningState.covering) return@LaunchedEffect
        delay(7_500)
        pager.animateScrollToPage((pager.settledPage + 1) % EntrySlide.entries.size)
    }

    EntryFacets(Modifier.fillMaxSize())
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(HeaderTop))
        OlenaWordmark(Modifier.alpha(if (OpeningState.covering) 0f else 1f))
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { page ->
            EntryPage(EntrySlide.entries[page])
        }
        Row(Modifier.height(40.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(EntrySlide.entries.size) { EntryMark(it == pager.currentPage) }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            val colors = AuthColors
            AuthButton(colors, "Entrar", primary = true, onClick = onSignIn)
            Spacer(Modifier.height(14.dp))
            AuthButton(colors, "Criar nova conta", primary = false, onClick = onCreate)
            TermsLine(colors, "Ao usar o app, você aceita os ", Modifier.padding(top = 16.dp, bottom = 8.dp))
        }
    }
}
