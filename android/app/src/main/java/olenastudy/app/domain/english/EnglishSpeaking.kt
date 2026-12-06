package olenastudy.app.domain.english

import java.text.Normalizer

/** Estado de cada palavra pedida durante a fala: ainda não dita, reconhecida ou a repetir. */
enum class SpokenWordState { Waiting, Correct, Retry }

data class SpokenWord(val word: String, val state: SpokenWordState)

/**
 * Regras da prática de fala de Inglês (porte de `english-speaking.ts` e `english-speaking-words.ts` da web,
 * antes da retirada de 05/11/2026). Só texto: nenhum áudio passa por aqui.
 */
object EnglishSpeaking {
    /** O reconhecimento local erra mais com frases longas: a fala só pede frases curtas (até 6 palavras). */
    const val MAX_SPEAKING_WORDS = 6

    /** As tarefas de ordenação viram fala a partir da faixa didática 1 (a primeira é 0), só quando a frase é curta. */
    fun isSpeakingQuestion(kind: String, level: Int, answer: String) =
        kind == "order" && level >= 1 && answer.trim().split(Regex("\\s+")).size <= MAX_SPEAKING_WORDS

    private val CONTRACTIONS = mapOf(
        "i'm" to "i am", "you're" to "you are", "we're" to "we are", "they're" to "they are", "he's" to "he is",
        "she's" to "she is", "it's" to "it is", "what's" to "what is", "that's" to "that is", "there's" to "there is",
        "where's" to "where is", "who's" to "who is", "isn't" to "is not", "aren't" to "are not", "weren't" to "were not",
        "don't" to "do not", "doesn't" to "does not", "didn't" to "did not", "can't" to "cannot", "won't" to "will not",
        "wouldn't" to "would not", "i'll" to "i will", "we'll" to "we will", "i've" to "i have", "i'd" to "i would",
        "let's" to "let us",
    )
    private val CONTRACTION = Regex("\\b(" + CONTRACTIONS.keys.joinToString("|") { Regex.escape(it) } + ")\\b")
    private val SMALL = "zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen".split(" ")
    private val TENS = mapOf("twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50, "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90)
    private val NUMBER_WORD = Regex("\\b(" + (SMALL + TENS.keys).joinToString("|") + ")\\b")
    private val DECIMAL = Regex("(\\d)\\.(?=\\d)")
    private val PUNCTUATION = Regex("[.,!?;:\"'()]")
    private val HYPHEN = Regex("(?<=\\p{L})-(?=\\p{L})")
    private val TENS_UNITS = Regex("\\b([2-9]0) ([1-9])\\b")
    private val SPACES = Regex("\\s+")

    /** Forma de comparação: caixa, pontuação, contrações comuns e números de 0 a 99 viram o mesmo texto. */
    fun spokenEnglish(value: String): String {
        var text = Normalizer.normalize(value, Normalizer.Form.NFKC).lowercase().replace('’', '\'').replace('‘', '\'')
        text = CONTRACTION.replace(text) { CONTRACTIONS.getValue(it.value) }
        text = DECIMAL.replace(text) { it.groupValues[1] + " point " }
        text = PUNCTUATION.replace(text, "")
        text = HYPHEN.replace(text, " ")
        text = text.replace(Regex("\\bcan not\\b"), "cannot")
        text = NUMBER_WORD.replace(text) { match ->
            val small = SMALL.indexOf(match.value)
            (if (small >= 0) small else TENS.getValue(match.value)).toString()
        }
        text = TENS_UNITS.replace(text) { (it.groupValues[1].toInt() + it.groupValues[2].toInt()).toString() }
        return SPACES.replace(text, " ").trim()
    }

    // Palavras que nunca divergem em uma letra: negações que carregam a gramática treinada.
    private val PROTECTED = setOf("cannot", "never", "nobody", "nothing", "nowhere", "neither", "without")

    // Palavras que soam igual (ou que o reconhecimento confunde pela mesma pronúncia): valem como a mesma.
    private const val SOUND_ALIKE =
        "are air ar|our hour|to too 2|for 4 fore|there their|here hear|by buy bye|no know|right write|i eye|you u|where wear|weather whether|which witch|would wood|hi high|a uh"
    private val SOUND_KEY: Map<String, String> = SOUND_ALIKE.split("|").flatMap { group ->
        val words = group.split(" ")
        words.map { it to words.first() }
    }.toMap()

    fun soundKey(word: String) = SOUND_KEY[word] ?: word

    private fun editDistance(a: String, b: String): Int {
        val row = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var diagonal = row[0]
            row[0] = i
            for (j in 1..b.length) {
                val above = row[j]
                row[j] = minOf(row[j] + 1, row[j - 1] + 1, diagonal + if (a[i - 1] == b[j - 1]) 0 else 1)
                diagonal = above
            }
        }
        return row[b.length]
    }

    /** Uma palavra de conteúdo (4 letras ou mais, mesma inicial) pode divergir em uma letra; o "a" átono vale "of". */
    fun nearSpokenWord(expected: String, heard: String): Boolean {
        if ((expected == "a" && heard == "of") || (expected == "of" && heard == "a")) return true
        if (expected == heard || expected.length < 4 || heard.length < 4) return false
        if (expected in PROTECTED || heard in PROTECTED || (expected + heard).any { it.isDigit() }) return false
        return expected[0] == heard[0] && editDistance(expected, heard) == 1
    }

    /** Quantas palavras podem divergir por uma letra: uma em frases curtas, duas nas longas. */
    fun nearWordAllowance(words: Int) = if (words <= 6) 1 else 2

    // O Whisper inventa um "Thank you." quando sobra silêncio, e anotações como [BLANK_AUDIO].
    private val EDGE_FILLERS = listOf(listOf("thank", "you", "very", "much"), listOf("thank", "you"), listOf("thanks"), listOf("bye"), listOf("you"))
    private val LEADING_FILLERS = setOf("uh", "um", "hmm", "ah", "oh", "er")
    private val ANNOTATION = Regex("\\[[^\\]]*\\]|\\([^)]*\\)|\\*[^*]*\\*")

    private fun heardTokens(heard: String, expected: String): List<String> {
        val tokens = spokenEnglish(ANNOTATION.replace(heard, " ")).split(" ").filter { it.isNotEmpty() }.take(128).toMutableList()
        val wanted = spokenEnglish(expected).split(" ").filter { it.isNotEmpty() }
        while (tokens.size > 1 && tokens.first() in LEADING_FILLERS && wanted.firstOrNull() !in LEADING_FILLERS) tokens.removeAt(0)
        var again = true
        while (again && tokens.size > 1) {
            again = false
            for (filler in EDGE_FILLERS) {
                val tail = tokens.takeLast(filler.size).joinToString(" ")
                if (tokens.size > filler.size && tail == filler.joinToString(" ") && wanted.takeLast(filler.size).joinToString(" ") != tail) {
                    repeat(filler.size) { tokens.removeAt(tokens.lastIndex) }
                    again = true
                    break
                }
            }
        }
        return tokens
    }

    private const val EXACT = 0
    private const val NEAR = 3
    private const val MISS = 10

    private data class Token(val text: String, val index: Int)

    /**
     * Compara a frase pedida com o que foi ouvido palavra por palavra. Antes do fim ([final] falso) as palavras ainda
     * não ditas ficam em espera; no fim, tudo o que não bateu pede nova tentativa.
     */
    fun speakingWords(expected: String, heard: String, final: Boolean = false): List<SpokenWord> {
        val words = expected.trim().split(Regex("\\s+"))
        val tokens = words.flatMapIndexed { index, word -> spokenEnglish(word).split(" ").filter { it.isNotEmpty() }.map { Token(it, index) } }
        val heardList = heardTokens(heard, expected)
        fun pair(i: Int, j: Int): Int {
            val a = tokens[i - 1].text
            val b = heardList[j - 1]
            return if (soundKey(a) == soundKey(b)) EXACT else if (nearSpokenWord(a, b)) NEAR else MISS
        }
        val matrix = Array(tokens.size + 1) { IntArray(heardList.size + 1) }
        for (i in 0..tokens.size) matrix[i][0] = i * MISS
        for (j in 0..heardList.size) matrix[0][j] = j * MISS
        for (i in 1..tokens.size) for (j in 1..heardList.size) {
            matrix[i][j] = minOf(matrix[i - 1][j - 1] + pair(i, j), matrix[i - 1][j] + MISS, matrix[i][j - 1] + MISS)
        }
        val states = MutableList(tokens.size) { if (final) SpokenWordState.Retry else SpokenWordState.Waiting }
        val extra = mutableSetOf<Int>()
        val near = mutableListOf<Int>()
        var i = tokens.size
        var j = heardList.size
        while (i > 0 || j > 0) {
            if (i > 0 && j > 0 && matrix[i][j] == matrix[i - 1][j - 1] + pair(i, j)) {
                val cost = pair(i, j)
                states[i - 1] = if (cost == MISS) SpokenWordState.Retry else SpokenWordState.Correct
                if (cost == NEAR) near.add(i - 1)
                i--; j--
            } else if (i > 0 && matrix[i][j] == matrix[i - 1][j] + MISS) {
                states[i - 1] = if (!final && j == heardList.size) SpokenWordState.Waiting else SpokenWordState.Retry
                i--
            } else {
                extra.add(maxOf(0, i - 1))
                j--
            }
        }
        // Mais divergências de uma letra do que o permitido: nenhuma delas vale.
        if (near.size > nearWordAllowance(tokens.size)) for (n in near) states[n] = SpokenWordState.Retry
        for (index in extra) if (index in states.indices) states[index] = SpokenWordState.Retry
        return words.mapIndexed { index, word ->
            val own = tokens.indices.filter { tokens[it].index == index }.map { states[it] }
            SpokenWord(
                word,
                when {
                    SpokenWordState.Retry in own -> SpokenWordState.Retry
                    own.all { it == SpokenWordState.Correct } -> SpokenWordState.Correct
                    else -> SpokenWordState.Waiting
                },
            )
        }
    }

    /** A frase final vale quando cada palavra pedida foi reconhecida e nada sobrou. */
    fun accepted(expected: String, heard: String) = speakingWords(expected, heard, true).all { it.state == SpokenWordState.Correct }
}
