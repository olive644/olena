package olenastudy.app.ui.plan

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import olenastudy.app.R
import olenastudy.app.data.account.LeagueEntry
import olenastudy.app.data.account.LeagueMove
import olenastudy.app.data.account.LeagueResult
import olenastudy.app.data.account.Loadable
import olenastudy.app.data.account.OlenaLeague
import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.domain.profile.AvatarComposition
import olenastudy.app.domain.profile.AvatarFraming
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.AvatarView
import olenastudy.app.ui.components.HelenaLoading
import olenastudy.app.ui.components.LocalOwnAvatar
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.screens.LocalAccountRuntime
import olenastudy.app.ui.screens.personAvatarFor
import olenastudy.app.ui.screens.AccountPublicProfileDialog
import olenastudy.app.ui.screens.profileAction
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val PLACES = 10
private val Rising = Color(0xFF1FA463)
private val Falling = Color(0xFFE23D55)

/** O que a aba Ranking mostra. */
internal sealed interface LeagueState {
    data object Loading : LeagueState
    data object SignedOut : LeagueState
    data object Hidden : LeagueState
    data object Failed : LeagueState
    data class Ready(val league: OlenaLeague) : LeagueState
}

/**
 * A aba Ranking: a liga semanal da Olena em que a pessoa está, e só ela. São 10 lugares; os três primeiros ganham medalha e sobem para a
 * Olena seguinte, e os lugares 8, 9 e 10 descem para a anterior. Na primeira visita depois da virada, o resultado da semana aparece.
 */
@Composable
internal fun LeagueScreen(player: olenastudy.app.sound.CuePlayer?) {
    val view = rememberLeague()
    LeagueContent(view.state, view.username, LocalOwnAvatar.current, onRetry = view.retry)
    val username = view.username
    val last = (view.state as? LeagueState.Ready)?.league?.last
    if (username != null && last != null) {
        val context = LocalContext.current
        val seen = remember(context) { context.getSharedPreferences("olena-league", Context.MODE_PRIVATE) }
        var shown by remember(username, last.week) { mutableStateOf(seen.getInt(username, -1) >= last.week) }
        if (!shown) LeagueResultDialog(last, player) { seen.edit().putInt(username, last.week).apply(); shown = true }
    }
}

private class LeagueView(val state: LeagueState, val username: String?, val retry: () -> Unit)

/** Lê a liga desta conta e relê quando o XP muda. */
@Composable
private fun rememberLeague(): LeagueView {
    val runtime = LocalAccountRuntime.current
    val snapshot = runtime?.snapshot?.collectAsStateWithLifecycle()?.value
    val profile = ((snapshot as? Loadable.Ready)?.value?.profile as? AccountResult.Ok)?.value
    val practiceXp = rememberPracticeXpTotal()
    var state by remember { mutableStateOf<LeagueState>(LeagueState.Loading) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(runtime) { runtime?.refresh() }
    LaunchedEffect(runtime, profile?.username, profile?.shared, practiceXp, attempt) {
        if (runtime == null) { state = LeagueState.SignedOut; return@LaunchedEffect }
        val loaded = when (val result = runtime.league()) {
            is AccountResult.Err -> if (result.failure == AccountFailure.NotSignedIn || result.failure == AccountFailure.SessionExpired) LeagueState.SignedOut else LeagueState.Failed
            is AccountResult.Ok -> when {
                result.value != null -> LeagueState.Ready(result.value)
                profile?.shared == false -> LeagueState.Hidden
                // Conta pública que ainda não ganhou XP nenhum: a primeira liga aparece vazia, esperando por ela.
                practiceXp != null -> LeagueState.Ready(OlenaLeague(1, 0L, 3, 0, emptyList(), null, 0L, null))
                else -> LeagueState.Loading
            }
        }
        // Uma falha ao atualizar não apaga o ranking que já estava na tela.
        if (loaded != LeagueState.Failed || state !is LeagueState.Ready) state = loaded
    }
    return LeagueView(state, profile?.username) { state = LeagueState.Loading; attempt++ }
}

private const val HIDDEN_TEXT = "Seu perfil está privado. Deixe o perfil público para entrar no ranking: as pessoas da sua sala veem seu nome, seu @ e o XP da semana."

/** O mesmo ranking da semana dentro da estante das Olenas: a sala da sua Olena, com cada pessoa aberta ao toque. */
@Composable
internal fun LeagueSection() {
    val view = rememberLeague()
    LeagueSectionContent(view.state, view.username, LocalOwnAvatar.current, onRetry = view.retry)
}

@Composable
internal fun LeagueSectionContent(state: LeagueState, ownUsername: String?, ownAvatar: AvatarComposition?, now: Long? = null, onRetry: () -> Unit = {}) {
    val colors = OlenaTheme.colors
    @Composable fun note(text: String) = Text(text, color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Lettering("ranking da semana", colors.text, colors.muted.copy(alpha = .35f), 26.dp, Modifier.weight(1f).semantics { heading() }, Alignment.CenterStart)
            if (state is LeagueState.Ready && state.league.endsAt > 0L) Countdown(state.league.endsAt, now)
        }
        when (state) {
            LeagueState.Loading -> note("Carregando o ranking...")
            LeagueState.SignedOut -> note("Entre na sua conta para disputar o ranking da sua Olena.")
            LeagueState.Hidden -> note(HIDDEN_TEXT)
            LeagueState.Failed -> { note("Não deu para abrir o ranking agora."); PaperButton("Tentar de novo", onRetry, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet) }
            is LeagueState.Ready -> {
                note("Olena de ${OlenaTierNames[state.league.tier - 1]}. ${standing(state.league)}")
                Places(state.league, ownUsername, ownAvatar)
            }
        }
    }
}

/** A tela sem a conta por trás (também usada nas imagens de teste). */
@Composable
internal fun LeagueContent(state: LeagueState, ownUsername: String?, ownAvatar: AvatarComposition?, now: Long? = null, onRetry: () -> Unit = {}) {
    val colors = OlenaTheme.colors
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().height(60.dp), verticalAlignment = Alignment.CenterVertically) {
            Lettering("ranking", colors.text, colors.muted.copy(alpha = .35f), 38.dp, Modifier.weight(1f).semantics { heading() }, Alignment.CenterStart)
            if (state is LeagueState.Ready && state.league.endsAt > 0L) Countdown(state.league.endsAt, now)
        }
        when (state) {
            LeagueState.Loading -> HelenaLoading("Abrindo o ranking…", Modifier.fillMaxSize())
            LeagueState.SignedOut -> Message("Entre na sua conta para disputar o ranking da sua Olena.")
            LeagueState.Hidden -> Message(HIDDEN_TEXT)
            LeagueState.Failed -> Message("Não deu para abrir o ranking agora.") { PaperButton("Tentar de novo", onRetry, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet) }
            is LeagueState.Ready -> Board(state.league, ownUsername, ownAvatar)
        }
    }
}

@Composable
private fun Message(text: String, action: @Composable () -> Unit = {}) {
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
        WinsTrophy(1, 140.dp)
        Text(text, color = OlenaTheme.colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 24.sp, textAlign = TextAlign.Center)
        action()
    }
}

/** Quanto falta para a semana virar: "3d 4h", "4h 12m" ou "8m". */
internal fun leagueCountdown(left: Long): String {
    val minutes = (left.coerceAtLeast(0L) + 59_999L) / 60_000L
    return when {
        minutes >= 1440 -> "${minutes / 1440}d ${minutes % 1440 / 60}h"
        minutes >= 60 -> "${minutes / 60}h ${minutes % 60}m"
        else -> "${minutes}m"
    }
}

@Composable
private fun Countdown(endsAt: Long, fixed: Long?) {
    val colors = OlenaTheme.colors
    var now by remember { mutableLongStateOf(fixed ?: System.currentTimeMillis()) }
    if (fixed == null) LaunchedEffect(endsAt) { while (true) { now = System.currentTimeMillis(); delay(30_000) } }
    val left = leagueCountdown(endsAt - now)
    Column(Modifier.semantics(mergeDescendants = true) { contentDescription = "A semana termina em $left" }, horizontalAlignment = Alignment.End) {
        Text("termina em", color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Lettering(left, colors.text, colors.muted.copy(alpha = .3f), 20.dp, Modifier.width((left.length * 12 + 4).dp).height(20.dp), Alignment.CenterEnd)
    }
}

@Composable
private fun Board(league: OlenaLeague, ownUsername: String?, ownAvatar: AvatarComposition?) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LeagueStage(league.tier)
        Text(
            standing(league), Modifier.fillMaxWidth().padding(vertical = 4.dp), color = OlenaTheme.colors.text, fontFamily = ManropeFamily,
            fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center,
        )
        Places(league, ownUsername, ownAvatar)
        Text(
            "Vale o XP que você ganha em qualquer prática até domingo. Descer de ranking não tira nenhum troféu seu.",
            Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 20.dp), color = OlenaTheme.colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold,
            fontSize = 13.sp, lineHeight = 19.sp, textAlign = TextAlign.Center,
        )
    }
}

/** Os 10 lugares com as zonas. O toque numa pessoa abre o perfil dela. */
@Composable
private fun Places(league: OlenaLeague, ownUsername: String?, ownAvatar: AvatarComposition?) {
    val byRank = league.entries.associateBy { it.rank }
    var visiting by remember { mutableStateOf<String?>(null) }
    visiting?.let { username -> AccountPublicProfileDialog(username, onDismiss = { visiting = null }, onBack = { visiting = null }) }
    if (league.promoteTo > 0) ZoneTitle("zona de promoção", up = true)
    for (rank in 1..PLACES) {
        if (league.demoteFrom == rank) ZoneTitle("zona de rebaixamento", up = false)
        val zone = when {
            rank <= league.promoteTo -> Rising
            league.demoteFrom in 1..rank -> Falling
            else -> null
        }
        Place(rank, byRank[rank], zone, ownUsername, ownAvatar) { visiting = it }
        if (rank == league.promoteTo) Spacer(Modifier.height(6.dp))
    }
}

/** A frase com a situação de quem está olhando. */
internal fun standing(league: OlenaLeague): String {
    val rank = league.mineRank ?: return "Ganhe XP em qualquer prática para entrar na disputa desta semana."
    val toRise = league.entries.firstOrNull { it.rank == league.promoteTo }?.xp
    return when {
        league.mineXp == 0L -> "Você está em ${rank}º. Ganhe XP para disputar a subida."
        rank <= league.promoteTo -> "Você está em ${rank}º, na zona de promoção."
        league.demoteFrom in 1..rank -> "Você está em ${rank}º, na zona de rebaixamento."
        league.promoteTo > 0 && toRise != null -> "Você está em ${rank}º. Faltam ${toRise - league.mineXp + 1} de XP para a zona de promoção."
        else -> "Você está em ${rank}º."
    }
}

/**
 * O palco: a Olena desta liga na prateleira, com raios de papel girando devagar na cor dela, a de baixo à esquerda e a de cima, ainda de
 * pedra, à direita.
 */
@Composable
private fun LeagueStage(tier: Int) {
    val reduce = LocalReduceMotion.current
    val turn = if (reduce) 0f else rememberInfiniteTransition(label = "raios").animateFloat(0f, 30f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "giro").value
    val glow = remember(tier) { olenaGlow(tier) }
    val name = OlenaTierNames[tier - 1]
    Box(Modifier.fillMaxWidth().height(222.dp).clip(RoundedCornerShape(8.dp, 20.dp, 10.dp, 18.dp)).semantics(mergeDescendants = true) { contentDescription = "Ranking da Olena de $name" }) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(glow.first)
            val c = Offset(size.width / 2f, 92.dp.toPx())
            val r = size.width
            for (i in 0 until 12) {
                val a = (i * 30f - 8f + turn) * PI.toFloat() / 180f
                val b = a + 15f * PI.toFloat() / 180f
                drawPath(Path().apply { moveTo(c.x, c.y); lineTo(c.x + cos(a) * r, c.y + sin(a) * r); lineTo(c.x + cos(b) * r, c.y + sin(b) * r); close() }, glow.second)
            }
            val top = 162.dp.toPx()
            val front = 176.dp.toPx()
            drawRect(Color(0xFFF8F0DE), Offset(0f, top), Size(size.width, front - top))
            drawRect(Color(0xFFC9B797), Offset(0f, front), Size(size.width, size.height - front))
            drawRect(Color(0xFFD9C9A8), Offset(0f, front), Size(size.width / 2f, size.height - front))
            drawRect(Color(0xFFA8956F), Offset(0f, size.height - 4.dp.toPx()), Size(size.width, 4.dp.toPx()))
        }
        if (tier > 1) WinsTrophy(tier - 1, 68.dp, Modifier.align(Alignment.TopStart).padding(start = 20.dp).offset(y = 104.dp).alpha(.85f), still = true)
        if (tier < OlenaTierNames.size) WinsTrophy(0, 68.dp, Modifier.align(Alignment.TopEnd).padding(end = 20.dp).offset(y = 104.dp).alpha(.85f), still = true)
        WinsTrophy(tier, 152.dp, Modifier.align(Alignment.TopCenter).offset(y = 24.dp))
        Lettering("olena de $name", Color(0xFF4B2373), Color(0xFFF8F0DE), 26.dp, Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp).height(26.dp), Alignment.Center)
    }
}

/** O nome da zona com três setas de papel que andam para cima ou para baixo. */
@Composable
internal fun ZoneTitle(text: String, up: Boolean) {
    val reduce = LocalReduceMotion.current
    val color = if (up) Rising else Falling
    val beat = if (reduce) -1f else rememberInfiniteTransition(label = "setas").animateFloat(0f, 1f, infiniteRepeatable(tween(1500, easing = LinearEasing)), label = "passo").value
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp).semantics(mergeDescendants = true) { contentDescription = text; heading() }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Canvas(Modifier.size(22.dp, 26.dp)) {
            val h = size.height / 3.4f
            for (i in 0 until 3) {
                // A luz passa de uma seta para a outra, no sentido do movimento.
                val order = if (up) 2 - i else i
                val lit = if (beat < 0f) 1f else (1f - kotlin.math.abs(beat * 4f - order - .5f)).coerceIn(0f, 1f) * .6f + .4f
                val y = i * h * 1.15f + (if (beat < 0f) 0f else (lit - .4f) * h * (if (up) -.35f else .35f))
                chevron(y + 2.dp.toPx(), h, up, lerp(color, Color.Black, .3f).copy(alpha = lit))
                chevron(y, h, up, color.copy(alpha = lit))
            }
        }
        Lettering(text, color, color.copy(alpha = .22f), 20.dp, Modifier.weight(1f).height(20.dp), Alignment.CenterStart)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.chevron(y: Float, h: Float, up: Boolean, color: Color) {
    val w = size.width
    val tip = if (up) y else y + h
    val foot = if (up) y + h * .6f else y + h * .4f
    val thick = if (up) h * .5f else -h * .5f
    drawPath(Path().apply { moveTo(0f, foot); lineTo(w / 2f, tip); lineTo(w, foot); lineTo(w, foot + thick); lineTo(w / 2f, tip + thick); lineTo(0f, foot + thick); close() }, color)
}

private val Arrive = CubicBezierEasing(.2f, .9f, .25f, 1.15f)

/** Um dos 10 lugares: medalha nos três primeiros, a cor da zona no papel e o XP contando ao chegar. Lugar sem ninguém fica livre. */
@Composable
internal fun Place(rank: Int, entry: LeagueEntry?, zone: Color?, ownUsername: String?, ownAvatar: AvatarComposition?, onVisit: (String) -> Unit) {
    val colors = OlenaTheme.colors
    val reduce = LocalReduceMotion.current
    val mine = entry != null && entry.username == ownUsername
    val arrive = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduce) { delay(rank * 55L); arrive.animateTo(1f, tween(420, easing = Arrive)) } }
    val base = when {
        mine -> colors.lavender
        zone != null -> lerp(colors.soft, zone, if (colors.isDark) .22f else .13f)
        else -> colors.soft
    }
    val spoken = if (entry == null) "${rank}º lugar, livre" else "${rank}º lugar, ${entry.name}, ${entry.xp} de XP na semana${if (mine) ", você" else ""}. Ver perfil"
    Row(
        Modifier.fillMaxWidth()
            .graphicsLayer { val k = arrive.value; alpha = k.coerceIn(0f, 1f) * (if (entry == null) .6f else 1f); translationX = (1f - k) * 46.dp.toPx(); rotationZ = (1f - k) * 2f }
            .paperPlate(base, edge = if (mine) colors.lineStrong else if (zone != null) lerp(base, zone, .45f) else colors.line)
            .then(if (entry != null) Modifier.profileAction(onClick = { onVisit(entry.username) }) else Modifier)
            .semantics(mergeDescendants = true) { contentDescription = spoken }
            .padding(start = 10.dp, end = 12.dp, top = 6.dp, bottom = 10.dp).height(if (entry == null && rank > 3) 30.dp else 48.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (rank <= 3) Medal(rank, awarded = entry != null)
        else Box(Modifier.size(46.dp, 30.dp), contentAlignment = Alignment.Center) {
            Lettering("$rank", if (zone != null) lerp(zone, colors.text, .25f) else colors.muted, colors.muted.copy(alpha = .25f), 24.dp, Modifier.fillMaxWidth().height(24.dp), Alignment.Center)
        }
        if (entry == null) {
            Text("Lugar livre", Modifier.weight(1f), color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            return@Row
        }
        Box(Modifier.size(44.dp)) { AvatarView(personAvatarFor(entry.username, ownUsername, ownAvatar, entry.avatar), Modifier.size(44.dp), AvatarFraming.Bust) }
        Column(Modifier.weight(1f)) {
            Text(if (mine) "Você" else entry.name, color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("@${entry.username}", color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val xp = shortXp((entry.xp * arrive.value.coerceIn(0f, 1f)).toLong())
        Image(painterResource(R.drawable.ic_profile_xp_star), null, Modifier.size(22.dp))
        Lettering(xp, colors.text, colors.muted.copy(alpha = .3f), 20.dp, Modifier.width((xp.length * 12 + 4).dp).height(20.dp), Alignment.CenterEnd)
    }
}

/** A medalha do pódio: a de ouro balança e solta faíscas, a de prata balança menos e a de bronze só respira. Sem dono, fica apagada. */
@Composable
private fun Medal(rank: Int, awarded: Boolean, size: Dp = 46.dp) {
    if (!awarded || LocalReduceMotion.current) { PodiumMedal(rank, size, Modifier.alpha(if (awarded) 1f else .35f)); return }
    val wave by rememberInfiniteTransition(label = "medalha").animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(2200 + rank * 400, easing = LinearEasing)), label = "balanço")
    Box(Modifier.size(size)) {
        PodiumMedal(rank, size, Modifier.graphicsLayer {
            rotationZ = when (rank) { 1 -> 7f; 2 -> 4f; else -> 0f } * sin(wave)
            val s = 1f + .05f * sin(wave * (if (rank == 3) 1f else 2f)); scaleX = s; scaleY = s
        })
        if (rank == 1) Canvas(Modifier.fillMaxSize()) {
            for (i in 0 until 3) {
                val k = (sin(wave + i * 2.1f)).coerceAtLeast(0f)
                val c = Offset(this.size.width * listOf(.12f, .92f, .8f)[i], this.size.height * listOf(.3f, .16f, .84f)[i])
                val s = this.size.width * .11f * k
                drawPath(Path().apply { moveTo(c.x, c.y - s); lineTo(c.x + s * .3f, c.y - s * .3f); lineTo(c.x + s, c.y); lineTo(c.x + s * .3f, c.y + s * .3f); lineTo(c.x, c.y + s); lineTo(c.x - s * .3f, c.y + s * .3f); lineTo(c.x - s, c.y); lineTo(c.x - s * .3f, c.y - s * .3f); close() }, Color(0xFFFFF0A1))
            }
        }
    }
}

/** O resultado da semana: a subida usa a mesma apresentação das Olenas novas; a descida e a permanência são um aviso curto. */
@Composable
private fun LeagueResultDialog(result: LeagueResult, player: olenastudy.app.sound.CuePlayer?, onDone: () -> Unit) {
    if (result.move == LeagueMove.Up) {
        val tier = (result.tier + 1).coerceAtMost(OlenaTierNames.size)
        TrophyEarnedDialog(
            olenastudy.app.ui.plan.EarnedTrophy.Olena(tier), player,
            words = Triple("você subiu", "olena de ${OlenaTierNames[tier - 1]}", "Você terminou a semana em ${result.rank}º e subiu para este ranking."),
            button = "Ver meu ranking", onDone = onDone,
        )
    } else Dialog(onDismissRequest = onDone) { LeagueResultCard(result, onDone) }
}

@Composable
internal fun LeagueResultCard(result: LeagueResult, onDone: () -> Unit) {
    val colors = OlenaTheme.colors
    val reduce = LocalReduceMotion.current
    val down = result.move == LeagueMove.Down
    val tier = if (down) (result.tier - 1).coerceAtLeast(1) else result.tier
    // Na descida, a Olena de cima escorrega para fora da prateleira e a de baixo assume o lugar.
    val t = remember { Animatable(if (reduce || !down) 1f else 0f) }
    LaunchedEffect(Unit) { if (t.value < 1f) { delay(350); t.animateTo(1f, tween(1100, easing = LinearEasing)) } }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp, 22.dp, 10.dp, 20.dp)).background(colors.page).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Lettering(if (down) "você desceu" else "você ficou", if (down) Falling else colors.text, colors.muted.copy(alpha = .3f), 32.dp, Modifier.fillMaxWidth().height(32.dp), Alignment.Center)
        Box(Modifier.size(150.dp), contentAlignment = Alignment.Center) {
            val k = t.value
            if (k < .5f) WinsTrophy(result.tier, 140.dp, Modifier.graphicsLayer { val f = k * 2f; rotationZ = f * 38f; translationY = f * f * 120.dp.toPx(); alpha = 1f - f * f }, still = true)
            else WinsTrophy(tier, 140.dp, Modifier.graphicsLayer { val f = (k - .5f) * 2f; val s = .6f + .4f * Arrive.transform(f); scaleX = s; scaleY = s; alpha = f.coerceIn(0f, 1f) })
        }
        Lettering("olena de ${OlenaTierNames[tier - 1]}", colors.text, colors.muted.copy(alpha = .3f), 24.dp, Modifier.fillMaxWidth().height(24.dp), Alignment.Center)
        Text(
            "Você terminou a semana em ${result.rank}º." + if (down) " Seus troféus continuam com você." else " Os três primeiros sobem de ranking.",
            color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center,
        )
        PaperButton("Ver meu ranking", onDone, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
    }
}
