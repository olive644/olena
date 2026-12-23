package olenastudy.app.ui.plan

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import olenastudy.app.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.domain.chess.Game
import olenastudy.app.domain.chess.Move
import olenastudy.app.domain.chess.Piece
import olenastudy.app.domain.chess.Sq
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.drawAvatar
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class CnhChessScreenshotTest(private val dark: Boolean) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "dark={0}")
        fun cases(): List<Array<Any>> = listOf(arrayOf<Any>(false), arrayOf<Any>(true))
    }

    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false))

    @Test fun placas() {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) {
                Column(Modifier.background(OlenaTheme.colors.page).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Signs.ids.chunked(5).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { row.forEach { SignArt(it, 66.dp) } } }
                }
            }
        }
    }

    @Test fun pecas() {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) {
                Column(Modifier.background(OlenaTheme.colors.page).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, -1).forEach { sign -> Row { (1..6).forEach { PieceArt(sign * it, 62.dp) } } }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { ActionKind.entries.forEach { PaperActionIcon(it, 64.dp) } }
                }
            }
        }
    }

    /** Uma tira de quadros por reação: a simulação avança de verdade, então aparecem as orelhas, o rabo e as piscadas. */
    @Test fun olena() {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) {
                Column(Modifier.background(OlenaTheme.colors.page).padding(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    OlenaMood.entries.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            pair.forEach { mood ->
                                listOf(0.5f, 1.9f).forEach { at ->
                                    val sim = OlenaSim()
                                    sim.nudge()
                                    var elapsed = 0f
                                    while (elapsed < at) { sim.step(1f / 60f, mood); elapsed += 1f / 60f }
                                    OlenaFigure(sim, 94.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /** A abertura em três momentos: as peças entrando, no meio e saindo. */
    @Test fun abertura() {
        listOf("a" to .22f, "b" to .45f, "c" to .74f).forEach { (name, p) ->
            paparazzi.snapshot(name) { OlenaTheme(darkTheme = dark) { Box(Modifier.background(OlenaTheme.colors.page)) { IntroScene({ p }) } } }
        }
    }

    /** O cavalo e o resto das peças em tamanho grande, para conferir as facetas. */
    @Test fun pecasGrandes() {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) {
                Column(Modifier.background(OlenaTheme.colors.page).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, -1).forEach { sign -> Row { listOf(Piece.KNIGHT, Piece.QUEEN, Piece.KING).forEach { PieceArt(sign * it, 120.dp) } } }
                }
            }
        }
    }

    @Test fun fimDePartida() {
        val game = game("f2f3", "e7e5", "g2g4", "d8h4")
        paparazzi.snapshot { OlenaTheme(darkTheme = dark) { ChessScreen("Xadrez", null, {}, {}, {}, initial = game) } }
    }

    @Test fun exercicioNoTabuleiro() {
        val drill = olenastudy.app.domain.chess.ChessDrills.of("Xeque e xeque-mate").first()
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) {
                Column(Modifier.background(OlenaTheme.colors.page).size(393.dp, 760.dp)) { BoardDrill(PracticePage.Board(drill, retry = 1), null, {}, {}) }
            }
        }
    }

    @Test fun demonstracaoNoTabuleiro() {
        val drill = olenastudy.app.domain.chess.ChessDrills.of("Garfo e cravada").first()
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) {
                Column(Modifier.background(OlenaTheme.colors.page).size(393.dp, 760.dp)) { BoardDrill(PracticePage.Board(drill), null, {}, {}) }
            }
        }
    }

    @Test fun muitasCapturas() {
        val game = game("e2e4", "d7d5", "e4d5", "d8d5", "b1c3", "d5a5", "d2d4", "a5d8", "c1f4", "b8c6", "f4c7", "d8c7", "d4d5", "c6e5", "d1d4", "e5g6", "d4a7", "a8a7")
        paparazzi.snapshot { OlenaTheme(darkTheme = dark) { ChessScreen("Xadrez", null, {}, {}, {}, initial = game) } }
    }

    private val rival = olenastudy.app.data.account.ChessRival("bia.exemplo", "Bia Exemplo")
    private fun online(status: olenastudy.app.data.account.MatchStatus, moves: String, invitedByMe: Boolean = false, result: Int? = null, reason: String? = null, white: Boolean = false) =
        olenastudy.app.data.account.OnlineMatch("0", white, rival, status, invitedByMe, moves, result, reason, 1_766_000_000_000, olenastudy.app.data.account.MatchClock(421_000, 388_000))

    @Test fun amigosLista() {
        val list = olenastudy.app.data.account.MatchList(
            listOf(online(olenastudy.app.data.account.MatchStatus.Invited, ""), online(olenastudy.app.data.account.MatchStatus.Playing, "e2e4"), online(olenastudy.app.data.account.MatchStatus.Done, "e2e4", result = 1, reason = "checkmate")),
            listOf(olenastudy.app.data.account.ChessRival("caio.exemplo", "Caio Exemplo")),
        )
        paparazzi.snapshot { OlenaTheme(darkTheme = dark) { Box(Modifier.background(OlenaTheme.colors.page).size(393.dp, 820.dp)) { OnlineLobby(LobbyState.Ready(list), false, null, {}, {}, {}, {}, {}, {}) } } }
    }

    @Test fun amigosPartida() {
        paparazzi.snapshot { OlenaTheme(darkTheme = dark) { Box(Modifier.background(OlenaTheme.colors.page).size(393.dp, 820.dp)) { OnlineGame(online(olenastudy.app.data.account.MatchStatus.Playing, "e2e4 d7d5 e4d5"), null, null, { 0 }, {}, {}) } } }
    }

    /** A mesma partida vista pelos dois celulares: o meio do jogo e o fim. */
    @Test fun amigosDoisCelulares() {
        val playing = olenastudy.app.data.account.MatchStatus.Playing
        val done = olenastudy.app.data.account.MatchStatus.Done
        val middle = "e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 c2c3 g8f6 d2d4 e5d4 c3d4 c5b4 b1c3 f6e4"
        // Muitas trocas: as capturas dos dois lados já entram nas bolhas.
        val late = "e2e4 d7d5 e4d5 d8d5 b1c3 d5a5 d2d4 g8f6 g1f3 c8g4 h2h3 g4f3 d1f3 b8c6 f3c6 b7c6 f1c4 e7e5 d4e5 a5e5 c1e3 f6d5 c4d5 c6d5 c3d5 e5b2 d5c7 e8d7 c7a8 b2a1"
        val end = "e2e4 e7e5 f1c4 b8c6 d1h5 g8f6 h5f7"
        val ana = olenastudy.app.data.account.ChessRival("ana.exemplo", "Ana Exemplo")
        fun shot(name: String, match: olenastudy.app.data.account.OnlineMatch) = paparazzi.snapshot(name) {
            OlenaTheme(darkTheme = dark) { Box(Modifier.background(OlenaTheme.colors.page).size(393.dp, 820.dp)) { OnlineGame(match, null, null, { olenastudy.app.domain.chess.ChessElo.xp(it.result ?: 0) }, {}, {}, showEnd = true) } }
        }
        shot("meio-amarelo", online(playing, middle, white = true))
        shot("meio-roxo", online(playing, middle, white = false).copy(rival = ana))
        shot("troca-amarelo", online(playing, late, white = true))
        shot("troca-roxo", online(playing, late, white = false).copy(rival = ana))
        // Os avisos surgem e somem; aqui aparecem parados, sobre o tabuleiro.
        fun notice(name: String, text: String, plain: Boolean, note: String?) = paparazzi.snapshot(name) {
            OlenaTheme(darkTheme = dark) {
                Box(Modifier.background(OlenaTheme.colors.page).size(393.dp, 820.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                    OnlineGame(online(playing, middle, white = false).copy(rival = ana), null, null, { 0 }, {}, {})
                    BoardNotice(text, plain, note)
                }
            }
        }
        notice("aviso-vez", "vez de ana", false, null)
        shot("espera", online(olenastudy.app.data.account.MatchStatus.Ready, "").copy(clock = olenastudy.app.data.account.MatchClock(600_000, 600_000)))
        notice("aviso-erro", "Não deu para falar com o servidor. Confira a conexão e tente de novo.", true, null)
        shot("fim-amarelo", online(done, end, white = true, result = 1, reason = "checkmate"))
        shot("fim-roxo", online(done, end, white = false, result = -1, reason = "checkmate").copy(rival = ana))
    }

    @Test fun desafioDoDia() {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) { Box(Modifier.background(OlenaTheme.colors.page).size(393.dp, 820.dp)) { DailyTrainer(null, ChessIslandStore(androidx.compose.ui.platform.LocalContext.current), {}) } }
        }
    }

    @Test fun ilhaInicio() {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) {
                Box(Modifier.background(OlenaTheme.colors.page).size(393.dp, 820.dp)) { ChessIslandHome({}, {}, {}, {}, {}, {}, practiceXp = 420) }
            }
        }
    }

    private fun cardShot(friend: Boolean, result: Int, title: String, username: String) {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) {
                val context = androidx.compose.ui.platform.LocalContext.current
                val game = Game().also { g -> listOf("e2e4", "e7e5", "g1f3", "b8c6").forEach { t -> g.play(Move(Sq.parse(t.substring(0, 2)), Sq.parse(t.substring(2, 4)))) } }
                val info = ChessCardInfo(result, friend, if (friend) "Entre amigos" else "Olena, Elo 240", 4, game.position.board.copyOf(), if (friend) null else 212, if (friend) null else 12, 1_766_000_000_000L, title, username)
                val bitmap = remember { ChessCardPng.render(context, info).asImageBitmap() }
                Image(bitmap, null, Modifier.size(393.dp, 688.dp))
            }
        }
    }

    @Test fun cartaoDaPartida() = cardShot(false, 1, "Vitória", "ana.exemplo")

    @Test fun cartaoEntreAmigos() = cardShot(true, 1, "Amarelo venceu", "")

    @Test fun premios() {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) {
                Column(Modifier.background(OlenaTheme.colors.page).size(393.dp, 820.dp).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { olenastudy.app.domain.chess.ChessRanks.all.forEach { RankShield(it, 48.dp) } }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { olenastudy.app.domain.chess.ChessRanks.all.forEach { RankShield(it, 48.dp, locked = true) } }
                    (0..13).chunked(5).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { row.forEach { WinsTrophy(it, 68.dp) } } }
                }
            }
        }
    }

    @Test fun rankings() {
        paparazzi.snapshot { OlenaTheme(darkTheme = dark) { Box(Modifier.background(OlenaTheme.colors.page).size(393.dp, 1300.dp)) { ChessRanksScreen(420, onClose = {}) } } }
    }

    @Test fun rankingsOlenas() {
        paparazzi.snapshot { OlenaTheme(darkTheme = dark) { Box(Modifier.background(OlenaTheme.colors.page).size(393.dp, 1000.dp)) { ChessRanksScreen(420, onClose = {}, initialTab = 1) } } }
    }

    @Test fun cartaoDoRank() {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) {
                val context = androidx.compose.ui.platform.LocalContext.current
                val rank = remember { ChessRankCardPng.render(context, 420).asImageBitmap() }
                val olena = remember { ChessRankCardPng.renderOlena(context, 4200).asImageBitmap() }
                Row { Image(rank, null, Modifier.size(196.dp, 283.dp)); Image(olena, null, Modifier.size(196.dp, 283.dp)) }
            }
        }
    }

    @Test fun olenasPolidas() {
        paparazzi.snapshot { OlenaTheme(darkTheme = dark) { Column(Modifier.background(OlenaTheme.colors.page).padding(12.dp)) {
            (1..6).chunked(2).forEach { row -> Row { row.forEach { WinsTrophy(it, 170.dp, still = true) } } }
        } } }
    }

    @Test fun xpCurto() = org.junit.Assert.assertEquals(listOf("420", "9999", "10k", "999k", "1m"), listOf(420L, 9999L, 10_000L, 999_999L, 1_000_000L).map(::shortXp))

    @Test fun treinoDeMates() {
        val drill = olenastudy.app.domain.chess.ChessDrills.of("Xeque e xeque-mate")[1]
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) {
                Column(Modifier.background(OlenaTheme.colors.page).size(393.dp, 820.dp)) { BoardDrill(PracticePage.Board(drill), null, {}, {}, guided = true, reward = 10) }
            }
        }
    }

    @Test fun partidaEntreAmigos() {
        val game = game("e2e4", "e7e5", "g1f3")
        paparazzi.snapshot { OlenaTheme(darkTheme = dark) { ChessScreen("Xadrez entre amigos", null, {}, {}, {}, initial = game, friend = true) } }
    }

    @Test fun partidaComCapturas() {
        val game = game("e2e4", "d7d5", "e4d5", "d8d5", "b1c3", "d5a5")
        paparazzi.snapshot { OlenaTheme(darkTheme = dark) { ChessScreen("Xadrez", null, {}, {}, {}, initial = game) } }
    }

    @Test fun partida() {
        val game = Game()
        listOf("e2e4", "e7e5", "g1f3", "b8c6").forEach { text ->
            game.play(Move(Sq.parse(text.substring(0, 2)), Sq.parse(text.substring(2, 4))))
        }
        paparazzi.snapshot { OlenaTheme(darkTheme = dark) { ChessScreen("Xadrez", null, {}, {}, {}, initial = game) } }
    }

    private fun game(vararg text: String) = Game().also { g -> text.forEach { g.play(Move(Sq.parse(it.substring(0, 2)), Sq.parse(it.substring(2, 4)))) } }

    /** Um quadro do tabuleiro com o movimento montado à mão: o motor só dá a posição e os destinos. */
    @androidx.compose.runtime.Composable
    private fun BoardFrame(game: Game, selected: Int = -1, move: Move? = null, ms: Float = 0f, drag: Pair<Int, Offset>? = null, hint: Move? = null, check: Int = -1) {
        val motion = remember { BoardMotion() }
        val density = LocalDensity.current.density
        val width = 393f
        motion.cell = width / 8f * density
        motion.origin = Offset.Zero
        val board = game.position.board
        remember(move, ms, drag) {
            if (move != null) {
                motion.showAt(board, move, ms)
            }
            if (drag != null) motion.drag = Drag(board[drag.first], drag.first, drag.second.let { it * density }, -1)
        }
        val targets = game.legalMoves().filter { it.from == selected }.map { it.to }.toSet()
        Column(Modifier.background(OlenaTheme.colors.page).padding(16.dp)) {
            ChessBoard(board, motion, dark, selected, targets, game.moves.lastOrNull(), check, hint, { true }, {}, {}, { _, _, _ -> }, Modifier.fullBleed())
        }
    }

    @Test fun tabuleiro() {
        paparazzi.snapshot { OlenaTheme(darkTheme = dark) { BoardFrame(game("e2e4", "e7e5", "g1f3", "b8c6"), selected = Sq.parse("f1")) } }
    }

    @Test fun selecao() {
        paparazzi.snapshot { OlenaTheme(darkTheme = dark) { BoardFrame(game(), selected = Sq.parse("g1")) } }
    }

    @Test fun deslize() {
        paparazzi.snapshot { OlenaTheme(darkTheme = dark) { BoardFrame(game("e2e4", "e7e5"), move = Move(Sq.parse("g1"), Sq.parse("f3")), ms = 280f) } }
    }

    @Test fun arraste() {
        paparazzi.snapshot { OlenaTheme(darkTheme = dark) { BoardFrame(game(), selected = Sq.parse("e2"), drag = Sq.parse("e2") to Offset(110f, -50f)) } }
    }

    @Test fun captura() {
        val g = game("e2e4", "d7d5")
        listOf("a" to 300f, "b" to 540f, "c" to 700f, "d" to 1000f).forEach { (name, ms) ->
            paparazzi.snapshot(name) { OlenaTheme(darkTheme = dark) { BoardFrame(g, move = Move(Sq.parse("e4"), Sq.parse("d5")), ms = ms) } }
        }
    }

    @Test fun xeque() {
        paparazzi.snapshot { OlenaTheme(darkTheme = dark) { BoardFrame(game("e2e4", "f7f6", "d1h5"), check = Sq.parse("e8")) } }
    }

    @Test fun dica() {
        paparazzi.snapshot { OlenaTheme(darkTheme = dark) { BoardFrame(game("e2e4", "e7e5"), hint = Move(Sq.parse("g1"), Sq.parse("f3"))) } }
    }

    @Test fun historico() {
        val g = game("e2e4", "e7e5", "g1f3", "b8c6", "f1b5", "a7a6")
        paparazzi.snapshot { OlenaTheme(darkTheme = dark) { Box(Modifier.background(OlenaTheme.colors.page).padding(16.dp)) { MoveStrip(historyOf(g.notation, listOf(true, true, true, false, true, false)).takeLast(3)) } } }
    }

    /** A piscada em cinco momentos, em tons de pele e cabelos diferentes. */
    @Test fun piscada() {
        val people = listOf(
            olenastudy.app.domain.profile.AvatarComposition.Default,
            olenastudy.app.domain.profile.AvatarComposition(skin = 5, hair = 9, clothes = 3, brows = 3),
            olenastudy.app.domain.profile.AvatarComposition(skin = 8, hair = 24, clothes = 2, brows = 4),
        )
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) {
                androidx.compose.foundation.layout.Column(Modifier.background(OlenaTheme.colors.page).size(393.dp, 360.dp)) {
                    people.forEach { who ->
                        androidx.compose.foundation.layout.Row {
                            listOf(0f, .35f, .7f, 1f).forEach { lid ->
                                val plan = olenastudy.app.ui.components.AvatarDrawPlan.load(androidx.compose.ui.platform.LocalContext.current, who, olenastudy.app.domain.profile.AvatarFraming.Bust)
                                androidx.compose.foundation.Canvas(Modifier.size(98.dp, 120.dp)) { drawAvatar(plan, lid) }
                            }
                        }
                    }
                }
            }
        }
    }
}
