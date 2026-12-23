package olenastudy.app.domain.practice

import java.time.Instant
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Registros de prática no formato do site (`PracticeActivity` em `workspace.ts`). A tela Práticas, as sequências e o
 * painel do site contam por eles. O site descarta o que não passa em `isPracticeActivity`, então os campos seguem à
 * risca o que `english-island-journey.tsx` e `math-arcade.tsx` gravam.
 */
object PracticeActivities {
    private const val ENGLISH_NAME = "Cais dos Encontros · Inglês"
    private const val FINAL_QUESTIONS = 5
    private const val FINAL_PASS = 4

    /** Um registro por resposta, como no site. */
    fun math(id: String, courseId: String, subject: String, correct: Boolean, completedModule: Int?, at: Long): JsonObject =
        JsonObject(buildMap {
            put("id", JsonPrimitive(id))
            put("islandId", JsonPrimitive("mathematics:$courseId"))
            put("islandName", JsonPrimitive("Matemática · $subject"))
            put("completedAt", JsonPrimitive(Instant.ofEpochMilli(at).toString()))
            put("answers", JsonPrimitive(1))
            put("correct", JsonPrimitive(if (correct) 1 else 0))
            if (completedModule != null) put("moduleLevel", JsonPrimitive(completedModule))
        })

    /** Uma partida ou um mate de xadrez contra a Olena, um registro só (a ilha "chess", como o site agrupa as matérias). */
    fun chess(id: String, correct: Boolean, at: Long): JsonObject =
        JsonObject(
            mapOf(
                "id" to JsonPrimitive(id),
                "islandId" to JsonPrimitive("chess"),
                "islandName" to JsonPrimitive("Torre dos Lances · Xadrez"),
                "completedAt" to JsonPrimitive(Instant.ofEpochMilli(at).toString()),
                "answers" to JsonPrimitive(1),
                "correct" to JsonPrimitive(if (correct) 1 else 0),
            ),
        )

    /** Uma resposta da prática de Inglês. O id é o mesmo do recibo de XP, para o XP contar na matéria. */
    fun englishPractice(id: String, part: Int, question: Int, correct: Boolean, at: Long): JsonObject =
        english(id, part, "practice", listOf(question), if (correct) listOf(question) else emptyList(), at, emptyMap())

    /**
     * A confirmação de Inglês, um registro só. Quando as chances acabam antes das cinco questões o site grava como
     * falha (em modo de prática). Nulo quando o resultado não cabe em nenhum dos dois formatos.
     */
    fun englishFinal(id: String, part: Int, questions: List<Int>, correctQuestions: List<Int>, at: Long): JsonObject? {
        val answers = questions.size
        if (answers == FINAL_QUESTIONS) {
            val extra = if (correctQuestions.size >= FINAL_PASS) mapOf("moduleLevel" to JsonPrimitive(part)) else emptyMap()
            return english(id, part, "final", questions, correctQuestions, at, extra)
        }
        if (answers !in 3..4 || answers - correctQuestions.size != 3) return null
        val flag = if (part == 0) "englishA1FinalFailure" else "englishFinalFailure"
        return english(id, part, "practice", questions, correctQuestions, at, mapOf(flag to JsonPrimitive(true)))
    }

    private fun english(id: String, part: Int, mode: String, questions: List<Int>, correct: List<Int>, at: Long, extra: Map<String, JsonPrimitive>): JsonObject {
        val attempt = JsonObject(
            mapOf(
                "curriculum" to JsonPrimitive(if (part == 0) 5 else 4),
                "area" to JsonPrimitive("english"),
                "part" to JsonPrimitive(part),
                "mode" to JsonPrimitive(mode),
                "questions" to JsonArray(questions.map(::JsonPrimitive)),
                "correctQuestions" to JsonArray(correct.map(::JsonPrimitive)),
            ),
        )
        return JsonObject(
            mapOf(
                "id" to JsonPrimitive(id),
                "islandId" to JsonPrimitive("english"),
                "islandName" to JsonPrimitive(ENGLISH_NAME),
                "completedAt" to JsonPrimitive(Instant.ofEpochMilli(at).toString()),
                "answers" to JsonPrimitive(questions.size),
                "correct" to JsonPrimitive(correct.size),
                (if (part == 0) "englishA1Attempt" else "englishAttempt") to attempt,
            ) + extra,
        )
    }

    /**
     * Reconstrói as respostas de Inglês jogadas antes de o app gravar os registros, a partir do histórico do aparelho
     * (rodada, questão, acerto). O histórico não guarda a hora: todas recebem [at], a da última partida. [receipts]
     * são os recibos de XP, que dizem o id exato e quais rodadas foram confirmações.
     */
    fun recoverEnglish(history: JsonObject, receipts: Set<String>, at: Long): List<JsonObject> {
        val out = ArrayList<JsonObject>()
        for ((key, value) in history) {
            val part = key.toIntOrNull() ?: continue
            val rows = (value as? JsonArray)?.mapNotNull { row ->
                val a = row as? JsonArray ?: return@mapNotNull null
                val round = (a.getOrNull(0) as? JsonPrimitive)?.content ?: return@mapNotNull null
                val question = (a.getOrNull(1) as? JsonPrimitive)?.content?.toIntOrNull() ?: return@mapNotNull null
                Triple(round, question, (a.getOrNull(2) as? JsonPrimitive)?.content == "true")
            } ?: continue
            for ((round, answers) in rows.groupBy { it.first }) {
                if (round in receipts) {
                    englishFinal(round, part, answers.map { it.second }.distinct(), answers.filter { it.third }.map { it.second }.distinct(), at)?.let(out::add)
                } else {
                    answers.forEachIndexed { index, (_, question, correct) ->
                        val id = "$round:$index"
                        out.add(englishPractice(if ("$id:completed" in receipts) "$id:completed" else id, part, question, correct, at))
                    }
                }
            }
        }
        return out
    }

    fun idOf(activity: JsonObject): String? = (activity["id"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }

    class Appended(val text: String, val added: Int)

    /**
     * Acrescenta ao espaço de estudos da conta os registros que ele ainda não tem, sem tocar em mais nada. Nulo quando
     * o texto não é um espaço que o app reconheça: nesse caso nada é regravado.
     */
    fun append(workspace: String, activities: List<JsonObject>): Appended? {
        val root = try { Json.parseToJsonElement(workspace) as? JsonObject } catch (_: SerializationException) { null } ?: return null
        if (root["version"] !is JsonPrimitive || root["notes"] !is JsonArray) return null
        val current = root["practiceActivities"]?.let { it as? JsonArray ?: return null } ?: JsonArray(emptyList())
        // A última resposta de uma rodada leva o sufixo ":completed"; com ou sem ele é a mesma resposta.
        val known = current.mapNotNull { (it as? JsonObject)?.let(::idOf)?.removeSuffix(":completed") }.toHashSet()
        val fresh = activities.filter { activity -> idOf(activity)?.removeSuffix(":completed")?.let(known::add) == true }
        if (fresh.isEmpty()) return Appended(workspace, 0)
        return Appended(JsonObject(root + ("practiceActivities" to JsonArray(current + fresh))).toString(), fresh.size)
    }
}
