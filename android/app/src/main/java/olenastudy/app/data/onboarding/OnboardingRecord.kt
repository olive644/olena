package olenastudy.app.data.onboarding

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import olenastudy.app.data.math.MathRewardsMergeResult
import olenastudy.app.domain.onboarding.OnboardingAnswer
import olenastudy.app.domain.onboarding.OnboardingConfiguration
import olenastudy.app.domain.onboarding.OnboardingConfigurations

/**
 * Registro `helena.onboarding.v1`, o mesmo da web: respostas, marca de conclusão, detalhes (nome, avatar, escola),
 * dono da configuração e a configuração ainda pendente de aplicar. Guarda o JSON original para não perder campos
 * que só o site conhece.
 */
data class OnboardingRecord(
    val answers: List<OnboardingAnswer>,
    val completed: Boolean,
    val details: Map<String, String>,
    val owner: String?,
    val configuration: OnboardingConfiguration?,
    val pending: Boolean,
) {
    fun toJson(): String =
        buildJsonObject {
            put("answers", OnboardingConfigurations.answersToJson(answers))
            put("completed", completed)
            if (details.isNotEmpty()) put("details", buildJsonObject { details.forEach { (key, value) -> put(key, value) } })
            owner?.let { put("configurationOwner", it) }
            if (configuration != null) {
                put("configuration", OnboardingConfigurations.toJson(configuration))
                put("configurationPending", pending)
            }
        }.toString()

    companion object {
        const val KEY = "helena.onboarding.v1"

        private val json = Json

        /** Lê o registro; texto ilegível ou que não é um objeto vale como nenhum registro. */
        fun parse(raw: String?): OnboardingRecord? {
            if (raw.isNullOrBlank()) return null
            val obj = runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull() ?: return null
            val answers = OnboardingConfigurations.answersFromJson(obj["answers"]) ?: emptyList()
            val details =
                (obj["details"] as? JsonObject)?.mapNotNull { (key, value) -> (value as? JsonPrimitive)?.contentOrNull?.let { key to it } }?.toMap() ?: emptyMap()
            return OnboardingRecord(
                answers = answers,
                completed = (obj["completed"] as? JsonPrimitive)?.let { runCatching { it.boolean }.getOrNull() } == true,
                details = details,
                owner = (obj["configurationOwner"] as? JsonPrimitive)?.contentOrNull,
                configuration = if (answers.isEmpty()) null else OnboardingConfigurations.parseConfiguration(obj["configuration"], answers),
                pending = (obj["configurationPending"] as? JsonPrimitive)?.let { runCatching { it.boolean }.getOrNull() } == true,
            )
        }
    }
}

/**
 * Mescla do registro de onboarding entre aparelho e conta. Quem concluiu vence quem não concluiu; entre dois
 * concluídos fica o que tem respostas (o do site grava vazio quando a conta já tinha progresso). Nunca é conflito.
 */
internal object OnboardingMerge {
    private fun isObject(raw: String) = raw.isBlank() || runCatching { Json.parseToJsonElement(raw) is JsonObject }.getOrDefault(false)

    fun merge(@Suppress("UNUSED_PARAMETER") baseRaw: String?, localRaw: String, remoteRaw: String): MathRewardsMergeResult {
        if (!isObject(localRaw) || !isObject(remoteRaw)) return MathRewardsMergeResult(localRaw, conflict = true, unreadable = true)
        val local = OnboardingRecord.parse(localRaw)
        val remote = OnboardingRecord.parse(remoteRaw)
        val winner =
            when {
                local == null -> remoteRaw
                remote == null -> localRaw
                local.completed && !remote.completed -> localRaw
                remote.completed && !local.completed -> remoteRaw
                local.answers.isEmpty() && remote.answers.isNotEmpty() -> remoteRaw
                else -> localRaw
            }
        return MathRewardsMergeResult(winner, conflict = false)
    }

    /** Mesmo conteúdo, ignorando a ordem dos campos; sem registro, texto vazio e `{}` equivalem a nenhum (nunca se grava um registro vazio na conta). */
    fun same(a: String, b: String?): Boolean {
        fun canonical(raw: String?): String =
            raw?.let { runCatching { Json.parseToJsonElement(it) }.getOrNull() }?.takeUnless { it is JsonObject && it.isEmpty() }?.canonical() ?: ""
        return canonical(a) == canonical(b)
    }

    private fun JsonElement.canonical(): String =
        when (this) {
            is JsonObject -> entries.sortedBy { it.key }.joinToString(",", "{", "}") { "\"${it.key}\":${it.value.canonical()}" }
            is JsonArray -> joinToString(",", "[", "]") { it.canonical() }
            else -> toString()
        }
}
