package olenastudy.app.domain.chess

/**
 * O ritmo de um lance, em milissegundos, lido pelo desenho e pelo som para as batidas caírem juntas. [arrive] é quando a peça toca o
 * tabuleiro (ou a vítima); numa captura ela ainda leva [crush] para prensar a de baixo, que estoura em [burst].
 */
class ChessTempo(val type: Int, val squares: Int, val capture: Boolean, val dropped: Boolean, val castle: Boolean) {
    val arrive: Int = when {
        dropped && capture -> if (type == 6) 330 else 270
        dropped -> 150
        castle -> 340
        capture -> when (type) { 1 -> 480; 2 -> 640; 3 -> 420 + 34 * squares; 4 -> 540 + 36 * squares; 5 -> 520 + 34 * squares; else -> 600 }
        else -> when (type) { 1 -> 240 * hops; 2 -> 560; 3 -> 230 + 46 * squares; 4 -> 300 + 56 * squares; 5 -> 290 + 48 * squares; else -> 460 }
    }

    /** Quanto a peça de cima demora para achatar a de baixo: o cavalo é um coice, o rei afunda devagar. */
    val crush: Int = if (!capture) 0 else when (type) { 1 -> 100; 2 -> 75; 3 -> 80; 4 -> 140; 5 -> 120; else -> 220 }
    val burst: Int get() = arrive + crush

    /** O peão anda em pulinhos, um por casa. */
    val hops: Int get() = if (type == 1 && !capture && !dropped) squares.coerceIn(1, 2) else 1

    /** No roque a torre sai depois, salta por cima do rei e pousa aqui. */
    val castleStart: Int get() = 190
    val castleLand: Int get() = 690

    /** Até quando o lance prende o tabuleiro. Depois disso o resto (cacos, balanço) continua sozinho. */
    val total: Int get() = when { capture -> burst + 90; castle -> castleLand; else -> arrive }

    companion object {
        /** Quanto tempo os cacos e o balanço de um lance ainda aparecem depois dele. */
        const val AFTER = 1350
    }
}
