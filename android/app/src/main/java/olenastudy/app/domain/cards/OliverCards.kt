package olenastudy.app.domain.cards

/** Porte de src/data/oliver-cards.ts e arcana-ids.ts: as 78 cartas e o sorteio da Poeira cósmica. */
object OliverCards {
    /** ARCANA_IDS: 22 arcanos maiores (00 a 21) e 14 de cada naipe. */
    val ARCANA_IDS: List<String> = listOf("major", "wands", "cups", "swords", "pentacles").flatMap { group ->
        val major = group == "major"
        (0 until if (major) 22 else 14).map { i -> "$group-" + (i + if (major) 0 else 1).toString().padStart(2, '0') }
    }

    /** OLIVER_CARDS: todas menos a Estrela (major-17), que só vem na Poeira arcana. */
    val CARDS: List<String> = ARCANA_IDS.filter { it != "major-17" }

    const val BOOST_START_POINTS = 100
    const val BOOST_FULL_POINTS = 700
    private val EPIC_COUNT = CARDS.count { it.startsWith("major-") }
    private val BASE_EPIC = EPIC_COUNT.toDouble() / CARDS.size

    /** 0 até 100 pontos, 1 a partir de 700. */
    fun cardBoost(points: Double): Double =
        if (!points.isFinite()) 0.0
        else ((points - BOOST_START_POINTS) / (BOOST_FULL_POINTS - BOOST_START_POINTS)).coerceIn(0.0, 1.0)

    private fun roll(random: () -> Double): Double {
        val value = random()
        require(value.isFinite() && value >= 0 && value < 1) { "Sorteio inválido." }
        return value
    }

    /** drawOliverCards: Épica 21/77 e 2 cartas em 20% sem bônus; Épica 50% e 2 cartas 40% com bônus máximo. */
    fun draw(random: () -> Double, boost: Double = 0.0): List<String> {
        val level = if (boost.isFinite()) boost.coerceIn(0.0, 1.0) else 0.0
        val count = if (roll(random) < 0.8 - 0.2 * level) 1 else 2
        val epic = BASE_EPIC + (0.5 - BASE_EPIC) * level
        return List(count) {
            val value = roll(random)
            val index = if (value < epic) Math.floor(value / epic * EPIC_COUNT).toInt()
            else EPIC_COUNT + Math.floor((value - epic) / (1 - epic) * (CARDS.size - EPIC_COUNT)).toInt()
            CARDS[minOf(CARDS.size - 1, index)]
        }
    }
}
