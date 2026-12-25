package olenastudy.app.domain.profile

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Quanto cada peça do rosto sai do lugar, na tela de 296 por 296 da arte. Parado, tudo é zero (ou 1, nas escalas da boca).
 * [lidL] e [lidR] vão de 0 (aberto) a 1 (fechado); esquerda e direita são as de quem olha.
 */
data class FacePose(
    val tilt: Float = 0f, val dx: Float = 0f, val dy: Float = 0f,
    val browL: Float = 0f, val browR: Float = 0f,
    val mouthX: Float = 1f, val mouthY: Float = 1f, val mouthDx: Float = 0f, val mouthTilt: Float = 0f,
    val lidL: Float = 0f, val lidR: Float = 0f,
) {
    companion object { val Rest = FacePose() }
}

/** A cena de cada expressão do avatar: ela atua, volta ao repouso, descansa e repete. */
object ExpressionMotion {
    /** Duração de uma volta, em segundos, com o descanso do fim. */
    const val PERIOD = 2.8f

    private fun ease(x: Float): Float { val k = x.coerceIn(0f, 1f); return k * k * (3f - 2f * k) }

    /** Sobe até 1 a partir de [from] e volta a 0 em [to], cada passagem em [soft] segundos. */
    private fun hold(t: Float, from: Float, to: Float, soft: Float) = ease((t - from) / soft) * (1f - ease((t - to + soft) / soft))
    private fun wave(t: Float, hz: Float) = sin(2f * PI.toFloat() * hz * t)

    /** A pose no instante [seconds]. Cada expressão tem a própria boca, então é a boca que diz qual é a cena. */
    fun pose(mouth: Int, seconds: Float): FacePose {
        val t = seconds.coerceAtLeast(0f) % PERIOD
        val h = hold(t, .25f, 1.9f, .3f)
        if (t < .25f || t > 2.1f) return FacePose.Rest
        return when (mouth) {
            // Concentrada: franze a testa e aperta o olhar.
            0 -> FacePose(tilt = -2f * h, dy = 3f * h, browL = 4f * h + 1.2f * h * wave(t, 2f), browR = 4f * h + 1.2f * h * wave(t, 2f), mouthX = 1f - .12f * h, lidL = .3f * h, lidR = .3f * h)
            // Sorridente: inclina a cabeça e abre o sorriso.
            1 -> FacePose(tilt = 3f * h, dy = 1.5f * h, browL = -3f * h, browR = -3f * h, mouthX = 1f + .3f * h, mouthY = 1f + .3f * h, lidL = .25f * h, lidR = .25f * h)
            // Feliz: pula de alegria com os olhos fechados.
            2 -> FacePose(dy = 5f * h * abs(wave(t, 1.2f)), browL = -4f * h, browR = -4f * h, mouthX = 1f + .2f * h, mouthY = 1f + .4f * h * abs(wave(t, 1.2f)), lidL = hold(t, .7f, 1.5f, .12f), lidR = hold(t, .7f, 1.5f, .12f))
            // Rindo: gargalha: a cabeça e a boca sacodem.
            3 -> FacePose(tilt = -3f * h + 1.2f * h * wave(t, 3f), dy = 2.5f * h * abs(wave(t, 3f)), browL = -4f * h, browR = -4f * h, mouthX = 1f + .15f * h, mouthY = 1f + .3f * h * abs(wave(t, 3f)), lidL = hold(t, .4f, 1.7f, .12f), lidR = hold(t, .4f, 1.7f, .12f))
            // Surpresa: leva um susto: a testa salta e a boca abre.
            4 -> FacePose(browL = -7f * hold(t, .25f, 1.9f, .1f), browR = -7f * hold(t, .25f, 1.9f, .1f), mouthX = 1f + .35f * hold(t, .25f, 1.9f, .1f) + .06f * h * wave(t, 4f), mouthY = 1f + .5f * hold(t, .25f, 1.9f, .1f))
            // Tranquila: respira fundo de olhos fechados.
            5 -> FacePose(dy = 3f * h, browL = 1.5f * h, browR = 1.5f * h, mouthX = 1f + .2f * h, lidL = hold(t, .35f, 2.1f, .3f), lidR = hold(t, .35f, 2.1f, .3f))
            // Marota: levanta uma sobrancelha duas vezes.
            6 -> FacePose(tilt = 3.5f * h, browL = 2f * h, browR = -6f * h * abs(wave(t, 1f)), mouthDx = 2f * h, mouthX = 1f + .25f * h, lidL = .35f * h)
            // Sem graça: treme a boca e disfarça.
            7 -> FacePose(dx = 1.6f * h * wave(t, 2.2f), dy = 2f * h, browL = -3f * h, browR = -3f * h, mouthDx = 1.2f * h * wave(t, 5f), mouthX = 1f + .18f * h * wave(t, 3.3f), lidL = .3f * h, lidR = .3f * h)
            // Brincalhona: balança a cabeça, mostra a língua e pisca um olho.
            8 -> FacePose(tilt = 4f * h * wave(t, .9f), browL = -5f * h, mouthX = 1f + .2f * h, mouthY = 1f + .5f * h, lidR = hold(t, .6f, 1.5f, .1f))
            // Confiante: acena com a cabeça e levanta uma sobrancelha.
            9 -> FacePose(tilt = -3f * h, dy = 2.5f * h * abs(wave(t, .9f)), browL = -5f * h, mouthX = 1f + .25f * h, mouthY = 1f + .2f * h, lidR = .3f * h)
            // Sorriso discreto: aperta os olhos de leve.
            10 -> FacePose(tilt = 2f * h, dy = 1.5f * h, browL = -2f * h, browR = -2f * h, mouthX = 1f + .3f * h, lidL = .45f * h, lidR = .45f * h)
            // Sorriso de canto: dá uma piscadela e puxa o canto da boca.
            11 -> FacePose(tilt = -3.5f * h, browL = -4f * h, mouthDx = 1.5f * h, mouthTilt = -8f * h, mouthX = 1f + .2f * h, lidR = hold(t, .7f, 1.3f, .1f))
            else -> FacePose.Rest
        }
    }
}
