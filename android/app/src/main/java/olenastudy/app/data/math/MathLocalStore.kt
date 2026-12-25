package olenastudy.app.data.math

import olenastudy.app.data.practice.practiceStorage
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
 * (`helena.room-xp.v1`). É cache; o MathAccountSync envia o livro à conta (dentro do perfil).
 */
class MathLocalStore(context: Context, name: String = "math_island") : MathRewardsLocal {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE)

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
            synchronized(LOCK) {
                val saved = readMathGame().toMutableMap()
                saved[course] = saved[course]?.let { mergeMasteryProgress(it, progress) } ?: progress
                prefs.edit().putString(MASTERY_KEY, MathProgressCodec.encodeAll(saved)).commit()
            }.also { if (it) rewardsRevision.value += 1 }
        } catch (_: Exception) {
            false
        }
    }

    // -----------------------------------------------------------------------------------------
    // Recompensas (math-place-rewards.ts)

    fun stardust(): Int = stardustBalance(raw(MATH_PLACE_REWARDS_KEY), raw(ENGLISH_REWARDS_KEY))

    fun rewards(course: String, key: String = MATH_PLACE_REWARDS_KEY): MathPlaceRewards = MathRewardsCodec.parse(raw(key))[course] ?: MathPlaceRewards()

    private fun saveRewards(course: String, value: MathPlaceRewards, key: String = MATH_PLACE_REWARDS_KEY): MathPlaceRewards {
        val all = MathRewardsCodec.parse(raw(key)).toMutableMap()
        all[course] = value
        if (!prefs.edit().putString(key, MathRewardsCodec.encode(all)).commit()) error("Não foi possível salvar.")
        rewardsRevision.value += 1
        return value
    }

    // -----------------------------------------------------------------------------------------
    // Sincronização com a conta (MathAccountSync): o registro inteiro e o que já foi combinado com cada conta.

    /** O texto de um registro sincronizado (recompensas ou progresso das fases) ou nulo se ainda não há nada. */
    override fun itemRaw(key: String): String? = synchronized(LOCK) { raw(key) }

    /**
     * Troca o registro só se ele ainda é [expected] (nada mudou desde a leitura do sincronizador). Nulo em [next] apaga.
     * Falso quando o jogo gravou no meio: o sincronizador lê de novo e mescla outra vez.
     */
    override fun replaceItemIf(key: String, expected: String?, next: String?): Boolean = synchronized(LOCK) {
        if (raw(key) != expected) return@synchronized false
        if (expected == next) return@synchronized true
        val edit = prefs.edit()
        if (next == null) edit.remove(key) else edit.putString(key, next)
        if (!edit.commit()) return@synchronized false
        rewardsRevision.value += 1
        true
    }

    /**
     * Troca o registro por f(texto atual) de uma vez só (sob o mesmo cadeado do sincronizador). Devolve falso se a
     * gravação falhou. Serve ao livro de Inglês, que só cresce, e aos registros do aparelho.
     */
    fun updateItem(key: String, f: (String?) -> String?): Boolean = synchronized(LOCK) {
        val current = raw(key)
        val next = f(current)
        if (next == current) return@synchronized true
        val edit = prefs.edit()
        if (next == null) edit.remove(key) else edit.putString(key, next)
        if (!edit.commit()) return@synchronized false
        rewardsRevision.value += 1
        true
    }

    override fun syncOwner(): String? = raw(SYNC_OWNER_KEY)

    override fun syncMeta(key: String): String? = raw(key)

    /** Grava de uma vez o dono do registro, a base combinada, a reserva e a cópia de conflito (nulo apaga). */
    override fun writeSyncMeta(owner: Map<String, String?>): Boolean = synchronized(LOCK) {
        val edit = prefs.edit()
        for ((key, value) in owner) if (value == null) edit.remove(key) else edit.putString(key, value)
        edit.commit()
    }

    /** finishMathPlace: soma os pontos uma vez por rodada e, com 100 pontos, entrega uma Poeira cósmica. */
    fun finishMathPlace(course: String, id: String, points: Int, random: () -> Double = { Random.nextDouble() }): MathPlaceRewards =
        settlePlace(MATH_PLACE_REWARDS_KEY, course, id, points, points, random)

    /** finishMathPlace de Inglês (curso english-english): cada resposta certa vale 20 pontos, com recibo próprio. */
    fun finishEnglishPlace(id: String, points: Int, random: () -> Double = { Random.nextDouble() }): MathPlaceRewards =
        settlePlace(ENGLISH_REWARDS_KEY, ENGLISH_COURSE, id, points, points, random)

    /** finishEnglishRound: só a Poeira do fim da rodada, pelo total ganho (os pontos já têm recibo por resposta). */
    fun finishEnglishRound(id: String, earnedPoints: Int, random: () -> Double = { Random.nextDouble() }): MathPlaceRewards {
        require(earnedPoints in 0..4800) { "Rodada de inglês inválida." }
        return settlePlace(ENGLISH_REWARDS_KEY, ENGLISH_COURSE, id + ":completed", 0, earnedPoints, random)
    }

    private fun settlePlace(key: String, course: String, id: String, points: Int, chestPoints: Int, random: () -> Double): MathPlaceRewards = synchronized(LOCK) {
        val value = rewards(course, key)
        require(id.isNotEmpty() && points >= 0 && chestPoints >= 0) { "Pontuação inválida." }
        if (value.receipts.contains(id)) return@synchronized value
        val eligible = chestPoints >= COMMON_CHEST_POINTS && value.chests.count { !it.isCollected() } < MAX_MATH_CHESTS
        val roll = if (eligible) random() else 1.0
        require(roll.isFinite() && roll >= 0 && !(eligible && roll >= 1)) { "Sorteio inválido." }
        val arcane = roll < arcaneChestChance(chestPoints)
        saveRewards(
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
            key,
        )
    }

    /** unlockMathChest: começa a espera de 10 s das Poeiras escolhidas (as já abertas ficam como estão). */
    fun unlockChest(course: String, ids: List<String>, now: Long = System.currentTimeMillis(), key: String = MATH_PLACE_REWARDS_KEY): MathPlaceRewards = synchronized(LOCK) {
        val value = rewards(course, key)
        val chests = value.chests.map { if (it.id in ids && !it.opened) it.copy(unlockAt = now + COMMON_CHEST_WAIT) else it }
        saveRewards(course, value.copy(chests = chests), key)
    }

    /**
     * openMathChest: abre a Poeira pronta (espera terminada) e sorteia as cartas com o bônus dos pontos da rodada.
     * A Poeira arcana já traz a Estrela e não sorteia. Abrir de novo, ou antes da hora, não muda nada.
     */
    fun openChest(course: String, id: String, now: Long = System.currentTimeMillis(), random: () -> Double = { Random.nextDouble() }, key: String = MATH_PLACE_REWARDS_KEY): MathPlaceRewards =
        synchronized(LOCK) { saveRewards(course, rewards(course, key).withOpenedChest(id, now, random), key) }

    /** revealMathCard: revela a próxima carta da Poeira aberta e guarda a hora (vai para a coleção de Arcano). */
    fun revealCard(course: String, id: String, now: Long = System.currentTimeMillis(), key: String = MATH_PLACE_REWARDS_KEY): MathPlaceRewards = synchronized(LOCK) {
        require(now in 0..8_640_000_000_000_000L) { "Data inválida." }
        saveRewards(course, rewards(course, key).withRevealedCard(id, now), key)
    }

    // -----------------------------------------------------------------------------------------
    // XP (room-xp.ts): livro com recibos, para não contar a mesma rodada duas vezes.

    fun recordXp(id: String, xp: Int, completedAt: Long): Boolean = synchronized(LOCK) {
        require(id.isNotEmpty() && xp in 0..10000) { "XP inválido." }
        // Qualquer prática que rende XP conta como estudo do dia.
        olenastudy.app.data.practice.StudyDays(practiceStorage()).mark()
        val ledger = (raw(XP_LEDGER_KEY)?.let { runCatching { json.parseToJsonElement(it) as? JsonObject }.getOrNull() }) ?: JsonObject(emptyMap())
        val receipts = (ledger["receipts"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull } ?: emptyList()
        if (receipts.contains(id)) return@synchronized false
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
        rewardsRevision.value += 1
        // completedAt fica no recibo da web só para exibição; o total é o que conta.
        completedAt >= 0
    }

    companion object {
        const val MATH_PLACE_REWARDS_KEY = "helena.mathPlaceRewards.v1"
        const val ENGLISH_REWARDS_KEY = "helena.englishRewards.v1"
        const val ENGLISH_COURSE = "english-english"
        const val XP_LEDGER_KEY = "helena.room-xp.v1"
        const val COMMON_CHEST_POINTS = 100
        const val COMMON_CHEST_WAIT = 10_000L
        const val MAX_MATH_CHESTS = 3
        /** Lendária (a Estrela do Oliver): 5% com 100 pontos, subindo até 15% com 700 ou mais. */
        fun arcaneChestChance(points: Int): Double = 0.05 + 0.1 * olenastudy.app.domain.cards.OliverCards.cardBoost(points.toDouble())
        const val OLIVER_TAROT_ID = "major-17"
        const val SYNC_OWNER_KEY = "sync.mathRewards.owner"
        const val SYNC_BASE_PREFIX = "sync.mathRewards.base."
        const val SYNC_STASH_PREFIX = "sync.mathRewards.stash."
        const val SYNC_CONFLICT_PREFIX = "sync.mathRewards.conflict."

        /** Um só cadeado para todas as instâncias: o jogo e o sincronizador nunca gravam por cima um do outro. */
        private val LOCK = Any()

        /** Muda a cada gravação do registro de recompensas: o sincronizador envia e as telas releem. */
        val rewardsRevision = kotlinx.coroutines.flow.MutableStateFlow(0L)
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
    /** Poeira estelar que esta Poeira cósmica rendeu ao ser aberta. Nulo nas abertas antes da moeda existir. */
    val stardust: Int? = null,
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
                    stardust = long(chest["stardust"])?.toInt(),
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
            c.stardust?.let { put("stardust", JsonPrimitive(it)) }
        },
    )
}

/** Cada Poeira cósmica rende uma coisa só: carta (nesta chance) ou, no resto das vezes, Poeira estelar. */
internal const val CARD_CHANCE = 0.3

/** Quanto rende quando vem Poeira estelar. */
internal const val STARDUST_MIN = 2
internal const val STARDUST_MAX = 6

/** Saldo de Poeira estelar: a soma do que cada Poeira cósmica aberta rendeu, nos registros de recompensas. */
internal fun stardustBalance(vararg raws: String?): Int =
    raws.sumOf { raw -> MathRewardsCodec.parse(raw).values.sumOf { place -> place.chests.sumOf { it.stardust ?: 0 } } }

/** Regra de openMathChest sem gravar: só a Poeira pronta e fechada abre; a arcana mantém a carta, as outras sorteiam. */
internal fun MathPlaceRewards.withOpenedChest(id: String, now: Long, random: () -> Double): MathPlaceRewards =
    copy(
        chests = chests.map { chest ->
            if (chest.id == id && !chest.opened && chest.unlockAt != null && chest.unlockAt <= now) {
                when {
                    chest.arcana != null -> chest.copy(opened = true, revealed = 0)
                    random() < CARD_CHANCE -> chest.copy(
                        opened = true,
                        cards = olenastudy.app.domain.cards.OliverCards.draw(random, olenastudy.app.domain.cards.OliverCards.cardBoost((rounds[id] ?: 0).toDouble())),
                        revealed = 0,
                    )
                    // Sorteada uma vez e guardada junto: abrir de novo não paga outra vez. A lista vazia diz que
                    // esta Poeira não tem carta.
                    else -> chest.copy(
                        opened = true,
                        cards = emptyList(),
                        revealed = 0,
                        stardust = STARDUST_MIN + (random() * (STARDUST_MAX - STARDUST_MIN + 1)).toInt().coerceIn(0, STARDUST_MAX - STARDUST_MIN),
                    )
                }
            } else chest
        },
    )

/** Regra de revealMathCard sem gravar: conta mais uma carta revelada e guarda a hora dela. */
internal fun MathPlaceRewards.withRevealedCard(id: String, now: Long): MathPlaceRewards =
    copy(
        chests = chests.map { chest ->
            val revealed = chest.revealed ?: 0
            if (chest.id == id && chest.opened && revealed < chest.cardIds().size) {
                chest.copy(revealed = revealed + 1, revealedAt = List(revealed) { chest.revealedAt?.getOrNull(it) } + now)
            } else chest
        },
    )
