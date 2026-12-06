package olenastudy.app.domain.english

/** Uma questão montada (`EnglishQuestion` da web). */
data class EnglishQuestion(
    val id: Int,
    val kind: String,
    val phrase: String,
    val prompt: String,
    val answer: String,
    val options: List<String>,
    val meaning: String,
    val replyMeaning: String,
    val explanation: String,
    val focus: String,
    val level: Int,
)

object EnglishQuestions {
    const val PROMPT_MEANING = "O que foi dito?"
    const val PROMPT_GAP = "Complete a fala."
    const val PROMPT_REPLY = "Como você pode responder?"
    const val PROMPT_ORDER = "Monte a fala em inglês."
    private val KINDS = listOf("meaning", "gap", "reply", "order")

    private fun prompt(kind: String) = when (kind) {
        "meaning" -> PROMPT_MEANING
        "gap" -> PROMPT_GAP
        "reply" -> PROMPT_REPLY
        else -> PROMPT_ORDER
    }

    /** `normalizeEnglish`: caixa, aspas e pontuação, sem expandir contrações (usada só para achar a cena). */
    fun normalize(value: String): String = java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFKC)
        .lowercase().replace('’', '\'').replace('‘', '\'').replace(Regex("[.!?,]"), "").replace(EnglishRules.SPACES, " ").trim()

    /** `englishQuestion`: monta a questão do ID na parte (os IDs 120 e acima da parte 0 vêm do A1). */
    fun question(course: EnglishCourse, rules: EnglishRules, part: Int, id: Int, locale: String = "pt-BR"): EnglishQuestion {
        if (part == 0 && id >= 120) {
            val task = course.a1?.tasks?.getOrNull(id - 120) ?: error("english-a1-question")
            val options = task.options.map { it.get(locale) }
            val rotation = id % 3
            return EnglishQuestion(
                id = id, kind = task.kind, phrase = task.phrase, meaning = task.meaning.get(locale), replyMeaning = task.intent.get(locale),
                answer = task.answer.get(locale), options = options.drop(rotation) + options.take(rotation),
                explanation = task.explanation.get(locale), focus = task.focus, level = task.level, prompt = prompt(task.kind),
            )
        }
        val data = course.parts[part]
        val scenes = data.scenes
        val scene = id / 4
        val (phrase, translation, reply, word, replyTranslation) = scenes[scene]
        val kind = KINDS[id % 4]
        fun meaningOf(index: Int): String = data.interpretations?.getOrNull(index)?.get(locale) ?: if (locale == "pt-BR") scenes[index][1] else scenes[index][0]
        val meaning = data.interpretations?.getOrNull(scene)?.get(locale) ?: if (locale == "pt-BR") translation else phrase
        val answer = when (kind) { "meaning" -> meaning; "gap" -> word; "reply" -> reply; else -> phrase }
        val pool = if (scene < EnglishRules.LEGACY_SCENES) minOf(EnglishRules.LEGACY_SCENES, scenes.size) else scenes.size
        val others = (0 until pool - 1).map { offset -> (scene + offset + 1) % pool }
        val candidates = listOf(answer) + others.map { index ->
            when (kind) { "meaning" -> meaningOf(index); "gap" -> scenes[index][3]; else -> scenes[index][2] }
        }
        val options = candidates.distinct().take(3)
        val rotation = (part + id) % options.size
        return EnglishQuestion(
            id = id, kind = kind, phrase = phrase, meaning = meaning,
            replyMeaning = if (locale == "pt-BR") replyTranslation else reply,
            explanation = data.teaching[scene].explanation.get(locale), focus = data.teaching[scene].focus, level = data.teaching[scene].level,
            answer = answer, options = options.drop(rotation) + options.take(rotation), prompt = prompt(kind),
        )
    }

    /** `englishReplyMeaning`: o significado da resposta escolhida, para a revisão. */
    fun replyMeaning(course: EnglishCourse, part: Int, value: String, locale: String = "pt-BR"): String? {
        val task = if (part == 0) course.a1?.tasks?.firstOrNull { it.kind == "reply" && normalize(it.answer.en) == normalize(value) } else null
        if (task != null) return task.intent.get(locale)
        val scene = course.parts[part].scenes.firstOrNull { normalize(it[2]) == normalize(value) } ?: return null
        return if (locale == "pt-BR") scene[4] else scene[2]
    }
}
