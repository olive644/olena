package olenastudy.app.data.account

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountState
import olenastudy.app.domain.chess.ChessRecord
import olenastudy.app.domain.chess.ChessTally
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessAccountSyncTest {
    private class Remote(var text: String? = null) : MathRewardsRemote {
        var version = 0
        var writes = 0
        var before: (() -> Unit)? = null
        override suspend fun read(uid: String, localKey: String) = AccountResult.Ok(RemoteRewards(text, version.toString()))
        override suspend fun write(uid: String, localKey: String, text: String, etag: String): AccountResult<RemoteWrite> {
            before?.also { before = null }?.invoke()
            if (etag != version.toString()) return AccountResult.Ok(RemoteWrite.Changed)
            writes++; version++; this.text = text
            return AccountResult.Ok(RemoteWrite.Sent)
        }
    }

    private class Device(var record: ChessRecord, val owner: String = "u1") : ChessSyncLocal {
        override fun ownsFor(uid: String) = uid == owner
        override fun export() = record
        override fun adopt(record: ChessRecord) { this.record = record }
    }

    private fun sync(remote: Remote, device: Device) = ChessAccountSync(remote, MutableStateFlow(AccountState.SignedIn("u1", null)), { device })
    private fun played(id: String, games: Int) = ChessRecord(mapOf(id to ChessTally(elo = games * 10, xp = games * 8, games = games)))

    @Test fun aparelho_novo_recebe_tudo_e_repetir_nao_regrava() = runBlocking {
        val remote = Remote()
        assertTrue(sync(remote, Device(played("a", 5))).syncNow())
        val fresh = Device(ChessRecord(mapOf("b" to ChessTally())))
        val second = sync(remote, fresh)
        assertTrue(second.syncNow())
        assertEquals(5, fresh.record.total().games)
        assertEquals(50, fresh.record.total().elo)
        val writes = remote.writes
        assertTrue(second.syncNow())
        assertEquals(writes, remote.writes)
    }

    @Test fun gravacao_de_outro_aparelho_no_meio_nao_se_perde() = runBlocking {
        val remote = Remote()
        remote.before = { remote.text = played("b", 3).serialize(); remote.version++ }
        val device = Device(played("a", 2))
        assertTrue(sync(remote, device).syncNow())
        assertEquals(5, ChessRecord.parse(remote.text)!!.total().games)
        assertEquals(5, device.record.total().games)
    }

    @Test fun aparelho_de_outra_conta_e_registro_ilegivel_nao_sao_tocados() = runBlocking {
        val remote = Remote()
        assertFalse(sync(remote, Device(played("a", 2), owner = "u2")).syncNow())
        assertNull(remote.text)
        remote.text = "[1,2]"
        assertFalse(sync(remote, Device(played("a", 2))).syncNow())
        assertEquals("[1,2]", remote.text)
    }

    @Test fun quem_nunca_jogou_nao_grava_nada() = runBlocking {
        val remote = Remote()
        assertTrue(sync(remote, Device(ChessRecord(mapOf("a" to ChessTally())))).syncNow())
        assertEquals(0, remote.writes)
    }

    @Test fun resposta_do_servidor_vira_partida_e_lixo_e_recusado() {
        fun parse(text: String) = ChessMatchApi.match(Json.parseToJsonElement(text) as JsonObject)
        val ok = """{"id":"00000000-0000-4000-8000-000000000000","mine":"black","opponent":{"username":"bia","name":"Bia"},"status":"playing","invitedByMe":false,"moves":"e2e4","result":null,"reason":null,"at":5,"clock":{"mine":540000,"rival":600000,"hold":2000}}"""
        val match = parse(ok)!!
        assertTrue(match.myTurn && !match.white && match.plies == 1 && match.result == null)
        assertNull(parse(ok.replace("e2e4", "e2e9")))
        assertNull(parse(ok.replace("playing", "outro")))
        assertNull(parse(ok.replace("00000000-0000", "../x")))
        assertNull(parse(ok.replace("540000", "-1")))
        assertEquals(MatchStatus.Ready, parse(ok.replace("playing", "ready"))!!.status)
        val same = ChessMatchApi.parsePoll(Json.parseToJsonElement("""{"same":true,"clock":{"mine":1000,"rival":2000,"hold":0}}""") as JsonObject)!!
        assertTrue(same.match == null && same.clock.rival == 2_000L)
    }

    @Test fun o_relogio_so_anda_para_quem_esta_na_vez_e_nunca_fica_negativo() {
        val clock = MatchClock(mine = 540_000, rival = 600_000, hold = 2_000, since = 1_000)
        assertEquals(540_000, clock.left(ofMine = true, running = true, now = 3_000))
        assertEquals(530_000, clock.left(ofMine = true, running = true, now = 13_000))
        assertEquals(600_000, clock.left(ofMine = false, running = false, now = 13_000))
        assertEquals(0, clock.left(ofMine = true, running = true, now = 9_000_000))
    }
}
