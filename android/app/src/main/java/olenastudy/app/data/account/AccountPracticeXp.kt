package olenastudy.app.data.account

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import olenastudy.app.data.achievements.PracticeSubject

/** XP e rodadas de uma matéria praticada nas ilhas. */
data class PracticeXpEntry(val subject: PracticeSubject, val xp: Long, val rounds: Int)

/**
 * XP por matéria: cada recompensa do livro de XP tem como recibo o id da atividade (`recordRoomXp` da web), e a
 * atividade em `practiceActivities` diz a ilha. Somamos as recompensas das atividades de cada matéria. O XP antigo,
 * guardado só no total sem recompensa por recibo, não tem matéria conhecida e fica fora da divisão.
 */
object AccountPracticeXp {
    private val json = Json { ignoreUnknownKeys = true }
    private val mathIsland = Regex("^(math|mathematics)(:|$)")
    private val englishIslands = setOf("english", "languages")

    fun subjectOf(islandId: String?): PracticeSubject? = when {
        islandId == null -> null
        mathIsland.containsMatchIn(islandId) -> PracticeSubject.Mathematics
        islandId in englishIslands -> PracticeSubject.English
        islandId == "chess" -> PracticeSubject.Chess
        else -> null
    }

    /** Lista das duas matérias, da com mais XP para a com menos (empate: mais rodadas, depois matemática). */
    fun compute(rewards: Map<String, Long>, workspaceJson: String?, pending: List<JsonObject> = emptyList()): List<PracticeXpEntry>? {
        val workspace = try {
            if (workspaceJson.isNullOrBlank()) JsonObject(emptyMap()) else json.parseToJsonElement(workspaceJson) as? JsonObject ?: return null
        } catch (_: SerializationException) { return null }
        val activities = workspace["practiceActivities"]?.let { it as? JsonArray ?: return null } ?: JsonArray(emptyList())
        val xp = PracticeSubject.entries.associateWith { 0L }.toMutableMap()
        val rounds = PracticeSubject.entries.associateWith { 0 }.toMutableMap()
        val counted = HashSet<String>()
        for (row in activities.mapNotNull { it as? JsonObject } + pending) {
            val id = (row["id"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() } ?: continue
            val subject = subjectOf((row["islandId"] as? JsonPrimitive)?.takeIf { it.isString }?.content) ?: continue
            if (!counted.add(id)) continue
            rounds[subject] = rounds.getValue(subject) + 1
            xp[subject] = xp.getValue(subject) + (rewards[id] ?: 0L)
        }
        // A rodada de matemática do site (math-arcade) grava o XP com recibo próprio, `math:<curso>:<uuid>`, que não é o id da
        // atividade; esses recibos são de matemática por definição.
        for ((id, amount) in rewards) if (id.startsWith("math:") && id !in counted) xp[PracticeSubject.Mathematics] = xp.getValue(PracticeSubject.Mathematics) + amount
        return PracticeSubject.entries.map { PracticeXpEntry(it, xp.getValue(it), rounds.getValue(it)) }
            .sortedWith(compareByDescending<PracticeXpEntry> { it.xp }.thenByDescending { it.rounds }.thenBy { it.subject.ordinal })
    }
}
