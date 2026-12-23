package olenastudy.app.ui.plan

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val Paper = Color(0xFFFFF4DA)
private val PaperShade = Color(0xFFEBD7A8)

/** Recorte facetado em um quadro de 40 por 40, como o resto do papel do app. */
private fun DrawScope.cut(color: Color, vararg p: Float) {
    val u = size.width / 40f
    drawPath(Path().apply {
        moveTo(p[0] * u, p[1] * u)
        for (i in 2 until p.size step 2) lineTo(p[i] * u, p[i + 1] * u)
        close()
    }, color)
}

/** Ícones exclusivos de cada prova, um tom para cada uma. */
@Composable
internal fun ExamIcon(exam: String, size: Dp = 46.dp) {
    Canvas(Modifier.size(size)) {
        when (exam) {
            "ENEM" -> answerSheet()
            "Vestibular" -> university()
            "Prova da escola" -> backpack()
            else -> medal()
        }
    }
}

/** ENEM: o cartão-resposta com bolinhas marcadas e o lápis (turquesa). */
private fun DrawScope.answerSheet() {
    val main = Color(0xFF0FB5AE)
    val deep = Color(0xFF077A77)
    val light = Color(0xFF8DEBE4)
    cut(deep, 6f, 5f, 29f, 3f, 32f, 37f, 8f, 39f)
    cut(main, 4f, 3f, 28f, 2f, 30f, 35f, 6f, 36f)
    cut(light, 4f, 3f, 28f, 2f, 5f, 15f)
    cut(Paper, 8f, 8f, 25f, 7f, 26f, 31f, 10f, 32f)
    for (row in 0..2) {
        val y = 11f + row * 7f
        for (column in 0..2) {
            val x = 11f + column * 5f
            val marked = column == (row + 1) % 3
            cut(if (marked) deep else PaperShade, x, y + 1.5f, x + 1.5f, y, x + 3f, y + 1.5f, x + 1.5f, y + 3f)
        }
    }
    cut(Color(0xFFFFC928), 31f, 12f, 37f, 14f, 29f, 33f, 24f, 31f)
    cut(Color(0xFFFFE27A), 31f, 12f, 34f, 13f, 26.5f, 32f, 24f, 31f)
    cut(Color(0xFF2E2838), 24f, 31f, 29f, 33f, 24f, 38f)
    cut(Color(0xFFFF6B8B), 32.5f, 8f, 38.5f, 10f, 37f, 14f, 31f, 12f)
}

/** Vestibular: a fachada da universidade com colunas e bandeira (rosa). */
private fun DrawScope.university() {
    val main = Color(0xFFEC3F7A)
    val deep = Color(0xFFA81D52)
    val light = Color(0xFFFF9DBE)
    cut(Color(0xFF2E2838), 19.2f, 1f, 20.6f, 1f, 20.6f, 9f, 19.2f, 9f)
    cut(Color(0xFFFFC928), 20.6f, 1.5f, 28f, 3f, 20.6f, 6f)
    cut(main, 3f, 17f, 20f, 7f, 37f, 17f)
    cut(light, 3f, 17f, 20f, 7f, 20f, 17f)
    cut(Paper, 16f, 13f, 20f, 10.5f, 24f, 13f, 20f, 15.5f)
    cut(deep, 5f, 17f, 35f, 17f, 35f, 20f, 5f, 20f)
    for (x in listOf(8f, 17.5f, 27f)) {
        cut(Paper, x, 20f, x + 5f, 20f, x + 5f, 32f, x, 32f)
        cut(PaperShade, x + 3f, 20f, x + 5f, 20f, x + 5f, 32f, x + 3f, 32f)
    }
    cut(main, 4f, 32f, 36f, 32f, 37f, 35f, 3f, 35f)
    cut(deep, 2f, 35f, 38f, 35f, 39f, 39f, 1f, 39f)
}

/** Prova da escola: a mochila com bolso e estrela (verde). */
private fun DrawScope.backpack() {
    val main = Color(0xFF34B35A)
    val deep = Color(0xFF1C7A38)
    val light = Color(0xFF93E3A8)
    cut(deep, 13f, 9f, 15f, 3f, 25f, 2f, 28f, 9f, 24.5f, 9f, 23f, 6f, 17f, 6f, 16f, 9f)
    cut(deep, 4f, 20f, 9f, 17f, 10f, 34f, 5f, 33f)
    cut(deep, 36f, 20f, 31f, 17f, 30f, 34f, 35f, 33f)
    cut(main, 8f, 15f, 14f, 8f, 27f, 8f, 32f, 15f, 33f, 38f, 7f, 38f)
    cut(light, 8f, 15f, 14f, 8f, 27f, 8f, 9f, 23f)
    cut(deep, 11f, 24f, 29f, 23f, 29f, 35f, 11f, 35f)
    cut(Color(0xFF2A9A4A), 12f, 26f, 28f, 25f, 28f, 34f, 12f, 34f)
    cut(Color(0xFFFFC928), 20f, 25.5f, 21.7f, 29f, 25.5f, 29.4f, 22.7f, 31.8f, 23.6f, 35.4f, 20f, 33.5f, 16.4f, 35.4f, 17.3f, 31.8f, 14.5f, 29.4f, 18.3f, 29f)
    cut(Paper, 12f, 17f, 28f, 16f, 28f, 18f, 12f, 19f)
}

/** Concurso: a medalha de primeiro lugar com fitas (âmbar com azul). */
private fun DrawScope.medal() {
    val gold = Color(0xFFF59E0B)
    val deep = Color(0xFFB45309)
    val light = Color(0xFFFFD873)
    cut(Color(0xFF2F6BEA), 7f, 2f, 17f, 2f, 23f, 17f, 15f, 20f)
    cut(Color(0xFF5B93FF), 33f, 2f, 23f, 2f, 17f, 17f, 25f, 20f)
    cut(deep, 20f, 14f, 30f, 17f, 34f, 27f, 29f, 37f, 20f, 40f, 11f, 37f, 6f, 27f, 10f, 17f)
    cut(gold, 20f, 13f, 29f, 16f, 33f, 25f, 29f, 35f, 20f, 38f, 11f, 35f, 7f, 25f, 11f, 16f)
    cut(light, 20f, 13f, 11f, 16f, 7f, 25f, 20f, 25f)
    cut(Paper, 20f, 17.5f, 22.4f, 22.6f, 28f, 23.3f, 24f, 27.2f, 25f, 32.8f, 20f, 30f, 15f, 32.8f, 16f, 27.2f, 12f, 23.3f, 17.6f, 22.6f)
    cut(PaperShade, 20f, 17.5f, 22.4f, 22.6f, 28f, 23.3f, 24f, 27.2f, 25f, 32.8f, 20f, 30f)
}

internal enum class MockArt { Questions, Clock, Road, Flag, Trash, Star, Check, Cross, Share }

/** Recortes do simulado, um desenho e uma cor para cada informação. */
@Composable
internal fun MockIcon(art: MockArt, size: Dp = 40.dp, on: Color? = null) {
    Canvas(Modifier.size(size)) {
        // Sobre um bloco colorido o desenho usa os tons do próprio bloco, para nascer dele. O amarelo fica.
        fun tone(color: Color) = when {
            on == null || (color.red > .9f && color.green > .7f && color.blue < .5f) -> color
            color.luminance() > .6f -> lerp(on, Color.White, .92f)
            color.luminance() > .2f -> lerp(on, Color.White, .6f)
            color.luminance() > .11f -> lerp(on, Color.White, .34f)
            else -> lerp(on, Color.Black, .42f)
        }
        when (art) {
            MockArt.Questions -> {
                cut(tone(Color(0xFF1D4FB8)), 8f, 5f, 34f, 4f, 36f, 37f, 10f, 39f)
                cut(tone(Color(0xFF2F6BEA)), 5f, 2f, 31f, 2f, 33f, 34f, 7f, 36f)
                cut(tone(Color(0xFF7FA9FF)), 5f, 2f, 31f, 2f, 6f, 14f)
                for (y in listOf(9f, 17f, 25f)) {
                    cut(tone(Color(0xFFFFC928)), 10f, y + 2f, 12.5f, y, 15f, y + 2f, 12.5f, y + 4.5f)
                    cut(tone(Paper), 18f, y + 1f, 28f, y + .5f, 28f, y + 3.5f, 18f, y + 4f)
                }
            }
            MockArt.Clock -> {
                cut(tone(Color(0xFF4B209B)), 13f, 6f, 29f, 6f, 38f, 16f, 38f, 29f, 29f, 39f, 14f, 39f, 5f, 29f, 5f, 16f)
                cut(tone(Color(0xFF7C3AED)), 12f, 4f, 27f, 4f, 36f, 14f, 36f, 27f, 27f, 36f, 12f, 36f, 3f, 27f, 3f, 14f)
                cut(tone(Paper), 14f, 9f, 26f, 9f, 31f, 15f, 31f, 26f, 26f, 31f, 14f, 31f, 8f, 26f, 8f, 15f)
                cut(tone(Color(0xFF2E2838)), 18.5f, 12f, 21.5f, 12f, 21.5f, 21.5f, 18.5f, 21.5f)
                cut(tone(Color(0xFFE11D74)), 19f, 19f, 28f, 23f, 26.5f, 26f, 18.5f, 22f)
                cut(tone(Color(0xFFFFC928)), 17f, 0f, 23f, 0f, 22f, 4f, 18f, 4f)
            }
            MockArt.Road -> {
                cut(tone(Color(0xFF166534)), 3f, 37f, 13f, 3f, 29f, 3f, 39f, 37f)
                cut(tone(Color(0xFF22A559)), 2f, 35f, 12f, 2f, 27f, 2f, 37f, 35f)
                cut(tone(Paper), 18.5f, 6f, 20.5f, 6f, 21f, 12f, 18f, 12f)
                cut(tone(Paper), 18f, 17f, 21f, 17f, 21.5f, 24f, 17.5f, 24f)
                cut(tone(Color(0xFFFFC928)), 20f, 24f, 23f, 29f, 29f, 30f, 24.5f, 33.5f, 26f, 39f, 20f, 36f, 14f, 39f, 15.5f, 33.5f, 11f, 30f, 17f, 29f)
            }
            MockArt.Flag -> {
                cut(tone(Color(0xFF2E2838)), 8f, 3f, 12f, 3f, 12f, 39f, 8f, 39f)
                cut(tone(Color(0xFFB45309)), 12f, 6f, 36f, 8f, 28f, 16f, 35f, 25f, 12f, 23f)
                cut(tone(Color(0xFFF59E0B)), 11f, 4f, 34f, 5f, 26f, 13f, 33f, 22f, 11f, 21f)
                cut(tone(Color(0xFFFFD873)), 11f, 4f, 34f, 5f, 11f, 13f)
            }
            MockArt.Trash -> {
                cut(tone(Color(0xFFA81D52)), 14f, 3f, 27f, 2f, 28f, 8f, 13f, 9f)
                cut(tone(Color(0xFFEC3F7A)), 5f, 8f, 35f, 7f, 36f, 13f, 4f, 14f)
                cut(tone(Color(0xFFEC3F7A)), 8f, 15f, 33f, 14f, 30f, 38f, 11f, 39f)
                cut(tone(Color(0xFFFF9DBE)), 8f, 15f, 17f, 15f, 11f, 30f)
                for (x in listOf(15f, 23f)) cut(tone(Paper), x, 19f, x + 3f, 19f, x + 2.5f, 33f, x + .5f, 33f)
            }
            MockArt.Star -> {
                cut(tone(Color(0xFFB45309)), 21f, 4f, 26f, 15f, 39f, 16f, 29f, 24f, 33f, 38f, 21f, 31f, 9f, 38f, 13f, 24f, 3f, 16f, 16f, 15f)
                cut(tone(Color(0xFFFACC15)), 20f, 2f, 25f, 13f, 37f, 14f, 28f, 22f, 31f, 35f, 20f, 28f, 8f, 35f, 11f, 22f, 2f, 14f, 15f, 13f)
                cut(tone(Color(0xFFFFE27A)), 20f, 2f, 15f, 13f, 2f, 14f, 20f, 21f)
            }
            MockArt.Check -> {
                cut(tone(Color(0xFF166534)), 12f, 4f, 30f, 3f, 39f, 14f, 37f, 31f, 27f, 39f, 11f, 37f, 3f, 27f, 3f, 12f)
                cut(tone(Color(0xFF22A559)), 11f, 2f, 29f, 2f, 37f, 12f, 35f, 29f, 26f, 36f, 10f, 34f, 2f, 25f, 2f, 11f)
                cut(tone(Paper), 8f, 19f, 13f, 15f, 17f, 20f, 27f, 9f, 32f, 13f, 17f, 29f)
            }
            MockArt.Cross -> {
                cut(tone(Color(0xFF991B1B)), 12f, 4f, 30f, 3f, 39f, 14f, 37f, 31f, 27f, 39f, 11f, 37f, 3f, 27f, 3f, 12f)
                cut(tone(Color(0xFFE5484D)), 11f, 2f, 29f, 2f, 37f, 12f, 35f, 29f, 26f, 36f, 10f, 34f, 2f, 25f, 2f, 11f)
                cut(tone(Paper), 10f, 13f, 14f, 9f, 29f, 24f, 25f, 28f)
                cut(tone(Paper), 25f, 9f, 29f, 13f, 14f, 28f, 10f, 24f)
            }
            MockArt.Share -> {
                cut(tone(Color(0xFF9A3412)), 8f, 20f, 29f, 8f, 31f, 12f, 11f, 23f)
                cut(tone(Color(0xFF9A3412)), 8f, 20f, 31f, 30f, 29f, 34f, 7f, 24f)
                for ((x, y) in listOf(10f to 21f, 30f to 9f, 30f to 32f)) {
                    cut(tone(Color(0xFFEA580C)), x - 6f, y - 3f, x, y - 7f, x + 7f, y - 2f, x + 5f, y + 6f, x - 3f, y + 7f)
                    cut(tone(Color(0xFFFF8A3D)), x - 6f, y - 3f, x, y - 7f, x, y)
                }
            }
        }
    }
}
