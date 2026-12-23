package olenastudy.app.ui.plan

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import java.lang.reflect.Proxy
import olenastudy.app.domain.chess.ChessMistake
import olenastudy.app.domain.chess.ChessRecord
import olenastudy.app.domain.chess.Game
import olenastudy.app.domain.chess.Position
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** O armazenamento do xadrez de verdade, com preferências em memória no lugar das do aparelho. */
class ChessIslandStoreTest {
    private class Phone : ContextWrapper(null) {
        private val files = HashMap<String, SharedPreferences>()
        override fun getApplicationContext(): Context = this
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = files.getOrPut(name) { memory() }

        private fun memory(): SharedPreferences {
            val data = HashMap<String, Any?>()
            lateinit var editor: SharedPreferences.Editor
            val loader = Phone::class.java.classLoader
            // Como no aparelho, nada é gravado antes do apply.
            val pending = ArrayList<() -> Unit>()
            editor = Proxy.newProxyInstance(loader, arrayOf(SharedPreferences.Editor::class.java)) { _, method, args ->
                when {
                    method.name == "apply" || method.name == "commit" -> { pending.forEach { it() }; pending.clear(); if (method.name == "commit") true else null }
                    method.name == "remove" -> { pending += { data.remove(args[0]) }; editor }
                    method.name == "clear" -> { pending += { data.clear() }; editor }
                    else -> { pending += { data[args[0] as String] = args[1] }; editor }
                }
            } as SharedPreferences.Editor
            return Proxy.newProxyInstance(loader, arrayOf(SharedPreferences::class.java)) { _, method, args ->
                when (method.name) {
                    "edit" -> editor
                    "contains" -> args[0] in data
                    "getAll" -> data
                    else -> data[args[0]] ?: args[1]
                }
            } as SharedPreferences
        }
    }

    private fun moves(text: String) = Game().also { g -> text.split(" ").forEach { t -> g.play(g.legalMoves().first { it.toString() == t }) } }.moves.toList()
    private val mate = "e2e4 e7e5 d1h5 b8c6 f1c4 g8f6 h5f7"

    /** O que a sincronização faz: junta e devolve aos dois aparelhos. */
    private fun meet(a: ChessIslandStore, b: ChessIslandStore) {
        val account = ChessRecord.merge(a.export(), b.export())
        a.adopt(account)
        b.adopt(ChessRecord.merge(b.export(), account))
    }

    @Test fun trocar_de_celular_traz_elo_partidas_e_vitorias_e_nada_conta_em_dobro() {
        val old = ChessIslandStore(Phone())
        old.record(1, 240, moves(mate))
        old.record(-1, 240, moves("e2e4 e7e5"))
        val before = listOf(old.elo, old.xp, old.wins, old.games)
        val fresh = ChessIslandStore(Phone())
        repeat(3) { meet(old, fresh) }
        assertEquals(before, listOf(fresh.elo, fresh.xp, fresh.wins, fresh.games))
        assertEquals(before, listOf(old.elo, old.xp, old.wins, old.games))
        assertEquals(2, fresh.history().size)
        // Os troféus antigos chegam sem festa de novidade.
        assertTrue(fresh.claimTrophies(3, 2, null).isEmpty())
        // Cada aparelho segue jogando: as partidas dos dois se somam.
        fresh.record(1, 240, moves(mate))
        old.record(1, 240, moves(mate))
        repeat(2) { meet(old, fresh) }
        assertEquals(4, old.games)
        assertEquals(3, fresh.wins)
        assertEquals(old.elo, fresh.elo)
        assertEquals(old.xp, fresh.xp)
    }

    @Test fun desafio_e_erros_vao_juntos_e_partida_online_paga_uma_vez() {
        val a = ChessIslandStore(Phone())
        val b = ChessIslandStore(Phone())
        val day = java.time.LocalDate.of(2026, 12, 22)
        a.adopt(ChessRecord.merge(a.export(), ChessRecord(mistakes = listOf(ChessMistake("1-2", 1, Position.START_FEN, "a3", "e4", listOf("e2e4"))))))
        assertEquals(1, a.mistakes().size)
        a.solveDaily(day)
        a.solveMistake("1-2")
        meet(a, b)
        assertTrue(b.dailyDone(day) && b.mistakes().isEmpty())
        assertTrue(a.finishOnline("x", 1, 30) > 0)
        assertEquals(0, a.finishOnline("x", 1, 30))
        assertEquals(0, a.finishOnline("curta", 1, 4))
    }

    @Test fun lances_do_servidor_viram_partida_ou_sao_recusados() {
        assertEquals(7, gameFrom(mate)!!.moves.size)
        assertEquals(null, gameFrom("e2e5"))
        assertEquals(0, gameFrom("")!!.moves.size)
    }
}
