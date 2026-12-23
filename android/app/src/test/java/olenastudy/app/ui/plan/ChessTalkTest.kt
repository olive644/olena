package olenastudy.app.ui.plan

import olenastudy.app.domain.chess.Piece
import olenastudy.app.domain.chess.PolianaLevel
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessTalkTest {
    private fun input(
        moves: Int = 5, san: String? = "Cf3", byPlayer: Boolean = false, captured: Int = 0, castled: Boolean = false, promoted: Boolean = false,
        check: Boolean = false, whiteToMove: Boolean = true, lead: Int = 0, level: PolianaLevel = PolianaLevel.Easy, good: Boolean? = null,
        thinking: Boolean = false, sleepy: Boolean = false, white: Long = 600_000, black: Long = 600_000, pieces: Int = 32, loss: Int? = null, recapture: Boolean = false,
    ) = TalkInput(moves, san, byPlayer, captured, castled, promoted, check, whiteToMove, lead, level, good, thinking, sleepy, white, black, pieces, loss, recapture)

    private fun lines(make: () -> TalkInput) = (0..40).map { chessLine(make(), it) }

    @Test fun cada_situacao_tem_varias_falas_e_nenhuma_vazia() {
        val cases = mapOf<String, () -> TalkInput>(
            "início fácil" to { input(moves = 0, san = null, level = PolianaLevel.Easy) },
            "início difícil" to { input(moves = 0, san = null, level = PolianaLevel.Hard) },
            "pensando" to { input(moves = 21, byPlayer = true, good = true, thinking = true) },
            "xeque em você" to { input(check = true) },
            "xeque nela" to { input(byPlayer = true, check = true, whiteToMove = false) },
            "captura sua" to { input(byPlayer = true, captured = Piece.KNIGHT) },
            "captura dela" to { input(captured = Piece.PAWN) },
            "dama perdida por ela" to { input(byPlayer = true, captured = Piece.QUEEN) },
            "dama perdida por você" to { input(captured = Piece.QUEEN) },
            "troca" to { input(captured = Piece.BISHOP, recapture = true) },
            "sua entregada" to { input(byPlayer = true, good = false, loss = 500) },
            "ela aproveita a entregada" to { input(captured = Piece.ROOK, loss = 500) },
            "ela joga mal" to { input(moves = 20, good = false) },
            "cochilo" to { input(sleepy = true) },
            "roque" to { input(san = "O-O", castled = true) },
            "bom lance" to { input(byPlayer = true, good = true) },
            "lance ruim" to { input(byPlayer = true, good = false) },
            "final" to { input(moves = 40, pieces = 5) },
            "abertura" to { input(moves = 3) },
            "meio de jogo" to { input(moves = 20) },
        )
        cases.forEach { (name, make) ->
            val all = lines(make)
            assertTrue("$name vazia", all.none { it.isBlank() })
            assertTrue("$name com pouca variedade: ${all.distinct().size}", all.distinct().size >= 2)
            assertTrue("$name não cabe no balão: ${all.maxBy { it.length }}", all.all { it.length <= 75 })
            assertTrue("$name repete em seguida", all.windowed(3, 2).all { it[0] != it[2] })
            assertTrue("$name com travessão", all.none { "—" in it || "–" in it })
        }
    }

    @Test fun fala_do_lance_dela_cita_o_lance_e_a_peca_capturada() {
        assertTrue(lines { input(san = "Dxf7", captured = Piece.PAWN) }.let { all -> all.any { "Dxf7" in it } && all.any { "peão" in it } })
    }

    @Test fun fim_de_partida_tem_fala_para_cada_resultado() {
        listOf("win", "loss", "resign", "stalemate", "repetition", "insufficient", "fifty", "timeWin", "timeLoss").forEach { kind ->
            val all = (0..10).map { chessEndLine(kind, it) }
            assertTrue(kind, all.none { it.isBlank() || "—" in it })
        }
    }

    @Test fun ela_comenta_o_lance_da_pessoa_mesmo_enquanto_pensa() {
        assertTrue(lines { input(byPlayer = true, captured = Piece.ROOK, thinking = true) }.any { "minha torre" in it })
        assertTrue(lines { input(byPlayer = true, captured = Piece.KNIGHT, thinking = true) }.any { "meu cavalo" in it })
    }

    @Test fun lance_tranquilo_combina_com_a_peca() {
        assertTrue(lines { input(moves = 20, san = "Cd5") }.any { "cavalo" in it })
        assertTrue(lines { input(moves = 20, san = "Td8") }.any { "torre" in it })
    }
}
