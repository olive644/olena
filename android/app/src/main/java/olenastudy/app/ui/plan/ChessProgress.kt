package olenastudy.app.ui.plan

import android.content.Context
import olenastudy.app.domain.chess.PolianaLevel

/** A força da Olena cresce com as vitórias do aluno neste aparelho: começa fácil, sobe depois de 2 e de 5 vitórias. */
internal fun chessLevelFor(wins: Int): PolianaLevel = when {
    wins < 2 -> PolianaLevel.Easy
    wins < 5 -> PolianaLevel.Normal
    else -> PolianaLevel.Hard
}

/** Quantas partidas o aluno já ganhou, guardado só no aparelho (sem conta, sem rede). */
internal object ChessProgress {
    private const val FILE = "chess_progress"
    private const val WINS = "wins"

    fun wins(context: Context): Int = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getInt(WINS, 0)

    fun addWin(context: Context) {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        prefs.edit().putInt(WINS, prefs.getInt(WINS, 0) + 1).apply()
    }
}
