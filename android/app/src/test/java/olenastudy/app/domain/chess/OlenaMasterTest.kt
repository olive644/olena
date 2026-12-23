package olenastudy.app.domain.chess

import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OlenaMasterTest {
    @Test fun acha_mates_forcados() {
        // Mate em 2 e em 3: sacrifícios que uma busca rasa não vê.
        for ((fen, move, depth) in listOf(
            Triple("6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1", "d1d8", 2),
            Triple("r2qkb1r/pp2nppp/3p4/2pNN1B1/2BnP3/3P4/PPP2PPP/R2bK2R w KQkq - 1 1", "d5f6", 4),
        )) {
            val result = OlenaMaster().search(Position.fromFen(fen), depth)!!
            assertEquals(fen, move, result.move.toString())
            assertTrue(result.score > OlenaMaster.MATE - 10)
        }
    }

    @Test fun nao_repete_posicao_quando_esta_ganhando() {
        val position = Position.fromFen("7k/8/8/8/8/8/1Q6/K7 w - - 0 1")
        val first = OlenaMaster().search(position, 4)!!.move
        val again = OlenaMaster(visited = setOf(position.make(first).key())).search(position, 4)!!.move
        assertTrue(first != again)
    }

    @Test fun no_mesmo_tempo_vence_a_busca_comum() {
        // Oito partidas curtas, metade de cada lado, com o mesmo tempo por lance. O placar soma o saldo de material no fim.
        var balance = 0
        for (n in 0 until 4) {
            val game = Game()
            val random = Random(n)
            repeat(4) { game.play(game.legalMoves().random(random)) }
            val masterWhite = n % 2 == 0
            while (game.outcome() == Outcome.Playing && game.moves.size < 60) {
                val move = if (game.position.whiteToMove == masterWhite) OlenaMaster(System.nanoTime() + 60_000_000L).search(game.position, 20)!!.move
                else Poliana.chooseForElo(game.position, 1499, random)!!
                game.play(move)
            }
            val end = game.outcome()
            val white = if (end is Outcome.Checkmate) (if (end.whiteWins) 3000 else -3000) else Poliana.evaluate(game.position) * if (game.position.whiteToMove) 1 else -1
            balance += (if (masterWhite) white else -white).coerceIn(-3000, 3000)
        }
        println("MESTRE saldo=$balance")
        assertTrue("saldo $balance", balance > 0)
    }

    @Test fun aberturas_sao_todas_legais_e_tem_nome() {
        for (line in Openings.lines) {
            val game = Game()
            for (text in line.moves) assertTrue("${line.name}: $text", game.play(game.legalMoves().first { it.toString() == text }))
            assertTrue(line.name, Openings.nameOf(game.moves)!!.startsWith(line.name.substringBefore(",")))
        }
        val game = Game()
        game.play(game.legalMoves().first { it.toString() == "e2e4" })
        val replies = (0 until 40).map { Poliana.chooseForElo(game.position, 1000, Random(it), OlenaStyle.Attack, game.moves)!!.toString() }.toSet()
        assertTrue("$replies", replies.isNotEmpty() && replies.all { it == "c7c5" || it == "e7e5" })
        assertNull(Openings.nameOf(emptyList()))
    }

    @Test fun o_estilo_acompanha_o_rank_de_quem_joga() {
        val byRank = ChessRanks.all.map { OlenaStyle.forElo(it.minElo) }
        assertEquals(listOf(OlenaStyle.Defense, OlenaStyle.Trades, OlenaStyle.Trades, OlenaStyle.Attack, OlenaStyle.Attack, OlenaStyle.Balanced, OlenaStyle.Balanced), byRank)
        assertEquals(OlenaStyle.Defense, OlenaStyle.forElo(299))
    }

    @Test fun estilo_muda_o_jogo_sem_largar_peca() {
        // Só a dama preta está solta: qualquer estilo captura.
        val free = Position.fromFen("4k3/pppp1ppp/8/3Q4/8/2n5/PPP2PPP/4K3 b - - 0 1")
        for (style in OlenaStyle.entries) assertEquals(style.name, "c3d5", Poliana.chooseForElo(free, 1300, Random(1), style)!!.toString())
        val trade = Position.fromFen("r3k3/8/8/8/8/8/8/R3K2R w - - 0 1")
        assertTrue(OlenaStyle.Trades.bonus(trade, true) > OlenaStyle.Trades.bonus(Position.start(), true))
    }

    @Test fun erro_da_partida_vira_exercicio_que_tem_resposta() {
        // As amarelas põem a dama em h6, onde o peão captura.
        val hung = Game()
        for (t in "e2e4 e7e5 d1h5 g8f6 h5h6 g7h6".split(" ")) assertTrue(t, hung.play(hung.legalMoves().first { it.toString() == t }))
        val found = ChessMistakes.of(hung.moves.toList(), 77)
        assertTrue(found.any { it.played.startsWith("Q") || it.played.startsWith("D") })
        for (m in found) {
            val start = Position.fromFen(m.fen)
            assertTrue(start.whiteToMove && m.solutions.all { s -> start.legalMoves().any { it.toString().startsWith(s) } })
            assertTrue(m.id.startsWith("77-"))
            assertNotNull(ChessMistakes.drill(m))
        }
        assertEquals(emptyList<ChessMistake>(), ChessMistakes.of(hung.moves.toList(), 77) { true })
    }

    @Test fun registro_junta_aparelhos_sem_perder_nem_dobrar() {
        val a = ChessRecord(mapOf("a" to ChessTally(40, 100, 3, 5, listOf(1, 0, 0, 0, 0, 0, 0, 0))), 240, setOf("x"), mapOf("c" to 5L), listOf("1;2;300;4;5;6;e2e4"), daily = setOf("2026-12-20"))
        val b = ChessRecord(mapOf("b" to ChessTally(-10, 30, 0, 2)), 260, setOf("y"), mapOf("c" to 3L), listOf("1;2;900;4;5;6;d2d4"), listOf(ChessMistake("1-2", 1, Position.START_FEN, "e4", "d4", listOf("d2d4"))))
        val ab = ChessRecord.merge(a, b)
        assertEquals(ab, ChessRecord.merge(b, a))
        assertEquals(ab, ChessRecord.merge(ab, ChessRecord.merge(a, ab)))
        assertEquals(ChessTally(30, 130, 3, 7, listOf(1, 0, 0, 0, 0, 0, 0, 0)), ab.total())
        assertEquals(260, ab.peak)
        assertEquals(3L, ab.earned["c"])
        assertEquals("1;2;900;4;5;6;d2d4", ab.history.first())
        assertEquals(ab, ChessRecord.parse(ab.serialize()))
        assertNull(ChessRecord.parse("{quebrado"))
        val solved = ab.copy(mistakes = ab.mistakes.map { it.copy(done = true) })
        assertTrue(ChessRecord.merge(ab, solved).mistakes.single().done)
    }

    @Test fun desafios_do_dia_estao_certos() {
        val file = listOf(File("src/main/assets/chess/daily.txt"), File("app/src/main/assets/chess/daily.txt")).first { it.exists() }
        val all = DailyPuzzle.parse(file.readText())
        assertTrue("${all.size}", all.size >= 365)
        assertEquals(all.size, all.map { it.fen }.toSet().size)
        for (p in all) {
            val start = Position.fromFen(p.fen)
            val drill = p.drill()
            val move = start.legalMoves().first { it.toString().take(4) == p.move }
            assertTrue(p.fen, start.whiteToMove && drill.solutions == listOf(p.move))
            if (p.kind == "m1") assertEquals(p.fen, 1, start.legalMoves().map { it.toString().take(4) }.distinct().count { t -> start.make(start.legalMoves().filter { it.toString().take(4) == t }.maxBy { it.promotion }).outcome() is Outcome.Checkmate })
            if (p.kind == "m2") assertTrue(p.fen, start.make(move).let { after -> after.legalMoves().all { r -> after.make(r).let { q -> q.legalMoves().any { q.make(it).outcome() is Outcome.Checkmate } } } })
        }
        assertEquals(DailyPuzzle.indexFor(5, all.size), DailyPuzzle.indexFor(5L + all.size, all.size))
    }
}
