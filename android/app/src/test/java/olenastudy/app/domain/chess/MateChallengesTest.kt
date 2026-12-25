package olenastudy.app.domain.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MateChallengesTest {
    private fun name(move: Move) = Sq.name(move.from) + Sq.name(move.to)
    private fun Position.mates() = legalMoves().filter { make(it).outcome() == Outcome.Checkmate(whiteToMove) }
    private fun play(position: Position, text: String) = position.make(position.legalMoves().filter { name(it) == text }.maxBy { it.promotion })

    @Test fun os_mates_de_um_lance_tem_um_so_lance_certo() {
        val one = MateChallenges.all.filter { !it.twoMoves }
        assertEquals(180, one.size)
        one.forEach { drill ->
            val start = Position.fromFen(drill.fen)
            assertTrue(drill.title, start.whiteToMove && !start.make(start.legalMoves().first()).whiteToMove)
            assertEquals(drill.title + " " + drill.fen, drill.solutions.toSet(), start.mates().map(::name).toSet())
            assertTrue(drill.title, drill.why.isNotBlank() && "\u2014" !in drill.why)
        }
    }

    @Test fun os_mates_de_dois_lances_vencem_qualquer_resposta() {
        val two = MateChallenges.all.filter { it.twoMoves }
        assertEquals(100, two.size)
        two.forEach { drill ->
            val start = Position.fromFen(drill.fen)
            assertTrue(drill.title + " já tem mate em um", start.mates().isEmpty())
            val checked = play(start, drill.solutions.single())
            assertTrue(drill.title, checked.inCheck() && checked.legalMoves().isNotEmpty())
            checked.legalMoves().forEach { answer -> assertTrue(drill.title + " " + answer, checked.make(answer).mates().isNotEmpty()) }
            val next = requireNotNull(drill.next)
            val end = Position.fromFen(next.fen)
            assertTrue(drill.title, play(checked, requireNotNull(drill.reply)).board.contentEquals(end.board))
            assertEquals(drill.title, next.solutions.toSet(), end.mates().map(::name).toSet())
        }
    }

    @Test fun nenhuma_posicao_se_repete() {
        assertEquals(280, MateChallenges.all.map { it.fen.substringBefore(' ') }.distinct().size)
        assertEquals(280, MateChallenges.all.map { it.title }.distinct().size)
    }
}
