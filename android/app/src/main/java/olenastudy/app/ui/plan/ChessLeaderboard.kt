package olenastudy.app.ui.plan

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import olenastudy.app.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import olenastudy.app.data.account.Leaderboard
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.AvatarView
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.screens.LocalAccountRuntime
import olenastudy.app.ui.screens.personAvatarFor
import olenastudy.app.ui.screens.AccountPublicProfileDialog
import olenastudy.app.ui.screens.profileAction
import olenastudy.app.domain.profile.AvatarFraming

/** O que a lista do ranking global mostra. */
internal sealed interface BoardState {
    data object SignedOut : BoardState
    data object Loading : BoardState
    data object Failed : BoardState
    data class Ready(val data: Leaderboard) : BoardState
}

/**
 * O ranking global de [board] (\`practice\`: XP de todas as práticas, \`chess\`: só xadrez): os 10 primeiros, entre as pessoas que deixam o
 * perfil público. Sem conta não há ranking; com falha, [retry] tenta de novo.
 */
@Composable
internal fun LeaderboardSection(board: String, ownUsername: String?, ownAvatar: olenastudy.app.domain.profile.AvatarComposition?) {
    val colors = OlenaTheme.colors
    val runtime = LocalAccountRuntime.current
    var attempt by remember { mutableIntStateOf(0) }
    var state by remember(board) { mutableStateOf<BoardState>(if (runtime == null) BoardState.SignedOut else BoardState.Loading) }
    LaunchedEffect(board, attempt, runtime) {
        if (runtime == null) { state = BoardState.SignedOut; return@LaunchedEffect }
        state = BoardState.Loading
        state = when (val result = runtime.leaderboard(board)) {
            is AccountResult.Ok -> BoardState.Ready(result.value)
            is AccountResult.Err -> BoardState.Failed
        }
    }
    var visiting by remember { mutableStateOf<String?>(null) }
    visiting?.let { username -> AccountPublicProfileDialog(username, onDismiss = { visiting = null }, onBack = { visiting = null }) }
    val title = if (board == "chess") "top 10 xadrez" else "top 10 olenas"
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Lettering(title, colors.text, colors.muted.copy(alpha = .35f), 26.dp, Modifier.fillMaxWidth(), Alignment.CenterStart)
        Text(
            if (board == "chess") "Quem mais ganhou XP jogando xadrez." else "Quem mais ganhou XP em todas as práticas.",
            color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp,
        )
        when (val s = state) {
            BoardState.SignedOut -> Note("Entre na conta para ver o ranking e aparecer nele.")
            BoardState.Loading -> Note("Carregando o ranking...")
            BoardState.Failed -> {
                Note("Não deu para carregar o ranking agora.")
                PaperButton("Tentar de novo", { attempt++ }, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet)
            }
            is BoardState.Ready -> {
                if (s.data.entries.isEmpty()) Note("Ninguém apareceu ainda. Deixe o perfil público e jogue para abrir o ranking.")
                s.data.entries.forEach { entry ->
                    val mine = entry.username == ownUsername
                    Row(
                        Modifier.fillMaxWidth().paperPlate(if (mine) colors.lavender else colors.soft, edge = if (mine) colors.lineStrong else colors.line)
                            .profileAction(onClick = { visiting = entry.username })
                            .padding(start = 10.dp, end = 12.dp, top = 8.dp, bottom = 12.dp)
                            .semantics(mergeDescendants = true) { contentDescription = "${entry.rank}º lugar, ${entry.name}, ${entry.xp} de XP${if (mine) ", você" else ""}. Ver perfil" },
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (entry.rank <= 3) PodiumMedal(entry.rank, 48.dp)
                        else Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                            Lettering(entry.rank.toString(), colors.muted, colors.muted.copy(alpha = .25f), 24.dp, Modifier.width(40.dp).height(24.dp), Alignment.Center)
                        }
                        Box(Modifier.size(44.dp)) { AvatarView(personAvatarFor(entry.username, ownUsername, ownAvatar, entry.avatar), Modifier.size(44.dp), AvatarFraming.Bust) }
                        Column(Modifier.weight(1f)) {
                            Text(entry.name, color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1)
                            Text("@${entry.username}", color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                        }
                        Image(painterResource(R.drawable.ic_profile_xp_star), null, Modifier.size(20.dp))
                        Text(entry.xp.toString(), color = Color(0xFF6D28D9), fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 16.sp)
                    }
                }
                val rank = s.data.mineRank
                if (rank != null && rank > s.data.entries.size) Note("Você está em ${rank}º, com ${s.data.mineXp ?: 0} de XP.")
                else if (rank == null && s.data.entries.isNotEmpty()) Note("Você ainda não aparece aqui: deixe o perfil público e jogue para entrar no ranking.")
            }
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(text, color = OlenaTheme.colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp)
}

/** O XP total da conta (ilhas, estradas e tudo que rende XP), ou nulo sem conta ou antes de carregar. */
@Composable
internal fun rememberPracticeXpTotal(): Long? {
    val runtime = LocalAccountRuntime.current ?: return null
    val snapshot = runtime.snapshot.collectAsStateWithLifecycle().value
    return (((snapshot as? olenastudy.app.data.account.Loadable.Ready)?.value)?.xp as? AccountResult.Ok)?.value?.total
}
