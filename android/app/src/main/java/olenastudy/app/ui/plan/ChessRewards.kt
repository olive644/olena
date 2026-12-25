package olenastudy.app.ui.plan

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import olenastudy.app.R
import olenastudy.app.domain.chess.ChessRank
import olenastudy.app.domain.chess.ChessRanks
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.components.drawPaperDigit
import olenastudy.app.ui.components.GlyphColors
import olenastudy.app.ui.OlenaTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// Os ícones de recompensa do xadrez: a estrela de XP, a taça das vitórias e o escudo do rank. Todos têm um movimento parado
// (respirar, brilhar) e um movimento de mudança (estourar quando o valor sobe). Com "reduzir movimento", ficam parados.

private fun poly(vararg p: Float) = Path().apply { moveTo(p[0], p[1]); for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1]); close() }

/** A estrela de XP do perfil, respirando devagar e inclinando de leve; quando [burst] muda, ela estoura com faíscas. */
@Composable
internal fun XpIcon(size: Dp, modifier: Modifier = Modifier, burst: Int = 0) {
    val reduce = LocalReduceMotion.current
    val idle = rememberInfiniteTransition(label = "xp-parada")
    val breathe by idle.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "respira")
    val pop = remember { Animatable(0f) }
    LaunchedEffect(burst) {
        if (burst > 0 && !reduce) {
            pop.snapTo(0f)
            pop.animateTo(1f, tween(750, easing = LinearEasing))
        }
    }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        // As faíscas do estouro: oito losangos amarelos que se afastam e somem.
        Canvas(Modifier.fillMaxSize()) {
            val t = pop.value
            if (t > 0f && t < 1f) for (i in 0 until 8) {
                val a = i * (PI.toFloat() / 4f)
                val r = this.size.minDimension * (.35f + .55f * t)
                val c = Offset(this.size.width / 2f + cos(a) * r, this.size.height / 2f + sin(a) * r)
                val s = this.size.minDimension * .08f * (1f - t * .5f)
                drawPath(poly(c.x, c.y - s, c.x + s, c.y, c.x, c.y + s, c.x - s, c.y), Color(0xFFFACC15).copy(alpha = 1f - t))
            }
        }
        val grow = if (reduce) 1f else 1f + .06f * sin(breathe) + .45f * sin(pop.value * PI.toFloat())
        Image(
            painterResource(R.drawable.ic_profile_xp_star), null,
            Modifier.fillMaxSize().graphicsLayer { scaleX = grow; scaleY = grow; rotationZ = if (reduce) 0f else sin(breathe * .5f) * 5f + pop.value * 14f * (1f - pop.value) },
        )
    }
}

// --- o desenho original do app: objetos grossos e simples, divididos ao meio na vertical (esquerda clara, direita escura), com a espessura
// aparecendo embaixo e uma estrela dourada, como a taça das cartas (arcana_cat_cups) e o escudo das conquistas (conq_tab_general).

/** Um material: [lit] a metade clara da esquerda, [face] a da direita, [side] a espessura embaixo e [deep] a mais funda. */
private class Mat(val lit: Color, val face: Color, val side: Color, val deep: Color)

private val Bronze = Mat(Color(0xFFF2B27A), Color(0xFFD98A4A), Color(0xFFA85F2B), Color(0xFF7A4219))
private val Silver = Mat(Color(0xFFF4F6FB), Color(0xFFC9CFDC), Color(0xFF99A1B3), Color(0xFF6E7689))
private val Gold = Mat(Color(0xFFFFE27A), Color(0xFFFFC928), Color(0xFFD99A00), Color(0xFFA06A00))
// Os polidos: a mesma família de cor, mas de espelho, mais viva e com o escuro bem mais fundo. O claro nunca chega ao branco, para a cabeça não sumir no fundo creme.
private val BronzePolished = Mat(Color(0xFFFF9A5C), Color(0xFFE8692C), Color(0xFF8E3510), Color(0xFF5C1F08))
private val SilverPolished = Mat(Color(0xFFB9D2FA), Color(0xFF86A9E8), Color(0xFF4F73B5), Color(0xFF2C4A82))
private val GoldPolished = Mat(Color(0xFFFFD02E), Color(0xFFFFA90A), Color(0xFFB85C00), Color(0xFF7A3A00))
private val Emerald = Mat(Color(0xFF7BE0B4), Color(0xFF2FB584), Color(0xFF1B8460), Color(0xFF0F5A41))
private val Sapphire = Mat(Color(0xFF8EB8FF), Color(0xFF3F7BEA), Color(0xFF2557B8), Color(0xFF163A82))
private val Violet = Mat(Color(0xFF8B5CF6), Color(0xFF6D28D9), Color(0xFF4C1D95), Color(0xFF331170))
private val Ruby = Mat(Color(0xFFFF8E9E), Color(0xFFE23D55), Color(0xFFA71F36), Color(0xFF70101F))
private val Diamond = Mat(Color(0xFFD6FBFF), Color(0xFF6FE8FF), Color(0xFF1FA9D6), Color(0xFF0F7BA0))
private val Obsidian = Mat(Color(0xFF5A4B7A), Color(0xFF2E2244), Color(0xFF1B1428), Color(0xFF0F0A1A))
private val Rose = Mat(Color(0xFFFFC2DC), Color(0xFFF472B6), Color(0xFFC0407F), Color(0xFF7F1F52))
private val Lime = Mat(Color(0xFFD4F77A), Color(0xFF84CC16), Color(0xFF4D7C0F), Color(0xFF2F4D0A))
private val Amber = Mat(Color(0xFFFFD9A0), Color(0xFFFB923C), Color(0xFFC2540A), Color(0xFF7A3206))
private val Aqua = Mat(Color(0xFFA5F3FC), Color(0xFF22D3EE), Color(0xFF0E8FA8), Color(0xFF0B5566))
private val Pearl = Mat(Color(0xFFFFFFFF), Color(0xFFF4EDE6), Color(0xFFCFC2B8), Color(0xFFA29488))
private val Cobalt = Mat(Color(0xFF93A8FF), Color(0xFF4F46E5), Color(0xFF3730A3), Color(0xFF241F6B))
private val Magenta = Mat(Color(0xFFF0ABFC), Color(0xFFD946EF), Color(0xFF9F1FB5), Color(0xFF630F73))
private val Onyx = Mat(Color(0xFF6B6B7B), Color(0xFF3B3B4A), Color(0xFF23232E), Color(0xFF12121A))
private val Coral = Mat(Color(0xFFFFB4A2), Color(0xFFFB7185), Color(0xFFBE3A55), Color(0xFF7A1F33))
private val Mint = Mat(Color(0xFFB8F5D8), Color(0xFF5EEAD4), Color(0xFF1E9E8E), Color(0xFF0F615A))
private val Sun = Mat(Color(0xFFFFF3A8), Color(0xFFFDE047), Color(0xFFCA9A04), Color(0xFF8A6400))
private val Stone = Mat(Color(0xFFD9D3E3), Color(0xFFBDB6C9), Color(0xFF9A93A8), Color(0xFF7A738A))

private fun P(x: Float, y: Float) = Offset(x, y)

private fun pathOf(pts: List<Offset>) = Path().apply { moveTo(pts[0].x, pts[0].y); for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y); close() }

private fun polar(c: Offset, deg: Float, r: Float): Offset {
    val a = Math.toRadians(deg.toDouble())
    return Offset(c.x + (cos(a) * r).toFloat(), c.y + (sin(a) * r).toFloat())
}

/** A peça do app: o desenho repetido [depth] mais embaixo na cor da espessura, o desenho em [face] e a metade da esquerda em [lit]. */
private fun DrawScope.slab(path: Path, mat: Mat, depth: Float) {
    val b = path.getBounds()
    withTransform({ translate(0f, depth) }) { drawPath(path, mat.side) }
    drawPath(path, mat.face)
    clipPath(path) { drawRect(mat.lit, Offset(b.left, b.top), Size(b.width / 2f, b.height)) }
}

/** A estrela dourada de cinco pontas do app, com a metade da esquerda mais clara. */
private fun DrawScope.goldStar(c: Offset, r: Float, mat: Mat = Gold) {
    val star = pathOf((0 until 10).map { i -> polar(c, -90f + i * 36f, if (i % 2 == 0) r else r * .46f) })
    drawPath(star, mat.face)
    clipPath(star) { drawRect(mat.lit, Offset(c.x - r, c.y - r), Size(r, r * 2f)) }
}

/** O losango turquesa que enfeita as conquistas do app (duas metades, a da esquerda mais clara). */
private fun DrawScope.teal(c: Offset, r: Float) {
    drawPath(pathOf(listOf(P(c.x, c.y - r), P(c.x + r * .72f, c.y), P(c.x, c.y + r), P(c.x - r * .72f, c.y))), Color(0xFF168A90))
    drawPath(pathOf(listOf(P(c.x, c.y - r), P(c.x, c.y + r), P(c.x - r * .72f, c.y))), Color(0xFF3CC4C4))
}

// --- a Olena das vitórias: o busto da Olena (a silhueta do gato do app, `ic_stat_olena`), sem olhos, que muda de material a cada etapa

private fun polyOf(vararg v: Float): Path = Path().apply { moveTo(v[0], v[1]); for (i in 2 until v.size step 2) lineTo(v[i], v[i + 1]); close() }

/** O material do corpo, o da base e se a estrelinha da orelha é roxa (corpo dourado) em cada etapa de vitórias (0 apagada, 1 a 13). */
private class CupLook(val body: Mat, val base: Mat, val violetStar: Boolean, val polished: Boolean = false)

private val Cups: List<CupLook> = listOf(
    CupLook(Stone, Stone, false),
    CupLook(Bronze, Violet, false),
    CupLook(BronzePolished, Violet, false, polished = true),
    CupLook(Silver, Violet, false),
    CupLook(SilverPolished, Violet, false, polished = true),
    CupLook(Gold, Violet, true),
    CupLook(GoldPolished, Violet, true, polished = true),
    CupLook(Emerald, Violet, false),
    CupLook(Sapphire, Violet, false),
    CupLook(Violet, Violet, false),
    CupLook(Ruby, Violet, false),
    CupLook(Gold, Violet, true),
    CupLook(Violet, Gold, false),
    CupLook(Gold, Ruby, true),
    CupLook(Diamond, Violet, false),
    CupLook(Diamond, Ruby, false),
    CupLook(Obsidian, Gold, false),
    CupLook(Rose, Violet, false),
    CupLook(Lime, Violet, true),
    CupLook(Amber, Gold, false),
    CupLook(Aqua, Violet, false),
    CupLook(Pearl, Violet, true),
    CupLook(Cobalt, Gold, false),
    CupLook(Magenta, Violet, false),
    CupLook(Onyx, Gold, false),
    CupLook(Coral, Violet, false),
    CupLook(Mint, Violet, true),
    CupLook(Sun, Ruby, true),
    CupLook(Violet, Diamond, false),
)

/** O contorno da cabeça da Olena em 1254 por 1254, os mesmos pontos da silhueta do ícone de notificação. */
private val BustHead get() = polyOf(269f, 136f, 522f, 348f, 604f, 455f, 797f, 489f, 861f, 431f, 1173f, 294f, 1254f, 521f, 1254f, 545f, 1200f, 840f, 1254f, 1011f, 1040f, 1254f, 231f, 1254f, 104f, 1112f, 0f, 867f, 0f, 778f, 56f, 604f, 86f, 464f)

private val BustStar get() = polyOf(1149f, 426f, 1200f, 529f, 1254f, 546f, 1254f, 619f, 1233f, 734f, 1138f, 680f, 1020f, 712f, 1037f, 615f, 973f, 538f, 1088f, 514f)

/** O pedestal roxo (ou cinza) sob o busto ou a peça: a haste e a base. */
private fun DrawScope.pedestal(base: Mat, collar: Boolean) {
    slab(pathOf(listOf(P(41f, 66f), P(59f, 66f), P(59f, 80f), P(41f, 80f))), base, 3f)
    if (collar) slab(pathOf(listOf(P(35f, 66f), P(65f, 66f), P(67f, 73f), P(33f, 73f))), base, 3f)
    slab(pathOf(listOf(P(25f, 80f), P(75f, 80f), P(75f, 92f), P(25f, 92f))), base, 4f)
}

/**
 * O busto da Olena no desenho original do app: a cabeça de gato de polígonos, dividida ao meio na vertical e com a espessura
 * embaixo, algumas facetas leves por dentro e a estrelinha dourada na orelha, sobre o pedestal. Sem olhos. [shine] (de 0 a 1 e um
 * pouco mais) faz passar o brilho pela cabeça; nulo desliga.
 */
private fun DrawScope.drawBust(mat: Mat, base: Mat, starMat: Mat?, collar: Boolean, shine: Float?, polished: Boolean) {
    pedestal(base, collar)
    if (polished) polishedCollar(mat)
    drawHead(mat, starMat, shine, polished)
}

/** O colar do próprio metal, que só as Olenas polidas têm entre o busto e o pedestal. */
private fun DrawScope.polishedCollar(mat: Mat) = slab(pathOf(listOf(P(33f, 69f), P(67f, 69f), P(63f, 79f), P(37f, 79f))), mat, 3f)

/** Só a cabeça da Olena (sem o pedestal), na mesma área de 100 por 100. */
private fun DrawScope.drawHead(mat: Mat, starMat: Mat?, shine: Float?, polished: Boolean = false) {
    val k = .052f
    withTransform({ translate(50f - 627f * k, 3f); scale(k, k, Offset.Zero) }) {
        val head = BustHead
        slab(head, mat, 6f / k)
        clipPath(head) {
            drawPath(polyOf(522f, 348f, 797f, 489f, 627f, 640f, 440f, 575f), Color.White.copy(alpha = .12f))
            drawPath(polyOf(269f, 136f, 522f, 348f, 440f, 575f, 277f, 603f, 86f, 464f), Color.Black.copy(alpha = .07f))
            drawPath(polyOf(231f, 1254f, 1040f, 1254f, 873f, 1020f, 455f, 929f, 302f, 955f), Color.Black.copy(alpha = .12f))
            drawPath(polyOf(994f, 916f, 1200f, 840f, 1254f, 1011f, 1040f, 1254f, 873f, 1020f), Color.White.copy(alpha = .08f))
            if (polished) {
                // Metal de espelho: o chão refletido em baixo, a linha do horizonte e duas faixas de luz cortadas em diagonal.
                drawPath(polyOf(-40f, 800f, 420f, 720f, 760f, 850f, 1300f, 700f, 1300f, 1300f, -40f, 1300f), mat.side.copy(alpha = .5f))
                drawPath(polyOf(-40f, 772f, 420f, 692f, 760f, 822f, 1300f, 672f, 1300f, 704f, 760f, 854f, 420f, 724f, -40f, 804f), Color.White.copy(alpha = .7f))
                drawPath(polyOf(330f, 180f, 450f, 285f, 270f, 690f, 130f, 715f), Color.White.copy(alpha = .6f))
                drawPath(polyOf(530f, 350f, 580f, 420f, 430f, 690f, 365f, 690f), Color.White.copy(alpha = .6f))
                drawPath(polyOf(930f, 380f, 1080f, 310f, 960f, 740f, 850f, 770f), Color.White.copy(alpha = .4f))
            }
            if (shine != null) withTransform({ translate(shine * 1254f - 300f, 0f) }) { drawPath(polyOf(0f, 0f, 260f, 0f, 80f, 1254f, -180f, 1254f), Color.White.copy(alpha = .38f)) }
        }
        if (starMat != null) drawPath(BustStar, starMat.face)
    }
}

/** A cabeça da Olena dentro do último fogo da sequência: de ouro quando ele está aceso, de pedra quando apagado. */
internal fun DrawScope.drawFireOlena(lit: Boolean) = drawHead(if (lit) Gold else Stone, if (lit) Violet else null, null)

/** A cabeça da Olena no centro do QR code: roxa da marca, com a estrela dourada. Ocupa de 11 a 89 da área de 100. */
internal fun DrawScope.drawQrOlena() = drawHead(Violet, Gold, null)

/** O brilho parado de quatro pontas do metal polido. */
private fun DrawScope.glint(c: Offset, r: Float) {
    drawPath(pathOf(listOf(P(c.x, c.y - r), P(c.x + r * .24f, c.y - r * .24f), P(c.x + r, c.y), P(c.x + r * .24f, c.y + r * .24f), P(c.x, c.y + r), P(c.x - r * .24f, c.y + r * .24f), P(c.x - r, c.y), P(c.x - r * .24f, c.y - r * .24f))), Color(0xFFFFF0A1))
    drawPath(pathOf(listOf(P(c.x, c.y - r), P(c.x, c.y + r), P(c.x - r * .24f, c.y + r * .24f), P(c.x - r, c.y), P(c.x - r * .24f, c.y - r * .24f))), Color.White)
}

/**
 * A Olena da etapa [tier], numa área de 100 por 100, sem movimento. O material do busto muda a cada etapa; depois entram os losangos
 * turquesa das conquistas (etapas 5, 8 e 11), o pedestal com colar (7) e uma segunda estrelinha na outra orelha (10).
 */
private fun DrawScope.drawWinsOlena(tier: Int, shine: Float?) {
    val look = Cups[tier.coerceIn(0, Cups.lastIndex)]
    drawBust(look.body, look.base, if (tier == 0) null else if (look.violetStar) Violet else Gold, tier >= 7, shine, look.polished)
    if (tier >= 10) withTransform({ translate(100f, 0f); scale(-1f, 1f, Offset.Zero) }) {
        withTransform({ translate(50f - 627f * .052f, 3f); scale(.052f, .052f, Offset.Zero) }) { drawPath(BustStar, if (look.violetStar) Violet.face else Gold.face) }
    }
    if (look.polished) glint(P(21f, 14f), 9f)
    if (tier >= 5) teal(P(8f, 20f), 6f)
    if (tier >= 8) teal(P(93f, 62f), 6f)
    if (tier >= 11) teal(P(6f, 66f), 5f)
    if (tier >= 14) teal(P(94f, 24f), 5f)
    if (tier >= 20) teal(P(4f, 42f), 5f)
    if (tier >= 26) teal(P(96f, 44f), 5f)
}

/** A Olena de [tier] (de 0 a 13), com brilho que passa de tempos em tempos, estrelinhas nas etapas altas e um estouro quando a etapa sobe ([evolve] muda). */
@Composable
internal fun WinsTrophy(tier: Int, size: Dp, modifier: Modifier = Modifier, evolve: Int = 0, still: Boolean = false) {
    val reduce = LocalReduceMotion.current || still
    val idle = rememberInfiniteTransition(label = "olena-parada")
    val shine by idle.animateFloat(-.4f, 1.6f, infiniteRepeatable(tween(3600, easing = LinearEasing), RepeatMode.Restart), label = "brilho")
    val float by idle.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(2800, easing = LinearEasing)), label = "flutua")
    val pop = remember { Animatable(0f) }
    LaunchedEffect(evolve) {
        if (evolve > 0 && !reduce) {
            pop.snapTo(0f)
            pop.animateTo(1f, tween(1100, easing = LinearEasing))
        }
    }
    val locked = tier == 0
    Canvas(modifier.size(size).semantics { contentDescription = if (locked) "Olena das vitórias, ainda apagada" else "Olena das vitórias, etapa $tier" }) {
        val u = this.size.width / 100f
        val t = pop.value
        val scale = if (reduce || t == 0f) 1f else 1f + .35f * sin(t * PI.toFloat()) * (1f - t * .2f)
        // O anel que se abre quando a Olena evolui.
        if (!reduce && t > 0f && t < 1f) drawCircle(Color(0xFFFACC15).copy(alpha = (1f - t) * .8f), this.size.width * (.3f + .7f * t) / 2f, this.size.center, style = Stroke(5f * u * (1f - t)))
        val bob = if (reduce || locked) 0f else sin(float) * 2f
        withTransform({
            translate(0f, bob * u)
            scale(scale, scale, Offset(this.size.width / 2f, this.size.height / 2f))
            scale(u, u, Offset(0f, 0f))
        }) { drawWinsOlena(tier, if (reduce || locked) null else shine) }
        // Estrelinhas piscando nas etapas altas.
        if (!reduce && tier >= 5) for (i in 0 until 3) {
            val phase = (sin(float * 2f + i * 2.1f) + 1f) / 2f
            val c = Offset((16f + i * 34f) * u, (6f + (i % 2) * 10f) * u)
            val s = 5f * u * phase
            drawPath(pathOf(listOf(Offset(c.x, c.y - s), Offset(c.x + s * .4f, c.y), Offset(c.x, c.y + s), Offset(c.x - s * .4f, c.y))), Color(0xFFFFF0A1).copy(alpha = phase))
            drawPath(pathOf(listOf(Offset(c.x - s, c.y), Offset(c.x, c.y - s * .4f), Offset(c.x + s, c.y), Offset(c.x, c.y + s * .4f))), Color(0xFFFFF0A1).copy(alpha = phase))
        }
    }
}

// --- o rank: a peça de xadrez do rank, no mesmo desenho, em um material por rank, sobre o pedestal

/** O material de cada rank e quantos losangos turquesa ele leva. */
private class RankLook(val mat: Mat, val diamonds: Int)


private val RankLooks = listOf(
    RankLook(Bronze, 0),   // peão
    RankLook(Silver, 0),   // cavalo
    RankLook(Gold, 1),     // bispo
    RankLook(Emerald, 1),  // torre
    RankLook(Sapphire, 2), // dama
    RankLook(Ruby, 2),     // rei
    RankLook(Diamond, 3),  // grande mestre
)
private val LockedRank = RankLook(Stone, 0)

/** A silhueta da peça do rank [id] (0 peão, 1 cavalo, 2 bispo, 3 torre, 4 dama, 5 e 6 rei), na área de 100 por 68 acima do pedestal. */
private fun rankPiece(id: Int): Path = when (id) {
    0 -> Path().apply {
        addPath(pathOf((0 until 8).map { polar(P(50f, 19f), -67.5f + it * 45f, 14f) }))
        addPath(polyOf(35f, 33f, 65f, 33f, 63f, 39f, 37f, 39f))
        addPath(polyOf(40f, 39f, 60f, 39f, 68f, 61f, 32f, 61f))
        addPath(polyOf(27f, 61f, 73f, 61f, 73f, 68f, 27f, 68f))
    }
    1 -> polyOf(28f, 68f, 30f, 58f, 38f, 50f, 36f, 41f, 26f, 40f, 21f, 33f, 30f, 23f, 35f, 11f, 40f, 2f, 46f, 10f, 55f, 9f, 66f, 18f, 73f, 36f, 74f, 56f, 72f, 68f)
    2 -> Path().apply {
        addPath(polyOf(50f, 3f, 62f, 16f, 62f, 31f, 56f, 36f, 44f, 36f, 38f, 31f, 38f, 16f))
        addPath(polyOf(34f, 36f, 66f, 36f, 62f, 42f, 38f, 42f))
        addPath(polyOf(40f, 42f, 60f, 42f, 68f, 61f, 32f, 61f))
        addPath(polyOf(27f, 61f, 73f, 61f, 73f, 68f, 27f, 68f))
    }
    3 -> polyOf(28f, 8f, 39f, 8f, 39f, 15f, 45f, 15f, 45f, 8f, 55f, 8f, 55f, 15f, 61f, 15f, 61f, 8f, 72f, 8f, 72f, 28f, 65f, 33f, 68f, 58f, 74f, 62f, 74f, 68f, 26f, 68f, 26f, 62f, 32f, 58f, 35f, 33f, 28f, 28f)
    4 -> polyOf(24f, 9f, 33f, 27f, 41f, 6f, 50f, 25f, 59f, 6f, 67f, 27f, 76f, 9f, 72f, 41f, 65f, 46f, 69f, 61f, 75f, 65f, 75f, 68f, 25f, 68f, 25f, 65f, 31f, 61f, 35f, 46f, 28f, 41f)
    else -> Path().apply {
        addPath(polyOf(47f, 1f, 53f, 1f, 53f, 7f, 59f, 7f, 59f, 12f, 53f, 12f, 53f, 18f, 47f, 18f, 47f, 12f, 41f, 12f, 41f, 7f, 47f, 7f))
        addPath(polyOf(36f, 18f, 64f, 18f, 71f, 36f, 63f, 43f, 67f, 60f, 74f, 64f, 74f, 68f, 26f, 68f, 26f, 64f, 33f, 60f, 37f, 43f, 29f, 36f))
    }
}

/**
 * A peça do rank no desenho original do app: um corpo grosso dividido ao meio na vertical (esquerda clara, direita escura), com a
 * espessura embaixo, sobre o pedestal. O material muda a cada rank e os losangos turquesa do app crescem junto. Rank ainda não
 * alcançado fica cinza.
 */
internal fun DrawScope.drawRankShield(rank: ChessRank, locked: Boolean) {
    val id = rank.id.coerceIn(0, RankLooks.lastIndex)
    val look = if (locked) LockedRank else RankLooks[id]
    withTransform({ scale(size.width / 100f, size.height / 100f, Offset.Zero) }) {
        pedestal(if (locked) Stone else Violet, false)
        slab(rankPiece(id), look.mat, 5f)
        if (!locked) {
            val spots = listOf(P(8f, 20f), P(93f, 62f), P(6f, 66f))
            for (i in 0 until look.diamonds) teal(spots[i], 6f)
        }
    }
}

/** A peça do rank, sobre o pedestal. */
@Composable
internal fun RankShield(rank: ChessRank, size: Dp, modifier: Modifier = Modifier, locked: Boolean = false) {
    Box(modifier.size(size).semantics { contentDescription = "${rank.name}, rank de xadrez${if (locked) ", ainda bloqueado" else ""}" }) {
        Canvas(Modifier.fillMaxSize()) { drawRankShield(rank, locked) }
    }
}

/** Um número que sobe (ou desce) contando de [from] até [to], para o Elo e o XP do fim da partida. */
@Composable
internal fun countingValue(from: Int, to: Int, millis: Int = 1100, delayMillis: Int = 400): Int {
    val reduce = LocalReduceMotion.current
    var shown by remember(from, to) { mutableIntStateOf(if (reduce) to else from) }
    val progress = remember(from, to) { Animatable(0f) }
    LaunchedEffect(from, to) {
        if (reduce || from == to) { shown = to; return@LaunchedEffect }
        kotlinx.coroutines.delay(delayMillis.toLong())
        progress.animateTo(1f, tween(millis, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { shown = from + ((to - from) * value).toInt() }
        shown = to
    }
    return shown
}

/**
 * O fim da partida com a Olena, animado: o Elo conta até o novo valor com uma seta verde (subiu) ou vermelha (caiu), o XP estoura
 * a estrela ao somar, e, se o rank mudou, o escudo novo aparece com uma etiqueta.
 */
@Composable
internal fun ResultTally(eloBefore: Int, eloAfter: Int, xp: Int, modifier: Modifier = Modifier) {
    val colors = OlenaTheme.colors
    val delta = eloAfter - eloBefore
    val up = delta >= 0
    val shownElo = countingValue(eloBefore, eloAfter)
    val shownXp = countingValue(0, xp, millis = 800, delayMillis = 900)
    val rankBefore = ChessRanks.of(eloBefore)
    val rankAfter = ChessRanks.of(eloAfter)
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RankShield(if (rankAfter.id != rankBefore.id) rankAfter else rankBefore, 56.dp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Lettering("elo $shownElo", Color(0xFF6D28D9), Color(0x226D28D9), 28.dp, Modifier.width((("elo $shownElo").length * 17 + 6).dp), Alignment.CenterStart)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Canvas(Modifier.size(16.dp)) {
                        val tone = if (up) Color(0xFF1FA463) else Color(0xFFE23D55)
                        if (up) drawPath(poly(8f * density, 1f * density, 15f * density, 12f * density, 1f * density, 12f * density), tone)
                        else drawPath(poly(1f * density, 3f * density, 15f * density, 3f * density, 8f * density, 15f * density), tone)
                    }
                    Lettering("${if (up) "+" else "-"}${abs(delta)}", if (up) Color(0xFF1FA463) else Color(0xFFE23D55), Color(0x22000000), 20.dp, Modifier.width((abs(delta).toString().length * 12 + 16).dp), Alignment.CenterStart)
                }
            }
            Spacer(Modifier.width(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                XpIcon(34.dp, burst = if (shownXp == xp && xp > 0) 1 else 0)
                Lettering("+$shownXp", Color(0xFFB45309), Color(0x33B45309), 24.dp, Modifier.width((("+$shownXp").length * 14 + 8).dp), Alignment.CenterStart)
            }
        }
        if (rankAfter.id != rankBefore.id) Lettering(if (rankAfter.id > rankBefore.id) "novo rank ${rankAfter.name.lowercase()}" else "rank ${rankAfter.name.lowercase()}", if (rankAfter.id > rankBefore.id) Color(0xFF1FA463) else colors.muted, Color(0x22000000), 22.dp, Modifier.fillMaxWidth().height(22.dp), Alignment.Center)
    }
}

/** A Olena da etapa [tier] numa área quadrada, sem movimento: para os cards de compartilhar. */
internal fun DrawScope.drawOlenaTier(tier: Int) {
    withTransform({ scale(size.width / 100f, size.height / 100f, Offset.Zero) }) { drawWinsOlena(tier, null) }
}

/**
 * A medalha do pódio do ranking global, uma para cada posição e cada uma com o seu desenho e a sua cor: o primeiro lugar é uma estrela
 * dourada, o segundo um hexágono de prata e o terceiro um octógono de bronze, com o número em letras de papel.
 */
@Composable
internal fun PodiumMedal(position: Int, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size).semantics { contentDescription = "$position° lugar" }) {
        withTransform({ scale(this.size.width / 100f, this.size.height / 100f, Offset.Zero) }) {
            val c = Offset(50f, 48f)
            val (mat, ink) = when (position) {
                1 -> Gold to Color(0xFF4C1D95)
                2 -> Silver to Color(0xFF2E3446)
                else -> Bronze to Color(0xFF4A2410)
            }
            when (position) {
                1 -> {
                    // Estrela de cinco pontas grossa, com uma faixa em V embaixo.
                    slab(pathOf(listOf(P(38f, 78f), P(50f, 70f), P(62f, 78f), P(62f, 98f), P(50f, 91f), P(38f, 98f))), Violet, 2f)
                    slab(pathOf((0 until 10).map { polar(c, -90f + it * 36f, if (it % 2 == 0) 46f else 24f) }), mat, 5f)
                }
                2 -> {
                    slab(pathOf(listOf(P(40f, 74f), P(50f, 68f), P(60f, 74f), P(60f, 96f), P(50f, 90f), P(40f, 96f))), Sapphire, 2f)
                    slab(pathOf((0 until 6).map { polar(c, -90f + it * 60f, 42f) }), mat, 5f)
                }
                else -> {
                    slab(pathOf(listOf(P(40f, 74f), P(50f, 68f), P(60f, 74f), P(60f, 96f), P(50f, 90f), P(40f, 96f))), Emerald, 2f)
                    slab(pathOf((0 until 8).map { polar(c, -67.5f + it * 45f, 40f) }), mat, 5f)
                }
            }
            if (position == 1) teal(P(86f, 14f), 5f)
            if (position == 2) teal(P(88f, 18f), 4.5f)
            val digit = position.toString()[0]
            val h = 30f
            val w = h * 66f / 98f
            drawPaperDigit(digit, c.x - w / 2f, c.y - h / 2f, h, GlyphColors(ink, ink.copy(alpha = .5f)))
        }
    }
}

// --- as camadas de um troféu, soltas, para a apresentação de troféu novo (ChessTrophyShow.kt)

/** As cores do material de um troféu. */
internal class TrophyInk(val lit: Color, val face: Color, val side: Color, val deep: Color)

private fun trophyMat(trophy: EarnedTrophy): Mat = when (trophy) {
    is EarnedTrophy.Rank -> RankLooks[trophy.rank.id.coerceIn(0, RankLooks.lastIndex)].mat
    is EarnedTrophy.Wins -> Cups[trophy.tier.coerceIn(0, Cups.lastIndex)].body
    is EarnedTrophy.Olena -> Cups[trophy.tier.coerceIn(0, Cups.lastIndex)].body
}

private fun tierOf(trophy: EarnedTrophy): Int = when (trophy) {
    is EarnedTrophy.Rank -> 0
    is EarnedTrophy.Wins -> trophy.tier
    is EarnedTrophy.Olena -> trophy.tier
}.coerceIn(0, Cups.lastIndex)

internal fun trophyInk(trophy: EarnedTrophy): TrophyInk = trophyMat(trophy).let { TrophyInk(it.lit, it.face, it.side, it.deep) }

internal fun DrawScope.trophyBase(trophy: EarnedTrophy) {
    if (trophy is EarnedTrophy.Rank) pedestal(Violet, false) else {
        val look = Cups[tierOf(trophy)]
        pedestal(look.base, tierOf(trophy) >= 7)
        if (look.polished) polishedCollar(look.body)
    }
}

/** O corpo sem pedestal e sem enfeites; [stone] desenha a versão ainda de pedra. */
internal fun DrawScope.trophyBody(trophy: EarnedTrophy, stone: Boolean) {
    val mat = if (stone) Stone else trophyMat(trophy)
    if (trophy is EarnedTrophy.Rank) slab(rankPiece(trophy.rank.id), mat, 5f) else drawHead(mat, null, null, polished = !stone && Cups[tierOf(trophy)].polished)
}

/** A peça de outro rank em uma cor só, para os vultos do Grande mestre e da dama. */
internal fun DrawScope.ghostPiece(id: Int, color: Color) = drawPath(rankPiece(id), color)

/** Os vértices da cabeça da Olena na área de 100 por 100. */
internal val OlenaOutline: List<Offset> = listOf(
    269f, 136f, 522f, 348f, 604f, 455f, 797f, 489f, 861f, 431f, 1173f, 294f, 1254f, 521f, 1254f, 545f, 1200f, 840f, 1254f, 1011f,
    1040f, 1254f, 231f, 1254f, 104f, 1112f, 0f, 867f, 0f, 778f, 56f, 604f, 86f, 464f,
).chunked(2).map { (x, y) -> Offset(50f + (x - 627f) * .052f, 3f + y * .052f) }

internal fun trophyBodyPath(trophy: EarnedTrophy): Path = if (trophy is EarnedTrophy.Rank) rankPiece(trophy.rank.id) else pathOf(OlenaOutline)

/** Onde fica cada enfeite do troféu, na ordem em que eles entram: primeiro as estrelas das orelhas, depois os losangos. */
internal fun trophyExtras(trophy: EarnedTrophy): List<Offset> {
    if (trophy is EarnedTrophy.Rank) return listOf(P(8f, 20f), P(93f, 62f), P(6f, 66f)).take(RankLooks[trophy.rank.id.coerceIn(0, RankLooks.lastIndex)].diamonds)
    val tier = tierOf(trophy)
    val stars = if (tier >= 10) listOf(P(75.6f, 33f), P(24.4f, 33f)) else listOf(P(75.6f, 33f))
    val teals = listOf(5 to P(8f, 20f), 8 to P(93f, 62f), 11 to P(6f, 66f), 14 to P(94f, 24f), 20 to P(4f, 42f), 26 to P(96f, 44f))
    return stars + teals.filter { tier >= it.first }.map { it.second }
}

/** O enfeite [index] de [trophyExtras], crescido até [grow] (1 é o tamanho final). */
internal fun DrawScope.trophyExtra(trophy: EarnedTrophy, index: Int, grow: Float) {
    val at = trophyExtras(trophy)[index]
    val tier = tierOf(trophy)
    val stars = if (trophy is EarnedTrophy.Rank) 0 else if (tier >= 10) 2 else 1
    if (index >= stars) { teal(at, 6f * grow); return }
    val color = if (Cups[tier].violetStar) Violet.face else Gold.face
    withTransform({ scale(if (index == 1) -grow else grow, grow, at); translate(if (index == 1) at.x - 75.6f else 0f, 0f) }) {
        withTransform({ translate(50f - 627f * .052f, 3f); scale(.052f, .052f, Offset.Zero) }) { drawPath(BustStar, color) }
    }
}

/**
 * O fundo do card da Olena [tier]: a parede e os raios, claros e na cor do material dela. As de corpo roxo ou escuro ganham dourado, para
 * se destacarem.
 */
internal fun olenaGlow(tier: Int): Pair<Color, Color> {
    val mat = Cups[tier.coerceIn(0, Cups.lastIndex)].body
    fun pale(color: Color, k: Float) = androidx.compose.ui.graphics.lerp(Color(0xFFFFF9EF), color, k)
    val warm = mat === Violet || mat === Obsidian || mat === Onyx || mat === Cobalt || mat === Magenta
    val tone = if (warm) Gold.face else if (mat === Pearl || mat === Stone) Sapphire.lit else mat.face
    return pale(tone, .34f) to pale(tone, .56f)
}

/** A estrela dourada do app, solta, para os cards. */
internal fun DrawScope.cardStar(at: Offset, r: Float) = goldStar(at, r)
