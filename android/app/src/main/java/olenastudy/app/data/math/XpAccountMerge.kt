package olenastudy.app.data.math

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import olenastudy.app.data.account.AccountXp
import olenastudy.app.data.account.XpLedger

/**
 * XP do aparelho (`helena.room-xp.v1`) com o da conta. Na conta o livro mora dentro do registro do perfil
 * (`helena.profile.v1`, campo `xpLedger`), como a web grava em `mergeProfileProgress`: aqui só esse campo muda e
 * todo o resto do perfil é devolvido como veio. O total nunca diminui e a mesma rodada nunca soma duas vezes
 * (`mergeXpLedgers`). Livro ilegível, ou perfil que não é um objeto, é conflito e nunca é regravado.
 */
internal object XpAccountMerge {
    private val json = Json

    fun encode(ledger: XpLedger): JsonObject = JsonObject(
        mapOf(
            "total" to JsonPrimitive(ledger.total),
            "receipts" to JsonArray(ledger.receipts.sorted().map(::JsonPrimitive)),
            "legacy" to JsonPrimitive(ledger.legacy),
            "legacyReceipts" to JsonArray(ledger.legacyReceipts.sorted().map(::JsonPrimitive)),
            "rewards" to JsonObject(ledger.rewards.toSortedMap().mapValues { JsonPrimitive(it.value) }),
        ),
    )

    private fun element(text: String?): JsonElement? =
        if (text.isNullOrBlank()) null else try { json.parseToJsonElement(text) } catch (_: SerializationException) { null }

    /** [localRaw] é o livro do aparelho ("{}" quando ainda não há); [remoteRaw] é o perfil da conta ("{}" quando não há). */
    fun merge(@Suppress("UNUSED_PARAMETER") baseRaw: String?, localRaw: String, remoteRaw: String): MathRewardsMergeResult {
        val localEmpty = localRaw == "{}"
        val local = element(localRaw) as? JsonObject
        val localLedger = if (localEmpty) null else AccountXp.parse(local)
        if (!localEmpty && localLedger == null) return MathRewardsMergeResult(localRaw, conflict = true, unreadable = true)
        if (remoteRaw == "{}") {
            // Conta sem registro de perfil: nada a mesclar nem a criar por aqui.
            return MathRewardsMergeResult(localRaw, conflict = false, remote = null)
        }
        val profile = element(remoteRaw) as? JsonObject ?: return MathRewardsMergeResult(localRaw, conflict = true, unreadable = true)
        val merged = AccountXp.merge(listOfNotNull(localLedger, AccountXp.parse(profile["xpLedger"])))
            ?: return MathRewardsMergeResult(localRaw, conflict = false, remote = remoteRaw)
        val ledger = encode(merged)
        return MathRewardsMergeResult(ledger.toString(), conflict = false, remote = JsonObject(profile + ("xpLedger" to ledger)).toString())
    }

    /** Mesmo conteúdo, qualquer ordem dos campos. Sem [remote]: o livro do aparelho vazio equivale a nada na conta. */
    fun same(merged: String, remote: String?): Boolean {
        if (remote == null) {
            val ledger = AccountXp.parse(element(merged))
            return merged == "{}" || (ledger != null && ledger.total == 0L && ledger.receipts.isEmpty())
        }
        val a = element(merged)
        val b = element(remote)
        return a != null && a == b
    }
}
