package olenastudy.app.ui.screens

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import olenastudy.app.ui.plan.drawFireOlena

/**
 * Os fogos da sequência. Cada marca de dias troca o fogo inteiro: silhueta, cores e movimento próprios, no mesmo papel recortado de
 * três facetas da chama original. O quadro é o da chama, 48 por 56, com a base em 56.
 */
internal class FireStage(val days: Int, val name: String, val back: Color, val middle: Color, val core: Color, val millis: Int = 1300)

internal object FireStages {
    val Base = FireStage(0, "Chama", Color(0xFFD7263D), Color(0xFFFF5A36), Color(0xFFFFD3BD))
    val all = listOf(
        FireStage(3, "Faísca", Color(0xFFE07A00), Color(0xFFFFB020), Color(0xFFFFF0B3), 900),
        FireStage(6, "Fogueira", Color(0xFFC2410C), Color(0xFFFB7A29), Color(0xFFFFE2A8), 1300),
        FireStage(10, "Tocha", Color(0xFFB91C1C), Color(0xFFF59E0B), Color(0xFFFFF3C4), 1100),
        FireStage(15, "Broto", Color(0xFF15803D), Color(0xFF22C55E), Color(0xFFDCFCE7), 2600),
        FireStage(20, "Onda", Color(0xFF1D4ED8), Color(0xFF38A3F5), Color(0xFFE0F2FE), 2400),
        FireStage(30, "Coração", Color(0xFFBE185D), Color(0xFFF4528F), Color(0xFFFFD9E8), 1500),
        FireStage(40, "Raio", Color(0xFF292432), Color(0xFF51465D), Color(0xFFFACC15), 1700),
        FireStage(50, "Estrela", Color(0xFF51259B), Color(0xFF7C3AED), Color(0xFFFACC15), 3200),
        FireStage(75, "Lótus", Color(0xFF9D174D), Color(0xFFE879F9), Color(0xFFFFF0FA), 3400),
        FireStage(100, "Coroa", Color(0xFFB45309), Color(0xFFFBBF24), Color(0xFFFFF7D6), 2200),
        FireStage(150, "Cristal", Color(0xFF5B21B6), Color(0xFF67E8F9), Color(0xFFF0FDFF), 3000),
        FireStage(200, "Luar", Color(0xFF1E1B4B), Color(0xFF4338CA), Color(0xFFFFF4C7), 3600),
        FireStage(250, "Vulcão", Color(0xFF7F1D1D), Color(0xFFF97316), Color(0xFFFFE08A), 1900),
        FireStage(300, "Cometa", Color(0xFF0E7490), Color(0xFF22D3EE), Color(0xFFFFFFFF), 2000),
        FireStage(365, "Aurora", Color(0xFF065F46), Color(0xFF34D399), Color(0xFFF5D0FE), 4200),
        FireStage(400, "Galáxia", Color(0xFF3B0764), Color(0xFFC026D3), Color(0xFFFDE68A), 3800),
        FireStage(500, "Olena eterna", Color(0xFFDC2626), Color(0xFFFACC15), Color(0xFFFFF9EF), 4600),
    )

    /** O fogo de quem está com [count] dias seguidos. */
    fun of(count: Int): FireStage = all.lastOrNull { count >= it.days } ?: Base

    /** A próxima marca, ou nulo depois da última. */
    fun next(count: Int): FireStage? = all.firstOrNull { count < it.days }
}

private const val TURN = (2 * PI).toFloat()

/** O pincel de um fogo: posições no quadro de 48 por 56 e cores que viram cinza quando ele apaga. */
private class Fire(val scope: DrawScope, val unit: Float, val phase: Float, val heat: Float, val flicker: Float) {
    fun wave(offset: Float, turns: Int = 1) = sin((phase * turns + offset) * TURN) * flicker
    fun at(x: Float, y: Float) = Offset(x * unit, y * unit)

    /** A cor acesa, ou o cinza de brasa fria com a mesma claridade. */
    fun lit(color: Color): Color {
        if (heat >= 1f) return color
        val light = color.red * .3f + color.green * .59f + color.blue * .11f
        return lerp(lerp(Color(0xFF3B3545), Color(0xFFB4ADBF), light), color, heat.coerceIn(0f, 1f)).copy(alpha = color.alpha)
    }

    fun cut(color: Color, vararg points: Float) = scope.facet(lit(color), unit, *points)

    /** Uma camada que estica e balança presa em ([x], [y]). */
    fun sway(offset: Float, wide: Float, tall: Float, x: Float = 24f, y: Float = 55f, lean: Float = 0f, turns: Int = 1, draw: Fire.() -> Unit) = scope.withTransform({
        scale(1f + wide * wave(offset, turns), 1f + tall * wave(offset, turns), at(x, y))
        if (lean != 0f) rotate(lean * wave(offset + .2f), at(x, y))
    }) { Fire(this, unit, phase, heat, flicker).draw() }

    fun diamond(color: Color, x: Float, y: Float, r: Float, alpha: Float = 1f) {
        if (r <= .05f || alpha <= .01f) return
        scope.facet(lit(color).copy(alpha = alpha.coerceIn(0f, 1f)), unit, x, y - r * 1.4f, x + r, y, x, y + r * 1.4f, x - r, y)
    }

    fun star(color: Color, x: Float, y: Float, r: Float, turn: Float = 0f, dent: Float = .46f) {
        val points = FloatArray(20)
        for (i in 0 until 10) {
            val a = turn + i * PI.toFloat() / 5f - PI.toFloat() / 2f
            val d = if (i % 2 == 0) r else r * dent
            points[i * 2] = x + cos(a) * d
            points[i * 2 + 1] = y + sin(a) * d
        }
        cut(color, *points)
    }

    fun shape(vararg p: Float) = Path().apply {
        moveTo(p[0] * unit, p[1] * unit)
        for (i in 2 until p.size step 2) lineTo(p[i] * unit, p[i + 1] * unit)
        close()
    }
}

/**
 * O fogo [stage]. [heat] vai de 0 (brasa cinza) a 1 (aceso) e [flicker] é a força do movimento. Os enfeites que voam só existem com o
 * fogo aceso.
 */
internal fun DrawScope.fire(stage: FireStage, unit: Float, phase: Float, heat: Float = 1f, flicker: Float = 1f) {
    val f = Fire(this, unit, phase, heat, flicker)
    val alive = heat > .6f && flicker > .3f
    with(f) {
        when (stage.days) {
            3 -> {
                sway(0f, -.05f, .07f) { cut(stage.back, 24f, 9f, 31f, 22f, 39f, 27f, 42f, 40f, 34f, 52f, 24f, 56f, 13f, 52f, 6f, 40f, 10f, 28f, 17f, 26f) }
                sway(.33f, .05f, .1f) { cut(stage.middle, 24f, 9f, 28f, 27f, 35f, 38f, 30f, 49f, 17f, 47f, 13f, 37f, 19f, 27f) }
                sway(.66f, .08f, .14f) { cut(stage.core, 23f, 30f, 30f, 42f, 25f, 53f, 17f, 45f) }
                // Três faíscas que saltam uma de cada vez.
                if (alive) listOf(Triple(9f, -7f, 0f), Triple(38f, 7f, .34f), Triple(25f, 1f, .67f)).forEach { (x, drift, start) ->
                    val t = (phase + start) % 1f
                    diamond(stage.middle, x + drift * t, 22f - 24f * t, 3f * (1f - t) + .8f, sin(t * PI.toFloat()))
                }
            }
            6 -> {
                sway(0f, -.03f, .05f, y = 46f) { cut(stage.back, 25f, 0f, 32f, 17f, 40f, 10f, 46f, 28f, 40f, 46f, 8f, 46f, 2f, 28f, 8f, 17f, 14f, 24f) }
                sway(.33f, .04f, .1f, y = 46f) { cut(stage.middle, 25f, 0f, 31f, 19f, 38f, 34f, 31f, 46f, 14f, 46f, 10f, 33f, 17f, 25f) }
                sway(.66f, .07f, .14f, y = 46f) { cut(stage.core, 24f, 21f, 32f, 37f, 26f, 47f, 17f, 45f, 15f, 36f) }
                // As duas toras cruzadas.
                cut(Color(0xFF6B3A1E), 1f, 44f, 6f, 40f, 47f, 51f, 45f, 57f)
                cut(Color(0xFF8A4F2B), 1f, 44f, 6f, 40f, 47f, 51f, 46f, 53f)
                cut(Color(0xFF7C4526), 47f, 44f, 42f, 40f, 1f, 51f, 3f, 57f)
                cut(Color(0xFFB27243), 47f, 44f, 42f, 40f, 1f, 51f, 2f, 53f)
                cut(Color(0xFFF3CFA0), 1f, 51f, 5f, 50f, 6f, 55f, 3f, 57f)
                cut(Color(0xFFF3CFA0), 47f, 51f, 43f, 50f, 42f, 55f, 45f, 57f)
            }
            10 -> {
                sway(0f, -.04f, .06f, y = 34f, lean = 5f) { cut(stage.back, 27f, -6f, 32f, 8f, 39f, 6f, 41f, 21f, 34f, 35f, 14f, 35f, 7f, 21f, 14f, 9f, 18f, 14f) }
                sway(.33f, .05f, .1f, y = 34f, lean = 6f) { cut(stage.middle, 27f, -6f, 30f, 11f, 34f, 22f, 29f, 34f, 17f, 34f, 13f, 22f, 20f, 13f) }
                sway(.66f, .08f, .12f, y = 34f, lean = 7f) { cut(stage.core, 24f, 13f, 29f, 24f, 25f, 34f, 18f, 31f, 18f, 23f) }
                cut(Color(0xFF292432), 19f, 40f, 29f, 40f, 27f, 57f, 21f, 57f)
                cut(Color(0xFF51465D), 19f, 40f, 24f, 40f, 24f, 57f, 21f, 57f)
                cut(Color(0xFFD99A00), 10f, 32f, 38f, 32f, 33f, 43f, 15f, 43f)
                cut(Color(0xFFFFC928), 10f, 32f, 24f, 32f, 24f, 43f, 15f, 43f)
                cut(Color(0xFFFFE27A), 9f, 30f, 39f, 30f, 38f, 34f, 10f, 34f)
            }
            15 -> {
                sway(0f, .02f, .03f, lean = 3f) {
                    cut(stage.back, 24f, 0f, 37f, 12f, 43f, 29f, 37f, 46f, 24f, 56f, 11f, 46f, 5f, 29f, 11f, 12f)
                    cut(stage.middle, 24f, 0f, 24f, 56f, 11f, 46f, 5f, 29f, 11f, 12f)
                    // A nervura da folha é o miolo da chama.
                    cut(stage.core, 24f, 14f, 27f, 27f, 35f, 22f, 28f, 34f, 35f, 34f, 27f, 42f, 24f, 53f, 21f, 42f, 13f, 34f, 20f, 34f, 13f, 22f, 21f, 27f)
                }
                if (alive) listOf(0f, .5f).forEachIndexed { i, start ->
                    val t = (phase + start) % 1f
                    val x = (if (i == 0) 6f else 42f) + sin(t * TURN) * 4f
                    val y = 2f + t * 46f
                    rotate(sin(t * TURN) * 50f, at(x, y)) { facet(stage.middle.copy(alpha = sin(t * PI.toFloat())), unit, x, y - 5f, x + 3f, y, x, y + 5f, x - 3f, y) }
                }
            }
            20 -> {
                sway(0f, .02f, .04f, lean = 3f) {
                    cut(stage.back, 3f, 56f, 1f, 38f, 6f, 20f, 18f, 6f, 33f, 1f, 44f, 8f, 47f, 20f, 40f, 27f, 41f, 17f, 34f, 14f, 28f, 20f, 29f, 31f, 38f, 38f, 47f, 41f, 45f, 56f)
                    cut(stage.middle, 3f, 56f, 1f, 38f, 6f, 20f, 18f, 6f, 33f, 1f, 24f, 11f, 18f, 24f, 19f, 38f, 29f, 48f, 45f, 56f)
                }
                sway(.4f, .03f, .06f) { cut(stage.core, 5f, 56f, 6f, 40f, 11f, 28f, 12f, 41f, 20f, 50f, 32f, 56f) }
                // A crista de espuma.
                cut(stage.core, 33f, 1f, 44f, 8f, 47f, 20f, 40f, 27f, 41f, 17f, 34f, 14f, 38f, 9f)
                if (alive) listOf(0f, .33f, .66f).forEachIndexed { i, start ->
                    val t = (phase + start) % 1f
                    diamond(stage.middle, 38f + i * 4f - t * 5f, 27f + t * 22f * t + t * 6f, 2.2f, 1f - t)
                }
            }
            30 -> {
                // Duas batidas curtas e uma pausa.
                val beat = listOf(.08f, .3f).maxOf { b -> (1f - abs(phase - b) / .1f).coerceAtLeast(0f) } * flicker
                scale(1f + .09f * beat, 1f + .09f * beat, at(24f, 32f)) {
                    with(Fire(this, unit, phase, heat, flicker)) {
                        cut(stage.back, 24f, 56f, 9f, 43f, 1f, 28f, 3f, 14f, 13f, 0f, 14f, 9f, 24f, 17f, 31f, 8f, 38f, 3f, 39f, 10f, 46f, 17f, 47f, 29f, 39f, 43f)
                        cut(stage.middle, 24f, 56f, 9f, 43f, 1f, 28f, 3f, 14f, 13f, 0f, 14f, 9f, 24f, 17f)
                        cut(stage.core, 24f, 47f, 14f, 36f, 11f, 26f, 17f, 21f, 24f, 28f, 31f, 21f, 37f, 26f, 34f, 36f)
                    }
                }
                if (beat > 0f) drawCircle(stage.middle.copy(alpha = .3f * beat), (24f + 5f * beat) * unit, at(24f, 30f), style = Stroke(1.6f * unit))
            }
            40 -> {
                val flash = if (flicker > .3f && (phase in .0f..<.06f || phase in .12f..<.2f)) 1f else 0f
                sway(0f, -.02f, .04f) {
                    cut(stage.back, 25f, 0f, 31f, 21f, 41f, 15f, 47f, 34f, 39f, 51f, 23f, 56f, 5f, 47f, 0f, 32f, 13f, 15f, 15f, 28f)
                    cut(stage.middle, 25f, 0f, 15f, 28f, 13f, 15f, 0f, 32f, 5f, 47f, 23f, 56f)
                }
                sway(.3f, .02f, .05f) {
                    cut(Color(0xFFD99A00), 31f, 9f, 13f, 34f, 23f, 34f, 18f, 54f, 38f, 27f, 28f, 27f)
                    cut(if (flash > 0f) Color.White else stage.core, 29f, 8f, 11f, 33f, 21f, 33f, 16f, 53f, 36f, 26f, 26f, 26f)
                }
                if (flash > 0f && heat > .6f) {
                    cut(stage.core, 45f, 2f, 40f, 9f, 43f, 9f, 40f, 16f, 48f, 7f, 45f, 7f)
                    cut(stage.core, 3f, 8f, 1f, 15f, 4f, 14f, 3f, 21f, 9f, 11f, 5f, 12f)
                }
            }
            50 -> {
                sway(0f, -.03f, .05f) { cut(stage.back, 24f, -2f, 32f, 14f, 43f, 12f, 47f, 30f, 41f, 49f, 24f, 56f, 7f, 49f, 1f, 30f, 5f, 12f, 16f, 14f) }
                sway(.33f, .03f, .07f) { cut(stage.middle, 24f, -2f, 24f, 56f, 7f, 49f, 1f, 30f, 5f, 12f, 16f, 14f) }
                val turn = sin(phase * TURN) * .3f * flicker
                star(Color(0xFFD99A00), 24f, 34f, 15f, turn)
                star(stage.core, 24f, 32.4f, 15f, turn)
                star(Color(0xFFFFE88D), 24f, 32.4f, 7f, turn)
                if (alive) listOf(Triple(5f, 5f, 0f), Triple(43f, 4f, .4f), Triple(46f, 48f, .7f)).forEach { (x, y, o) ->
                    diamond(stage.core, x, y, 3f * sin(((phase * 2f + o) % 1f) * PI.toFloat()))
                }
            }
            75 -> {
                // As pétalas abrem e fecham devagar, cada par no seu tempo.
                val open = .5f + .5f * wave(0f)
                fun petal(angle: Float, color: Color, light: Color, long: Float, wide: Float) = rotate(angle, at(24f, 52f)) {
                    facet(lit(color), unit, 24f, 52f - long, 24f + wide, 52f - long * .55f, 24f, 53f, 24f - wide, 52f - long * .55f)
                    facet(lit(light), unit, 24f, 52f - long, 24f, 53f, 24f - wide, 52f - long * .55f)
                }
                val spread = 6f * open
                petal(-62f - spread, stage.back, Color(0xFFBE1E63), 27f, 6f)
                petal(62f + spread, stage.back, Color(0xFFBE1E63), 27f, 6f)
                petal(-34f - spread, Color(0xFFC026A8), Color(0xFFDB52C8), 38f, 8f)
                petal(34f + spread, Color(0xFFC026A8), Color(0xFFDB52C8), 38f, 8f)
                petal(0f, stage.middle, Color(0xFFF5B8FF), 52f, 10f)
                sway(.4f, .04f, .1f) { cut(stage.core, 24f, 20f, 30f, 38f, 24f, 52f, 18f, 38f) }
                cut(Color(0xFF15803D), 6f, 52f, 24f, 49f, 42f, 52f, 34f, 57f, 14f, 57f)
                cut(Color(0xFF22C55E), 6f, 52f, 24f, 49f, 24f, 57f, 14f, 57f)
            }
            100 -> {
                sway(0f, -.03f, .05f, y = 44f) { cut(stage.back, 25f, -5f, 31f, 12f, 40f, 7f, 45f, 25f, 42f, 46f, 6f, 46f, 3f, 25f, 10f, 8f, 16f, 17f) }
                sway(.33f, .03f, .09f, y = 44f) { cut(stage.middle, 25f, -5f, 31f, 14f, 36f, 28f, 34f, 46f, 13f, 46f, 11f, 28f, 18f, 18f) }
                sway(.66f, .05f, .12f, y = 44f) { cut(stage.core, 24f, 14f, 30f, 28f, 28f, 42f, 19f, 42f, 18f, 28f) }
                cut(Color(0xFFA06A00), 4f, 30f, 14f, 41f, 24f, 28f, 34f, 41f, 44f, 30f, 41f, 57f, 7f, 57f)
                cut(Color(0xFFFFC928), 4f, 28f, 14f, 39f, 24f, 26f, 34f, 39f, 44f, 28f, 41f, 53f, 7f, 53f)
                cut(Color(0xFFFFE27A), 4f, 28f, 14f, 39f, 24f, 26f, 24f, 53f, 7f, 53f)
                diamond(Color(0xFFE23D55), 24f, 45f, 4f)
                diamond(Color(0xFF2DD4BF), 13f, 46.5f, 2.6f)
                diamond(Color(0xFF2DD4BF), 35f, 46.5f, 2.6f)
                if (alive) {
                    // O brilho que corre pela coroa.
                    clipPath(shape(4f, 28f, 14f, 39f, 24f, 26f, 34f, 39f, 44f, 28f, 41f, 53f, 7f, 53f)) {
                        val x = -14f + phase * 90f
                        facet(Color.White.copy(alpha = .6f), unit, x, 24f, x + 6f, 24f, x - 4f, 56f, x - 10f, 56f)
                    }
                }
            }
            150 -> {
                val outline = floatArrayOf(25f, -2f, 36f, 13f, 45f, 20f, 42f, 42f, 25f, 57f, 7f, 44f, 2f, 24f, 12f, 16f)
                cut(stage.back, *outline)
                cut(Color(0xFF7C3AED), 25f, -2f, 12f, 16f, 2f, 24f, 7f, 44f, 17f, 27f)
                cut(Color(0xFFA78BFA), 25f, -2f, 36f, 13f, 31f, 26f, 17f, 27f)
                cut(stage.middle, 17f, 27f, 31f, 26f, 35f, 38f, 25f, 57f, 14f, 40f)
                cut(Color(0xFF22B8D9), 31f, 26f, 45f, 20f, 42f, 42f, 35f, 38f)
                sway(.2f, .03f, .06f, y = 50f) { cut(stage.core, 23f, 30f, 29f, 38f, 24f, 50f, 18f, 40f) }
                if (alive) {
                    clipPath(shape(*outline)) {
                        val x = -26f + phase * 110f
                        facet(Color.White.copy(alpha = .7f), unit, x, -4f, x + 7f, -4f, x - 11f, 60f, x - 18f, 60f)
                    }
                    listOf(Triple(38f, 6f, .1f), Triple(5f, 14f, .45f), Triple(44f, 46f, .75f)).forEach { (x, y, o) ->
                        val r = 4f * sin(((phase + o) % 1f) * PI.toFloat())
                        facet(Color.White, unit, x, y - r, x + r * .25f, y - r * .25f, x + r, y, x + r * .25f, y + r * .25f, x, y + r, x - r * .25f, y + r * .25f, x - r, y, x - r * .25f, y - r * .25f)
                    }
                }
            }
            200 -> {
                sway(0f, -.02f, .04f, lean = 2f) { cut(stage.back, 21f, -2f, 31f, 12f, 42f, 10f, 48f, 30f, 41f, 49f, 24f, 56f, 6f, 49f, 0f, 30f, 7f, 14f, 13f, 20f) }
                sway(.33f, .02f, .06f, lean = 2f) { cut(stage.middle, 21f, -2f, 13f, 20f, 7f, 14f, 0f, 30f, 6f, 49f, 24f, 56f, 18f, 34f) }
                rotate(8f * wave(.1f), at(25f, 34f)) {
                    with(Fire(this, unit, phase, heat, flicker)) {
                        cut(Color(0xFFD9B95B), 27f, 17f, 16f, 22f, 12f, 34f, 17f, 46f, 29f, 50f, 38f, 44f, 28f, 42f, 22f, 34f, 23f, 25f)
                        cut(stage.core, 27f, 16f, 16f, 21f, 12f, 33f, 17f, 44f, 27f, 47f, 22f, 41f, 19f, 33f, 21f, 23f)
                    }
                }
                listOf(Triple(35f, 24f, 0f), Triple(38f, 36f, .35f), Triple(31f, 33f, .7f)).forEach { (x, y, o) ->
                    diamond(stage.core, x, y, if (alive) 1f + 1.6f * sin(((phase * 2f + o) % 1f) * PI.toFloat()) else 1.8f)
                }
            }
            250 -> {
                sway(0f, -.05f, .08f, y = 32f) { cut(stage.back, 25f, -6f, 30f, 9f, 38f, 5f, 38f, 22f, 32f, 33f, 16f, 33f, 9f, 21f, 12f, 8f, 18f, 13f) }
                sway(.33f, .06f, .12f, y = 32f) { cut(stage.middle, 25f, -6f, 29f, 12f, 33f, 22f, 28f, 33f, 18f, 33f, 14f, 21f, 20f, 14f) }
                sway(.66f, .08f, .14f, y = 32f) { cut(stage.core, 24f, 12f, 28f, 23f, 25f, 33f, 20f, 31f, 19f, 23f) }
                // A montanha e a lava que escorre.
                cut(Color(0xFF292432), 14f, 30f, 34f, 30f, 48f, 57f, 0f, 57f)
                cut(Color(0xFF51465D), 14f, 30f, 24f, 30f, 21f, 57f, 0f, 57f)
                cut(stage.middle, 13f, 29f, 35f, 29f, 37f, 34f, 33f, 45f, 30f, 36f, 26f, 39f, 23f, 52f, 19f, 38f, 15f, 41f, 11f, 34f)
                cut(stage.core, 16f, 29f, 32f, 29f, 29f, 33f, 18f, 33f)
                if (alive) listOf(Triple(-1f, 0f, .9f), Triple(1f, .3f, 1f), Triple(-1f, .55f, .55f), Triple(1f, .8f, .6f)).forEach { (side, start, reach) ->
                    val t = (phase + start) % 1f
                    diamond(if (reach > .7f) stage.middle else stage.core, 24f + side * 23f * reach * t, 26f - 58f * t * (1f - t) + 24f * t * t, 2.6f, (1f - t) * 1.6f)
                }
            }
            300 -> {
                sway(0f, .02f, .05f, 16f, 40f, lean = 2f) {
                    cut(stage.back, 47f, -4f, 41f, 10f, 48f, 12f, 38f, 24f, 41f, 31f, 32f, 47f, 16f, 56f, 3f, 48f, 0f, 34f, 9f, 20f, 18f, 15f, 21f, 7f, 28f, 10f)
                    cut(stage.middle, 47f, -4f, 28f, 10f, 18f, 24f, 8f, 28f, 3f, 48f, 16f, 50f, 28f, 40f, 33f, 24f)
                }
                sway(.4f, .04f, .06f, 16f, 40f) { cut(Color(0xFFCFFAFE), 39f, 6f, 26f, 22f, 28f, 40f, 16f, 50f, 6f, 42f, 8f, 30f, 20f, 22f) }
                star(Color(0xFFD99A00), 16.6f, 38.6f, 11f, phase * TURN * .2f * flicker, .55f)
                star(Color(0xFFFACC15), 16f, 37f, 11f, phase * TURN * .2f * flicker, .55f)
                if (alive) listOf(0f, .25f, .5f, .75f).forEachIndexed { i, start ->
                    val t = (phase + start) % 1f
                    diamond(if (i % 2 == 0) stage.middle else Color(0xFFFACC15), 22f + 26f * t + i * 1.5f, 30f - 34f * t + i * 3f, 2.4f * (1f - t) + .4f, 1f - t)
                }
            }
            365 -> {
                // Cinco fitas de luz, uma para cada cor da aurora, ondulando em sequência.
                val ribbons = listOf(Color(0xFF065F46), Color(0xFF10B981), Color(0xFF22D3EE), Color(0xFF818CF8), Color(0xFFE879F9))
                val tops = floatArrayOf(17f, 5f, -4f, 7f, 20f)
                val feet = floatArrayOf(47f, 53f, 57f, 53f, 47f)
                ribbons.forEachIndexed { i, color ->
                    val x = 1f + i * 9.2f
                    val lift = wave(i * .17f) * 4f
                    val drift = wave(i * .17f + .25f) * 2f
                    cut(color, x + 4.6f + drift, tops[i] + lift, x + 9.4f + drift * .5f, tops[i] + 12f + lift, x + 9.4f, feet[i], x + 4.6f, feet[i] + 1.5f, x, feet[i], x + drift * .5f, tops[i] + 12f + lift)
                    cut(lerp(color, Color.White, .35f), x + 4.6f + drift, tops[i] + lift, x + 4.6f, feet[i] + 1.5f, x, feet[i], x + drift * .5f, tops[i] + 12f + lift)
                }
                sway(.5f, .05f, .1f) { cut(stage.core, 24f, 22f, 31f, 38f, 24f, 53f, 17f, 38f) }
            }
            400 -> {
                fun ring(front: Boolean) = rotate(-16f, at(24f, 34f)) {
                    val style = Stroke(4f * unit)
                    drawArc(lit(if (front) Color(0xFFFACC15) else Color(0xFFA06A00)), if (front) 0f else 180f, 180f, false, at(-1f, 27f), Size(50f * unit, 15f * unit), style = style)
                    val a = phase * TURN
                    if (alive && (sin(a) >= 0f) == front) {
                        val x = 24f + cos(a) * 25f
                        val y = 34.5f + sin(a) * 7.5f
                        facet(Color.White, unit, x, y - 5f, x + 1.4f, y - 1.4f, x + 5f, y, x + 1.4f, y + 1.4f, x, y + 5f, x - 1.4f, y + 1.4f, x - 5f, y, x - 1.4f, y - 1.4f)
                    }
                }
                ring(front = false)
                sway(0f, -.02f, .04f) { cut(stage.back, 25f, -3f, 31f, 14f, 39f, 11f, 43f, 32f, 36f, 50f, 24f, 56f, 11f, 50f, 5f, 32f, 11f, 14f, 16f, 22f) }
                sway(.33f, .03f, .07f) { cut(stage.middle, 25f, -3f, 16f, 22f, 11f, 14f, 5f, 32f, 11f, 50f, 24f, 56f, 19f, 38f, 27f, 20f) }
                sway(.66f, .04f, .09f) { cut(stage.core, 26f, 24f, 32f, 38f, 25f, 50f, 19f, 40f) }
                ring(front = true)
            }
            500 -> {
                // As facetas passam por todas as cores dos fogos anteriores; no miolo, a Olena de ouro.
                val palette = listOf(Color(0xFFFF5A36), Color(0xFFFACC15), Color(0xFF22C55E), Color(0xFF22D3EE), Color(0xFF7C3AED), Color(0xFFF4528F))
                fun hue(offset: Float): Color {
                    val p = ((phase * (if (flicker > .3f) 1f else 0f) + offset) % 1f) * palette.size
                    return lerp(palette[p.toInt() % palette.size], palette[(p.toInt() + 1) % palette.size], p - p.toInt())
                }
                sway(0f, -.02f, .05f) {
                    cut(Color(0xFF51259B), 25f, -7f, 32f, 9f, 42f, 3f, 49f, 27f, 43f, 48f, 24f, 57f, 5f, 48f, -1f, 27f, 6f, 5f, 15f, 14f)
                    cut(hue(0f), 25f, -7f, 15f, 14f, 24f, 22f)
                    cut(hue(.17f), 25f, -7f, 32f, 9f, 24f, 22f)
                    cut(hue(.34f), 42f, 3f, 49f, 27f, 24f, 22f, 32f, 9f)
                    cut(hue(.51f), 6f, 5f, 15f, 14f, 24f, 22f, -1f, 27f)
                    cut(hue(.68f), -1f, 27f, 24f, 22f, 24f, 57f, 5f, 48f)
                    cut(hue(.85f), 49f, 27f, 43f, 48f, 24f, 57f, 24f, 22f)
                }
                sway(.33f, .02f, .04f) { cut(stage.core, 24f, 12f, 38f, 22f, 42f, 36f, 36f, 49f, 24f, 54f, 12f, 49f, 6f, 36f, 10f, 22f) }
                withTransform({
                    translate((24f - 15.5f) * unit, (18f + wave(.2f) * 1f) * unit)
                    scale(.31f * unit, .31f * unit, Offset.Zero)
                }) { drawFireOlena(heat > .5f) }
            }
            else -> {
                sway(0f, -.025f, .04f) { cut(stage.back, 25f, 0f, 31f, 21f, 41f, 15f, 47f, 34f, 39f, 51f, 23f, 56f, 5f, 47f, 0f, 32f, 13f, 15f, 15f, 28f) }
                sway(.33f, .03f, .09f) { cut(stage.middle, 25f, 0f, 15f, 28f, 30f, 36f, 31f, 21f) }
                sway(.66f, .06f, .12f) { cut(stage.core, 23f, 25f, 36f, 43f, 26f, 53f, 14f, 44f) }
            }
        }
    }
}
