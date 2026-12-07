package olenastudy.app.data.onboarding

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import olenastudy.app.data.math.MathLocalStore
import olenastudy.app.domain.onboarding.OnboardingAnswer
import olenastudy.app.domain.onboarding.OnboardingConfiguration

/** Onde o onboarding concluído mora no aparelho: o mesmo cofre dos registros sincronizados com a conta. */
class OnboardingStore(private val store: MathLocalStore) {
    fun read(): OnboardingRecord? = OnboardingRecord.parse(store.itemRaw(OnboardingRecord.KEY))

    /** Concluído para quem manda neste aparelho: sem dono gravado vale para qualquer um, com dono só para ele. */
    fun completed(owner: String?): Boolean {
        val record = read() ?: return false
        return record.completed && (owner == null || record.owner == null || record.owner == owner)
    }

    /** Grava a conclusão com as respostas e a configuração, que ficam pendentes até serem aplicadas. */
    fun complete(answers: List<OnboardingAnswer>, configuration: OnboardingConfiguration?, details: Map<String, String>, owner: String?): Boolean {
        val record = OnboardingRecord(answers, completed = true, details = details, owner = owner, configuration = configuration, pending = configuration != null)
        return store.updateItem(OnboardingRecord.KEY) { record.toJson() }
    }

    /** Conta que já tem progresso e só falta a marca: grava concluído sem respostas, como o site faz. */
    fun markReturning(owner: String?): Boolean =
        store.updateItem(OnboardingRecord.KEY) { current ->
            if (OnboardingRecord.parse(current)?.completed == true) current
            else OnboardingRecord(emptyList(), completed = true, details = emptyMap(), owner = owner, configuration = null, pending = false).toJson()
        }

    fun markApplied(): Boolean =
        store.updateItem(OnboardingRecord.KEY) { current ->
            val record = OnboardingRecord.parse(current)
            if (record == null || !record.pending) current else record.copy(pending = false).toJson()
        }

    /** Pontos, acertos ou itens concluídos em Matemática ou Inglês: sinal de que este aparelho já estudou (`accountHasProgress`). */
    fun hasProgress(): Boolean =
        listOf(MathLocalStore.MATH_PLACE_REWARDS_KEY, MathLocalStore.ENGLISH_REWARDS_KEY).any { key ->
            store.itemRaw(key)?.let { raw -> runCatching { progressSign(Json.parseToJsonElement(raw)) }.getOrDefault(false) } == true
        }

    private fun progressSign(element: JsonElement): Boolean =
        when (element) {
            is JsonObject -> element.entries.any { (key, child) ->
                (key == "points" && child is JsonPrimitive && !child.isString && (child.doubleOrNull ?: 0.0) > 0.0) ||
                    ((key == "receipts" || key == "solved") && child is JsonArray && child.isNotEmpty()) ||
                    progressSign(child)
            }
            is JsonArray -> element.any { progressSign(it) }
            else -> false
        }
}
