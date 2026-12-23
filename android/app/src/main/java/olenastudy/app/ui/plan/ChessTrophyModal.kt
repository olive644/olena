package olenastudy.app.ui.plan

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import olenastudy.app.domain.chess.ChessRank
import olenastudy.app.domain.chess.ChessRanks
import olenastudy.app.domain.chess.ChessWinTiers
import olenastudy.app.domain.chess.OlenaXpTiers
import olenastudy.app.domain.chess.TrophyShow
import olenastudy.app.sound.CuePlayer
import olenastudy.app.sound.TrophySounds
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle

/** Um troféu recém-ganho: um rank novo, uma etapa nova de vitórias ou uma Olena nova pelo XP de todas as práticas. */
internal sealed interface EarnedTrophy {
    data class Rank(val rank: ChessRank) : EarnedTrophy
    data class Wins(val tier: Int) : EarnedTrophy
    data class Olena(val tier: Int) : EarnedTrophy
}

/**
 * Quando a tela abre, vê se há troféus que a pessoa ainda não viu (rank, vitórias, Olena) e apresenta um depois do outro. Na primeira
 * vez só anota onde a pessoa está, sem avisar do que já tinha. [olenaTier] é nulo sem conta (sem XP da conta não há Olena).
 */
@Composable
internal fun TrophyEarnedHost(store: ChessIslandStore, elo: Int, wins: Int, olenaTier: Int?, player: CuePlayer?) {
    var queue by remember { mutableStateOf<List<EarnedTrophy>>(emptyList()) }
    LaunchedEffect(elo, wins, olenaTier) {
        val fresh = store.claimTrophies(ChessRanks.of(elo).id, ChessWinTiers.tier(wins), olenaTier)
        if (fresh.isNotEmpty()) queue = queue + fresh
    }
    queue.firstOrNull()?.let { trophy -> key(trophy) { TrophyEarnedDialog(trophy, player) { queue = queue.drop(1) } } }
}

/** O título, o nome e a frase da apresentação. */
internal fun trophyWords(trophy: EarnedTrophy): Triple<String, String, String> {
    fun olena(tier: Int) = "olena de ${OlenaTierNames.getOrElse(tier - 1) { "ouro" }}"
    return when (trophy) {
        is EarnedTrophy.Rank -> Triple("rank novo", trophy.rank.name.lowercase(), "Você chegou a ${trophy.rank.minElo} de Elo no xadrez.")
        is EarnedTrophy.Wins -> Triple("vitórias", olena(trophy.tier), "Suas vitórias contra a Olena abriram uma etapa nova.")
        is EarnedTrophy.Olena -> Triple("olena nova", olena(trophy.tier), "Você passou de ${java.text.NumberFormat.getIntegerInstance(java.util.Locale("pt", "BR")).format(OlenaXpTiers.thresholds.getOrElse(trophy.tier - 1) { 0 })} de XP nas práticas.")
    }
}

/**
 * A apresentação de um troféu novo, na tela inteira (ver ChessTrophyShow.kt). O som é preparado antes e começa no mesmo quadro que a
 * imagem. Tocar na tela durante a chegada pula para o fim; Continuar guarda o troféu na estante. Com "Reduzir movimento" aparece
 * direto o quadro final, com um acorde curto.
 */
@Composable
internal fun TrophyEarnedDialog(
    trophy: EarnedTrophy, player: CuePlayer?, words: Triple<String, String, String> = trophyWords(trophy), button: String = "Guardar na estante", onDone: () -> Unit,
) {
    val reduce = LocalReduceMotion.current
    val settled = trophySettled(trophy)
    var time by remember { mutableFloatStateOf(if (reduce) settled else 0f) }
    var skip by remember { mutableFloatStateOf(0f) }
    var leaving by remember { mutableStateOf(false) }
    var exit by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val extras = trophyExtras(trophy).size
        val name = if (reduce) "trophy-still" else "trophy-$trophy"
        val render = {
            when {
                reduce -> TrophySounds.still()
                trophy is EarnedTrophy.Rank -> TrophySounds.rank(trophy.rank.id, extras)
                else -> TrophySounds.olena((trophy as? EarnedTrophy.Olena)?.tier ?: (trophy as EarnedTrophy.Wins).tier, extras)
            }
        }
        if (player != null) {
            // As preferências de som chegam um instante depois da tela.
            withTimeoutOrNull(700) { snapshotFlow { player.ready }.first { it } }
            withContext(Dispatchers.Default) { player.prepare(name, render); player.prepare("trophy-shelve", TrophySounds::shelve) }
            player.play(name, render)
        }
        if (reduce) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) withFrameNanos { time = (it - start) / 1_000_000_000f + skip }
    }
    LaunchedEffect(leaving) {
        if (!leaving) return@LaunchedEffect
        if (!reduce) {
            player?.play("trophy-shelve", TrophySounds::shelve)
            val start = withFrameNanos { it }
            while (exit < 1f) withFrameNanos { exit = ((it - start) / 1_000_000_000f / TrophyShow.EXIT).coerceAtMost(1f) }
        }
        onDone()
    }
    Dialog(onDismissRequest = { leaving = true }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(
            Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, enabled = time < settled, onClickLabel = "Pular a animação") {
                skip += (settled - time).coerceAtLeast(0f)
            },
        ) {
            // O botão só vale depois de aparecer; antes disso o toque nele também pula a chegada.
            TrophyEarnedContent(trophy, { time }, { exit }, words, button) { if (time < trophyHit(trophy) + 1f) skip += settled - time else leaving = true }
        }
    }
}

/** A cena com o texto e o botão, sem a janela em volta (também usada nas imagens de teste). */
@Composable
internal fun TrophyEarnedContent(trophy: EarnedTrophy, time: () -> Float, exit: () -> Float,
    words: Triple<String, String, String> = trophyWords(trophy), button: String = "Guardar na estante", onContinue: () -> Unit,
) {
    val (title, name, line) = words
    val hit = trophyHit(trophy)
    BoxWithConstraints(Modifier.fillMaxSize().semantics { liveRegion = LiveRegionMode.Polite; contentDescription = "$title: $name" }) {
        Canvas(Modifier.fillMaxSize()) { drawTrophyShow(trophy, time(), exit(), title, name) }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 28.dp).padding(bottom = maxHeight * .07f).graphicsLayer {
                val k = ((time() - hit - .95f) / .35f).coerceIn(0f, 1f)
                alpha = k * (1f - exit() * 3f).coerceIn(0f, 1f)
                translationY = (1f - k) * (1f - k) * 40.dp.toPx()
            },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(line, color = Color(0xFFE9DFF5), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
            PaperButton(button, onContinue, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
        }
    }
}
