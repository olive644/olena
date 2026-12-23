package olenastudy.app.domain.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EloTest {
    @Test fun vitoria_sobe_derrota_desce_e_empate_fica_perto() {
        val start = ChessElo.START
        val opponent = ChessElo.opponent(PolianaLevel.Normal)
        assertTrue(ChessElo.after(start, opponent, 1.0) > start)
        assertTrue(ChessElo.after(start, opponent, 0.0) <= start)
        assertTrue(ChessElo.after(1000, 250, 0.5) < 1000)
    }

    @Test fun elo_nao_passa_do_piso_e_ganhar_de_nivel_forte_rende_mais() {
        assertEquals(ChessElo.FLOOR, ChessElo.after(ChessElo.FLOOR, 250, 0.0))
        val easy = ChessElo.after(300, ChessElo.opponent(PolianaLevel.Easy), 1.0) - 300
        val hard = ChessElo.after(300, ChessElo.opponent(PolianaLevel.Hard), 1.0) - 300
        assertTrue(hard > easy)
    }

    @Test fun xp_por_resultado() {
        assertEquals(30, ChessElo.xp(1))
        assertEquals(15, ChessElo.xp(0))
        assertEquals(8, ChessElo.xp(-1))
    }
}
