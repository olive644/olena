package olenastudy.app.domain.english

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * O registro de Inglês que só o app usa e que vai à conta (`olena.english.device.v1`): a revisão depois de falhar na
 * confirmação, as tentativas, o histórico recente que alimenta a escolha da próxima questão ([play]) e os contadores
 * das conquistas, um bloco por aparelho ([devices]). Cada aparelho escreve só no próprio bloco, então a soma dos blocos
 * é o total da conta sem contar nada duas vezes.
 *
 * Mescla: os blocos de aparelho só crescem (maior contador, união de dias e de datas de conquista); o [play] é do
 * aparelho que jogou por último ([playAt] maior). O registro nunca é apagado pela mescla.
 */
data class EnglishDeviceRecord(
    val devices: Map<String, EnglishStats> = emptyMap(),
    val play: JsonObject = JsonObject(emptyMap()),
    val playAt: Long = 0,
) {
    /** Os contadores da conta inteira: soma dos aparelhos, dias e datas de conquista unidos. */
    fun total(): EnglishStats = devices.values.fold(EnglishStats()) { sum, d ->
        sum.copy(
            roundsClosed = sum.roundsClosed + d.rounds,
            perfectClosed = sum.perfectClosed + d.perfect,
            correct = sum.correct + d.correct,
            days = sum.days + d.days,
            partCorrect = List(EnglishStats.PARTS) { sum.partCorrect[it] + d.partCorrect[it] },
            earnedAt = (sum.earnedAt.keys + d.earnedAt.keys).associateWith { listOfNotNull(sum.earnedAt[it], d.earnedAt[it]).min() },
        )
    }

    companion object {
        const val KEY = "olena.english.device.v1"
        const val MAX_DEVICES = 20
        private val json = Json

        fun parse(raw: String?): EnglishDeviceRecord? {
            val root = try { json.parseToJsonElement(raw ?: return null) as? JsonObject } catch (_: SerializationException) { null } ?: return null
            val devices = (root["devices"] as? JsonObject)?.mapNotNull { (id, value) ->
                if (!ID.matches(id)) null else (value as? JsonObject)?.let { id to EnglishStatsCodec.fromJson(it) }
            }?.take(MAX_DEVICES)?.toMap() ?: emptyMap()
            val play = root["play"] as? JsonObject ?: JsonObject(emptyMap())
            return EnglishDeviceRecord(devices, play, (root["playAt"] as? JsonPrimitive)?.longOrNull?.coerceAtLeast(0) ?: 0)
        }

        fun serialize(record: EnglishDeviceRecord): String = JsonObject(
            mapOf(
                "devices" to JsonObject(record.devices.toSortedMap().mapValues { EnglishStatsCodec.toJson(it.value) }),
                "play" to record.play,
                "playAt" to JsonPrimitive(record.playAt),
            ),
        ).toString()

        private val ID = Regex("^[A-Za-z0-9-]{8,64}$")

        /** Um contador de um mesmo aparelho só cresce: junta a cópia do aparelho com a da conta. */
        private fun mergeSame(a: EnglishStats, b: EnglishStats): EnglishStats {
            val open = when {
                a.open == null -> b.open
                b.open == null -> a.open
                a.open.root == b.open.root -> if (b.open.answers > a.open.answers) b.open else a.open
                else -> a.open
            }
            return EnglishStats(
                roundsClosed = maxOf(a.roundsClosed, b.roundsClosed),
                perfectClosed = maxOf(a.perfectClosed, b.perfectClosed),
                open = open,
                correct = maxOf(a.correct, b.correct),
                days = a.days + b.days,
                partCorrect = List(EnglishStats.PARTS) { maxOf(a.partCorrect[it], b.partCorrect[it]) },
                earnedAt = (a.earnedAt.keys + b.earnedAt.keys).associateWith { listOfNotNull(a.earnedAt[it], b.earnedAt[it]).min() },
            )
        }

        fun merge(local: EnglishDeviceRecord, remote: EnglishDeviceRecord): EnglishDeviceRecord {
            val ids = (local.devices.keys + remote.devices.keys).toList()
            val devices = ids.associateWith { id ->
                val x = local.devices[id]
                val y = remote.devices[id]
                if (x != null && y != null) mergeSame(x, y) else (x ?: y)!!
            }
            val keep = if (devices.size <= MAX_DEVICES) devices
            else devices.entries.sortedByDescending { it.value.correct + it.value.rounds }.take(MAX_DEVICES).associate { it.key to it.value }
            val useRemote = remote.playAt > local.playAt
            return EnglishDeviceRecord(keep, if (useRemote) remote.play else local.play, maxOf(local.playAt, remote.playAt))
        }
    }
}
