package olenastudy.app.domain.chess

import olenastudy.app.domain.plan.PlanSubjects
import olenastudy.app.domain.plan.PlanTopics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DrillsTest {
    private fun move(position: Position, text: String): Move {
        val from = Sq.parse(text.substring(0, 2))
        val to = Sq.parse(text.substring(2, 4))
        val legal = position.legalMoves().filter { it.from == from && it.to == to }
        assertTrue("lance ilegal $text em ${position.board.size}", legal.isNotEmpty())
        // Promoção vira dama.
        return legal.maxByOrNull { it.promotion } ?: legal.first()
    }

    @Test fun todo_exercicio_tem_posicao_valida_e_solucoes_legais() {
        ChessDrills.allDrills.forEach { drill ->
            val position = Position.fromFen(drill.fen)
            assertTrue(drill.title + ": vez das brancas", position.whiteToMove)
            assertTrue(drill.title + ": sem solução", drill.solutions.isNotEmpty())
            drill.solutions.forEach { text ->
                val next = position.make(move(position, text))
                if (drill.mate) assertEquals(drill.title + " $text não é mate", Outcome.Checkmate(true), next.outcome())
            }
            assertTrue(drill.title, drill.prompt.isNotBlank() && drill.why.isNotBlank())
        }
    }

    @Test fun demonstracoes_sao_jogadas_legais_em_sequencia() {
        ChessDrills.allDrills.filter { it.demo.isNotEmpty() }.forEach { drill ->
            var position = Position.fromFen(requireNotNull(drill.demoFen) { drill.title })
            drill.demo.forEach { step ->
                position = position.make(move(position, step.move))
                assertTrue(drill.title, step.say.isNotBlank())
            }
        }
    }

    @Test fun todo_topico_do_xadrez_tem_pelo_menos_dois_exercicios_e_nenhum_outro_assunto_usa_os_nomes() {
        val topics = PlanTopics.of("chess", null).flatten()
        topics.forEach { assertTrue(it, ChessDrills.of(it).size >= 2) }
        assertEquals(emptySet<String>(), ChessDrills.topics - topics.toSet())
        PlanSubjects.all.filter { it.id != "chess" }.forEach { subject ->
            val others = PlanTopics.of(subject.id, null).flatten().toSet() + PlanTopics.of(subject.id, "ENEM").flatten().toSet()
            assertEquals(subject.id, emptySet<String>(), others intersect ChessDrills.topics)
        }
    }

    @Test fun os_circulos_de_uma_estrada_nao_repetem_exercicio() {
        ChessDrills.topics.forEach { topic ->
            (0..5).forEach { seed ->
                val picked = (0..2).mapNotNull { ChessDrills.pick(topic, it, seed) }
                assertEquals(topic, picked.size, picked.map { it.title }.distinct().size)
            }
        }
    }

    @Test fun nenhum_texto_tem_travessao() {
        ChessDrills.allDrills.forEach { d ->
            val text = listOf(d.title, d.prompt, d.why) + d.demo.map { it.say }
            assertTrue(d.title, text.none { "—" in it || "–" in it })
        }
    }
}
