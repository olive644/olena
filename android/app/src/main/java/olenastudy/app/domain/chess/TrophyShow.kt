package olenastudy.app.domain.chess

/** Como uma Olena nasce, conforme o material dela. */
enum class OlenaBirth { Forge, Geode, Bloom, Stars, Sunrise }

/**
 * Os tempos (em segundos) da apresentação de um troféu novo. O desenho e o som leem daqui, para cada batida cair junto com a imagem.
 * [hit] é o instante em que o troféu fica pronto; as batidas de antes estão em [beats].
 */
object TrophyShow {
    /** Quanto dura a cor subindo pela peça depois do [hit]. */
    const val FILL = .55f

    /** Quando entra o primeiro enfeite (estrela ou losango) depois do [hit], e o intervalo entre eles. */
    const val EXTRA_START = .62f
    const val EXTRA_STEP = .13f

    /** A despedida: a prateleira entra, o troféu pousa nela e os dois descem. */
    const val EXIT = .8f
    const val EXIT_LAND = .34f

    private val rankHits = floatArrayOf(1.05f, 1f, .95f, .8f, 1.15f, 1.6f, 1.75f)

    fun rankHit(id: Int): Float = rankHits[id.coerceIn(0, rankHits.lastIndex)]

    /** As batidas antes do pouso: os passos do peão, o galope do cavalo, as oito direções da dama, as oito casas do rei, as seis peças do Grande mestre. */
    fun rankBeats(id: Int): List<Float> = when (id) {
        0 -> listOf(.35f, .7f, 1.05f)
        1 -> listOf(.14f, .3f, .46f)
        4 -> (0 until 8).map { .12f + it * .085f }
        5 -> (0 until 8).map { .15f + it * .14f }
        6 -> (0 until 6).map { .1f + it * .2f }
        else -> emptyList()
    }

    /** O nascimento da Olena de cada etapa: metal é forjado, gema racha a pedra, flor desabrocha, noite vira constelação e o sol nasce. */
    fun birth(tier: Int): OlenaBirth = when (tier) {
        in 1..6, 11, 13 -> OlenaBirth.Forge
        7, 8, 9, 10, 12, 14, 15, 20, 22 -> OlenaBirth.Geode
        17, 18, 19, 21, 25, 26 -> OlenaBirth.Bloom
        27 -> OlenaBirth.Sunrise
        else -> OlenaBirth.Stars
    }

    fun olenaHit(birth: OlenaBirth): Float = when (birth) {
        OlenaBirth.Forge -> 1.15f
        OlenaBirth.Geode -> 1.2f
        OlenaBirth.Bloom -> 1.25f
        OlenaBirth.Stars -> 1.7f
        OlenaBirth.Sunrise -> 1.45f
    }

    fun olenaBeats(birth: OlenaBirth): List<Float> = when (birth) {
        OlenaBirth.Forge -> listOf(.35f, .75f, 1.15f)
        OlenaBirth.Geode -> listOf(.3f, .6f, .9f)
        OlenaBirth.Bloom -> (0 until 5).map { .35f + it * .16f }
        OlenaBirth.Stars -> (0 until 17).map { .15f + it * .085f }
        OlenaBirth.Sunrise -> listOf(.2f, .6f, 1f)
    }
}
