package olenastudy.app.data.math

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import olenastudy.app.data.account.FirebaseMathRewardsRemote
import olenastudy.app.data.account.MathRewardsRemote
import olenastudy.app.data.account.RemoteRewards
import olenastudy.app.data.account.RemoteWrite
import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountState
import olenastudy.app.domain.math.MathProgressCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mesclagem igual à web (math-rewards-sync.test.ts) e o sincronizador com conta e aparelho de mentira. */
class MathAccountSyncTest {
    private fun round(id: String, points: Int) = MathChest(id, unlockAt = 0, opened = false)

    private fun rewards(points: Long, rounds: Map<String, Int>, chests: List<MathChest> = emptyList()) =
        MathRewardsCodec.encode(mapOf("foundations" to MathPlaceRewards(points, rounds.keys.toList(), chests, rounds)))

    private fun parsed(raw: String) = MathRewardsCodec.parse(raw).getValue("foundations")

    @Test fun offline_rounds_join_without_counting_the_shared_one_twice() {
        val base = rewards(100, mapOf("shared" to 100), listOf(round("shared", 100)))
        val phone = rewards(250, mapOf("shared" to 100, "phone" to 150), listOf(round("shared", 100), round("phone", 150)))
        val desktop = rewards(300, mapOf("shared" to 100, "desktop" to 200), listOf(round("shared", 100), round("desktop", 200)))
        val merged = MathRewardsMerge.merge(base, phone, desktop)
        assertFalse(merged.conflict)
        assertEquals(450, parsed(merged.value).points)
        assertEquals(3, parsed(merged.value).chests.size)
        // Mesclar de novo com uma cópia velha não muda nada.
        assertEquals(parsed(merged.value), parsed(MathRewardsMerge.merge(merged.value, merged.value, phone).value))
    }

    @Test fun cloud_countdown_loot_and_reveals_survive_a_stale_device() {
        val base = rewards(100, mapOf("one" to 100), listOf(MathChest("one", null, false)))
        val remote = rewards(100, mapOf("one" to 100), listOf(MathChest("one", 11_000, true, cards = listOf("major-00"), revealed = 1, revealedAt = listOf(61_000))))
        val chest = parsed(MathRewardsMerge.merge(base, base, remote).value).chests.single()
        assertEquals(11_000L, chest.unlockAt)
        assertTrue(chest.opened)
        assertEquals(1, chest.revealed)
        assertEquals(listOf("major-00"), chest.cards)
    }

    @Test fun earliest_reveal_dates_win() {
        fun make(revealed: Int, at: List<Long?>?) = rewards(100, mapOf("one" to 100), listOf(MathChest("one", 0, true, cards = listOf("cups-01", "cups-02"), revealed = revealed, revealedAt = at)))
        val chest = parsed(MathRewardsMerge.merge(null, make(1, listOf(1000)), make(2, listOf(900, 2000))).value).chests.single()
        assertEquals(2, chest.revealed)
        assertEquals(listOf<Long?>(900, 2000), chest.revealedAt)
        assertEquals(listOf<Long?>(null, 2000), parsed(MathRewardsMerge.merge(null, make(1, null), make(2, listOf(null, 2000))).value).chests.single().revealedAt)
    }

    @Test fun different_loot_is_a_conflict_and_is_never_rerolled() {
        val base = rewards(100, mapOf("one" to 100), listOf(MathChest("one", 0, false)))
        val local = rewards(100, mapOf("one" to 100), listOf(MathChest("one", 0, true, cards = listOf("major-00"), revealed = 0)))
        val remote = rewards(100, mapOf("one" to 100), listOf(MathChest("one", 0, true, cards = listOf("cups-05"), revealed = 0)))
        val merged = MathRewardsMerge.merge(base, local, remote)
        assertTrue(merged.conflict)
        assertEquals(listOf("major-00"), parsed(merged.value).chests.single().cards)
    }

    @Test fun legacy_totals_are_not_credited_again() {
        val modern = rewards(100, mapOf("one" to 100))
        val legacy = MathRewardsCodec.encode(mapOf("foundations" to MathPlaceRewards(100, listOf("one"))))
        assertEquals(100, parsed(MathRewardsMerge.merge(null, legacy, modern).value).points)
    }

    @Test fun unreadable_account_data_keeps_this_device_and_flags_it() {
        val local = rewards(100, mapOf("one" to 100))
        val merged = MathRewardsMerge.merge(null, local, "corrupt")
        assertTrue(merged.conflict)
        assertEquals(local, merged.value)
    }

    // ---------------------------------------------------------------------------------------
    // Sincronizador

    private class FakeLocal : MathRewardsLocal {
        val prefs = mutableMapOf<String, String>()
        val items = mutableMapOf<String, String>()
        var rewards: String?
            get() = items[MathLocalStore.MATH_PLACE_REWARDS_KEY]
            set(value) { if (value == null) items.remove(MathLocalStore.MATH_PLACE_REWARDS_KEY) else items[MathLocalStore.MATH_PLACE_REWARDS_KEY] = value }
        override fun itemRaw(key: String) = items[key]
        override fun replaceItemIf(key: String, expected: String?, next: String?): Boolean {
            if (items[key] != expected) return false
            if (next == null) items.remove(key) else items[key] = next
            return true
        }
        override fun syncOwner() = prefs[MathLocalStore.SYNC_OWNER_KEY]
        override fun syncMeta(key: String) = prefs[key]
        fun base(uid: String) = prefs[SyncedItem.REWARDS.base(uid)]
        override fun writeSyncMeta(owner: Map<String, String?>): Boolean {
            for ((k, v) in owner) if (v == null) prefs.remove(k) else prefs[k] = v
            return true
        }
    }

    private class FakeRemote : MathRewardsRemote {
        private val items = mutableMapOf<String, String>()
        private val versions = mutableMapOf<String, Int>()
        var failure: AccountFailure? = null
        var writes = 0
        /** Simula outro aparelho gravando entre a leitura e a gravação. */
        var interfere: (() -> Unit)? = null
        inner class Rewards {
            operator fun get(uid: String) = items[uid + "|" + MathLocalStore.MATH_PLACE_REWARDS_KEY]
            operator fun set(uid: String, value: String) { items[uid + "|" + MathLocalStore.MATH_PLACE_REWARDS_KEY] = value }
            fun getValue(uid: String) = items.getValue(uid + "|" + MathLocalStore.MATH_PLACE_REWARDS_KEY)
        }
        val accounts = Rewards()
        fun put(uid: String, key: String, text: String) { items[uid + "|" + key] = text }
        fun get(uid: String, key: String) = items[uid + "|" + key]
        fun bump(uid: String, key: String) { versions[uid + "|" + key] = (versions[uid + "|" + key] ?: 0) + 1 }
        override suspend fun read(uid: String, localKey: String): AccountResult<RemoteRewards> =
            failure?.let { AccountResult.Err(it) } ?: AccountResult.Ok(RemoteRewards(items[uid + "|" + localKey], "\"v" + (versions[uid + "|" + localKey] ?: 0) + "\""))
        override suspend fun write(uid: String, localKey: String, text: String, etag: String): AccountResult<RemoteWrite> {
            failure?.let { return AccountResult.Err(it) }
            interfere?.invoke()
            interfere = null
            if (etag != "\"v" + (versions[uid + "|" + localKey] ?: 0) + "\"") return AccountResult.Ok(RemoteWrite.Changed)
            items[uid + "|" + localKey] = text
            bump(uid, localKey)
            writes++
            return AccountResult.Ok(RemoteWrite.Sent)
        }
    }

    private val state = MutableStateFlow<AccountState>(AccountState.SignedIn("ana", null))

    @Test fun guest_rounds_go_to_the_first_account_and_join_the_web_ones() = runBlocking {
        val local = FakeLocal().apply { rewards = rewards(150, mapOf("phone" to 150)) }
        val remote = FakeRemote().apply { accounts["ana"] = rewards(200, mapOf("web" to 200)) }
        assertEquals(MathSyncStatus.Synced, MathAccountSync(local, remote, state).syncNow())
        assertEquals(350, parsed(remote.accounts.getValue("ana")).points)
        assertEquals(remote.accounts["ana"], local.rewards)
        assertEquals("ana", local.syncOwner())
    }

    @Test fun nothing_is_written_when_the_account_already_has_it() = runBlocking {
        val local = FakeLocal().apply { rewards = rewards(100, mapOf("one" to 100)) }
        val remote = FakeRemote().apply { accounts["ana"] = local.rewards!! }
        MathAccountSync(local, remote, state).syncNow()
        assertEquals(0, remote.writes)
    }

    @Test fun another_device_writing_in_the_middle_is_merged_not_overwritten() = runBlocking {
        val local = FakeLocal().apply { rewards = rewards(100, mapOf("phone" to 100)) }
        val remote = FakeRemote()
        remote.interfere = { remote.accounts["ana"] = rewards(50, mapOf("web" to 50)); remote.bump("ana", MathLocalStore.MATH_PLACE_REWARDS_KEY) }
        assertEquals(MathSyncStatus.Synced, MathAccountSync(local, remote, state).syncNow())
        assertEquals(150, parsed(remote.accounts.getValue("ana")).points)
    }

    @Test fun offline_keeps_the_rounds_and_says_pending() = runBlocking {
        val local = FakeLocal().apply { rewards = rewards(100, mapOf("one" to 100)) }
        val remote = FakeRemote().apply { failure = AccountFailure.Offline }
        assertEquals(MathSyncStatus.Pending, MathAccountSync(local, remote, state).syncNow())
        assertEquals(100, parsed(local.rewards!!).points)
        assertNull(local.base("ana"))
    }

    @Test fun switching_accounts_never_mixes_their_rewards() = runBlocking {
        val local = FakeLocal().apply { rewards = rewards(100, mapOf("ana-round" to 100)) }
        val remote = FakeRemote().apply { accounts["bia"] = rewards(70, mapOf("bia-round" to 70)) }
        val sync = MathAccountSync(local, remote, state)
        sync.syncNow()
        // Ana jogou de novo sem rede e trocou de conta antes de enviar.
        remote.failure = AccountFailure.Offline
        local.rewards = rewards(130, mapOf("ana-round" to 100, "ana-offline" to 30))
        sync.syncNow()
        remote.failure = null
        state.value = AccountState.SignedIn("bia", null)
        sync.syncNow()
        assertEquals(70, parsed(local.rewards!!).points)
        assertEquals(100, parsed(remote.accounts.getValue("ana")).points)
        assertEquals(70, parsed(remote.accounts.getValue("bia")).points)
        // Ana volta: a rodada sem rede, reservada para ela, chega à conta dela.
        state.value = AccountState.SignedIn("ana", null)
        sync.syncNow()
        assertEquals(130, parsed(remote.accounts.getValue("ana")).points)
        assertEquals(70, parsed(remote.accounts.getValue("bia")).points)
    }

    @Test fun signing_out_empties_the_device_and_says_so() = runBlocking {
        val local = FakeLocal().apply { rewards = rewards(100, mapOf("one" to 100)) }
        val remote = FakeRemote()
        val sync = MathAccountSync(local, remote, state)
        sync.syncNow()
        state.value = AccountState.SignedOut
        assertEquals(MathSyncStatus.SignedOut, sync.syncNow())
        assertNull(local.rewards)
        assertNull(local.syncOwner())
    }

    private val masteryKey = "helena.mathGame.v5"
    /** Progresso válido de verdade: o de um passo da partida simulada que a web também gravou (engine-traces.json). */
    private fun mastery(step: Int): String {
        val run = Json.parseToJsonElement(javaClass.getResource("/math/engine-traces.json")!!.readText()).jsonArray.first().jsonObject
        val progress = run.getValue("trace").jsonArray[step].jsonObject.getValue("progress")
        return "{\"foundations\":" + progress + "}"
    }

    @Test fun lesson_progress_from_the_web_reaches_the_app_and_back() = runBlocking {
        val local = FakeLocal().apply { items[masteryKey] = mastery(0) }
        val remote = FakeRemote().apply { put("ana", masteryKey, mastery(8)) }
        MathAccountSync(local, remote, state).syncNow()
        val onDevice = MathProgressCodec.parseMasteryProgress(local.items[masteryKey]).getValue("foundations")
        assertTrue(onDevice.attempts > MathProgressCodec.parseMasteryProgress(mastery(0)).getValue("foundations").attempts)
        assertEquals(onDevice, MathProgressCodec.parseMasteryProgress(remote.get("ana", masteryKey)).getValue("foundations"))
    }

    @Test fun an_account_course_the_app_cannot_read_is_never_overwritten() = runBlocking {
        val local = FakeLocal().apply { items[masteryKey] = mastery(0) }
        val unreadable = "{\"foundations\":{\"level\":0},\"school\":\"???\"}"
        val remote = FakeRemote().apply { put("ana", masteryKey, unreadable) }
        val status = MathAccountSync(local, remote, state).syncNow()
        assertEquals(MathSyncStatus.Conflict, status)
        assertEquals(unreadable, remote.get("ana", masteryKey))
    }

    @Test fun etag_validation_accepts_firebase_tags_only() {
        assertTrue(FirebaseMathRewardsRemote.validEtag("\"abc123\""))
        assertTrue(FirebaseMathRewardsRemote.validEtag("null_etag"))
        assertFalse(FirebaseMathRewardsRemote.validEtag("*"))
        assertFalse(FirebaseMathRewardsRemote.validEtag("W/\"x\""))
        // O texto gravado é o JSON da web: cursos e Poeiras na mesma forma.
        val sample = Json.parseToJsonElement(rewards(100, mapOf("one" to 100), listOf(MathChest("one", null, false)))).jsonObject
        assertEquals("one", sample.getValue("foundations").jsonObject.getValue("chests").jsonArray[0].jsonObject.getValue("id").jsonPrimitive.content)
    }

    // ---------------------------------------------------------------------------------------
    // XP: o livro do aparelho com o xpLedger dentro do perfil da conta

    private val profileKey = "helena.profile.v1"

    private fun ledger(total: Long, rewards: Map<String, Long>) = Json.parseToJsonElement(
        "{\"total\":$total,\"receipts\":[" + rewards.keys.joinToString(",") { "\"$it\"" } + "],\"legacy\":${total - rewards.values.sum()}," +
            "\"legacyReceipts\":[],\"rewards\":{" + rewards.entries.joinToString(",") { "\"${it.key}\":${it.value}" } + "}}",
    ).toString()

    private fun profileWith(xp: String?) =
        "{\"name\":\"Ana\",\"avatar\":\"a.png\",\"socialLinks\":[\"x\"]" + (if (xp != null) ",\"xpLedger\":$xp" else "") + "}"

    private fun xpOf(profile: String) =
        olenastudy.app.data.account.AccountXp.parse(Json.parseToJsonElement(profile).jsonObject["xpLedger"])!!

    @Test fun app_xp_reaches_the_account_profile_and_keeps_every_other_field() = runBlocking {
        val local = FakeLocal().apply { items[MathLocalStore.XP_LEDGER_KEY] = ledger(120, mapOf("round-a" to 120)) }
        val remote = FakeRemote().apply { put("ana", profileKey, profileWith(ledger(50, mapOf("web-1" to 50)))) }
        assertEquals(MathSyncStatus.Synced, MathAccountSync(local, remote, state).syncNow())
        val profile = Json.parseToJsonElement(remote.get("ana", profileKey)!!).jsonObject
        assertEquals(170L, xpOf(remote.get("ana", profileKey)!!).total)
        assertEquals("Ana", profile.getValue("name").toString().trim('"'))
        assertEquals("a.png", profile.getValue("avatar").toString().trim('"'))
        assertTrue(profile.containsKey("socialLinks"))
        // O aparelho passa a ter o mesmo livro (e o total da web).
        assertEquals(170L, olenastudy.app.data.account.AccountXp.parse(Json.parseToJsonElement(local.items.getValue(MathLocalStore.XP_LEDGER_KEY)))!!.total)
    }

    @Test fun web_xp_reaches_the_app_and_the_same_round_counts_once() = runBlocking {
        val local = FakeLocal().apply { items[MathLocalStore.XP_LEDGER_KEY] = ledger(100, mapOf("shared" to 100)) }
        val remote = FakeRemote().apply { put("ana", profileKey, profileWith(ledger(180, mapOf("shared" to 100, "web-only" to 80)))) }
        MathAccountSync(local, remote, state).syncNow()
        assertEquals(180L, olenastudy.app.data.account.AccountXp.parse(Json.parseToJsonElement(local.items.getValue(MathLocalStore.XP_LEDGER_KEY)))!!.total)
        assertEquals(0, remote.writes)
    }

    @Test fun xp_never_creates_a_profile_the_account_does_not_have() = runBlocking {
        val local = FakeLocal().apply { items[MathLocalStore.XP_LEDGER_KEY] = ledger(40, mapOf("r" to 40)) }
        val remote = FakeRemote()
        assertEquals(MathSyncStatus.Synced, MathAccountSync(local, remote, state).syncNow())
        assertEquals(null, remote.get("ana", profileKey))
        assertEquals(40L, olenastudy.app.data.account.AccountXp.parse(Json.parseToJsonElement(local.items.getValue(MathLocalStore.XP_LEDGER_KEY)))!!.total)
    }

    @Test fun an_unreadable_xp_book_is_a_conflict_and_is_never_replaced() = runBlocking {
        val broken = "{\"total\":\"muito\"}"
        val local = FakeLocal().apply { items[MathLocalStore.XP_LEDGER_KEY] = broken }
        val remote = FakeRemote().apply { put("ana", profileKey, profileWith(ledger(50, mapOf("w" to 50)))) }
        assertEquals(MathSyncStatus.Conflict, MathAccountSync(local, remote, state).syncNow())
        assertEquals(broken, local.items[MathLocalStore.XP_LEDGER_KEY])
        assertEquals(50L, xpOf(remote.get("ana", profileKey)!!).total)
    }

    @Test fun xp_of_one_account_never_reaches_another() = runBlocking {
        val local = FakeLocal().apply { items[MathLocalStore.XP_LEDGER_KEY] = ledger(90, mapOf("ana-round" to 90)) }
        val remote = FakeRemote().apply {
            put("ana", profileKey, profileWith(null))
            put("bia", profileKey, profileWith(ledger(10, mapOf("bia-round" to 10))))
        }
        val sync = MathAccountSync(local, remote, state)
        sync.syncNow()
        state.value = AccountState.SignedIn("bia", null)
        sync.syncNow()
        assertEquals(10L, xpOf(remote.get("bia", profileKey)!!).total)
        assertEquals(90L, xpOf(remote.get("ana", profileKey)!!).total)
        state.value = AccountState.SignedIn("ana", null)
    }
}
