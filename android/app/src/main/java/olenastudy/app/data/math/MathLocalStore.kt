package olenastudy.app.data.math

import android.content.Context
import android.content.SharedPreferences
import kotlin.random.Random
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import olenastudy.app.domain.math.CHALLENGE_KEY
import olenastudy.app.domain.math.MASTERY_KEY
import olenastudy.app.domain.math.MATH_COURSE_IDS
import olenastudy.app.domain.math.MATH_GAME_KEY
import olenastudy.app.domain.math.MasteryProgress
import olenastudy.app.domain.math.MathProgressCodec
import olenastudy.app.domain.math.emptyMasteryProgress
import olenastudy.app.domain.math.mergeMasteryProgress
import olenastudy.app.domain.math.validMasteryProgress

/**
 * Cópia no aparelho dos mesmos registros que a web guarda no localStorage: progresso
 * (`helena.mathGame.v3/v4/v5`), pontos e Poeira cósmica (`helena.mathPlaceRewards.v1`) e o livro de XP
 * (`helena.room-xp.v1`). É cache: o envio para a conta entra na etapa de sincronização, com o mesmo formato.
 */
class MathLocalStore(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences("math_island", Context.MODE_PRIVATE)

    fun raw(key: String): String? = prefs.getString(key, null)

    /** readMathGame() da web. */
    fun readMathGame(): Map<String, MasteryProgress> =
        MathProgressCodec.readMathGame(raw(MATH_GAME_KEY), raw(CHALLENGE_KEY), raw(MASTERY_KEY))

    /** mathGameLearning(course): o progresso salvo ou um começo vazio. */
    fun progress(course: String): MasteryProgress = readMathGame()[course] ?: emptyMasteryProgress()

    /** saveMathGame: mescla com o salvo e grava o registro v5 inteiro. */
    fun save(course: String, progress: MasteryProgress): Boolean {
        if (!validMasteryProgress(progress)) return false
        return try {
            val saved = readMathGame().toMutableMap()
            saved[course] = saved[course]?.let { mergeMasteryProgress(it, progress) } ?: progress
            prefs.edit().putString(MASTERY_KEY, MathProgressCodec.encodeAll(saved)).commit()
        } catch (_: Exception) {
            false
        }
    }

    // -----------------------------------------------------------------------------------------
    // Recompensas (math-place-rewards.ts)

    fun rewards(course: String): MathPlaceRewards = MathRewardsCodec.parse(raw(MATH_PLACE_REWARDS_KEY))[course] ?: MathPlaceRewards()

    private fun saveRewards(course: String, value: MathPlaceRewards): MathPlaceRewards {
        val all = MathRewardsCodec.parse(raw(MATH_PLACE_REWARDS_KEY)).toMutableMap()
        all[course] = value
        if (!prefs.edit().putString(MATH_PLACE_REWARDS_KEY, MathRewardsCodec.encode(all)).commit()) error("Não foi possível salvar.")
        return value
    }

    /** finishMathPlace: soma os pontos uma vez por rodada e, com 100 pontos, entrega uma Poeira cósmica. */
    fun finishMathPlace(course: String, id: String, points: Int, random: () -> Double = { Random.nextDouble() }): MathPlaceRewards {
        val value = rewards(course)
        require(id.isNotEmpty() && points >= 0) { "Pontuação inválida." }
        if (value.receipts.contains(id)) return value
        val eligible = points >= COMMON_CHEST_POINTS && value.chests.count { !it.isCollected() } < MAX_MATH_CHESTS
        val roll = if (eligible) random() else 1.0
        require(roll.isFinite() && roll >= 0 && !(eligible && roll >= 1)) { "Sorteio inválido." }
        val arcane = roll < arcaneChestChance(points)
        return saveRewards(
            course,
            value.copy(
                points = value.points + points,
                receipts = value.receipts + id,
                rounds = value.rounds + (id to points),
                chests = if (eligible) value.chests + MathChest(
                    id = id,
                    unlockAt = System.currentTimeMillis() + COMMON_CHEST_WAIT,
                    opened = false,
                    kind = if (arcane) "arcane" else null,
                    arcana = if (arcane) OLIVER_TAROT_ID else null,
                ) else value.chests,
            ),
        )
    }

    /** unlockMathChest: começa a espera de 10 s das Poeiras escolhidas (as já abertas ficam como estão). */
    fun unlockChest(course: String, ids: List<String>, now: Long = System.currentTimeMillis()): MathPlaceRewards {
        val value = rewards(course)
        val chests = value.chests.map { if (it.id in ids && !it.opened) it.copy(unlockAt = now + COMMON_CHEST_WAIT) else it }
        return saveRewards(course, value.copy(chests = chests))
    }

    // -----------------------------------------------------------------------------------------
    // XP (room-xp.ts): livro com recibos, para não contar a mesma rodada duas vezes.

    fun recordXp(id: String, xp: Int, completedAt: Long): Boolean {
        require(id.isNotEmpty() && xp in 0..10000) { "XP inválido." }
        val ledger = (raw(XP_LEDGER_KEY)?.let { runCatching { json.parseToJsonElement(it) as? JsonObject }.getOrNull() }) ?: JsonObject(emptyMap())
        val receipts = (ledger["receipts"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull } ?: emptyList()
        if (receipts.contains(id)) return false
        val total = ((ledger["total"] as? JsonPrimitive)?.doubleOrNull ?: 0.0).toLong() + xp
        val rewards = (ledger["rewards"] as? JsonObject)?.toMutableMap() ?: mutableMapOf()
        rewards[id] = JsonPrimitive(xp)
        val next = JsonObject(
            ledger.toMutableMap().apply {
                put("total", JsonPrimitive(total))
                put("receipts", JsonArray((receipts + id).map(::JsonPrimitive)))
                putIfAbsent("legacy", JsonPrimitive(0))
                putIfAbsent("legacyReceipts", JsonArray(emptyList()))
                put("rewards", JsonObject(rewards))
            },
        )
        if (!prefs.edit().putString(XP_LEDGER_KEY, next.toString()).commit()) error("Não foi possível salvar.")
        // completedAt fica no recibo da web só para exibição; o total é o que conta.
        return completedAt >= 0
    }

    companion object {
        const val MATH_PLACE_REWARDS_KEY = "helena.mathPlaceRewards.v1"
        const val XP_LEDGER_KEY = "helena.room-xp.v1"
        const val COMMON_CHEST_POINTS = 100
        const val COMMON_CHEST_WAIT = 10_000L
        const val MAX_MATH_CHESTS = 3
        /** Lendária (a Estrela do Oliver): 5% com 100 pontos, subindo até 15% com 700 ou mais. */
        fun arcaneChestChance(points: Int): Double = 0.05 + 0.1 * olenastudy.app.domain.cards.OliverCards.cardBoost(points.toDouble())
        const val OLIVER_TAROT_ID = "major-17"
        private val json = Json
    }
}

data class MathChest(
    val id: String,
    val unlockAt: Long?,
    val opened: Boolean,
    val cards: List<String>? = null,
    val revealed: Int? = null,
    val revealedAt: List<Long?>? = null,
    val kind: String? = null,
    val arcana: String? = null,
) {
    /** chestCards: a carta arcana ou as cartas sorteadas. */
    fun cardIds(): List<String> = arcana?.let { listOf(it) } ?: cards ?: emptyList()

    /** isChestCollected */
    fun isCollected(): Boolean = opened && (cardIds().isEmpty() || (revealed ?: 0) >= cardIds().size)
}

data class MathPlaceRewards(
    val points: Long = 0,
    val receipts: List<String> = emptyList(),
    val chests: List<MathChest> = emptyList(),
    val rounds: Map<String, Int> = emptyMap(),
)

/** Leitura tolerante do registro de recompensas: guarda o que a web gravou e reescreve no mesmo formato. */
internal object MathRewardsCodec {
    private val json = Json

    private fun long(e: JsonElement?): Long? = (e as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull?.takeIf { it == Math.floor(it) && it >= 0 }?.toLong()

    fun parse(raw: String?): Map<String, MathPlaceRewards> {
        val root = runCatching { json.parseToJsonElement(raw ?: "{}") as? JsonObject }.getOrNull() ?: return emptyMap()
        return root.mapNotNull { (course, item) ->
            if (course !in MATH_COURSE_IDS && !course.startsWith("english")) return@mapNotNull null
            val o = item as? JsonObject ?: return@mapNotNull null
            val points = long(o["points"]) ?: return@mapNotNull null
            val receipts = (o["receipts"] as? JsonArray)?.map { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content ?: return@mapNotNull null } ?: return@mapNotNull null
            val chests = (o["chests"] as? JsonArray)?.map { c ->
                val chest = c as? JsonObject ?: return@mapNotNull null
                MathChest(
                    id = (chest["id"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null,
                    unlockAt = if (chest["unlockAt"] is JsonNull || chest["unlockAt"] == null) null else long(chest["unlockAt"]),
                    opened = (chest["opened"] as? JsonPrimitive)?.booleanOrNull ?: return@mapNotNull null,
                    cards = (chest["cards"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull },
                    revealed = long(chest["revealed"])?.toInt(),
                    revealedAt = (chest["revealedAt"] as? JsonArray)?.map { if (it is JsonNull) null else long(it) },
                    kind = (chest["kind"] as? JsonPrimitive)?.contentOrNull,
                    arcana = (chest["arcana"] as? JsonPrimitive)?.contentOrNull,
                )
            } ?: return@mapNotNull null
            val rounds = (o["rounds"] as? JsonObject)?.mapNotNull { (k, v) -> long(v)?.let { k to it.toInt() } }?.toMap() ?: emptyMap()
            course to MathPlaceRewards(points, receipts, chests, rounds)
        }.toMap()
    }

    fun encode(all: Map<String, MathPlaceRewards>): String = JsonObject(
        all.mapValues { (_, v) ->
            JsonObject(
                buildMap {
                    put("points", JsonPrimitive(v.points))
                    put("receipts", JsonArray(v.receipts.map(::JsonPrimitive)))
                    put("chests", JsonArray(v.chests.map(::chestJson)))
                    if (v.rounds.isNotEmpty()) put("rounds", JsonObject(v.rounds.mapValues { JsonPrimitive(it.value) }))
                },
            )
        },
    ).toString()

    private fun chestJson(c: MathChest): JsonObject = JsonObject(
        buildMap {
            put("id", JsonPrimitive(c.id))
            put("unlockAt", c.unlockAt?.let(::JsonPrimitive) ?: JsonNull)
            put("opened", JsonPrimitive(c.opened))
            c.kind?.let { put("kind", JsonPrimitive(it)) }
            c.arcana?.let { put("arcana", JsonPrimitive(it)) }
            c.cards?.let { put("cards", JsonArray(it.map(::JsonPrimitive))) }
            c.revealed?.let { put("revealed", JsonPrimitive(it)) }
            c.revealedAt?.let { put("revealedAt", JsonArray(it.map { at -> at?.let(::JsonPrimitive) ?: JsonNull })) }
        },
    )
}
