package olenastudy.app.domain.chess

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/** O que um aparelho somou no xadrez. Só cresce (o Elo é a soma do que cada partida deu ou tirou), então dois aparelhos se juntam somando. */
data class ChessTally(val elo: Int = 0, val xp: Int = 0, val wins: Int = 0, val games: Int = 0, val facts: List<Int> = List(FACTS) { 0 }) {
    operator fun plus(o: ChessTally) = ChessTally(elo + o.elo, xp + o.xp, wins + o.wins, games + o.games, facts.zip(o.facts, Int::plus))
    operator fun minus(o: ChessTally) = ChessTally(elo - o.elo, (xp - o.xp).coerceAtLeast(0), (wins - o.wins).coerceAtLeast(0), (games - o.games).coerceAtLeast(0), facts.zip(o.facts) { a, b -> (a - b).coerceAtLeast(0) })

    companion object { const val FACTS = 8 }
}

/** Um lance ruim de uma partida, guardado para treinar: a posição antes dele, o que foi jogado e os lances que serviam. */
data class ChessMistake(val id: String, val at: Long, val fen: String, val played: String, val best: String, val solutions: List<String>, val done: Boolean = false)

/**
 * O progresso de xadrez guardado na conta (`olena.chess.device.v1`): Elo, XP, vitórias, partidas, mates aprendidos, conquistas, erros
 * para treinar e desafios do dia. Cada aparelho só mexe na própria parcela, por isso juntar duas cópias nunca perde nem conta em
 * dobro, em qualquer ordem e quantas vezes for.
 */
data class ChessRecord(
    val devices: Map<String, ChessTally> = emptyMap(),
    val peak: Int = 0,
    val learned: Set<String> = emptySet(),
    val earned: Map<String, Long> = emptyMap(),
    val history: List<String> = emptyList(),
    val mistakes: List<ChessMistake> = emptyList(),
    val daily: Set<String> = emptySet(),
) {
    fun total(): ChessTally = devices.values.fold(ChessTally(), ChessTally::plus)

    fun serialize(): String = JsonObject(mapOf(
        "devices" to JsonObject(devices.toSortedMap().mapValues { (_, t) ->
            JsonObject(mapOf("elo" to JsonPrimitive(t.elo), "xp" to JsonPrimitive(t.xp), "wins" to JsonPrimitive(t.wins), "games" to JsonPrimitive(t.games), "facts" to JsonArray(t.facts.map(::JsonPrimitive))))
        }),
        "peak" to JsonPrimitive(peak),
        "learned" to JsonArray(learned.sorted().map(::JsonPrimitive)),
        "earned" to JsonObject(earned.toSortedMap().mapValues { JsonPrimitive(it.value) }),
        "history" to JsonArray(history.map(::JsonPrimitive)),
        "mistakes" to JsonArray(mistakes.map { m ->
            JsonObject(mapOf("id" to JsonPrimitive(m.id), "at" to JsonPrimitive(m.at), "fen" to JsonPrimitive(m.fen), "played" to JsonPrimitive(m.played), "best" to JsonPrimitive(m.best), "solutions" to JsonArray(m.solutions.map(::JsonPrimitive)), "done" to JsonPrimitive(m.done)))
        }),
        "daily" to JsonArray(daily.sorted().map(::JsonPrimitive)),
    )).toString()

    companion object {
        const val KEY = "olena.chess.device.v1"
        const val HISTORY = 20
        const val MISTAKES = 30
        private const val DAYS = 400
        private const val MAX_DEVICES = 20

        fun dateOf(line: String): Long = line.split(";").getOrNull(2)?.toLongOrNull() ?: 0

        fun merge(a: ChessRecord, b: ChessRecord): ChessRecord = ChessRecord(
            devices = (a.devices.keys + b.devices.keys).associateWith { id ->
                val x = a.devices[id]; val y = b.devices[id]
                // A parcela de um aparelho só cresce: vale a mais adiantada.
                if (x == null) y!! else if (y == null) x else maxOf(x, y, compareBy({ it.games }, { it.xp }, { it.elo }))
            },
            peak = maxOf(a.peak, b.peak),
            learned = a.learned + b.learned,
            earned = (a.earned.keys + b.earned.keys).associateWith { minOf(a.earned[it] ?: Long.MAX_VALUE, b.earned[it] ?: Long.MAX_VALUE) },
            history = (a.history + b.history).distinct().sortedWith(compareByDescending<String> { dateOf(it) }.thenBy { it }).take(HISTORY),
            mistakes = (a.mistakes + b.mistakes).groupBy { it.id }.map { (_, same) -> same.minBy { it.toString() }.copy(done = same.any { it.done }) }
                .sortedWith(compareByDescending<ChessMistake> { it.at }.thenBy { it.id }).take(MISTAKES),
            daily = (a.daily + b.daily).sorted().takeLast(DAYS).toSet(),
        )

        /** Nulo quando o texto não é um registro que este app entende: aí ele nunca é regravado. */
        fun parse(raw: String?): ChessRecord? = runCatching {
            val root = Json.parseToJsonElement(raw ?: return null) as? JsonObject ?: return null
            fun strings(key: String, from: JsonObject = root) = (from[key] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            fun JsonObject.int(key: String) = (this[key] as? JsonPrimitive)?.intOrNull ?: 0
            ChessRecord(
                devices = (root["devices"] as? JsonObject).orEmpty().entries.take(MAX_DEVICES).associate { (id, value) ->
                    val t = value as JsonObject
                    val facts = (t["facts"] as? JsonArray).orEmpty().map { (it as? JsonPrimitive)?.intOrNull ?: 0 }
                    id to ChessTally(t.int("elo"), t.int("xp"), t.int("wins"), t.int("games"), List(ChessTally.FACTS) { facts.getOrElse(it) { 0 } })
                },
                peak = root.int("peak"),
                learned = strings("learned").toSet(),
                earned = (root["earned"] as? JsonObject).orEmpty().mapNotNull { (id, at) -> (at as? JsonPrimitive)?.longOrNull?.let { id to it } }.toMap(),
                history = strings("history"),
                mistakes = (root["mistakes"] as? JsonArray).orEmpty().mapNotNull { row ->
                    val m = row as? JsonObject ?: return@mapNotNull null
                    fun text(key: String) = (m[key] as? JsonPrimitive)?.contentOrNull
                    val fen = text("fen")?.takeIf { runCatching { Position.fromFen(it).legalMoves().isNotEmpty() }.getOrDefault(false) } ?: return@mapNotNull null
                    ChessMistake(text("id") ?: return@mapNotNull null, (m["at"] as? JsonPrimitive)?.longOrNull ?: 0, fen, text("played").orEmpty(), text("best").orEmpty(), strings("solutions", m).filter { Regex("^[a-h][1-8][a-h][1-8]$").matches(it) }, (m["done"] as? JsonPrimitive)?.booleanOrNull ?: false).takeIf { it.solutions.isNotEmpty() }
                },
                daily = strings("daily").toSet(),
            )
        }.getOrNull()
    }
}
