package olenastudy.app.data.english

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import olenastudy.app.data.math.MathLocalStore
import olenastudy.app.domain.english.EnglishAdaptive
import olenastudy.app.domain.english.EnglishEvidence
import olenastudy.app.domain.english.EnglishGame
import olenastudy.app.domain.english.EnglishLedger
import olenastudy.app.domain.english.EnglishMiss
import olenastudy.app.domain.english.EnglishPartRecord
import olenastudy.app.domain.english.EnglishPartState
import olenastudy.app.domain.english.EnglishProgress
import olenastudy.app.domain.english.EnglishAchievements
import olenastudy.app.domain.english.EnglishDeviceRecord
import olenastudy.app.domain.english.EnglishRules
import olenastudy.app.domain.english.EnglishStats
import olenastudy.app.domain.english.EnglishStatsCodec
import olenastudy.app.domain.english.EnglishSelection

/** Uma resposta guardada para a escolha da próxima questão (as últimas 24 de cada parte, as da rodada à parte). */
data class EnglishHistoryEntry(val round: String, val id: Int, val correct: Boolean)

/** Ponto de retomada: a questão da prática ou a confirmação em andamento (checkpoint da web). */
data class EnglishCheckpoint(
    val part: Int,
    val mode: String,
    val question: Int?,
    val finalId: String? = null,
    val finalIds: List<Int> = emptyList(),
    val finalAt: Int = 0,
    val finalCorrect: List<Int> = emptyList(),
    val finalMissed: List<EnglishMiss> = emptyList(),
)

/**
 * O que a partida de Inglês guarda no aparelho. O livro `helena.englishProgress.v1` (resolvidas e confirmadas, só cresce)
 * é o mesmo da web e vai à conta; o resto (revisão depois de falhar na confirmação, histórico recente, quantas tentativas
 * já foram aceitas e o ponto de retomada) é do aparelho. A web deriva isso das atividades do espaço de trabalho, que o
 * app não grava (decisão registrada em docs/ANDROID_ENGLISH_PARITY.md).
 */
class EnglishLocalStore(private val store: MathLocalStore, private val rules: EnglishRules, private val clock: () -> Long = System::currentTimeMillis) {
    private val json = Json

    private fun root(key: String): JsonObject =
        try { json.parseToJsonElement(store.raw(key) ?: "{}") as? JsonObject } catch (_: SerializationException) { null } ?: JsonObject(emptyMap())

    private fun ledger(): List<EnglishPartRecord> = EnglishLedger.parse(store.raw(EnglishLedger.KEY), rules.partCount) ?: List(rules.partCount) { EnglishPartRecord() }

    fun progress() = EnglishProgress(rules, EnglishLedger.parse(store.raw(EnglishLedger.KEY), rules.partCount))

    // -- Registro do app que vai à conta: revisão, tentativas, histórico e contadores (olena.english.device.v1) ----

    private fun deviceId(): String {
        store.updateItem(DEVICE_ID_KEY) { old -> old ?: java.util.UUID.randomUUID().toString() }
        return store.raw(DEVICE_ID_KEY) ?: error("sem identificador do aparelho")
    }

    /** O registro guardado; antes da primeira gravação, monta-o dos dois registros antigos deste aparelho. */
    private fun device(): EnglishDeviceRecord = EnglishDeviceRecord.parse(store.raw(EnglishDeviceRecord.KEY)) ?: legacy()

    private fun legacy(): EnglishDeviceRecord {
        val play = root(LOCAL_KEY)
        val oldStats = store.raw(EnglishStatsCodec.KEY)?.let { EnglishStatsCodec.parse(it) }
        return EnglishDeviceRecord(
            devices = if (oldStats != null) mapOf(deviceId() to oldStats) else emptyMap(),
            play = play,
            playAt = if (play.isEmpty()) 0 else clock(),
        )
    }

    private fun play() = device().play

    fun review(part: Int): Int = (play()["review"] as? JsonArray)?.getOrNull(part)?.let { (it as? JsonPrimitive)?.intOrNull }?.coerceIn(0, 4) ?: 0

    /** Tentativas aceitas (cada resposta da prática e cada confirmação contam uma): gira as questões da confirmação. */
    fun attempts(): Int = (play()["attempts"] as? JsonPrimitive)?.intOrNull?.coerceAtLeast(0) ?: 0

    fun state(part: Int): EnglishPartState {
        val record = ledger().getOrNull(part) ?: EnglishPartRecord()
        return EnglishPartState(record.solved, record.confirmed, review(part))
    }

    fun history(part: Int): List<EnglishHistoryEntry> =
        ((play()["history"] as? JsonObject)?.get(part.toString()) as? JsonArray)?.mapNotNull {
            val a = it as? JsonArray ?: return@mapNotNull null
            val round = (a.getOrNull(0) as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
            val id = (a.getOrNull(1) as? JsonPrimitive)?.intOrNull ?: return@mapNotNull null
            EnglishHistoryEntry(round, id, (a.getOrNull(2) as? JsonPrimitive)?.booleanOrNull == true)
        } ?: emptyList()

    /**
     * Aplica uma resposta ou uma confirmação ao progresso: livro (união), revisão, histórico, tentativas e contadores.
     * [ids]: 1 na prática, 5 (ou menos, se as chances acabaram) na confirmação.
     */
    fun record(part: Int, mode: String, round: String, ids: List<Int>, correctIds: List<Int>, finalFailure: Boolean = false): EnglishPartState {
        var result = state(part)
        if (mode == "practice") {
            ids.forEach { id -> result = EnglishGame.applyPractice(result, id, id in correctIds) }
        } else {
            result = if (finalFailure) result.copy(review = EnglishGame.FINAL_PASS) else EnglishGame.applyFinal(result, ids.size, correctIds.size)
        }
        val ok = store.updateItem(EnglishLedger.KEY) { old ->
            val current = EnglishLedger.parse(old, rules.partCount) ?: List(rules.partCount) { EnglishPartRecord() }
            val grown = current.mapIndexed { index, record ->
                if (index != part) record else EnglishPartRecord(record.solved + result.solved, record.confirmed || result.confirmed)
            }
            EnglishLedger.serialize(grown)
        }
        check(ok) { "Não foi possível salvar o progresso de Inglês." }
        updateDevice { rec, own ->
            val base = rec.play
            val reviews = MutableList(rules.partCount) { (base["review"] as? JsonArray)?.getOrNull(it)?.let { e -> (e as? JsonPrimitive)?.intOrNull } ?: 0 }
            reviews[part] = result.review
            val histories = (base["history"] as? JsonObject)?.toMutableMap() ?: mutableMapOf()
            val kept = ((histories[part.toString()] as? JsonArray)?.toList() ?: emptyList()) +
                ids.map { JsonArray(listOf(JsonPrimitive(round), JsonPrimitive(it), JsonPrimitive(it in correctIds))) }
            histories[part.toString()] = JsonArray(kept.takeLast(HISTORY_LIMIT))
            val attempts = ((base["attempts"] as? JsonPrimitive)?.intOrNull ?: 0) + if (mode == "practice") ids.size else 1
            val play = JsonObject(mapOf("review" to JsonArray(reviews.map(::JsonPrimitive)), "history" to JsonObject(histories), "attempts" to JsonPrimitive(attempts)))
            rec.copy(play = play, playAt = clock()) to own.add(part, round, ids.size, correctIds.size, complete = mode == "final", day = today())
        }
        return result
    }

    // -- Conquistas de Inglês (contadores por aparelho somados na conta; variedade e partes vêm do livro) -------

    /** O fim da prática (a confirmação já fecha a rodada ao ser registrada). */
    fun completeRound(root: String) { updateDevice { rec, own -> rec to own.complete(root) } }

    /** Obtidas agora (de todos os aparelhos da conta): reavalia contra o livro e carimba as novas. */
    fun refreshEarned(): Map<String, Long> {
        updateDevice { rec, own -> rec to own }
        return device().total().earnedAt
    }

    private fun today(): String = java.time.Instant.ofEpochMilli(clock()).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()

    /** Muda o registro de uma vez (só o bloco deste aparelho e o [EnglishDeviceRecord.play]) e carimba as conquistas novas. */
    private fun updateDevice(change: (EnglishDeviceRecord, EnglishStats) -> Pair<EnglishDeviceRecord, EnglishStats>) {
        val id = deviceId()
        store.updateItem(EnglishDeviceRecord.KEY) { old ->
            val rec = EnglishDeviceRecord.parse(old) ?: legacy()
            val (next, stats) = change(rec, rec.devices[id] ?: EnglishStats())
            var out = next.copy(devices = next.devices + (id to stats))
            val total = out.total()
            val fresh = EnglishAchievements.earned(total, EnglishLedger.parse(store.raw(EnglishLedger.KEY), rules.partCount)).filter { it !in total.earnedAt }
            if (fresh.isNotEmpty()) out = out.copy(devices = out.devices + (id to stats.copy(earnedAt = stats.earnedAt + fresh.associateWith { clock() })))
            EnglishDeviceRecord.serialize(out)
        }
    }

    /** Evidência da seleção adaptativa: as respostas de rodadas anteriores mais as da rodada em andamento. */
    fun selection(part: Int, a1: Boolean, state: EnglishPartState, activeRound: String?, roundIds: List<Int>, roundCorrect: List<Int>): EnglishSelection {
        val past = history(part).filter { it.round != activeRound }.map { EnglishEvidence(it.id, it.correct) }
        val live = roundIds.map { EnglishEvidence(it, it in roundCorrect) }
        return EnglishSelection(if (a1) 5 else null, part, (state.solved + roundCorrect).toList(), (past + live).takeLast(24), roundIds)
    }

    fun next(part: Int, a1: Boolean, state: EnglishPartState, activeRound: String?, roundIds: List<Int>, roundCorrect: List<Int>): Int =
        EnglishAdaptive.next(rules, selection(part, a1, state, activeRound, roundIds, roundCorrect)).id

    // -- Retomada --------------------------------------------------------------------------------------------

    fun checkpoint(part: Int, mode: String): EnglishCheckpoint? {
        val entry = (root(CHECKPOINT_KEY)["$part:$mode"] as? JsonObject) ?: return null
        val question = (entry["question"] as? JsonPrimitive)?.intOrNull
        if (question == null) return null
        val final = entry["final"] as? JsonObject
        fun ints(e: kotlinx.serialization.json.JsonElement?) = (e as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.intOrNull } ?: emptyList()
        return EnglishCheckpoint(
            part, mode, question,
            finalId = (final?.get("id") as? JsonPrimitive)?.contentOrNull,
            finalIds = ints(final?.get("ids")),
            finalAt = (final?.get("at") as? JsonPrimitive)?.intOrNull ?: 0,
            finalCorrect = ints(final?.get("correct")),
            finalMissed = (final?.get("missed") as? JsonArray)?.mapNotNull {
                val o = it as? JsonObject ?: return@mapNotNull null
                EnglishMiss(
                    (o["id"] as? JsonPrimitive)?.intOrNull ?: return@mapNotNull null,
                    (o["choice"] as? JsonPrimitive)?.contentOrNull ?: "",
                    (o["timedOut"] as? JsonPrimitive)?.booleanOrNull == true,
                )
            } ?: emptyList(),
        )
    }

    /** Guarda o ponto de retomada; [checkpoint] nulo com [question] nulo limpa a questão pendente. */
    fun saveCheckpoint(part: Int, mode: String, question: Int?, final: EnglishCheckpoint? = null): Boolean = store.updateItem(CHECKPOINT_KEY) { old ->
        val base = (try { json.parseToJsonElement(old ?: "{}") as? JsonObject } catch (_: SerializationException) { null })?.toMutableMap() ?: mutableMapOf()
        val entry = mutableMapOf<String, kotlinx.serialization.json.JsonElement>(
            "question" to (question?.let { JsonPrimitive(it) } ?: kotlinx.serialization.json.JsonNull),
            "updatedAt" to JsonPrimitive(System.currentTimeMillis()),
        )
        if (mode == "final" && question != null && final != null) {
            entry["final"] = JsonObject(
                mapOf(
                    "id" to JsonPrimitive(final.finalId ?: ""),
                    "ids" to JsonArray(final.finalIds.map(::JsonPrimitive)),
                    "at" to JsonPrimitive(final.finalAt),
                    "correct" to JsonArray(final.finalCorrect.map(::JsonPrimitive)),
                    "missed" to JsonArray(
                        final.finalMissed.map {
                            JsonObject(mapOf("id" to JsonPrimitive(it.id), "choice" to JsonPrimitive(it.choice), "timedOut" to JsonPrimitive(it.timedOut)))
                        },
                    ),
                ),
            )
        }
        base["$part:$mode"] = JsonObject(entry)
        JsonObject(base).toString()
    }

    companion object {
        /** Chaves antigas, lidas só para migrar para [EnglishDeviceRecord.KEY]. */
        const val LOCAL_KEY = "olena.english.local.v1"
        private const val DEVICE_ID_KEY = "olena.english.device.id"
        const val CHECKPOINT_KEY = "olena.english.checkpoint.v1"
        private const val HISTORY_LIMIT = 60
    }
}

/**
 * Ponte do publicador com os contadores. O dono dos contadores é a conta (o registro viaja com ela pelo
 * [olenastudy.app.data.math.MathAccountSync]: ao sair ou trocar de conta, ele é reservado para a conta anterior e o
 * aparelho esvazia), então não há mais nada a ligar aqui.
 */
class EnglishAchievementDevice(private val english: EnglishLocalStore) : EnglishAchievementLocal {
    override fun earned(): Map<String, Long> = english.refreshEarned()

    override fun bindOwner(uid: String) = Unit
}
