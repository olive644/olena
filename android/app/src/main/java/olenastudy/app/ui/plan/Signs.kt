package olenastudy.app.ui.plan

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import olenastudy.app.ui.ManropeFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * As placas e marcas da CNH, desenhadas em papel recortado. Uma pergunta ou um par de ligar usa uma placa
 * escrevendo `{placa:pare}` no começo do texto.
 */
internal object Signs {
    /** Nome falado de cada placa, na ordem em que aparecem no conteúdo. */
    val names = linkedMapOf(
        "pare" to "Placa PARE",
        "de-a-preferencia" to "Placa Dê a preferência",
        "sentido-proibido" to "Placa Sentido proibido",
        "proibido-estacionar" to "Placa Proibido estacionar",
        "proibido-parar-estacionar" to "Placa Proibido parar e estacionar",
        "proibido-ultrapassar" to "Placa Proibido ultrapassar",
        "proibido-virar-esquerda" to "Placa Proibido virar à esquerda",
        "velocidade-40" to "Placa Velocidade máxima 40 quilômetros por hora",
        "siga-em-frente" to "Placa Siga em frente",
        "proibido-buzinar" to "Placa Proibido buzinar",
        "curva-direita" to "Placa Curva à direita",
        "curva-esquerda" to "Placa Curva à esquerda",
        "cruzamento" to "Placa Cruzamento",
        "pista-escorregadia" to "Placa Pista escorregadia",
        "passagem-pedestres" to "Placa Passagem de pedestres",
        "animais" to "Placa Passagem de animais",
        "semaforo-a-frente" to "Placa Semáforo à frente",
        "lombada" to "Placa Lombada",
        "obras" to "Placa Obras",
        "pista-estreita" to "Placa Estreitamento de pista",
        "semaforo-vermelho" to "Semáforo com a luz vermelha",
        "semaforo-amarelo" to "Semáforo com a luz amarela",
        "semaforo-verde" to "Semáforo com a luz verde",
        "faixa-amarela-tracejada" to "Marca no chão: linha amarela tracejada",
        "faixa-amarela-dupla" to "Marca no chão: linha amarela dupla contínua",
        "faixa-pedestres" to "Marca no chão: faixa de pedestres",
        "proibido-virar-direita" to "Placa Proibido virar à direita",
        "proibido-retornar" to "Placa Proibido retornar",
        "vire-a-direita" to "Placa Vire à direita",
        "duplo-sentido" to "Placa Duplo sentido de circulação",
        "altura-maxima" to "Placa Altura máxima 3 metros e meio",
        "rotatoria-a-frente" to "Placa Rotatória à frente",
        "area-escolar" to "Placa Área escolar",
        "declive" to "Placa Declive acentuado",
        "mao-dupla-adiante" to "Placa Mão dupla adiante",
        "depressao" to "Placa Depressão",
        "via-lateral" to "Placa Via lateral à direita",
        "cruz-santo-andre" to "Cruz de Santo André",
        "faixa-amarela-mista" to "Marca no chão: linha amarela contínua ao lado de tracejada",
        "faixa-branca-tracejada" to "Marca no chão: linha branca tracejada",
        "faixa-branca-continua" to "Marca no chão: linha branca contínua",
    )

    val ids: List<String> get() = names.keys.toList()
    private val token = Regex("\\{placa:([a-z0-9-]+)\\}")

    /** O identificador da placa citada no texto, se houver. */
    fun of(text: String): String? = token.find(text)?.groupValues?.get(1)

    /** O texto sem a marca da placa. */
    fun plain(text: String): String = token.replace(text, "").trim()

    fun label(id: String): String = names[id] ?: "Placa"
}

private val Red = Color(0xFFD62828)
private val RedDeep = Color(0xFF8E1B1B)
private val Paper = Color(0xFFFFFCF2)
private val Yellow = Color(0xFFFFC928)
private val YellowDeep = Color(0xFFC98B00)
private val Orange = Color(0xFFF58220)
private val OrangeDeep = Color(0xFFB4530A)
private val Ink = Color(0xFF22201F)
private val Asphalt = Color(0xFF4A4650)
private val AsphaltDeep = Color(0xFF2E2B33)

/** Uma placa ou marca da CNH, em papel recortado, com o nome falado para o leitor de tela. */
@Composable
internal fun SignArt(id: String, size: Dp = 112.dp, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    Canvas(modifier.size(size).semantics { contentDescription = Signs.label(id) }) { drawSign(id, measurer) }
}

private fun DrawScope.poly(color: Color, vararg p: Float) {
    val u = size.width / 100f
    drawPath(Path().apply {
        moveTo(p[0] * u, p[1] * u)
        for (i in 2 until p.size step 2) lineTo(p[i] * u, p[i + 1] * u)
        close()
    }, color)
}

private fun DrawScope.disc(color: Color, x: Float, y: Float, r: Float) {
    val u = size.width / 100f
    drawCircle(color, r * u, Offset(x * u, y * u))
}

private fun DrawScope.line(color: Color, width: Float, vararg p: Float) {
    val u = size.width / 100f
    drawPath(Path().apply {
        moveTo(p[0] * u, p[1] * u)
        for (i in 2 until p.size step 2) lineTo(p[i] * u, p[i + 1] * u)
    }, color, style = Stroke(width * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Um polígono regular com [sides] lados, centrado, para o octógono e o losango. */
private fun regular(sides: Int, cx: Float, cy: Float, r: Float, start: Float): FloatArray =
    FloatArray(sides * 2) { i ->
        val angle = (start + 360f / sides * (i / 2)) * PI.toFloat() / 180f
        if (i % 2 == 0) cx + r * cos(angle) else cy + r * sin(angle)
    }

private fun DrawScope.label(measurer: TextMeasurer, text: String, x: Float, y: Float, sp: Float, color: Color) {
    val u = size.width / 100f
    val result = measurer.measure(text, TextStyle(color = color, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = (sp * u).toSp()))
    drawText(result, topLeft = Offset(x * u - result.size.width / 2f, y * u - result.size.height / 2f))
}

/** A corda de luz do papel: uma faceta clara no canto de cima. */
private fun DrawScope.facet(vararg p: Float) = poly(Color.White.copy(alpha = .22f), *p)

private fun DrawScope.roundSign(ring: Color, ringDeep: Color, face: Color, faceHighlight: Boolean = true) {
    disc(ringDeep, 52f, 54f, 46f)
    disc(ring, 50f, 50f, 46f)
    disc(face, 50f, 50f, 36f)
    if (faceHighlight) facet(24f, 36f, 40f, 16f, 60f, 16f, 30f, 40f)
}

private fun DrawScope.slash(color: Color = Red) {
    poly(RedDeep.copy(alpha = .5f), 22f, 28.5f, 28.5f, 22f, 80f, 73.5f, 73.5f, 80f)
    poly(color, 20f, 26f, 26f, 20f, 78f, 72f, 72f, 78f)
}

private fun DrawScope.diamond(face: Color = Yellow, deep: Color = YellowDeep) {
    poly(deep, 50f, 7f, 99f, 53f, 50f, 99f, 1f, 53f)
    poly(Ink, 50f, 3f, 97f, 50f, 50f, 97f, 3f, 50f)
    poly(face, 50f, 10f, 90f, 50f, 50f, 90f, 10f, 50f)
    facet(50f, 10f, 90f, 50f, 70f, 30f, 38f, 22f)
}

/** Seta reta de [x1],[y1] até a ponta em [x2],[y2], com o peso dos símbolos das placas. */
private fun DrawScope.arrow(color: Color, x1: Float, y1: Float, x2: Float, y2: Float, width: Float = 8f, head: Float = 11f) {
    val length = kotlin.math.hypot(x2 - x1, y2 - y1)
    val dx = (x2 - x1) / length
    val dy = (y2 - y1) / length
    val bx = x2 - dx * head * 1.3f
    val by = y2 - dy * head * 1.3f
    val w = width / 2f
    poly(color, x1 - dy * w, y1 + dx * w, bx - dy * w, by + dx * w, bx + dy * w, by - dx * w, x1 + dy * w, y1 - dx * w)
    poly(color, x2, y2, bx - dy * head, by + dx * head, bx + dy * head, by - dx * head)
}

private fun DrawScope.road() {
    poly(AsphaltDeep, 10f, 8f, 92f, 8f, 92f, 94f, 10f, 94f)
    poly(Asphalt, 6f, 4f, 90f, 4f, 90f, 90f, 6f, 90f)
}

private fun DrawScope.dashes(color: Color, x: Float, width: Float = 6f) {
    for (k in 0..2) poly(color, x, 8f + k * 30f, x + width, 8f + k * 30f, x + width, 26f + k * 30f, x, 26f + k * 30f)
}

private fun DrawScope.drawSign(id: String, measurer: TextMeasurer) {
    when (id) {
        "pare" -> {
            poly(RedDeep, *regular(8, 52f, 54f, 47f, 22.5f))
            poly(Red, *regular(8, 50f, 50f, 47f, 22.5f))
            poly(Paper, *regular(8, 50f, 50f, 41f, 22.5f))
            poly(Red, *regular(8, 50f, 50f, 37f, 22.5f))
            poly(Color.White.copy(alpha = .18f), 50f, 14f, 76f, 24f, 86f, 50f, 64f, 40f)
            label(measurer, "PARE", 50f, 51f, 24f, Paper)
        }
        "de-a-preferencia" -> {
            poly(RedDeep, 8f, 16f, 96f, 16f, 52f, 94f)
            poly(Red, 5f, 12f, 95f, 12f, 50f, 90f)
            poly(Paper, 18.3f, 19.3f, 81.7f, 19.3f, 50f, 75.4f)
            poly(Color.White.copy(alpha = .0f), 18f, 19f, 82f, 19f, 50f, 75f)
        }
        "sentido-proibido" -> {
            roundSign(Red, RedDeep, Paper)
            arrow(Ink, 50f, 78f, 50f, 20f, 10f, 14f)
            slash()
        }
        "proibido-estacionar" -> {
            roundSign(Red, RedDeep, Paper)
            label(measurer, "E", 50f, 50f, 52f, Ink)
            slash()
        }
        "proibido-parar-estacionar" -> {
            roundSign(Red, RedDeep, Paper)
            label(measurer, "E", 50f, 50f, 52f, Ink)
            slash()
            poly(Red, 80f, 26f, 74f, 20f, 22f, 72f, 28f, 78f)
        }
        "proibido-ultrapassar" -> {
            roundSign(Red, RedDeep, Paper)
            poly(Ink, 18f, 56f, 18f, 47f, 24f, 45f, 28f, 38f, 38f, 38f, 42f, 45f, 46f, 47f, 46f, 56f)
            poly(Ink, 54f, 56f, 54f, 47f, 58f, 45f, 62f, 38f, 72f, 38f, 76f, 45f, 82f, 47f, 82f, 56f)
            disc(Ink, 25f, 58f, 5f); disc(Ink, 39f, 58f, 5f); disc(Paper, 25f, 58f, 2f); disc(Paper, 39f, 58f, 2f)
            disc(Ink, 61f, 58f, 5f); disc(Ink, 75f, 58f, 5f); disc(Paper, 61f, 58f, 2f); disc(Paper, 75f, 58f, 2f)
            slash()
        }
        "proibido-virar-esquerda" -> {
            roundSign(Red, RedDeep, Paper)
            poly(Ink, 52f, 76f, 60f, 76f, 60f, 42f, 36f, 42f, 36f, 34f, 66f, 34f, 66f, 76f)
            poly(Ink, 20f, 46f, 40f, 28f, 40f, 62f)
            slash()
        }
        "velocidade-40" -> {
            roundSign(Red, RedDeep, Paper)
            label(measurer, "40", 50f, 51f, 36f, Ink)
        }
        "siga-em-frente" -> {
            roundSign(Red, RedDeep, Paper)
            arrow(Ink, 50f, 80f, 50f, 18f, 11f, 16f)
        }
        "proibido-buzinar" -> {
            roundSign(Red, RedDeep, Paper)
            poly(Ink, 28f, 42f, 42f, 42f, 60f, 28f, 60f, 72f, 42f, 58f, 28f, 58f)
            line(Ink, 4f, 68f, 40f, 72f, 50f)
            line(Ink, 4f, 72f, 34f, 80f, 66f)
            slash()
        }
        "curva-direita", "curva-esquerda" -> {
            diamond()
            val flip = id == "curva-esquerda"
            fun x(v: Float) = if (flip) 100f - v else v
            line(Ink, 7f, x(40f), 76f, x(40f), 56f, x(54f), 42f)
            poly(Ink, x(48f), 28f, x(70f), 30f, x(62f), 52f)
        }
        "cruzamento" -> {
            diamond()
            poly(Ink, 46f, 22f, 54f, 22f, 54f, 78f, 46f, 78f)
            poly(Ink, 22f, 46f, 78f, 46f, 78f, 54f, 22f, 54f)
        }
        "pista-escorregadia" -> {
            diamond()
            poly(Ink, 34f, 52f, 36f, 42f, 44f, 36f, 58f, 36f, 66f, 44f, 68f, 52f, 68f, 58f, 34f, 58f)
            disc(Ink, 41f, 60f, 5f); disc(Ink, 61f, 60f, 5f); disc(Yellow, 41f, 60f, 2f); disc(Yellow, 61f, 60f, 2f)
            line(Ink, 3f, 30f, 68f, 38f, 74f, 30f, 80f)
            line(Ink, 3f, 60f, 68f, 68f, 74f, 60f, 80f)
        }
        "passagem-pedestres" -> {
            diamond()
            disc(Ink, 46f, 28f, 5.5f)
            line(Ink, 5f, 46f, 38f, 48f, 56f)
            line(Ink, 5f, 48f, 56f, 38f, 76f)
            line(Ink, 5f, 48f, 56f, 58f, 74f)
            line(Ink, 4.5f, 46f, 42f, 34f, 50f)
            line(Ink, 4.5f, 46f, 42f, 60f, 48f)
        }
        "animais" -> {
            diamond()
            poly(Ink, 32f, 44f, 62f, 44f, 66f, 58f, 30f, 58f)
            line(Ink, 4.5f, 36f, 58f, 34f, 74f)
            line(Ink, 4.5f, 60f, 58f, 62f, 74f)
            line(Ink, 5f, 34f, 44f, 26f, 32f)
            disc(Ink, 24f, 30f, 6f)
            line(Ink, 3f, 20f, 24f, 16f, 18f)
            line(Ink, 3f, 28f, 24f, 32f, 18f)
        }
        "semaforo-a-frente" -> {
            diamond()
            poly(Ink, 40f, 20f, 60f, 20f, 60f, 80f, 40f, 80f)
            disc(Red, 50f, 32f, 6f); disc(Yellow, 50f, 50f, 6f); disc(Color(0xFF1FA862), 50f, 68f, 6f)
        }
        "lombada" -> {
            diamond()
            poly(Ink, 22f, 68f, 36f, 52f, 64f, 52f, 78f, 68f)
            line(Ink, 4f, 30f, 44f, 70f, 44f)
        }
        "obras" -> {
            diamond(Orange, OrangeDeep)
            disc(Ink, 42f, 30f, 5.5f)
            line(Ink, 5f, 42f, 40f, 46f, 58f)
            line(Ink, 5f, 46f, 58f, 38f, 76f)
            line(Ink, 5f, 46f, 58f, 54f, 76f)
            line(Ink, 4.5f, 44f, 46f, 60f, 52f)
            line(Ink, 3.5f, 60f, 52f, 68f, 68f)
            poly(Ink, 62f, 66f, 74f, 70f, 68f, 78f)
            poly(Ink, 22f, 76f, 34f, 64f, 44f, 76f)
        }
        "pista-estreita" -> {
            diamond()
            line(Ink, 5f, 34f, 24f, 34f, 42f, 42f, 58f, 42f, 78f)
            line(Ink, 5f, 66f, 24f, 66f, 42f, 58f, 58f, 58f, 78f)
        }
        "semaforo-vermelho", "semaforo-amarelo", "semaforo-verde" -> {
            poly(AsphaltDeep, 32f, 10f, 70f, 10f, 70f, 98f, 32f, 98f)
            poly(Ink, 30f, 6f, 68f, 6f, 68f, 94f, 30f, 94f)
            facet(30f, 6f, 68f, 6f, 58f, 30f, 30f, 40f)
            val on = when (id) { "semaforo-vermelho" -> 0; "semaforo-amarelo" -> 1; else -> 2 }
            val lights = listOf(Color(0xFFE5484D), Color(0xFFFFC928), Color(0xFF1FA862))
            lights.forEachIndexed { i, c ->
                val y = 26f + i * 24f
                disc(if (i == on) c else c.copy(alpha = .22f), 49f, y, 10f)
                if (i == on) disc(Color.White.copy(alpha = .35f), 45f, y - 4f, 3.5f)
            }
        }
        "faixa-amarela-tracejada", "faixa-amarela-dupla" -> {
            poly(AsphaltDeep, 10f, 8f, 92f, 8f, 92f, 94f, 10f, 94f)
            poly(Asphalt, 6f, 4f, 90f, 4f, 90f, 90f, 6f, 90f)
            poly(Paper, 14f, 4f, 18f, 4f, 18f, 90f, 14f, 90f)
            poly(Paper, 78f, 4f, 82f, 4f, 82f, 90f, 78f, 90f)
            if (id == "faixa-amarela-dupla") {
                poly(Yellow, 43f, 4f, 48f, 4f, 48f, 90f, 43f, 90f)
                poly(Yellow, 53f, 4f, 58f, 4f, 58f, 90f, 53f, 90f)
            } else for (k in 0..2) poly(Yellow, 46f, 8f + k * 30f, 54f, 8f + k * 30f, 54f, 26f + k * 30f, 46f, 26f + k * 30f)
        }
        "faixa-pedestres" -> {
            poly(AsphaltDeep, 10f, 8f, 92f, 8f, 92f, 94f, 10f, 94f)
            poly(Asphalt, 6f, 4f, 90f, 4f, 90f, 90f, 6f, 90f)
            for (k in 0..5) poly(Paper, 14f + k * 12.5f, 10f, 22f + k * 12.5f, 10f, 22f + k * 12.5f, 84f, 14f + k * 12.5f, 84f)
        }
        "proibido-virar-direita", "vire-a-direita" -> {
            roundSign(Red, RedDeep, Paper)
            poly(Ink, 34f, 76f, 34f, 38f, 60f, 38f, 60f, 47f, 43f, 47f, 43f, 76f)
            poly(Ink, 79f, 42.5f, 58f, 28f, 58f, 57f)
            if (id == "proibido-virar-direita") slash()
        }
        "proibido-retornar" -> {
            roundSign(Red, RedDeep, Paper)
            line(Ink, 8f, 64f, 76f, 64f, 40f, 58f, 31f, 48f, 28f, 38f, 31f, 34f, 40f, 34f, 54f)
            poly(Ink, 34f, 74f, 22f, 53f, 46f, 53f)
            slash()
        }
        "duplo-sentido" -> {
            roundSign(Red, RedDeep, Paper)
            arrow(Ink, 38f, 24f, 38f, 76f, 9f, 11f)
            arrow(Ink, 62f, 76f, 62f, 24f, 9f, 11f)
        }
        "altura-maxima" -> {
            roundSign(Red, RedDeep, Paper)
            label(measurer, "3,5 m", 50f, 50f, 20f, Ink)
            poly(Ink, 50f, 37f, 39f, 20f, 61f, 20f)
            poly(Ink, 50f, 63f, 39f, 80f, 61f, 80f)
        }
        "rotatoria-a-frente" -> {
            diamond()
            for (k in 0..2) {
                fun at(degrees: Float, r: Float): Offset {
                    val angle = (degrees + k * 120f) * PI.toFloat() / 180f
                    return Offset(50f + r * cos(angle), 50f + r * sin(angle))
                }
                val arc = (0..5).flatMap { at(-90f - it * 14f, 19f).let { p -> listOf(p.x, p.y) } }.toFloatArray()
                line(Ink, 6.5f, *arc)
                val tip = at(-192f, 19f)
                val inner = at(-160f, 9f)
                val outer = at(-160f, 29f)
                poly(Ink, tip.x, tip.y, inner.x, inner.y, outer.x, outer.y)
            }
        }
        "area-escolar" -> {
            diamond()
            for ((x, h) in listOf(39f to 0f, 60f to 6f)) {
                disc(Ink, x, 32f + h, 5f)
                line(Ink, 5f, x, 41f + h, x + 1f, 56f + h)
                line(Ink, 4.5f, x + 1f, 56f + h, x - 6f, 72f)
                line(Ink, 4.5f, x + 1f, 56f + h, x + 8f, 72f)
                line(Ink, 4f, x, 44f + h, x + 9f, 51f + h)
            }
            poly(Ink, 66f, 52f, 76f, 52f, 76f, 61f, 66f, 61f)
        }
        "declive" -> {
            diamond()
            poly(Ink, 24f, 50f, 76f, 70f, 24f, 70f)
            poly(Ink, 36f, 46f, 38.5f, 36f, 47f, 34f, 57f, 38f, 63f, 46f, 69f, 51f, 67f, 58f)
            disc(Ink, 42f, 50f, 5f); disc(Ink, 61f, 57f, 5f)
            disc(Yellow, 42f, 50f, 2f); disc(Yellow, 61f, 57f, 2f)
        }
        "mao-dupla-adiante" -> {
            diamond()
            arrow(Ink, 41f, 28f, 41f, 72f, 7f, 9f)
            arrow(Ink, 59f, 72f, 59f, 28f, 7f, 9f)
        }
        "depressao" -> {
            diamond()
            poly(Ink, 20f, 46f, 34f, 46f, 42f, 56f, 58f, 56f, 66f, 46f, 80f, 46f, 80f, 53f, 69f, 53f, 60f, 65f, 40f, 65f, 31f, 53f, 20f, 53f)
        }
        "via-lateral" -> {
            diamond()
            poly(Ink, 42f, 22f, 51f, 22f, 51f, 78f, 42f, 78f)
            poly(Ink, 51f, 46f, 76f, 46f, 76f, 54f, 51f, 54f)
        }
        "cruz-santo-andre" -> {
            poly(RedDeep, 8f, 26f, 18f, 14f, 98f, 78f, 88f, 90f)
            poly(RedDeep, 88f, 14f, 98f, 26f, 18f, 90f, 8f, 78f)
            poly(Red, 5f, 23f, 15f, 11f, 95f, 75f, 85f, 87f)
            poly(Red, 85f, 11f, 95f, 23f, 15f, 87f, 5f, 75f)
            poly(Paper, 9.5f, 22.5f, 15.5f, 15.5f, 90.5f, 75.5f, 84.5f, 82.5f)
            poly(Paper, 84.5f, 15.5f, 90.5f, 22.5f, 15.5f, 82.5f, 9.5f, 75.5f)
        }
        "faixa-amarela-mista" -> {
            road()
            poly(Paper, 14f, 4f, 18f, 4f, 18f, 90f, 14f, 90f)
            poly(Paper, 78f, 4f, 82f, 4f, 82f, 90f, 78f, 90f)
            poly(Yellow, 41f, 4f, 47f, 4f, 47f, 90f, 41f, 90f)
            dashes(Yellow, 52f)
        }
        "faixa-branca-tracejada", "faixa-branca-continua" -> {
            road()
            if (id == "faixa-branca-continua") poly(Paper, 45f, 4f, 51f, 4f, 51f, 90f, 45f, 90f) else dashes(Paper, 45f)
            arrow(Paper, 26f, 78f, 26f, 46f, 5f, 7f)
            arrow(Paper, 70f, 78f, 70f, 46f, 5f, 7f)
        }
        else -> poly(Yellow, 50f, 8f, 92f, 50f, 50f, 92f, 8f, 50f)
    }
}
