package olenastudy.app.data.math

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import olenastudy.app.data.account.FirebaseMathRewardsRemote
import olenastudy.app.data.account.MathRewardsRemote
import olenastudy.app.data.account.RemoteRewards
import olenastudy.app.data.account.RemoteWrite
import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountState
import olenastudy.app.domain.english.EnglishLedger
import olenastudy.app.domain.english.EnglishPartRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Livro e recompensas de Inglês na conta: união que só cresce, mesma mescla da Matemática, isolamento entre contas. */
class EnglishAccountSyncTest {
    private fun ledger(vararg parts: Pair<Int, EnglishPartRecord>): String {
        val list = MutableList(8) { EnglishPartRecord() }
        for ((index, record) in parts) list[index] = record
        return EnglishLedger.serialize(list)
    }

    private fun parts(raw: String) = EnglishLedger.parse(raw, 8)!!

    @Test fun ledger_merge_is_a_union_that_never_shrinks() {
        val phone = ledger(0 to EnglishPartRecord(setOf(1, 2, 3)), 1 to EnglishPartRecord(setOf(7), confirmed = true))
        val web = ledger(0 to EnglishPartRecord(setOf(3, 4)), 2 to EnglishPartRecord(setOf(9)))
        val merged = EnglishLedgerMerge.merge(null, phone, web)
        assertFalse(merged.conflict)
        assertFalse(merged.unreadable)
        val result = parts(merged.value)
        assertEquals(setOf(1, 2, 3, 4), result[0].solved)
        assertTrue(result[1].confirmed)
        assertEquals(setOf(9), result[2].solved)
        // Mesclar de novo com a cópia antiga não muda nada.
        assertEquals(merged.value, EnglishLedgerMerge.merge(merged.value, merged.value, phone).value)
    }

    @Test fun an_empty_account_takes_the_device_ledger() {
        val phone = ledger(0 to EnglishPartRecord(setOf(5)))
        val merged = EnglishLedgerMerge.merge(null, phone, "{}")
        assertEquals(setOf(5), parts(merged.value)[0].solved)
        assertFalse(EnglishLedgerMerge.same(merged.value, null))
        assertTrue(EnglishLedgerMerge.same(ledger(), null))
    }

    @Test fun same_ignores_field_order() {
        val a = ledger(0 to EnglishPartRecord(setOf(1, 2), confirmed = true))
        val reordered = """{"english":[{"confirmed":true,"solved":[2,1]},{"solved":[],"confirmed":false},{"solved":[],"confirmed":false},{"solved":[],"confirmed":false},{"solved":[],"confirmed":false},{"solved":[],"confirmed":false},{"solved":[],"confirmed":false},{"solved":[],"confirmed":false}]}"""
        assertTrue(EnglishLedgerMerge.same(a, reordered))
    }

    @Test fun unreadable_ledger_is_never_written_back() {
        val phone = ledger(0 to EnglishPartRecord(setOf(5)))
        val merged = EnglishLedgerMerge.merge(null, phone, "[1,2")
        assertTrue(merged.unreadable)
        assertEquals(phone, merged.value)
    }

    @Test fun english_keys_are_allowed_for_the_account_only_in_the_remote_whitelist() {
        assertTrue(EnglishLedger.KEY in FirebaseMathRewardsRemote.ALLOWED_KEYS)
        assertTrue(MathLocalStore.ENGLISH_REWARDS_KEY in FirebaseMathRewardsRemote.ALLOWED_KEYS)
        assertTrue(SyncedItem.ENGLISH_PROGRESS in SyncedItem.ALL && SyncedItem.ENGLISH_REWARDS in SyncedItem.ALL)
    }

    // ---------------------------------------------------------------------------------------

    private class FakeLocal : MathRewardsLocal {
        val prefs = mutableMapOf<String, String>()
        val items = mutableMapOf<String, String>()
        override fun itemRaw(key: String) = items[key]
        override fun replaceItemIf(key: String, expected: String?, next: String?): Boolean {
            if (items[key] != expected) return false
            if (next == null) items.remove(key) else items[key] = next
            return true
        }
        override fun syncOwner() = prefs[MathLocalStore.SYNC_OWNER_KEY]
        override fun syncMeta(key: String) = prefs[key]
        override fun writeSyncMeta(owner: Map<String, String?>): Boolean {
            for ((k, v) in owner) if (v == null) prefs.remove(k) else prefs[k] = v
            return true
        }
    }

    private class FakeRemote : MathRewardsRemote {
        val items = mutableMapOf<String, String>()
        private val versions = mutableMapOf<String, Int>()
        var failure: AccountFailure? = null
        override suspend fun read(uid: String, localKey: String): AccountResult<RemoteRewards> =
            failure?.let { AccountResult.Err(it) } ?: AccountResult.Ok(RemoteRewards(items["$uid|$localKey"], "\"v" + (versions["$uid|$localKey"] ?: 0) + "\""))
        override suspend fun write(uid: String, localKey: String, text: String, etag: String): AccountResult<RemoteWrite> {
            failure?.let { return AccountResult.Err(it) }
            items["$uid|$localKey"] = text
            versions["$uid|$localKey"] = (versions["$uid|$localKey"] ?: 0) + 1
            return AccountResult.Ok(RemoteWrite.Sent)
        }
    }

    private val state = MutableStateFlow<AccountState>(AccountState.SignedIn("ana", null))

    @Test fun device_progress_joins_the_account_ledger_and_rewards() = runBlocking {
        val local = FakeLocal().apply { items[EnglishLedger.KEY] = ledger(0 to EnglishPartRecord(setOf(1, 2))) }
        val remote = FakeRemote().apply { items["ana|${EnglishLedger.KEY}"] = ledger(0 to EnglishPartRecord(setOf(2, 3), confirmed = true)) }
        assertEquals(MathSyncStatus.Synced, MathAccountSync(local, remote, state).syncNow())
        val onAccount = parts(remote.items.getValue("ana|${EnglishLedger.KEY}"))
        assertEquals(setOf(1, 2, 3), onAccount[0].solved)
        assertTrue(onAccount[0].confirmed)
        assertEquals(onAccount, parts(local.items.getValue(EnglishLedger.KEY)))
    }

    @Test fun english_rewards_are_merged_by_receipt_and_not_counted_twice() = runBlocking {
        fun rewards(points: Long, rounds: Map<String, Int>) =
            MathRewardsCodec.encode(mapOf("english-english" to MathPlaceRewards(points, rounds.keys.toList(), emptyList(), rounds)))
        val local = FakeLocal().apply { items[MathLocalStore.ENGLISH_REWARDS_KEY] = rewards(40, mapOf("english:arcade:a:0" to 20, "english:arcade:a:1" to 20)) }
        val remote = FakeRemote().apply { items["ana|${MathLocalStore.ENGLISH_REWARDS_KEY}"] = rewards(20, mapOf("english:arcade:a:0" to 20)) }
        MathAccountSync(local, remote, state).syncNow()
        val onAccount = MathRewardsCodec.parse(remote.items.getValue("ana|${MathLocalStore.ENGLISH_REWARDS_KEY}")).getValue("english-english")
        assertEquals(40L, onAccount.points)
    }

    @Test fun signing_out_keeps_english_progress_for_the_account_and_empties_the_device() = runBlocking {
        val local = FakeLocal().apply { items[EnglishLedger.KEY] = ledger(0 to EnglishPartRecord(setOf(1))) }
        val remote = FakeRemote()
        val sync = MathAccountSync(local, remote, state)
        sync.syncNow()
        state.value = AccountState.SignedOut
        sync.syncNow()
        assertNull(local.items[EnglishLedger.KEY])
        // Outra conta não recebe o livro da anterior.
        state.value = AccountState.SignedIn("bia", null)
        sync.syncNow()
        assertNull(remote.items["bia|${EnglishLedger.KEY}"])
        assertEquals(setOf(1), parts(remote.items.getValue("ana|${EnglishLedger.KEY}"))[0].solved)
    }

    @Test fun offline_keeps_the_ledger_and_says_pending() = runBlocking {
        val local = FakeLocal().apply { items[EnglishLedger.KEY] = ledger(0 to EnglishPartRecord(setOf(1))) }
        val remote = FakeRemote().apply { failure = AccountFailure.Offline }
        assertEquals(MathSyncStatus.Pending, MathAccountSync(local, remote, state).syncNow())
        assertEquals(setOf(1), parts(local.items.getValue(EnglishLedger.KEY))[0].solved)
    }

    // ---------------------------------------------------------------------------------------
    // Registro do app (revisão, histórico e contadores)

    private fun deviceRecord(id: String, correct: Int, attempts: Int = 0, playAt: Long = 0) = olenastudy.app.domain.english.EnglishDeviceRecord.serialize(
        olenastudy.app.domain.english.EnglishDeviceRecord(
            mapOf(id to olenastudy.app.domain.english.EnglishStats(correct = correct)),
            kotlinx.serialization.json.JsonObject(mapOf("attempts" to kotlinx.serialization.json.JsonPrimitive(attempts))), playAt,
        ),
    )

    @Test fun device_record_joins_the_phone_and_the_other_device_through_the_account() = runBlocking {
        val key = olenastudy.app.domain.english.EnglishDeviceRecord.KEY
        val local = FakeLocal().apply { items[key] = deviceRecord("aaaaaaaa", 10, attempts = 12, playAt = 200) }
        val remote = FakeRemote().apply { items["ana|$key"] = deviceRecord("bbbbbbbb", 7, attempts = 4, playAt = 100) }
        assertEquals(MathSyncStatus.Synced, MathAccountSync(local, remote, state).syncNow())
        val onAccount = olenastudy.app.domain.english.EnglishDeviceRecord.parse(remote.items.getValue("ana|$key"))!!
        assertEquals(17, onAccount.total().correct)
        assertEquals(setOf("aaaaaaaa", "bbbbbbbb"), onAccount.devices.keys)
        assertEquals(200L, onAccount.playAt)
        assertEquals(olenastudy.app.domain.english.EnglishDeviceRecord.parse(local.items.getValue(key)), onAccount)
    }

    @Test fun device_record_is_written_at_most_once_per_gap_and_then_follows_up() = runBlocking {
        val key = olenastudy.app.domain.english.EnglishDeviceRecord.KEY
        var now = 1_000_000L
        val local = FakeLocal().apply { items[key] = deviceRecord("aaaaaaaa", 1) }
        val remote = FakeRemote()
        val sync = MathAccountSync(local, remote, state, clock = { now })
        sync.syncNow()
        assertEquals(1, olenastudy.app.domain.english.EnglishDeviceRecord.parse(remote.items.getValue("ana|$key"))!!.total().correct)
        local.items[key] = deviceRecord("aaaaaaaa", 2)
        now += 5_000
        sync.syncNow()
        // Dentro da espera nada vai à conta.
        assertEquals(1, olenastudy.app.domain.english.EnglishDeviceRecord.parse(remote.items.getValue("ana|$key"))!!.total().correct)
        now += 30_000
        sync.syncNow()
        assertEquals(2, olenastudy.app.domain.english.EnglishDeviceRecord.parse(remote.items.getValue("ana|$key"))!!.total().correct)
    }

    @Test fun unreadable_device_record_on_the_account_is_never_overwritten() = runBlocking {
        val key = olenastudy.app.domain.english.EnglishDeviceRecord.KEY
        val local = FakeLocal().apply { items[key] = deviceRecord("aaaaaaaa", 1) }
        val remote = FakeRemote().apply { items["ana|$key"] = "[1,2" }
        assertEquals(MathSyncStatus.Conflict, MathAccountSync(local, remote, state).syncNow())
        assertEquals("[1,2", remote.items["ana|$key"])
    }
}
