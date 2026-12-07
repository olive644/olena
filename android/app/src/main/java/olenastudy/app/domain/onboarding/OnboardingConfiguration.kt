package olenastudy.app.domain.onboarding

import java.security.MessageDigest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/** Resposta de uma pergunta: uma opção, ou várias (só a pergunta "Como você prefere aprender?"). */
sealed interface OnboardingAnswer {
    data class One(val value: String) : OnboardingAnswer
    data class Many(val values: List<String>) : OnboardingAnswer
}

/** Preferências de estudo que a web guarda como `StudyPreferences`. */
data class OnboardingStudyPreferences(
    val modalities: List<String>,
    val processing: String,
    val rhythm: String,
    val programming: String,
    val dailyGoalMinutes: Int?,
    val initialSubjectName: String?,
    val initialIslandId: String?,
)

data class OnboardingSubject(val id: String, val name: String, val color: String)

/** O que as nove respostas viram, igual a `OnboardingConfiguration` de src/domain/onboarding-configuration.ts. */
data class OnboardingConfiguration(
    val id: String,
    val preferences: OnboardingStudyPreferences,
    val pomodoroMinutes: Int,
    val subject: OnboardingSubject?,
)

/**
 * Perguntas, validação e regras de preparação do onboarding, porte de `onboarding-configuration.ts` da web. É só
 * texto e regras: nada sai do aparelho e o id da configuração é o mesmo que o servidor do site calcularia.
 */
object OnboardingConfigurations {
    /** Opções aceitas em cada pergunta, na ordem da web (a primeira lista é validada, mas a tela mostra só três). */
    val OPTIONS: List<List<String>> =
        listOf(
            listOf("Ensino fundamental", "Ensino médio", "Ensino superior", "Estudo por conta própria", "Sou professor"),
            listOf("Idiomas", "Português", "Matemática", "Química", "Biologia", "Ciências", "História e geografia", "Artes e tecnologia", "Programação", "Ainda estou descobrindo"),
            listOf("Inglês", "Português", "Espanhol", "Japonês", "Chinês", "Outro idioma", "Não é meu foco agora"),
            listOf("Criar uma rotina", "Revisar para provas", "Aprender algo novo", "Praticar com minha turma"),
            listOf("Visual", "Ouvindo e conversando", "Lendo e escrevendo", "Praticando"),
            listOf("Passo a passo", "Visão geral primeiro"),
            listOf("Foco contínuo", "Alternar estudo e pausas"),
            listOf("Python", "JavaScript", "Python e JavaScript", "HTML e CSS", "Agora não"),
            listOf("5 minutos", "15 minutos", "30 minutos", "Prefiro decidir a cada dia"),
        )

    const val QUESTION_COUNT = 9
    const val MULTIPLE_STEP = 4

    private val MODALITY = mapOf("Visual" to "visual", "Ouvindo e conversando" to "auditivo", "Lendo e escrevendo" to "leitura-escrita", "Praticando" to "pratico")

    private class Subject(val id: String, val island: String? = null)

    private val SUBJECTS =
        mapOf(
            "Idiomas" to Subject("languages", "languages"),
            "Português" to Subject("portuguese", "portuguese"),
            "Matemática" to Subject("mathematics", "mathematics"),
            "Química" to Subject("chemistry", "chemistry"),
            "Biologia" to Subject("biology", "biology"),
            "Programação" to Subject("programming", "programming"),
            "Ciências" to Subject("science"),
            "História e geografia" to Subject("history-geography"),
            "Artes e tecnologia" to Subject("arts-technology"),
        )
    private val LANGUAGE_IDS = mapOf("Inglês" to "english", "Português" to "portuguese", "Espanhol" to "spanish", "Japonês" to "japanese", "Chinês" to "chinese")

    /** As nove respostas, ou nulo se alguma não é uma das opções (mesma regra de `parseOnboardingAnswers`). */
    fun parse(answers: List<OnboardingAnswer?>): List<OnboardingAnswer>? {
        if (answers.size != QUESTION_COUNT) return null
        answers.forEachIndexed { step, answer ->
            val allowed = OPTIONS[step]
            if (step == MULTIPLE_STEP) {
                val many = (answer as? OnboardingAnswer.Many)?.values ?: return null
                if (many.size !in 1..4 || many.toSet().size != many.size || many.any { it !in allowed }) return null
            } else {
                val one = (answer as? OnboardingAnswer.One)?.value ?: return null
                if (one !in allowed) return null
            }
        }
        return answers.requireNoNulls()
    }

    /** `JSON.stringify(answers)` do JavaScript, a base do id (texto sem espaços, sem escapar letras acentuadas). */
    fun stringify(answers: List<OnboardingAnswer>): String =
        answers.joinToString(",", "[", "]") { answer ->
            when (answer) {
                is OnboardingAnswer.One -> quote(answer.value)
                is OnboardingAnswer.Many -> answer.values.joinToString(",", "[", "]") { quote(it) }
            }
        }

    private fun quote(value: String): String =
        buildString {
            append('"')
            for (ch in value) when {
                ch == '"' -> append("\\\"")
                ch == '\\' -> append("\\\\")
                ch == '\b' -> append("\\b")
                ch == '\u000C' -> append("\\f")
                ch == '\n' -> append("\\n")
                ch == '\r' -> append("\\r")
                ch == '\t' -> append("\\t")
                ch < ' ' -> append("\\u%04x".format(ch.code))
                else -> append(ch)
            }
            append('"')
        }

    /** `onboarding-v1-` e os 24 primeiros dígitos hexadecimais do SHA-256 das respostas, como o servidor do site. */
    fun idFor(answers: List<OnboardingAnswer>): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(stringify(answers).toByteArray(Charsets.UTF_8))
        return "onboarding-v1-" + digest.joinToString("") { "%02x".format(it) }.take(24)
    }

    /** Regras transparentes, sem modelo nem rede: as respostas viram preferências, meta diária, Pomodoro e matéria. */
    fun prepare(answers: List<OnboardingAnswer>, id: String = idFor(answers)): OnboardingConfiguration {
        fun one(step: Int) = (answers[step] as? OnboardingAnswer.One)?.value
        val minutes = when (one(8)) { "5 minutos" -> 5; "15 minutos" -> 15; "30 minutos" -> 30; else -> null }
        val withBreaks = one(6) == "Alternar estudo e pausas"
        val chosen = one(1)?.let { SUBJECTS[it] }
        val language = one(2)
        val languageSubject = one(1) == "Idiomas" && language in LANGUAGE_IDS
        val subjectName = if (languageSubject) language.orEmpty() else one(1).orEmpty()
        return OnboardingConfiguration(
            id = id,
            preferences =
                OnboardingStudyPreferences(
                    modalities = ((answers[MULTIPLE_STEP] as? OnboardingAnswer.Many)?.values ?: emptyList()).mapNotNull { MODALITY[it] },
                    processing = if (one(5) == "Visão geral primeiro") "global" else "sequencial",
                    rhythm = if (withBreaks) "difuso" else "focado",
                    programming = when (one(7)) { "Python" -> "python"; "JavaScript" -> "javascript"; "Python e JavaScript" -> "python-javascript"; "HTML e CSS" -> "html-css"; else -> "nenhum" },
                    dailyGoalMinutes = minutes,
                    initialSubjectName = if (chosen != null) subjectName else null,
                    initialIslandId = chosen?.island,
                ),
            pomodoroMinutes = minOf(minutes ?: 25, if (withBreaks) 25 else 30),
            subject =
                chosen?.let {
                    OnboardingSubject("subject-" + (if (languageSubject) LANGUAGE_IDS.getValue(subjectName) else it.id), subjectName, "#7257e8")
                },
        )
    }

    /** JSON da configuração no mesmo formato do registro `helena.onboarding.v1` da web. */
    fun toJson(configuration: OnboardingConfiguration): JsonObject =
        buildJsonObject {
            put("version", 1)
            put("id", configuration.id)
            put(
                "preferences",
                buildJsonObject {
                    put("modalities", buildJsonArray { configuration.preferences.modalities.forEach { add(JsonPrimitive(it)) } })
                    put("processing", configuration.preferences.processing)
                    put("rhythm", configuration.preferences.rhythm)
                    put("programming", configuration.preferences.programming)
                    configuration.preferences.dailyGoalMinutes?.let { put("dailyGoalMinutes", it) }
                    configuration.preferences.initialSubjectName?.let { put("initialSubjectName", it) }
                    configuration.preferences.initialIslandId?.let { put("initialIslandId", it) }
                },
            )
            put("focusPreferences", buildJsonObject { put("pomodoroMinutes", configuration.pomodoroMinutes) })
            val subject = configuration.subject
            if (subject == null) put("subject", JsonPrimitive(null as String?))
            else put("subject", buildJsonObject { put("id", subject.id); put("name", subject.name); put("color", subject.color) })
        }

    /** Lê uma configuração gravada; só vale se for exatamente a que as próprias respostas produzem. */
    fun parseConfiguration(element: JsonElement?, answers: List<OnboardingAnswer>): OnboardingConfiguration? {
        val obj = element as? JsonObject ?: return null
        val id = (obj["id"] as? JsonPrimitive)?.contentOrNull ?: return null
        if (!Regex("^onboarding-v1-[a-f0-9]{24}$").matches(id)) return null
        val expected = prepare(answers, id)
        return expected.takeIf { toJson(it).canonical() == obj.canonical() }
    }

    private fun JsonElement.canonical(): String =
        when (this) {
            is JsonObject -> entries.sortedBy { it.key }.joinToString(",", "{", "}") { "\"${it.key}\":${it.value.canonical()}" }
            is JsonArray -> joinToString(",", "[", "]") { it.canonical() }
            else -> toString()
        }

    fun answersToJson(answers: List<OnboardingAnswer>): JsonArray =
        buildJsonArray {
            answers.forEach { answer ->
                when (answer) {
                    is OnboardingAnswer.One -> add(JsonPrimitive(answer.value))
                    is OnboardingAnswer.Many -> add(buildJsonArray { answer.values.forEach { add(JsonPrimitive(it)) } })
                }
            }
        }

    fun answersFromJson(element: JsonElement?): List<OnboardingAnswer>? {
        val array = element as? JsonArray ?: return null
        val list =
            array.map { item ->
                when (item) {
                    is JsonArray -> OnboardingAnswer.Many(item.map { (it as? JsonPrimitive)?.contentOrNull ?: return null })
                    is JsonPrimitive -> OnboardingAnswer.One(item.contentOrNull ?: return null)
                    else -> return null
                }
            }
        return parse(list)
    }

}

/** Escolhas do app (Configurações > Estudo e foco) que o onboarding preenche, com os mesmos valores dessa tela. */
data class OnboardingChoices(
    val dailyGoal: String,
    val startSubject: String,
    val learn: String,
    val organize: String,
    val rhythm: String,
    val programming: String,
    val pomodoroMinutes: Int,
) {
    companion object {
        fun from(configuration: OnboardingConfiguration): OnboardingChoices {
            val preferences = configuration.preferences
            val learn = mapOf("visual" to "visual", "auditivo" to "listen", "leitura-escrita" to "read", "pratico" to "practice")
            return OnboardingChoices(
                dailyGoal = preferences.dailyGoalMinutes?.toString() ?: "none",
                startSubject = if (configuration.subject?.id == "subject-english") "english" else "",
                learn = preferences.modalities.mapNotNull { learn[it] }.joinToString(","),
                organize = if (preferences.processing == "global") "overview" else "step",
                rhythm = if (preferences.rhythm == "difuso") "alternate" else "continuous",
                programming = mapOf("python" to "python", "javascript" to "javascript", "python-javascript" to "both", "html-css" to "web")[preferences.programming] ?: "none",
                pomodoroMinutes = configuration.pomodoroMinutes,
            )
        }
    }
}
