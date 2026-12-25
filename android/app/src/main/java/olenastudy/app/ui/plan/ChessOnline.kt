package olenastudy.app.ui.plan

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import olenastudy.app.R
import olenastudy.app.data.account.ChessMatchApi
import olenastudy.app.data.account.ChessRival
import olenastudy.app.data.account.MatchClock
import olenastudy.app.data.account.MatchList
import olenastudy.app.data.account.MatchReply
import olenastudy.app.data.account.MatchStatus
import olenastudy.app.data.account.OnlineMatch
import olenastudy.app.data.auth.AccountState
import olenastudy.app.domain.chess.Game
import olenastudy.app.domain.chess.Move
import olenastudy.app.domain.chess.Outcome
import olenastudy.app.domain.chess.Piece
import olenastudy.app.domain.chess.Position
import olenastudy.app.domain.profile.AvatarComposition
import olenastudy.app.domain.profile.AvatarFraming
import olenastudy.app.olenaApp
import olenastudy.app.sound.ChessSounds
import olenastudy.app.sound.CuePlayer
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.AvatarView
import olenastudy.app.ui.components.LocalOwnAvatar
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.screens.personAvatarFor
import olenastudy.app.ui.screens.profileAction

/** Refaz a partida pelos lances do servidor, ou nulo se algum não couber nas regras. */
internal fun gameFrom(moves: String): Game? {
    val game = Game()
    if (moves.isNotEmpty()) for (text in moves.split(" ")) {
        val move = game.legalMoves().firstOrNull { it.toString() == text } ?: return null
        if (!game.play(move)) return null
    }
    return game
}

/** Convites e a vez da pessoa primeiro; depois as que esperam o amigo; as terminadas no fim. */
internal fun sortMatches(matches: List<OnlineMatch>): List<OnlineMatch> = matches.sortedWith(
    compareBy<OnlineMatch> { if (it.status == MatchStatus.Done) 2 else if (it.status == MatchStatus.Playing || it.status == MatchStatus.Ready || it.status == MatchStatus.Invited && !it.invitedByMe) 0 else 1 }.thenByDescending { it.at },
)

internal fun matchStatusText(m: OnlineMatch): String = when (m.status) {
    MatchStatus.Invited -> if (m.invitedByMe) "Convite enviado. Vale por 1 dia." else "Convidou você. 10 minutos para cada um."
    MatchStatus.Ready -> "Convite aceito. Falta os dois entrarem."
    MatchStatus.Playing -> if (m.myTurn) "Sua vez. O seu relógio está correndo." else "Vez de ${m.rival.name}."
    MatchStatus.Done -> (when (m.result) { 1 -> "Você venceu"; -1 -> "Você perdeu"; else -> "Empate" }) + when (m.reason) {
        "checkmate" -> " por xeque-mate."; "resign" -> " por desistência."; "time" -> " por tempo."; "stalemate" -> " por afogamento."; "repetition" -> " por repetição."; "insufficient" -> " por falta de peças."; "fifty" -> " pela regra dos 50 lances."; "length" -> " pelo limite de lances."; else -> "."
    }
}

internal sealed interface LobbyState {
    data object SignedOut : LobbyState
    data object Loading : LobbyState
    data class Failed(val message: String) : LobbyState
    data class Ready(val list: MatchList) : LobbyState
}

/** As partidas com amigos: a lista, os convites e a partida aberta. */
@Composable
internal fun OnlineMatches(player: CuePlayer?, store: ChessIslandStore, onClose: () -> Unit) {
    val services = LocalContext.current.olenaApp.accountServices
    val api = services.chessMatches
    val account by services.session.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<LobbyState>(LobbyState.Loading) }
    var open by remember { mutableStateOf<OnlineMatch?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(attempt, account is AccountState.SignedIn) {
        if (account !is AccountState.SignedIn) { state = LobbyState.SignedOut; return@LaunchedEffect }
        val reply = api.list()
        state = reply.value?.let { list ->
            // Uma partida que acabou enquanto a pessoa estava fora também dá o XP dela, uma vez só.
            list.matches.filter { it.status == MatchStatus.Done }.forEach { store.finishOnline(it.id, it.result ?: 0, it.plies) }
            LobbyState.Ready(list.copy(matches = sortMatches(list.matches)))
        } ?: LobbyState.Failed(reply.message.orEmpty())
    }
    // Com a lista aberta, um convite novo ou um amigo na sala aparece em poucos segundos. A lista inteira só recarrega se algo mudou.
    LaunchedEffect(open == null, account is AccountState.SignedIn) {
        if (open != null || account !is AccountState.SignedIn) return@LaunchedEffect
        var before: Set<Pair<String, Long>>? = null
        while (true) {
            api.waiting().value?.let { list ->
                val now = list.map { it.id to it.at }.toSet()
                if (before != null && now != before && !busy) attempt++
                before = now
            }
            delay(10_000)
        }
    }
    fun act(call: suspend () -> MatchReply<*>) {
        if (busy) return
        busy = true
        message = null
        scope.launch {
            val reply = try { call() } finally { busy = false }
            message = reply.message
            val match = reply.value as? OnlineMatch
            if (match != null && match.status != MatchStatus.Done) open = match else attempt++
        }
    }
    val current = open
    if (current != null) key(current.id) {
        OnlineGame(current, api, player, onFinished = { store.finishOnline(it.id, it.result ?: 0, it.plies) }, onRematch = { open = null; act { api.invite(it) } }, onClose = { open = null; attempt++ })
    } else OnlineLobby(
        state, busy, message, onClose, onRetry = { state = LobbyState.Loading; attempt++ }, onOpen = { open = it },
        onAccept = { act { api.accept(it.id) } }, onDecline = { act { api.decline(it.id) } }, onInvite = { act { api.invite(it.username) } },
    )
}

@Composable
internal fun OnlineLobby(
    state: LobbyState, busy: Boolean, message: String?, onClose: () -> Unit, onRetry: () -> Unit, onOpen: (OnlineMatch) -> Unit,
    onAccept: (OnlineMatch) -> Unit, onDecline: (OnlineMatch) -> Unit, onInvite: (ChessRival) -> Unit,
) {
    val colors = OlenaTheme.colors
    ChessPage("com amigos", onClose) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (message != null) ChessNote(message)
            when (state) {
                LobbyState.SignedOut -> ChessNote("Entre na conta para jogar com amigos.")
                LobbyState.Loading -> ChessNote("Carregando as partidas...")
                is LobbyState.Failed -> {
                    ChessNote(state.message)
                    PaperButton("Tentar de novo", onRetry, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet)
                }
                is LobbyState.Ready -> {
                    state.list.matches.forEach { match ->
                        PersonRow(match.rival, matchStatusText(match), highlight = match.status == MatchStatus.Playing || match.status == MatchStatus.Ready || match.status == MatchStatus.Invited && !match.invitedByMe) {
                            when {
                                match.status == MatchStatus.Ready || match.status == MatchStatus.Invited && match.invitedByMe -> {
                                    PaperButton("Cancelar", { onDecline(match) }, Modifier.weight(1f), style = PaperButtonStyle.Quiet, enabled = !busy)
                                    PaperButton("Entrar", { onOpen(match) }, Modifier.weight(1f), style = PaperButtonStyle.Accent, enabled = !busy)
                                }
                                match.status == MatchStatus.Invited -> {
                                    PaperButton("Recusar", { onDecline(match) }, Modifier.weight(1f), style = PaperButtonStyle.Quiet, enabled = !busy)
                                    PaperButton("Aceitar", { onAccept(match) }, Modifier.weight(1f), style = PaperButtonStyle.Accent, enabled = !busy)
                                }
                                else -> PaperButton(if (match.status == MatchStatus.Playing) "Voltar para a partida" else "Ver a partida", { onOpen(match) }, Modifier.weight(1f), style = if (match.status == MatchStatus.Playing) PaperButtonStyle.Accent else PaperButtonStyle.Quiet, enabled = !busy)
                            }
                        }
                    }
                    val playing = state.list.matches.filter { it.status != MatchStatus.Done }.map { it.rival.username }.toSet()
                    val free = state.list.friends.filter { it.username !in playing }
                    Lettering("convidar", colors.text, colors.muted.copy(alpha = .35f), 24.dp, Modifier.fillMaxWidth())
                    if (state.list.friends.isEmpty()) ChessNote("Para convidar alguém, vocês precisam seguir um ao outro. Procure a pessoa na aba de amigos do perfil.")
                    else if (free.isEmpty()) ChessNote("Você já tem uma partida aberta com cada amigo.")
                    free.forEach { friend -> PersonRow(friend, "@${friend.username}", highlight = false) { PaperButton("Convidar", { onInvite(friend) }, Modifier.weight(1f), style = PaperButtonStyle.Accent, enabled = !busy) } }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun RivalAvatar(rival: ChessRival, size: androidx.compose.ui.unit.Dp) {
    Box(Modifier.size(size)) { AvatarView(personAvatarFor(rival.username, null, null, rival.avatar), Modifier.size(size), AvatarFraming.Bust) }
}

@Composable
private fun PersonRow(person: ChessRival, status: String, highlight: Boolean, actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    val colors = OlenaTheme.colors
    Column(
        Modifier.fillMaxWidth().paperPlate(if (highlight) colors.lavender else colors.soft, edge = if (highlight) colors.lineStrong else colors.line).padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RivalAvatar(person, 52.dp)
            Column(Modifier.weight(1f)) {
                Text(person.name, color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                ChessNote(status)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
    }
}

/**
 * Uma partida com amigo. Cada um vê o tabuleiro do seu lado. O lance aparece na hora e vai para o servidor; se não chegar lá, a peça
 * volta. São dez minutos para cada um, e o relógio que vale é o do servidor. Ele só começa quando os dois estão na tela: antes disso, a
 * tela é uma sala de espera. Na vez do amigo o app consulta a cada 2 segundos.
 */
@Composable
internal fun OnlineGame(initial: OnlineMatch, api: ChessMatchApi?, player: CuePlayer?, onFinished: (OnlineMatch) -> Int, onRematch: (String) -> Unit, onClose: () -> Unit, showEnd: Boolean = initial.status != MatchStatus.Done) {
    val colors = OlenaTheme.colors
    val reduce = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current
    val motion = remember { BoardMotion(scope).also { it.flipped = !initial.white } }
    PrepareBoardSounds(player)
    var match by remember { mutableStateOf(initial) }
    var game by remember { mutableStateOf(gameFrom(initial.moves) ?: Game()) }
    var tick by remember { mutableIntStateOf(0) }
    var picked by remember { mutableIntStateOf(-1) }
    var promoting by remember { mutableStateOf<List<Move>?>(null) }
    var sending by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var gained by remember { mutableIntStateOf(0) }
    var sharing by remember { mutableStateOf(false) }
    var lost by remember { mutableStateOf<String?>(null) }
    var clock by remember { mutableStateOf(initial.clock) }
    val done = match.status == MatchStatus.Done
    val waiting = match.status == MatchStatus.Invited || match.status == MatchStatus.Ready
    val position: Position = remember(game, tick) { game.position }
    val legal = remember(game, tick) { game.legalMoves() }
    val myTurn = match.status == MatchStatus.Playing && position.whiteToMove == match.white && !sending
    val targets = remember(game, tick, picked) { legal.filter { it.from == picked }.map { it.to }.toSet() }

    suspend fun show(move: Move, release: Offset? = null) {
        moving = true
        try {
            val before = game.position.board.copyOf()
            playMoveSound(player, before, move, dropped = release != null, reduce = reduce)
            motion.animate(before, move, reduce, release)
            game.play(move)
            tick++
            if (game.position.inCheck() && game.outcome() == Outcome.Playing) player?.play("chess-check", ChessSounds::check)
        } finally { moving = false }
    }

    /** Leva a tela ao que o servidor tem: anima os lances novos ou, se a história for outra, refaz o tabuleiro. */
    suspend fun follow(fresh: OnlineMatch) {
        clock = fresh.clock
        val mine = game.moves.joinToString(" ")
        if (fresh.moves == mine) { match = fresh; return }
        if (fresh.moves.startsWith(mine)) for (text in fresh.moves.removePrefix(mine).trim().split(" ")) {
            show(game.legalMoves().firstOrNull { it.toString() == text } ?: break)
        }
        if (game.moves.joinToString(" ") != fresh.moves) gameFrom(fresh.moves)?.let { motion.cancel(); game = it; tick++ }
        match = fresh
    }

    LaunchedEffect(match.id, match.plies, match.status) {
        if (api == null || match.status != MatchStatus.Playing) return@LaunchedEffect
        lifecycle.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val plies = match.plies
                api.poll(match.id, plies).value?.let { poll ->
                    if (sending || match.plies != plies) return@let
                    val fresh = poll.match
                    if (fresh == null) clock = poll.clock
                    else if (fresh.plies >= plies) scope.launch { follow(fresh) }
                }
                // Na própria vez, só falta saber se o amigo desistiu. Perto do fim do tempo, consulta na hora em que ele acaba.
                delay(clock.left(match.myTurn, running = true).plus(300).coerceIn(1_000, if (match.myTurn) 10_000 else 2_000))
            }
        }
    }
    LaunchedEffect(match.id, waiting) {
        if (api == null || !waiting) return@LaunchedEffect
        lifecycle.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            repeat(ROOM_SIGNALS) {
                val reply = api.join(match.id)
                if (reply.gone) { lost = "${match.rival.name} não pode jogar agora."; return@repeatOnLifecycle }
                reply.value?.let { scope.launch { follow(it) } }
                delay(8_000)
            }
            lost = "${match.rival.name} ainda não entrou. O convite continua valendo: tente de novo mais tarde."
        }
    }
    LaunchedEffect(done) {
        if (!done) return@LaunchedEffect
        gained = onFinished(match)
        if (gained > 0 || initial.status != MatchStatus.Done) when (match.result) {
            1 -> player?.play("chess-victory", ChessSounds::victory)
            -1 -> player?.play("chess-defeat", ChessSounds::defeat)
            else -> player?.play("chess-draw", ChessSounds::draw)
        }
    }

    fun play(move: Move, release: Offset? = null) {
        if (!myTurn || moving || motion.busy || api == null) return
        picked = -1; promoting = null; problem = null
        sending = true
        val ply = game.moves.size
        scope.launch {
            try {
                show(move, release)
                val reply = api.move(match.id, ply, move.toString())
                val fresh = reply.value
                if (fresh != null) follow(fresh)
                else {
                    problem = reply.message
                    // Pode ter chegado mesmo sem resposta: o servidor diz como a partida está.
                    val real = api.match(match.id).value ?: match
                    follow(real)
                }
            } finally { sending = false }
        }
    }
    fun canGrab(square: Int) = myTurn && !moving && promoting == null && legal.any { it.from == square }
    fun choose(from: Int, to: Int, release: Offset?): Boolean {
        val options = legal.filter { it.from == from && it.to == to }
        if (options.isEmpty()) return false
        if (options.size > 1) { motion.drag = null; promoting = options } else play(options.first(), release)
        return true
    }

    val firstName = match.rival.name.trim().substringBefore(' ').take(12)
    val own = LocalOwnAvatar.current ?: AvatarComposition.Default
    // Sair no meio não para o relógio: como na partida com a Olena, o X pergunta antes.
    val leave = { if (match.status == MatchStatus.Playing) { if (!sending) leaving = true } else onClose() }
    var now by remember { mutableLongStateOf(MatchClock.monotonicMs()) }
    LaunchedEffect(match.status) { while (match.status == MatchStatus.Playing) { now = MatchClock.monotonicMs(); delay(200) } }
    val running = match.status == MatchStatus.Playing && api != null
    val idle = if (colors.isDark) Color(0xFF332C44) else Color(0xFFEDE6F8)
    BackHandler(onBack = leave)
    Box(Modifier.fillMaxSize()) {
        // Sem margem embaixo: o personagem de quem joga sai do limite do celular.
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).profileAction(onClick = leave).semantics { contentDescription = "Fechar" }, contentAlignment = Alignment.Center) {
                    Image(painterResource(R.drawable.art_close), null, Modifier.size(30.dp))
                }
                Lettering(match.rival.name.take(16), colors.text, colors.muted.copy(alpha = .35f), 22.dp, Modifier.weight(1f).padding(horizontal = 8.dp), Alignment.Center)
                when {
                    match.status == MatchStatus.Playing -> Box(Modifier.size(48.dp).profileAction(enabled = !sending, onClick = { leaving = true }).semantics { contentDescription = "Desistir da partida" }, contentAlignment = Alignment.Center) {
                        PaperActionIcon(ActionKind.Resign, 36.dp)
                    }
                    done -> Box(Modifier.size(48.dp).profileAction(onClick = { sharing = true }).semantics { contentDescription = "Compartilhar a partida" }, contentAlignment = Alignment.Center) {
                        Image(painterResource(R.drawable.art_friends_share_dark), null, Modifier.size(28.dp))
                    }
                    else -> Spacer(Modifier.size(48.dp))
                }
            }
            PlayerPeek(personAvatarFor(match.rival.username, null, null, match.rival.avatar), "${match.rival.name}, seu adversário", active = !done && !myTurn && !sending, captured = lostPieces(position.board, white = match.white), Modifier.weight(1f), present = !waiting) {
                if (!waiting) ClockChip(clock.left(false, running && !match.myTurn, now), -Piece.KING, match.status == MatchStatus.Playing && !match.myTurn, if (match.white) VioletSide else YellowSide, idle, rival = "de ${match.rival.name}", icon = false)
            }
            Box {
                ChessBoard(
                    board = position.board, motion = motion, night = colors.isDark, selected = picked, targets = targets, last = game.moves.lastOrNull(),
                    checkSquare = if (position.inCheck()) position.kingSquare(position.whiteToMove) else -1, hint = null,
                    canGrab = ::canGrab,
                    onTap = { square ->
                        if (myTurn && !moving && promoting == null && !(picked >= 0 && choose(picked, square, null))) picked = if (picked != square && legal.any { it.from == square }) square else -1
                    },
                    onGrab = { if (canGrab(it)) picked = it },
                    onDrop = { from, to, release -> if (!choose(from, to, release)) scope.launch { motion.returnDrag(reduce) } },
                    onHover = { piece, step -> playCatch(player, piece, step) }, onReturn = { playBack(player, it) },
                )
                val turn = if (position.inCheck()) "xeque" else if (position.whiteToMove == match.white) "sua vez" else "vez de $firstName"
                val ended = lost
                if (waiting) BoardNotice(ended ?: "esperando $firstName", plain = ended != null, note = "O relógio só começa quando os dois estiverem aqui.", Modifier.align(Alignment.Center).semantics { liveRegion = LiveRegionMode.Polite })
                else BoardFlash(problem ?: turn, plain = problem != null, key = (problem ?: turn) to tick, enabled = !done && !moving, Modifier.align(Alignment.Center))
            }
            PlayerPeek(own, "Você", active = myTurn, captured = lostPieces(position.board, white = !match.white), Modifier.weight(1f), below = true) {
                if (!waiting) ClockChip(clock.left(true, running && match.myTurn, now), Piece.KING, match.status == MatchStatus.Playing && match.myTurn, if (match.white) YellowSide else VioletSide, idle, icon = false)
            }
        }
        promoting?.let { options ->
            Box(Modifier.fillMaxSize().background(Color(0xB30F0A1A)).clickable { promoting = null }, contentAlignment = Alignment.Center) {
                Column(Modifier.padding(horizontal = 22.dp).paperPlate(if (colors.isDark) Color(0xFF26222F) else Color(0xFFFFF9EF)).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Lettering("escolha a nova peça", colors.text, colors.muted.copy(alpha = .35f), 22.dp, Modifier.fillMaxWidth(), Alignment.Center)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        options.forEach { move ->
                            Box(Modifier.weight(1f).faceted(Color(0xFFD9C7FB)).profileAction { play(move) }.padding(6.dp), contentAlignment = Alignment.Center) { PieceArt(if (match.white) move.promotion else -move.promotion, 52.dp) }
                        }
                    }
                }
            }
        }
        if (done && showEnd) EndModal(
            when (match.result) { 1 -> "você venceu"; -1 -> "fim de jogo"; else -> "empate" }, match.result == 1, matchStatusText(match), false, emptyList(), emptyList(), emptyList(), onReplay = {}, onResult = {},
            draw = if (match.result == 0) DrawReason.of(match.reason) else null, board = position.board,
            friend = true, onAgain = { onRematch(match.rival.username) }, onLeave = onClose, onShare = { sharing = true }, shareLabel = "Compartilhar com meu amigo",
            tally = if (gained == 0) null else { @Composable { Row(verticalAlignment = Alignment.CenterVertically) { XpIcon(30.dp); Text("+$gained", color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 20.sp) } } },
        )
        if (leaving) ConfirmResign("TEM CERTEZA QUE QUER DESISTIR DA PARTIDA E DAR A VITÓRIA PARA ${match.rival.name.uppercase()}?", onStay = { leaving = false }) {
            leaving = false; sending = true; problem = null
            scope.launch { try { val reply = api?.resign(match.id); reply?.value?.let { follow(it) }; problem = reply?.message } finally { sending = false } }
        }
    }
    if (sharing) {
        val whiteWon = when (match.result) { 1 -> match.white; -1 -> !match.white; else -> null }
        ChessCardShare(
            ChessCardInfo(
                result = match.result ?: 0, friend = true, levelLabel = "Entre amigos", moves = game.moves.size, board = position.board.copyOf(), elo = null, delta = null, date = match.at,
                username = rememberChessUsername(), avatar = LocalOwnAvatar.current ?: AvatarComposition.Default, look = olenastudy.app.ui.screens.LocalProfileLook.current,
                title = when (whiteWon) { true -> "Amarelo venceu"; false -> "Roxo venceu"; null -> "Empate" },
            ), onDismiss = { sharing = false },
        )
    }
}

/**
 * Um jogador da partida, no centro, com o relógio à esquerda e as peças que ele capturou à direita. Sem [present], ele ainda não chegou. O amigo sai de trás do tabuleiro; com [below], a pessoa sai
 * do limite de baixo do celular. Os dois sobem ao entrar, e quem está na vez dá um pulinho.
 */
@Composable
private fun PlayerPeek(avatar: AvatarComposition, name: String, active: Boolean, captured: List<Int>, modifier: Modifier, below: Boolean = false, present: Boolean = true, clock: @Composable () -> Unit) {
    val reduce = LocalReduceMotion.current
    val rise = remember { Animatable(if (reduce) 0f else 1f) }
    val hop = remember { Animatable(0f) }
    LaunchedEffect(present) { if (present && !reduce) rise.animateTo(0f, spring(dampingRatio = .55f, stiffness = 180f)) }
    LaunchedEffect(active) {
        if (active && !reduce) { hop.animateTo(-1f, tween(130)); hop.animateTo(0f, spring(dampingRatio = .35f, stiffness = 380f)) }
    }
    BoxWithConstraints(modifier.fillMaxWidth().clipToBounds()) {
        val tall = minOf(maxHeight, 176.dp)
        if (present) AvatarView(
            avatar,
            Modifier.align(Alignment.BottomCenter).height(tall).offset(y = tall * .08f).graphicsLayer { translationY = rise.value * size.height + hop.value * 10.dp.toPx() },
            AvatarFraming.Bust, contentDescription = name + if (active) ", na vez" else "",
        )
        Box(Modifier.align(if (below) Alignment.TopStart else Alignment.BottomStart).padding(horizontal = 10.dp, vertical = 8.dp)) { clock() }
        CapturedBubbles(captured, Modifier.align(if (below) Alignment.TopEnd else Alignment.BottomEnd).padding(end = 10.dp, top = 8.dp, bottom = 8.dp).width(114.dp))
    }
}

/** Até quatro capturas aparecem soltas. Com mais, cada tipo de peça entra na sua bolha, com a quantidade. */
@Composable
internal fun CapturedBubbles(pieces: List<Int>, modifier: Modifier = Modifier) {
    val groups = pieces.groupingBy { it }.eachCount().toList().sortedByDescending { abs(it.first) }
    Column(modifier, horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (pieces.size <= LOOSE_PIECES) Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) { pieces.sortedByDescending { abs(it) }.forEach { PieceArt(it, 30.dp) } }
        else groups.chunked(3).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) { row.forEach { (piece, count) -> key(piece) { PieceBubble(piece, count) } } } }
    }
}

private const val LOOSE_PIECES = 4

/** Dez minutos na sala de espera, com um sinal a cada 8 segundos. */
private const val ROOM_SIGNALS = 75

@Composable
private fun PieceBubble(piece: Int, count: Int) {
    val colors = OlenaTheme.colors
    val reduce = LocalReduceMotion.current
    val pop = remember { Animatable(1f) }
    // Cada peça que entra faz a bolha inchar e voltar.
    LaunchedEffect(count) { if (!reduce) { pop.snapTo(.7f); pop.animateTo(1f, spring(dampingRatio = .4f, stiffness = 420f)) } }
    val face = if (colors.isDark) Color(0xFF3A3150) else Color(0xFFEFE7FB)
    val edge = if (colors.isDark) Color(0xFF211B30) else Color(0xFFCDBBEE)
    Box(Modifier.size(36.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(36.dp)) {
            val r = size.minDimension / 2f - 1.5.dp.toPx()
            drawCircle(edge, r, center.copy(y = center.y + 1.5.dp.toPx()))
            drawCircle(face, r, center.copy(y = center.y - 1.dp.toPx()))
        }
        PieceArt(piece, 26.dp)
        if (count > 1) Box(Modifier.align(Alignment.BottomEnd).size(16.dp).background(Color(0xFFFACC15), CircleShape), contentAlignment = Alignment.Center) {
            Lettering("$count", Color(0xFF2B1650), Color(0x332B1650), 10.dp, Modifier.fillMaxWidth().height(10.dp), Alignment.Center)
        }
    }
}

/** O aviso no meio do tabuleiro, que surge e some como na partida com a Olena. Os erros ([plain]) são frases e ficam um pouco mais. */
@Composable
private fun BoardFlash(text: String, plain: Boolean, key: Any, enabled: Boolean, modifier: Modifier) {
    val reduce = LocalReduceMotion.current
    val shown = remember { Animatable(0f) }
    LaunchedEffect(key, enabled) {
        shown.snapTo(0f)
        if (!enabled) return@LaunchedEffect
        shown.animateTo(1f, tween(if (reduce) 80 else 220))
        delay(if (plain) 3200 else 750)
        shown.animateTo(0f, tween(if (reduce) 80 else 420))
    }
    BoardNotice(text, plain, null, modifier.graphicsLayer { alpha = shown.value; val k = .84f + .16f * shown.value; scaleX = k; scaleY = k }.semantics { liveRegion = LiveRegionMode.Polite })
}

@Composable
internal fun BoardNotice(text: String, plain: Boolean, note: String?, modifier: Modifier = Modifier) {
    val colors = OlenaTheme.colors
    val card = if (colors.isDark) Color(0xFF26222F) else Color(0xFFFFF9EF)
    Column(
        modifier.fillMaxWidth().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!plain) Lettering(text, Color(0xFFFACC15), Color(0xFF4B2373), 56.dp, Modifier.fillMaxWidth(), Alignment.Center)
        val small = if (plain) text else note
        if (small != null) Box(Modifier.paperPlate(card).padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 12.dp)) {
            Text(small, color = inkOn(card), fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, lineHeight = 19.sp, textAlign = TextAlign.Center)
        }
    }
}
