package olenastudy.app.domain.chess

import kotlin.random.Random

/** As aberturas que a Olena conhece: ela segue uma delas enquanto a partida combinar e diz o nome. São linhas clássicas, de conhecimento comum. */
object Openings {
    class Line(val name: String, val moves: List<String>, val styles: Set<OlenaStyle>)

    private val A = OlenaStyle.Attack
    private val D = OlenaStyle.Defense
    private val T = OlenaStyle.Trades
    private fun line(name: String, moves: String, vararg styles: OlenaStyle) = Line(name, moves.split(" "), styles.toSet() + OlenaStyle.Balanced)

    val lines = listOf(
        line("Defesa Siciliana, Dragão", "e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 g7g6 c1e3 f8g7 f2f3 e8g8", A),
        line("Defesa Siciliana, Najdorf", "e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6 c1e3 e7e5 d4b3 f8e7", A),
        line("Defesa Siciliana, Alapin", "e2e4 c7c5 c2c3 g8f6 e4e5 f6d5 d2d4 c5d4 c3d4 d7d6", A),
        line("Defesa Siciliana Fechada", "e2e4 c7c5 b1c3 b8c6 g2g3 g7g6 f1g2 f8g7 d2d3 d7d6", A),
        line("Abertura Italiana", "e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 c2c3 g8f6 d2d3 d7d6 e1g1 a7a6", A, T),
        line("Defesa dos Dois Cavalos", "e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 d2d3 f8e7 e1g1 e8g8", D),
        line("Ruy López, Berlim", "e2e4 e7e5 g1f3 b8c6 f1b5 g8f6 e1g1 f6e4 d2d4 e4d6 b5c6 d7c6 d4e5 d6f5", T, D),
        line("Ruy López Fechada", "e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 e1g1 f8e7 f1e1 b7b5 a4b3 d7d6 c2c3 e8g8", D),
        line("Abertura Escocesa", "e2e4 e7e5 g1f3 b8c6 d2d4 e5d4 f3d4 g8f6 d4c6 b7c6", T),
        line("Gambito do Rei", "e2e4 e7e5 f2f4 e5f4 g1f3 g7g5 h2h4 g5g4 f3e5 g8f6", A),
        line("Abertura Vienense", "e2e4 e7e5 b1c3 g8f6 f2f4 d7d5 f4e5 f6e4", A),
        line("Defesa contra o mate do pastor", "e2e4 e7e5 f1c4 b8c6 d1h5 g7g6 h5f3 g8f6", D),
        line("Defesa contra a dama cedo", "e2e4 e7e5 d1h5 b8c6 f1c4 g7g6 h5f3 g8f6", D),
        line("Defesa Francesa", "e2e4 e7e6 d2d4 d7d5 e4e5 c7c5 c2c3 b8c6 g1f3 d8b6", D),
        line("Defesa Francesa, Trocas", "e2e4 e7e6 d2d4 d7d5 e4d5 e6d5 g1f3 g8f6 f1d3 f8d6", T, D),
        line("Defesa Caro-Kann", "e2e4 c7c6 d2d4 d7d5 b1c3 d5e4 c3e4 c8f5 e4g3 f5g6 h2h4 h7h6", D),
        line("Defesa Caro-Kann, Trocas", "e2e4 c7c6 d2d4 d7d5 e4d5 c6d5 f1d3 b8c6 c2c3 g8f6", T, D),
        line("Defesa Escandinava", "e2e4 d7d5 e4d5 d8d5 b1c3 d5a5 d2d4 g8f6 g1f3 c7c6", T),
        line("Gambito da Dama Recusado", "d2d4 d7d5 c2c4 e7e6 b1c3 g8f6 c1g5 f8e7 e2e3 e8g8 g1f3 b8d7", D),
        line("Gambito da Dama Aceito", "d2d4 d7d5 c2c4 d5c4 g1f3 g8f6 e2e3 e7e6 f1c4 c7c5", T),
        line("Defesa Eslava", "d2d4 d7d5 c2c4 c7c6 g1f3 g8f6 b1c3 d5c4 a2a4 c8f5", D),
        line("Defesa Índia do Rei", "d2d4 g8f6 c2c4 g7g6 b1c3 f8g7 e2e4 d7d6 g1f3 e8g8 f1e2 e7e5", A),
        line("Defesa Nimzoíndia", "d2d4 g8f6 c2c4 e7e6 b1c3 f8b4 e2e3 e8g8 f1d3 d7d5", T),
        line("Sistema Londres", "d2d4 d7d5 c1f4 g8f6 e2e3 c7c5 c2c3 b8c6 b1d2 e7e6 g1f3 f8d6", D, T),
        line("Sistema Londres", "d2d4 d7d5 g1f3 g8f6 c1f4 c7c5 e2e3 b8c6 c2c3 e7e6", D, T),
        line("Abertura Inglesa", "c2c4 e7e5 b1c3 g8f6 g1f3 b8c6 g2g3 d7d5 c4d5 f6d5", A, T),
        line("Abertura Réti", "g1f3 d7d5 g2g3 g8f6 f1g2 e7e6 e1g1 f8e7 d2d3 e8g8", D),
        line("Abertura Bird", "f2f4 d7d5 g1f3 g8f6 e2e3 g7g6", A),
    )

    private fun matching(history: List<Move>): List<Line> {
        val played = history.map { it.toString() }
        return lines.filter { it.moves.size >= played.size && it.moves.subList(0, played.size) == played }
    }

    /** O próximo lance de livro, de preferência numa abertura do [style], ou nulo se a partida já saiu do que ela conhece. */
    fun reply(position: Position, history: List<Move>, style: OlenaStyle, random: Random): Move? {
        val known = matching(history).filter { it.moves.size > history.size }
        val fit = known.filter { style in it.styles && (style == OlenaStyle.Balanced || it.styles.size > 1) }.ifEmpty { known }
        if (fit.isEmpty()) return null
        val next = fit[random.nextInt(fit.size)].moves[history.size]
        return position.legalMoves().firstOrNull { it.toString() == next }
    }

    /** O nome da abertura, quando só uma família combina com os lances jogados. */
    fun nameOf(history: List<Move>): String? {
        if (history.size < 3) return null
        val played = history.map { it.toString() }
        val names = lines.filter { line -> minOf(line.moves.size, played.size).let { it >= 3 && line.moves.subList(0, it) == played.subList(0, it) } }.map { it.name }.distinct()
        if (names.size == 1) return names.first()
        // Várias variantes da mesma defesa: diz só a parte em comum ("Defesa Siciliana").
        return names.map { it.substringBefore(",") }.distinct().singleOrNull()
    }
}
