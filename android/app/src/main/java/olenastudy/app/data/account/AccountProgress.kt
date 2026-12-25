package olenastudy.app.data.account

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sqrt
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

/** Chaves do armazenamento sincronizado da web (localStorage) que a conta guarda em users/{uid}/stateV2/items. */
object AccountStateKeys {
    const val XP_LEDGER = "helena.room-xp.v1"
    const val PROFILE = "helena.profile.v1"
    const val MATH_REWARDS = "helena.mathPlaceRewards.v1"
    const val ENGLISH_REWARDS = "helena.englishRewards.v1"

    /**
     * Nomes de localStorage têm pontos, proibidos como filho do Realtime Database. O transporte usa
     * `k_` mais base64url sem preenchimento (docs/ACCOUNT_SYNC_SETUP.md, "Formato de transporte").
     */
    fun wire(key: String): String = "k_" + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(key.toByteArray(Charsets.UTF_8))
}

private val json = Json { ignoreUnknownKeys = true }
private const val MAX_SAFE = 9_007_199_254_740_991L

private fun parseObject(text: String?): JsonObject? =
    if (text.isNullOrBlank()) null else try { json.parseToJsonElement(text) as? JsonObject } catch (_: SerializationException) { null }

private fun safeCount(element: JsonElement?, max: Long = MAX_SAFE): Long? =
    (element as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull?.takeIf { it in 0..max }

// ---------------------------------------------------------------------------------------------
// XP e nível (src/domain/xp-ledger.ts e profile-study.ts)
// ---------------------------------------------------------------------------------------------

/** Livro de XP da conta. `legacy` é o que sobra do total que não tem recibo por recompensa. */
data class XpLedger(val total: Long, val receipts: List<String>, val legacy: Long, val legacyReceipts: List<String>, val rewards: Map<String, Long>)

data class ProfileLevel(val xp: Long, val level: Long, val current: Long, val next: Long)

object AccountXp {
    /** `parseXpLedger` da web, regra por regra. Qualquer inconsistência invalida o livro inteiro. */
    fun parse(value: JsonElement?): XpLedger? {
        val obj = value as? JsonObject ?: return null
        val total = safeCount(obj["total"]) ?: return null
        val receiptsRaw = obj["receipts"] as? JsonArray ?: return null
        val receipts = receiptsRaw.map { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content ?: return null }
        val rewards = LinkedHashMap<String, Long>()
        if (obj.containsKey("rewards")) {
            val raw = obj["rewards"] as? JsonObject ?: return null
            for ((id, amount) in raw) {
                if (id !in receipts) return null
                rewards[id] = safeCount(amount, 10_000) ?: return null
            }
        }
        val sum = rewards.values.sum()
        if (sum > total) return null
        val legacyReceipts =
            if (obj.containsKey("legacyReceipts")) {
                val array = obj["legacyReceipts"] as? JsonArray ?: return null
                array.map { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content?.takeIf { id -> id in receipts } ?: return null }
            } else {
                receipts
            }
        return XpLedger(total, receipts.distinct(), total - sum, legacyReceipts, rewards)
    }

    /** `mergeXpLedgers`: livros inválidos são ignorados; o total nunca diminui; recibos e recompensas se unem. */
    fun merge(ledgers: List<XpLedger>): XpLedger? {
        if (ledgers.isEmpty()) return null
        val legacyReceipts = ledgers.flatMap { it.legacyReceipts }.distinct().sorted()
        val rewards = HashMap<String, Long>()
        for (ledger in ledgers) for ((id, amount) in ledger.rewards) if (id !in legacyReceipts) rewards[id] = max(rewards[id] ?: 0L, amount)
        val sum = rewards.values.sum()
        val total = minOf(MAX_SAFE, max(ledgers.maxOf { it.total }, ledgers.maxOf { it.legacy } + sum))
        return XpLedger(
            total = total,
            receipts = ledgers.flatMap { it.receipts }.distinct().sorted(),
            legacy = total - sum,
            legacyReceipts = legacyReceipts,
            rewards = rewards.toSortedMap(),
        )
    }

    /**
     * XP da conta: o livro `helena.room-xp.v1` e o `xpLedger` dentro de `helena.profile.v1`, mesclados como
     * `readRoomXp` da web. Nenhum dos dois presente = a conta não tem XP registrado (0), não um erro.
     */
    fun total(roomLedgerJson: String?, profileJson: String?, deviceJson: String? = null): Long = ledger(roomLedgerJson, profileJson, deviceJson)?.total ?: 0L

    /** O livro mesclado de [total], com as recompensas por recibo; nulo quando a conta não tem XP registrado. */
    fun ledger(roomLedgerJson: String?, profileJson: String?, deviceJson: String? = null): XpLedger? {
        fun read(text: String?) = try { if (text.isNullOrBlank()) null else json.parseToJsonElement(text) } catch (_: SerializationException) { null }
        val inProfile = parseObject(profileJson)?.get("xpLedger")
        return merge(listOfNotNull(parse(read(roomLedgerJson)), parse(inProfile), parse(read(deviceJson))))
    }

    /** `profileLevel` da web: nível N custa 50 * N * (N + 3) / 2 de XP acumulado, e cada nível pede 50 a mais que o anterior. */
    fun level(points: Long): ProfileLevel {
        val xp = if (points >= 0) points else 0L
        fun threshold(count: Long) = 50L * count * (count + 3) / 2
        var completed = max(0.0, floor((sqrt(9.0 + 8.0 * xp / 50.0) - 3.0) / 2.0)).toLong()
        while (threshold(completed + 1) <= xp) completed++
        while (threshold(completed) > xp) completed--
        return ProfileLevel(xp, completed + 1, xp - threshold(completed), 100L + completed * 50L)
    }
}

// ---------------------------------------------------------------------------------------------
// Cartas obtidas (src/data/math-place-rewards.ts: oliverCollection e oliverCardDates)
// ---------------------------------------------------------------------------------------------

object AccountCards {
    private val SUITS = listOf("wands", "cups", "swords", "pentacles")

    /** Ids de carta ativos do site (ARCANA_IDS): major-00 a major-21 e os quatro naipes de 01 a 14. */
    val arcanaIds: Set<String> =
        buildSet {
            for (i in 0..21) add("major-%02d".format(i))
            for (suit in SUITS) for (i in 1..14) add("$suit-%02d".format(i))
        }

    /** `activeArcanaId`: a Estrela antiga vira major-17; id fora do catálogo ativo não conta. */
    fun activeId(value: String?): String? = if (value == "oliver-star-tarot") "major-17" else value?.takeIf { it in arcanaIds }

    /**
     * Cartas realmente reveladas, com a data mais antiga em que cada uma foi revelada (ou nulo se não há data).
     * Entra o texto de `helena.mathPlaceRewards.v1` e o de `helena.englishRewards.v1`. Como `parseMathRewards` da web,
     * um curso com qualquer baú fora do formato é descartado inteiro, nunca aproveitado em parte.
     */
    fun earned(vararg rewardsJson: String?): Map<String, Long?> {
        val result = LinkedHashMap<String, Long?>()
        val seen = HashSet<String>()
        for (text in rewardsJson) {
            val root = parseObject(text) ?: continue
            for ((_, courseElement) in root) {
                val chests = validCourse(courseElement) ?: continue
                for (chest in chests) {
                    val cards = cardsOf(chest)
                    val revealed = ((chest["revealed"] as? JsonPrimitive)?.longOrNull ?: 0L).toInt().coerceIn(0, cards.size)
                    val dates = chest["revealedAt"] as? JsonArray
                    cards.take(revealed).forEachIndexed { index, id ->
                        val at = (dates?.getOrNull(index) as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull
                        val old = result[id]
                        result[id] = if (id !in seen) at else if (at != null && (old == null || at < old)) at else old
                        seen += id
                    }
                }
            }
        }
        return result
    }

    private fun cardsOf(chest: JsonObject): List<String> {
        val arcana = (chest["arcana"] as? JsonPrimitive)?.contentOrNull
        val raw =
            if (arcana != null) {
                listOf(arcana)
            } else {
                (chest["cards"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content } ?: emptyList()
            }
        return raw.mapNotNull { activeId(it) }
    }

    /** Valida o curso como `parseMathRewards`; devolve os baús ou nulo se qualquer parte estiver fora do formato. */
    private fun validCourse(element: JsonElement): List<JsonObject>? {
        val course = element as? JsonObject ?: return null
        safeCount(course["points"]) ?: return null
        val receipts = course["receipts"] as? JsonArray ?: return null
        if (receipts.any { (it as? JsonPrimitive)?.isString != true }) return null
        val chests = course["chests"] as? JsonArray ?: return null
        return chests.map { chest -> (chest as? JsonObject)?.takeIf { validChest(it) } ?: return null }
    }

    private fun validChest(chest: JsonObject): Boolean {
        if ((chest["id"] as? JsonPrimitive)?.isString != true) return false
        val opened = (chest["opened"] as? JsonPrimitive)?.booleanOrNull ?: return false
        val revealedAt = chest["revealedAt"]
        if (revealedAt != null) {
            val array = revealedAt as? JsonArray ?: return false
            if (array.size > 2 || array.any { it !is JsonNull && safeCount(it, 8_640_000_000_000_000L) == null }) return false
        }
        val kind = (chest["kind"] as? JsonPrimitive)?.contentOrNull
        if (kind != null && kind != "common" && kind != "arcane") return false
        val arcana = (chest["arcana"] as? JsonPrimitive)?.contentOrNull
        if (arcana != null && (kind != "arcane" || (arcana != "major-17" && arcana != "oliver-star-tarot"))) return false
        if (kind == "arcane" && arcana == null) return false
        val revealed = (chest["revealed"] as? JsonPrimitive)?.longOrNull
        if (arcana != null && opened && (revealed == null || revealed !in 0L..2L)) return false
        val cards = chest["cards"]
        if (cards != null) {
            val array = cards as? JsonArray ?: return false
            if (array.size !in 1..2 || array.any { (it as? JsonPrimitive)?.isString != true }) return false
            if (!opened || revealed == null || revealed !in 0L..array.size.toLong()) return false
        }
        val unlock = chest["unlockAt"]
        if (unlock == null || (unlock !is JsonNull && safeCount(unlock) == null)) return false
        return true
    }
}
