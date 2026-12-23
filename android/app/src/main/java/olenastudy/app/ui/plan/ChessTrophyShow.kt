package olenastudy.app.ui.plan

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import olenastudy.app.domain.chess.OlenaBirth
import olenastudy.app.domain.chess.TrophyShow
import olenastudy.app.ui.components.GlyphColors
import olenastudy.app.ui.components.drawPaperText
import olenastudy.app.ui.components.paperTextWidth
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// A apresentação de um troféu novo, desenhada inteira a partir de um relógio em segundos: a mesma hora dá sempre o mesmo quadro.
// Nada de raio ou confete: a peça de rank chega andando como anda no xadrez e acende as casas que ataca; a Olena nasce do material dela.

private const val Cell = 25f
private val Foot = Offset(50f, 94f)
private val Cream = Color(0xFFFFF9EF)
private val Night = Color(0xFF17101F)

private fun seg(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)
private fun ease(x: Float) = 1f - (1f - x) * (1f - x) * (1f - x)
private fun back(x: Float): Float { val y = x - 1f; return 1f + 2.4f * y * y * y + 1.4f * y * y }
private fun chance(n: Int): Float { val x = sin(n * 127.1f + 11.7f) * 43758.547f; return x - kotlin.math.floor(x) }
private fun rad(deg: Float) = deg * PI.toFloat() / 180f
private fun shape(vararg v: Float) = Path().apply { moveTo(v[0], v[1]); for (i in 2 until v.size step 2) lineTo(v[i], v[i + 1]); close() }

internal fun trophyHit(trophy: EarnedTrophy): Float = when (trophy) {
    is EarnedTrophy.Rank -> TrophyShow.rankHit(trophy.rank.id)
    is EarnedTrophy.Wins -> TrophyShow.olenaHit(TrophyShow.birth(trophy.tier))
    is EarnedTrophy.Olena -> TrophyShow.olenaHit(TrophyShow.birth(trophy.tier))
}

/** O instante em que tudo já entrou: tocar na tela durante a apresentação pula para cá. */
internal fun trophySettled(trophy: EarnedTrophy): Float = trophyHit(trophy) + 1.7f

/**
 * O quadro de [t] segundos da apresentação de [trophy], na tela inteira. [exit] (de 0 a 1) é a despedida: a prateleira entra, o troféu
 * pousa nela e os dois descem. [title] e [name] saem em letras de papel, uma letra por vez.
 */
internal fun DrawScope.drawTrophyShow(trophy: EarnedTrophy, t: Float, exit: Float, title: String, name: String) {
    val ink = trophyInk(trophy)
    val hit = trophyHit(trophy)
    val after = t - hit
    val leave = exit * TrophyShow.EXIT
    val gone = seg(leave, TrophyShow.EXIT_LAND + .1f, TrophyShow.EXIT)
    val shade = seg(t, 0f, .25f) * (1f - gone)
    // O fundo: noite puxada para a cor do material, com a dobra de papel no canto.
    drawRect(lerp(Color(0xFF1D1333), ink.deep, .14f), alpha = .97f * shade)
    drawPath(shape(0f, 0f, size.width * .75f, 0f, 0f, size.height * .42f), Color.White.copy(alpha = .035f * shade))

    val side = min(size.width * .56f, size.height * .3f)
    val u = side / 100f
    val center = Offset(size.width / 2f, size.height * .42f)
    // O tranco: forte na torre e na forja, leve no resto.
    val heavy = when { trophy is EarnedTrophy.Rank && trophy.rank.id == 3 -> 5f; trophy is EarnedTrophy.Rank -> 1.6f; else -> 1.8f }
    var quake = if (after > 0f) heavy * exp(-after * 9f) * sin(after * 95f) else 0f
    if (trophy !is EarnedTrophy.Rank) {
        val birth = TrophyShow.birth(tier(trophy))
        if (birth == OlenaBirth.Forge || birth == OlenaBirth.Geode) for (beat in TrophyShow.olenaBeats(birth)) if (t > beat) quake += 1.4f * exp(-(t - beat) * 16f) * sin((t - beat) * 110f)
    }
    val fall = gone * gone * size.height * .8f
    withTransform({
        translate(center.x - side / 2f, center.y - side / 2f + quake * u + fall)
        scale(u, u, Offset.Zero)
    }) {
        val fade = 1f - seg(leave, 0f, .3f)
        if (trophy is EarnedTrophy.Rank) rankScene(trophy, t, after, fade, ink) else olenaScene(trophy, t, after, fade, ink)
        if (after > 0f) {
            shards(after, ink, if (heavy > 4f) 30 else 20)
            // Os enfeites encaixam um por um, cada um com o seu anel de papel.
            for (i in trophyExtras(trophy).indices) {
                val at = after - TrophyShow.EXTRA_START - i * TrophyShow.EXTRA_STEP
                if (at < 0f) continue
                trophyExtra(trophy, i, max(0f, back(seg(at, 0f, .3f))))
                val ring = seg(at, .04f, .4f)
                if (ring < 1f) squareRing(trophyExtras(trophy)[i], 5f + 12f * ease(ring), 1.6f * (1f - ring), Cream.copy(alpha = 1f - ring))
            }
        }
        if (exit > 0f) shelf(leave)
    }
    letters(title, size.height * .13f, size.width * .115f, GlyphColors(Color(0xFFFACC15), Color(0xFF6B3A05)), after - .3f, 1f - seg(leave, 0f, .25f))
    letters(name, size.height * .665f, size.width * .1f, GlyphColors(Cream, ink.side), after - .5f, 1f - seg(leave, 0f, .25f))
}

private fun tier(trophy: EarnedTrophy) = when (trophy) {
    is EarnedTrophy.Rank -> 0
    is EarnedTrophy.Wins -> trophy.tier
    is EarnedTrophy.Olena -> trophy.tier
}

/** Um quadrado de pé (losango) vazado, a moldura que abre em volta de cada enfeite. */
private fun DrawScope.squareRing(c: Offset, r: Float, width: Float, color: Color) {
    if (width <= 0f) return
    val path = shape(c.x, c.y - r, c.x + r, c.y, c.x, c.y + r, c.x - r, c.y)
    drawPath(path, color, style = androidx.compose.ui.graphics.drawscope.Stroke(width))
}

/** As letras de papel caindo uma por uma e assentando, cada uma com um giro pequeno. */
private fun DrawScope.letters(text: String, top: Float, height: Float, colors: GlyphColors, t: Float, alpha: Float) {
    if (t <= 0f || alpha <= 0f) return
    val natural = paperTextWidth(text, height, height * .3f)
    val h = height * min(1f, size.width * .88f / natural)
    var x = (size.width - paperTextWidth(text, h, h * .3f)) / 2f
    val step = paperTextWidth("a", h, h * .3f)
    var n = 0
    for (ch in text) {
        if (ch == ' ') { x += h * .3f; continue }
        val k = seg(t, n * .035f, n * .035f + .32f)
        if (k > 0f) withTransform({
            translate(0f, -(1f - back(k)) * h * .9f)
            rotate((1f - k) * (if (n % 2 == 0) -16f else 14f), Offset(x + step / 2f, top + h / 2f))
        }) {
            val a = min(1f, k * 2.5f) * alpha
            drawPaperText(ch.toString(), x + step / 2f, top, h, h * .3f, if (a >= 1f) colors else GlyphColors(colors.face.copy(alpha = a), colors.depth.copy(alpha = a)))
        }
        x += step
        n++
    }
}

/** O corpo pronto: de pedra até [front] e na cor do material do pé até lá, com a linha quente na divisa; [after] dá o achatado da batida. */
private fun DrawScope.body(trophy: EarnedTrophy, after: Float, ink: TrophyInk, fill: Float, over: DrawScope.() -> Unit = {}) {
    val spring = if (after > 0f) exp(-after * 6.5f) * cos(after * 19f) else 0f
    withTransform({ scale(1f + .13f * spring, 1f - .17f * spring, Offset(50f, 80f)) }) {
        if (fill < 1f) trophyBody(trophy, true)
        val y = 76f - 78f * fill
        if (fill > 0f) clipRect(-20f, if (fill >= 1f) -20f else y, 120f, 120f) { trophyBody(trophy, false) }
        if (fill > 0f && fill < 1f) clipPath(trophyBodyPath(trophy)) {
            drawPath(shape(-10f, y - 2f, 110f, y - 9f, 110f, y - 4f, -10f, y + 4f), Cream)
        }
        over()
        // Depois de pronto, a luz atravessa a peça de tempos em tempos.
        val pass = ((after - .95f) % 3.4f) / .7f
        if (after > .95f && pass < 1f) clipPath(trophyBodyPath(trophy)) {
            val x = -40f + 150f * pass
            drawPath(shape(x, -5f, x + 15f, -5f, x + 3f, 80f, x - 12f, 80f), Color.White.copy(alpha = .42f))
        }
    }
}

/** Lascas de papel do material: saltam da batida, giram e caem. Cada uma tem duas faces, como as facetas do app. */
private fun DrawScope.shards(t: Float, ink: TrophyInk, count: Int) {
    if (t > 1.5f) return
    for (i in 0 until count) {
        val a = -PI.toFloat() * (.06f + .88f * chance(i))
        val speed = 70f + 120f * chance(i + 50)
        val x = 50f + cos(a) * (18f + speed * t * .8f)
        val y = 78f + sin(a) * speed * t + 150f * t * t
        val r = (2f + 3.4f * chance(i + 90)) * (1f - seg(t, .8f, 1.5f))
        if (r <= 0f) continue
        withTransform({ rotate(t * (200f + 400f * chance(i + 20)) * (if (i % 2 == 0) 1f else -1f), Offset(x, y)) }) {
            drawPath(shape(x - r, y + r * .6f, x, y - r, x + r * .9f, y + r * .7f), if (i % 3 == 0) ink.lit else ink.face)
            drawPath(shape(x, y - r, x + r * .9f, y + r * .7f, x, y + r * .65f), ink.side)
        }
    }
}

// --- os ranks: o tabuleiro e a chegada de cada peça

/** Uma casa acesa na coluna [i] e na fileira [j] (para cima é negativo), crescida até [k]. */
private fun DrawScope.square(i: Int, j: Int, k: Float, color: Color, alpha: Float) {
    if (k <= 0f || alpha <= 0f) return
    val c = Offset(Foot.x + i * Cell, Foot.y - 4f + j * Cell)
    val r = Cell / 2f * .94f * k
    drawRect(color, Offset(c.x - r, c.y - r), Size(r * 2f, r * 2f), alpha = alpha)
    drawRect(Color.White, Offset(c.x - r, c.y - r), Size(r, r * 2f), alpha = alpha * .22f)
}

/** Em quantas casas de distância a peça [id] alcança ([i], [j]) num lance, ou 0 se não alcança. */
private fun reach(id: Int, i: Int, j: Int): Int {
    val x = abs(i)
    val y = abs(j)
    if (x == 0 && y == 0) return 0
    val straight = x == 0 || y == 0
    val diagonal = x == y
    val far = max(x, y)
    return when (id) {
        0 -> if (y == 1 && j < 0 && x == 1) 1 else 0
        1 -> if (x + y == 3 && !straight) 1 else 0
        2 -> if (diagonal) far else 0
        3 -> if (straight) far else 0
        4 -> if (straight || diagonal) far else 0
        5 -> if (far == 1) 1 else 0
        else -> far
    }
}

private fun DrawScope.rankScene(trophy: EarnedTrophy.Rank, t: Float, after: Float, fade: Float, ink: TrophyInk) {
    val id = trophy.rank.id
    val hit = TrophyShow.rankHit(id)
    val beats = TrophyShow.rankBeats(id)
    val inkOfSquare = ink.face
    // O tabuleiro apagado, que aparece junto com a peça.
    val board = seg(t, .05f, .4f) * fade
    for (i in -5..5) for (j in -7..4) if ((i + j) % 2 == 0) square(i, j, 1f, Cream, .045f * board)
    // O caminho da peça até o lugar dela, casa por casa.
    val trail = ArrayList<Triple<Int, Int, Float>>()
    when (id) {
        0 -> beats.forEachIndexed { n, at -> trail += Triple(0, 2 - n, at) }
        1 -> { trail += Triple(1, 2, .1f); trail += Triple(1, 1, .5f); trail += Triple(1, 0, .72f); trail += Triple(0, 0, hit) }
        2 -> for (n in 4 downTo 0) trail += Triple(-n, n, hit * (.35f + .65f * (4 - n) / 4f))
        3 -> for (n in 7 downTo 0) trail += Triple(0, -n, hit * (.25f + .75f * (7 - n) / 7f))
        5 -> listOf(0 to -1, 1 to -1, 1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0, -1 to -1).forEachIndexed { n, (i, j) -> trail += Triple(i, j, beats[n]) }
    }
    for ((i, j, at) in trail) square(i, j, back(seg(t, at, at + .2f)), Color(0xFFFACC15), .5f * (1f - seg(after, .1f, .6f)) * fade)
    // Depois do pouso, as casas que ela ataca acendem na cor do material, da mais perto para a mais longe, e ficam.
    if (after > 0f) for (i in -5..5) for (j in -7..4) {
        val d = reach(id, i, j)
        if (d == 0) continue
        val at = .08f + d * .07f
        val glow = .75f - .5f * seg(after, at + .15f, at + .7f)
        square(i, j, back(seg(after, at, at + .22f)), inkOfSquare, glow * (1f - .1f * d) * fade * (if (id == 6 && (i + j) % 2 != 0) .35f else 1f))
    }
    // O pedestal sobe do tabuleiro antes de a peça chegar.
    val rise = ease(seg(t, .02f, .3f))
    if (id != 0 && id != 1) withTransform({ translate(0f, 16f * (1f - rise)); scale(rise, rise, Offset(50f, 92f)) }) { trophyBase(trophy) }
    var dx = 0f
    var dy = 0f
    var tilt = 0f
    var grow = 1f
    var seen = true
    if (after < 0f) when (id) {
        // Peão: três passos, um por casa, com pulinho.
        0 -> {
            val n = beats.indexOfFirst { t < it }.coerceAtLeast(0)
            val from = if (n == 0) 0f else beats[n - 1]
            val k = seg(t, from, beats[n])
            dy = (3 - n - ease(k)) * Cell - sin(k * PI.toFloat()) * 9f
            tilt = sin(k * PI.toFloat()) * (if (n % 2 == 0) 5f else -5f)
        }
        // Cavalo: toma impulso e salta em L, duas casas para cima e uma para o lado.
        1 -> {
            val up = ease(seg(t, .48f, .78f))
            val across = seg(t, .72f, hit)
            dx = Cell * (1f - across)
            dy = 2f * Cell * (1f - up) - sin(seg(t, .48f, hit) * PI.toFloat()) * 26f
            val crouch = if (t < .48f) sin(seg(t, .08f, .48f) * PI.toFloat() * 3f) else 0f
            dy += -abs(crouch) * 4f
            tilt = crouch * 4f + (1f - across) * up * 16f - sin(across * PI.toFloat()) * 14f
        }
        // Bispo: corta a diagonal inteira.
        2 -> { val k = seg(t, .08f, hit); val e = k * k * (3f - 2f * k); dx = -(1f - e) * 4.4f * Cell; dy = (1f - e) * 4.4f * Cell; tilt = 8f * sin(e * PI.toFloat()) }
        // Torre: despenca pela coluna.
        3 -> { val k = seg(t, .1f, hit); dy = -(1f - k * k) * 230f; seen = t > .1f }
        // Dama: oito vultos, um de cada direção, viram uma só.
        4 -> {
            seen = false
            beats.forEachIndexed { n, at ->
                val k = seg(t, at, hit)
                if (t > at) {
                    val a = rad(n * 45f - 90f)
                    val r = (1f - k * k) * 120f
                    withTransform({ translate(cos(a) * r, sin(a) * r) }) { ghostPiece(4, (if (n % 2 == 0) ink.lit else ink.face).copy(alpha = .2f + .5f * k)) }
                }
            }
        }
        // Rei: não corre, sobe devagar enquanto as casas em volta acendem.
        5 -> { val k = seg(t, .3f, hit); grow = .72f + .28f * k; dy = (1f - k) * 10f; tilt = sin(k * PI.toFloat() * 2f) * 2.5f; seen = t > .2f }
        // Grande mestre: os vultos dos seis ranks se sobrepõem e se fecham num cristal.
        else -> {
            seen = false
            beats.forEachIndexed { n, at ->
                if (t > at) {
                    val k = ease(seg(t, at, at + .28f))
                    val close = seg(t, 1.2f, hit)
                    val side = (n - 2.5f) * 21f * (1f - close * close)
                    withTransform({ translate(side, (1f - k) * -34f - (1f - close) * 6f); scale(.5f + .5f * close, .5f + .5f * close, Offset(50f, 68f)) }) {
                        ghostPiece(n, lerp(ink.face, ink.lit, n / 5f).copy(alpha = k * (.85f - .4f * close)))
                    }
                }
            }
            val pull = seg(t, 1.15f, hit)
            if (pull > 0f) for (n in 0 until 16) {
                val a = rad(n * 22.5f + 40f * pull)
                val r = (1f - pull * pull) * (90f + 40f * chance(n)) + 6f
                val c = Offset(50f + cos(a) * r, 38f + sin(a) * r)
                drawPath(shape(c.x + cos(a) * 9f, c.y + sin(a) * 9f, c.x - sin(a) * 2.6f, c.y + cos(a) * 2.6f, c.x - cos(a) * 3f, c.y - sin(a) * 3f, c.x + sin(a) * 2.6f, c.y - cos(a) * 2.6f), if (n % 2 == 0) ink.lit else ink.face)
            }
        }
    } else {
        // O rei termina com a luz da cruz abrindo nos quatro lados.
        if (id == 5) { val k = seg(after, 0f, .5f); if (k < 1f) for (a in 0 until 4) { val r = 10f + 80f * ease(k); val d = rad(a * 90f); drawLine(Color(0xFFFACC15).copy(alpha = 1f - k), Offset(50f + cos(d) * r * .4f, 9f + sin(d) * r * .4f), Offset(50f + cos(d) * r, 9f + sin(d) * r), 3.4f * (1f - k) + .4f, StrokeCap.Butt) } }
    }
    withTransform({ translate(dx, dy); rotate(tilt, Offset(50f, 80f)); scale(grow, grow, Offset(50f, 80f)) }) {
        if (id == 0 || id == 1) trophyBase(trophy)
        if (seen) body(trophy, after, ink, if (after < 0f) 0f else seg(after, .04f, TrophyShow.FILL))
    }
    // O rastro do bispo: a lâmina de luz da diagonal, que some depois do pouso.
    if (id == 2) {
        val k = seg(t, .1f, hit)
        val a = 1f - seg(after, 0f, .4f)
        if (k > 0f && a > 0f) {
            val reachX = -4.4f * Cell
            val tail = Offset(50f + reachX, 60f - reachX)
            val head = Offset(50f + dx - 6f, 60f + dy + 6f)
            drawPath(shape(tail.x, tail.y, head.x - 5f, head.y - 5f, head.x + 3f, head.y - 3f, head.x + 5f, head.y + 5f), ink.lit.copy(alpha = .4f * a))
        }
    }
    // A torre racha o tabuleiro.
    if (id == 3 && after > 0f) {
        val k = ease(seg(after, 0f, .16f))
        for (n in 0 until 6) {
            val dir = if (n < 3) -1f else 1f
            val bend = (n % 3) * 9f
            val a = Offset(50f + dir * 24f, 95f + (n % 3) * 1.5f)
            val b = Offset(a.x + dir * 16f * k, a.y + (bend - 5f) * k)
            drawLine(Night.copy(alpha = .9f * fade), a, b, 1.8f)
            drawLine(Night.copy(alpha = .9f * fade), b, Offset(b.x + dir * 13f * k, b.y + (bend - 11f) * k), 1.1f)
        }
    }
}

// --- as Olenas: cada material nasce de um jeito

private fun DrawScope.olenaScene(trophy: EarnedTrophy, t: Float, after: Float, fade: Float, ink: TrophyInk) {
    val birth = TrophyShow.birth(tier(trophy))
    val hit = TrophyShow.olenaHit(birth)
    val beats = TrophyShow.olenaBeats(birth)
    val head = trophyBodyPath(trophy)
    val rise = ease(seg(t, .02f, .3f))
    fun base() = withTransform({ translate(0f, 16f * (1f - rise)); scale(rise, rise, Offset(50f, 92f)) }) { trophyBase(trophy) }
    when (birth) {
        // Metal: três marteladas. A pedra vai ficando em brasa e, na última, vira metal e esfria.
        OlenaBirth.Forge -> {
            base()
            val struck = beats.count { t >= it }
            val last = beats.lastOrNull { t >= it }
            val dent = if (last == null || after > 0f) 0f else exp(-(t - last) * 14f) * cos((t - last) * 26f)
            withTransform({ scale(1f + .07f * dent, (1f - .1f * dent) * (.6f + .4f * rise), Offset(50f, 80f)) }) {
                val heat = if (after < 0f) struck * .32f else .95f * (1f - seg(after, .1f, .95f))
                // A brasa vai junto com o corpo, então achata com ele; o lado da batida fica mais claro.
                body(trophy, after, ink, if (after >= 0f) 1f else 0f) {
                    if (heat > 0f) clipPath(head) {
                        drawRect(Color(0xFFFF6A1A), Offset(-10f, -10f), Size(120f, 120f), alpha = heat)
                        drawPath(shape(100f, -10f, 100f, 58f, 34f, -10f), Color(0xFFFFB347).copy(alpha = heat * .8f))
                        drawPath(shape(100f, -10f, 100f, 40f, 54f, -10f), Color(0xFFFFE27A).copy(alpha = heat))
                    }
                }
            }
            for ((n, at) in beats.withIndex()) if (t >= at && t < at + .55f) sparks(t - at, 9 + n * 4)
            // O martelo de papel: sobe, bate e, no fim, sai.
            val away = seg(after, .12f, .45f)
            if (away < 1f) {
                val next = beats.firstOrNull { t < it }
                val swing = if (next == null) 0f else {
                    val from = beats.lastOrNull { it <= t } ?: (next - .4f)
                    val k = seg(t, from, next)
                    if (k < .72f) sin(k / .72f * PI.toFloat() / 2f) else 1f - ((k - .72f) / .28f).let { it * it }
                }
                withTransform({ translate(60f * away * away, -90f * away * away); rotate(swing * 58f, Offset(128f, 34f)) }) {
                    drawPath(shape(86f, 17f, 128f, 32f, 126f, 39f, 84f, 24f), Color(0xFFA85F2B))
                    drawPath(shape(86f, 17f, 128f, 32f, 127f, 35f, 85f, 20f), Color(0xFFD98A4A))
                    withTransform({ rotate(20f, Offset(80f, 18f)) }) {
                        drawRect(Color(0xFF4C1D95), Offset(70f, 5f), Size(18f, 31f))
                        drawRect(Color(0xFF6D28D9), Offset(70f, 2f), Size(18f, 31f))
                        drawRect(Color(0xFF8B5CF6), Offset(70f, 2f), Size(9f, 31f))
                    }
                }
            }
        }
        // Gema: a pedra racha em três estalos, as duas cascas caem para os lados e os cristais brotam do pedestal.
        OlenaBirth.Geode -> {
            for (n in 0 until 9) {
                val k = back(seg(after, .04f + abs(n - 4) * .05f, .42f + abs(n - 4) * .05f))
                if (after <= 0f || k <= 0f) continue
                val a = rad(-90f + (n - 4) * 17f)
                val long = (if (n % 2 == 0) 78f else 58f) * k
                val foot = Offset(50f + (n - 4) * 5f, 84f)
                val tip = Offset(foot.x + cos(a) * long, foot.y + sin(a) * long)
                val w = 5.5f
                val neck = Offset(foot.x + cos(a) * long * .78f, foot.y + sin(a) * long * .78f)
                val px = -sin(a) * w
                val py = cos(a) * w
                drawPath(shape(foot.x, foot.y, foot.x - px, foot.y - py, neck.x - px, neck.y - py, tip.x, tip.y), ink.face.copy(alpha = .75f * fade))
                drawPath(shape(foot.x, foot.y, foot.x + px, foot.y + py, neck.x + px, neck.y + py, tip.x, tip.y), ink.side.copy(alpha = .75f * fade))
            }
            base()
            if (after >= 0f) {
                val flash = 1f - seg(after, 0f, .3f)
                body(trophy, after, ink, 1f) { if (flash > 0f) clipPath(head) { drawRect(Color.White, Offset(-10f, -10f), Size(120f, 120f), alpha = flash) } }
            }
            val apart = max(0f, after)
            if (apart < 1.1f) for (dir in listOf(-1f, 1f)) {
                val tremble = if (after < 0f) sin(t * 90f) * .5f * beats.count { t >= it } else 0f
                withTransform({
                    translate(dir * apart * 95f + tremble, -34f * apart + 210f * apart * apart)
                    rotate(dir * apart * 110f, Offset(50f + dir * 16f, 45f))
                    scale(rise, rise, Offset(50f, 70f))
                }) {
                    val zig = floatArrayOf(-12f, 52f, 14f, 45f, 28f, 55f, 42f, 46f, 57f, 54f, 90f, 49f)
                    val half = Path().apply {
                        moveTo(if (dir < 0) -20f else 120f, -12f)
                        for (i in zig.indices step 2) lineTo(zig[i + 1], zig[i])
                        lineTo(if (dir < 0) -20f else 120f, 90f); close()
                    }
                    clipPath(half) { trophyBody(trophy, true) }
                }
            }
            if (after < 0f) cracks(t, beats, head, ink)
        }
        // Flor: um botão de papel fechado se abre pétala por pétala; as de trás ficam como coroa.
        OlenaBirth.Bloom -> {
            val open = FloatArray(9) { n -> val at = beats[min(4, abs(n - 4))]; ease(seg(t, at, at + .5f)) }
            for (n in 0 until 9) petal((n - 4) * (4f + 19f * open[n]), 62f * rise + 22f * open[n], 15f, ink, .92f * fade, 0f)
            base()
            val show = seg(t, .55f, hit)
            withTransform({ val s = if (after < 0f) .5f + .5f * ease(show) else 1f; scale(s, s, Offset(50f, 80f)) }) { body(trophy, after, ink, if (after < 0f) 0f else seg(after, 0f, TrophyShow.FILL)) }
            for (n in listOf(0, 2, 1)) {
                val k = ease(seg(t, beats[n] + .12f, beats[n] + .72f))
                if (k < 1f) petal((n - 1) * (13f + 60f * k), 66f * rise * (1f - 1.25f * k), 21f, ink, 1f, .25f)
            }
        }
        // Noite: as estrelas acendem nos cantos da Olena, a linha liga uma na outra e o desenho se enche.
        OlenaBirth.Stars -> {
            for (n in 0 until 46) {
                val c = Offset(-45f + 190f * chance(n), -75f + 230f * chance(n + 200))
                val blink = .5f + .5f * sin(t * (1.5f + 2f * chance(n + 5)) + n)
                val r = (.6f + 1.1f * chance(n + 9)) * seg(t, chance(n + 3) * .6f, chance(n + 3) * .6f + .3f)
                drawPath(shape(c.x, c.y - r * 1.5f, c.x + r, c.y, c.x, c.y + r * 1.5f, c.x - r, c.y), Cream.copy(alpha = (.25f + .55f * blink) * fade))
            }
            base()
            if (after >= 0f) {
                val k = ease(seg(after, 0f, .45f))
                val door = Path().apply { for (n in 0 until 8) { val a = rad(n * 45f + 22.5f); val x = 50f + cos(a) * 75f * k; val y = 38f + sin(a) * 75f * k; if (n == 0) moveTo(x, y) else lineTo(x, y) }; close() }
                if (k < 1f) clipPath(door) { body(trophy, after, ink, 1f) } else body(trophy, after, ink, 1f)
                val streak = seg(after, .35f, .95f)
                if (streak > 0f && streak < 1f) { val x = -60f + 220f * streak; val y = -52f + 42f * streak; drawPath(shape(x, y, x - 42f, y - 12f, x - 40f, y - 5f), Cream.copy(alpha = .8f * sin(streak * PI.toFloat()))) }
            }
            val line = 1f - seg(after, .3f, .8f)
            if (line > 0f) for (n in OlenaOutline.indices) {
                val at = beats[n]
                if (t < at) continue
                val a = OlenaOutline[n]
                val b = OlenaOutline[(n + 1) % OlenaOutline.size]
                val k = seg(t, at, at + .085f)
                drawLine(ink.lit.copy(alpha = .9f * line), a, Offset(a.x + (b.x - a.x) * k, a.y + (b.y - a.y) * k), 1.1f)
                val r = 3.2f * max(0f, back(seg(t, at, at + .25f))) * line
                drawPath(shape(a.x, a.y - r, a.x + r * .34f, a.y - r * .34f, a.x + r, a.y, a.x + r * .34f, a.y + r * .34f, a.x, a.y + r, a.x - r * .34f, a.y + r * .34f, a.x - r, a.y, a.x - r * .34f, a.y - r * .34f), Color(0xFFFFE27A))
            }
        }
        // Sol: o disco nasce atrás da Olena em silhueta, a luz desce por ela e os raios de papel abrem.
        OlenaBirth.Sunrise -> {
            val up = ease(seg(t, .1f, hit))
            val c = Offset(50f, 118f - 80f * up)
            val rays = back(seg(after, 0f, .5f))
            if (after > 0f) for (n in 0 until 14) {
                val a = rad(n * 360f / 14f + after * 7f)
                val r = 56f + (if (n % 2 == 0) 30f else 19f) * rays
                val w = rad(6.5f)
                drawPath(shape(c.x + cos(a - w) * 54f, c.y + sin(a - w) * 54f, c.x + cos(a) * r, c.y + sin(a) * r, c.x + cos(a) * 54f, c.y + sin(a) * 54f), Color(0xFFFFE27A).copy(alpha = fade))
                drawPath(shape(c.x + cos(a + w) * 54f, c.y + sin(a + w) * 54f, c.x + cos(a) * r, c.y + sin(a) * r, c.x + cos(a) * 54f, c.y + sin(a) * 54f), Color(0xFFFB923C).copy(alpha = fade))
            }
            val disc = Path().apply { for (n in 0 until 16) { val a = rad(n * 22.5f + 11.25f); val x = c.x + cos(a) * 50f; val y = c.y + sin(a) * 50f; if (n == 0) moveTo(x, y) else lineTo(x, y) }; close() }
            clipRect(-200f, -300f, 300f, 88f + 200f * up * up) {
                drawPath(disc, lerp(Color(0xFF9F1F4B), Color(0xFFE2503F), up).copy(alpha = fade))
                clipPath(disc) { drawRect(lerp(Color(0xFFE23D55), Color(0xFFFF8A4A), up), Offset(c.x - 60f, c.y - 60f), Size(60f, 120f), alpha = fade) }
            }
            base()
            if (after >= 0f) body(trophy, after, ink, 1f)
            else {
                drawPath(head, lerp(Night, ink.deep, up * .5f))
                val y = 100f - 100f * seg(t, .5f, hit)
                clipPath(head) { drawPath(shape(-10f, 120f, -10f, y + 8f, 50f, y, 110f, y + 8f, 110f, 120f), ink.side.copy(alpha = .8f)) }
            }
        }
    }
}

/** Faíscas da martelada: riscos curtos que saltam do ponto da batida e caem. */
private fun DrawScope.sparks(t: Float, count: Int) {
    for (i in 0 until count) {
        val a = rad(-175f + 170f * chance(i + count))
        val v = 90f + 130f * chance(i * 3 + count)
        fun at(s: Float) = Offset(76f + cos(a) * v * s, 20f + sin(a) * v * s + 190f * s * s)
        val fade = 1f - seg(t, .2f, .55f)
        drawLine(if (i % 2 == 0) Color(0xFFFFE27A) else Color(0xFFFB923C), at(max(0f, t - .045f)), at(t), 1.7f * fade + .1f, StrokeCap.Butt, alpha = fade)
    }
}

/** As rachaduras da pedra: três linhas quebradas que crescem, com a cor da gema vazando por elas. */
private fun DrawScope.cracks(t: Float, beats: List<Float>, head: Path, ink: TrophyInk) {
    val lines = listOf(
        floatArrayOf(45f, 28f, 52f, 40f, 47f, 52f, 54f, 68f),
        floatArrayOf(52f, 40f, 63f, 36f, 69f, 45f, 83f, 40f),
        floatArrayOf(47f, 52f, 36f, 50f, 31f, 59f, 17f, 55f),
    )
    clipPath(head) {
        for ((n, points) in lines.withIndex()) {
            val total = points.size / 2 - 1
            val grown = ease(seg(t, beats[n], beats[n] + .14f)) * total
            for (i in 0 until total) {
                val k = (grown - i).coerceIn(0f, 1f)
                if (k <= 0f) continue
                val a = Offset(points[i * 2], points[i * 2 + 1])
                val b = Offset(points[i * 2 + 2], points[i * 2 + 3])
                val end = Offset(a.x + (b.x - a.x) * k, a.y + (b.y - a.y) * k)
                drawLine(ink.deep, a, end, 3.6f, StrokeCap.Square)
                drawLine(lerp(ink.face, Color.White, .35f + .35f * sin(t * 24f)), a, end, 1.7f, StrokeCap.Square)
            }
        }
    }
}

/** Uma pétala de papel presa no pé da Olena, aberta em [deg] graus; [dark] escurece as da frente. */
private fun DrawScope.petal(deg: Float, long: Float, wide: Float, ink: TrophyInk, alpha: Float, dark: Float) {
    withTransform({ rotate(deg, Offset(50f, 84f)) }) {
        drawPath(shape(50f, 84f, 50f - wide, 84f - long * .55f, 50f, 84f - long), lerp(ink.lit, ink.side, dark).copy(alpha = alpha))
        drawPath(shape(50f, 84f, 50f + wide, 84f - long * .55f, 50f, 84f - long), lerp(ink.face, ink.side, dark).copy(alpha = alpha))
        drawPath(shape(50f, 84f, 50f - wide * .16f, 84f - long * .5f, 50f, 84f - long * .9f, 50f + wide * .16f, 84f - long * .5f), ink.side.copy(alpha = alpha * .6f))
    }
}

/** A despedida: a prateleira da estante entra pelo lado e recebe o troféu. */
private fun DrawScope.shelf(t: Float) {
    val k = ease(seg(t, 0f, TrophyShow.EXIT_LAND))
    val bump = if (t > TrophyShow.EXIT_LAND) 2.5f * exp(-(t - TrophyShow.EXIT_LAND) * 14f) * sin((t - TrophyShow.EXIT_LAND) * 60f) else 0f
    withTransform({ translate(260f * (1f - k), bump) }) {
        drawRect(Color(0xFFF8F0DE), Offset(-90f, 93f), Size(280f, 6f))
        drawRect(Color(0xFFD7CBB7), Offset(-90f, 99f), Size(280f, 9f))
        drawRect(Color(0xFFE2D6BE), Offset(-90f, 99f), Size(140f, 9f))
        drawRect(Color(0xFFB9AA90), Offset(-90f, 108f), Size(280f, 3f))
    }
}
