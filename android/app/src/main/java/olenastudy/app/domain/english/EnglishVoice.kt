package olenastudy.app.domain.english

/** Escolha da voz de Inglês, portada de src/data/speech-voice.ts (voiceQualityScore e as dicas de nome). */
object EnglishVoice {
    private val PREMIUM = listOf(
        "natural", "ava", "andrew", "emma", "brian", "serena", "google us english", "google uk english",
        "samantha", "aria", "jenny", "guy", "zira", "david",
    )
    private val FEMALE = listOf("aria", "jenny", "ava", "emma", "samantha", "zira", "serena", "google us english")

    class Candidate(val name: String, val language: String, val isDefault: Boolean, val local: Boolean)

    fun isEnglish(language: String) = language.lowercase().replace('_', '-').startsWith("en")

    fun score(voice: Candidate): Int {
        val name = voice.name.lowercase()
        val language = voice.language.lowercase().replace('_', '-')
        var score = 0
        if (language == "en-us") score += 30 else if (language.startsWith("en")) score += 18
        if (voice.isDefault) score += 8
        if (voice.local) score += 3
        val hint = PREMIUM.indexOfFirst { name.contains(it) }
        if (hint >= 0) score += 50 - hint
        return score
    }

    /** A melhor voz local em inglês: a feminina de melhor nota, senão a de melhor nota. Sem voz local, nulo. */
    fun choose(voices: List<Candidate>): Candidate? {
        val ranked = voices.filter { it.local && isEnglish(it.language) }.sortedByDescending { score(it) }
        return ranked.firstOrNull { c -> FEMALE.any { c.name.lowercase().contains(it) } } ?: ranked.firstOrNull()
    }
}
