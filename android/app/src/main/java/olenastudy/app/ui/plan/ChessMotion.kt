package olenastudy.app.ui.plan

import olenastudy.app.domain.chess.ChessTempo
import olenastudy.app.domain.chess.Move
import olenastudy.app.domain.chess.Piece
import olenastudy.app.domain.chess.Sq
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// A parte pura do movimento do tabuleiro: o que anda num lance, a pose de cada peça em cada instante e a física dos cacos. Fica fora do
// Compose para poder ser testada: um quadro é sempre uma função do tempo, sem estado escondido.

/** Uma peça que anda de uma casa a outra durante um lance. */
internal data class Slide(val piece: Int, val from: Int, val to: Int)

/** O que se move num lance: as peças que andam (o roque move duas) e a peça que sai quebrada, se houver. */
internal class MovePlan(val slides: List<Slide>, val victimSquare: Int, val victim: Int)

/** Lê o lance sobre o tabuleiro de antes dele: roque move a torre junto e en passant quebra o peão de outra casa. */
internal fun planMove(board: IntArray, move: Move): MovePlan {
    val piece = board[move.from]
    val type = abs(piece)
    val slides = mutableListOf(Slide(piece, move.from, move.to))
    var victimSquare = -1
    if (type == Piece.KING && abs(move.to - move.from) == 2) {
        val rank = Sq.rank(move.from)
        val kingSide = move.to > move.from
        val rookFrom = Sq.of(if (kingSide) 7 else 0, rank)
        val rookTo = Sq.of(if (kingSide) 5 else 3, rank)
        slides += Slide(board[rookFrom], rookFrom, rookTo)
    } else if (type == Piece.PAWN && Sq.file(move.from) != Sq.file(move.to) && board[move.to] == 0) {
        victimSquare = Sq.of(Sq.file(move.to), Sq.rank(move.from))
    } else if (board[move.to] != 0) {
        victimSquare = move.to
    }
    return MovePlan(slides, victimSquare, if (victimSquare >= 0) board[victimSquare] else 0)
}

/** O ritmo de um lance já lido; [dropped] é quando a peça foi solta pelo dedo, já perto da casa. */
internal fun tempoOf(plan: MovePlan, dropped: Boolean): ChessTempo {
    val s = plan.slides.first()
    val squares = max(abs(Sq.file(s.to) - Sq.file(s.from)), abs(Sq.rank(s.to) - Sq.rank(s.from)))
    return ChessTempo(abs(s.piece).coerceIn(1, 6), squares.coerceAtLeast(1), plan.victimSquare >= 0, dropped, plan.slides.size > 1)
}

/**
 * Como uma peça está num instante: [x] e [y] são o deslocamento em casas, [lift] a altura do pé dela acima do tabuleiro (em casas),
 * [rot] a inclinação em graus com o pé fixo, [sx] e [sy] o quanto estica ou achata. [sx] negativo é a peça vista de costas (girando).
 */
internal data class PiecePose(val x: Float = 0f, val y: Float = 0f, val lift: Float = 0f, val rot: Float = 0f, val sx: Float = 1f, val sy: Float = 1f)

internal val StillPiece = PiecePose()

private const val Tau = 2f * PI.toFloat()
private fun seg(t: Float, a: Float, b: Float) = ((t - a) / (b - a)).coerceIn(0f, 1f)
private fun smooth(x: Float) = x * x * (3f - 2f * x)
private fun out(x: Float) = 1f - (1f - x).pow(3)
private fun noise(n: Double): Float = (abs(sin(n * 127.1) * 43758.5453) % 1.0).toFloat()

/** A altura do topo da peça [type], em casas: é onde o pé de quem esmaga encosta. */
internal fun pieceTop(type: Int): Float = when (type) { 1 -> .5f; 4 -> .62f; 6 -> .8f; else -> .7f }

/**
 * A pose de quem anda, [ms] depois do começo, indo de [fx],[fy] a [tx],[ty] (em casas). Cada peça tem o seu jeito: o peão pula casa por
 * casa, o cavalo empina e salta em L, o bispo se inclina e corta, a torre arrasta aos trancos, a dama gira e o rei anda gingando. Quem
 * captura sobe, paira sobre a vítima ([victim]) e cai em cima dela.
 */
internal fun flightPose(tempo: ChessTempo, fx: Float, fy: Float, tx: Float, ty: Float, ms: Float, victim: Int): PiecePose {
    val type = tempo.type
    val dir = if (tx >= fx) 1f else -1f
    if (ms >= tempo.arrive) {
        if (!tempo.capture) return settlePose(type, ms - tempo.arrive, false, dir).let { it.copy(x = tx, y = ty) }
        // O esmagamento: o pé está no topo da vítima e desce com ela.
        val left = 1f - crushed(tempo, ms)
        val lift = pieceTop(abs(victim)) * left
        if (ms < tempo.burst) {
            val press = sin(seg(ms, tempo.arrive.toFloat(), tempo.burst.toFloat()) * PI.toFloat())
            val turn = if (type == 5) cos(Tau * (1f - left)) else 1f
            val shove = if (type == 6) sin(ms * .12f) * 1.6f else if (type == 2) dir * 7f * press else 0f
            return PiecePose(tx, ty, lift, shove, turn * (1f + .06f * press), 1f - .1f * press)
        }
        return settlePose(type, ms - tempo.burst, true, dir).let { it.copy(x = tx, y = ty) }
    }
    val u = (ms / tempo.arrive).coerceIn(0f, 1f)
    val arc = sin(PI.toFloat() * u)
    if (tempo.capture) {
        val along = smooth(seg(u, if (tempo.dropped) 0f else .1f, .66f))
        val height = when (type) { 2 -> 1.35f; 4 -> 1.5f; 6 -> 1.05f; 1 -> 1.0f; else -> 1.2f }
        val rise = out(seg(u, .06f, .56f))
        val fall = seg(u, .74f, 1f).pow(2.4f)
        val top = pieceTop(abs(victim))
        val lift = height * rise + (top - height * rise) * fall
        val crouch = if (tempo.dropped) 0f else sin(PI.toFloat() * seg(u, 0f, .14f)) * .16f
        val stretch = .1f * sin(PI.toFloat() * seg(u, .74f, 1f))
        val x = fx + (tx - fx) * along
        val y = fy + (ty - fy) * along
        return when (type) {
            // O cavalo empina no alto e desce com as patas da frente.
            2 -> PiecePose(x, y, lift, dir * (-20f * sin(PI.toFloat() * seg(u, .1f, .78f)) + 16f * fall), 1f, 1f - crouch + stretch)
            3 -> PiecePose(x, y, lift, dir * (18f * rise * (1f - fall)), 1f - stretch * .5f, 1f - crouch + stretch)
            // A dama sobe girando e acelera na queda.
            5 -> { val spin = cos(Tau * 2f * (.45f * rise * smooth(seg(u, 0f, .74f)) + .55f * seg(u, 0f, 1f) * seg(u, 0f, 1f)).let { min(1f, it) }); PiecePose(x, y, lift, 0f, spin, 1f - crouch + stretch) }
            4 -> PiecePose(x, y, lift, dir * -5f * rise * (1f - fall), 1f, 1f - crouch + stretch * .6f)
            6 -> PiecePose(x, y, lift, dir * 6f * sin(Tau * seg(u, .1f, .74f)), 1f, 1f - crouch)
            else -> PiecePose(x, y, lift, dir * 10f * sin(PI.toFloat() * seg(u, .1f, .9f)), 1f, 1f - crouch + stretch)
        }
    }
    if (tempo.dropped) { val e = out(u); return PiecePose(fx + (tx - fx) * e, fy + (ty - fy) * e, .16f * (1f - u * u), 0f) }
    return when (type) {
        1 -> {
            val step = min(tempo.hops - 1, floor(u * tempo.hops).toInt())
            val k = u * tempo.hops - step
            val along = (step + smooth(seg(k, .12f, 1f))) / tempo.hops
            val hop = sin(PI.toFloat() * seg(k, .12f, 1f))
            val crouch = sin(PI.toFloat() * seg(k, 0f, .24f)) * .16f
            PiecePose(fx + (tx - fx) * along, fy + (ty - fy) * along, .24f * hop, (if (step % 2 == 0) 7f else -7f) * hop, 1f + crouch * .5f, 1f - crouch + .07f * hop)
        }
        2 -> {
            val crouch = sin(PI.toFloat() * seg(u, 0f, .2f)) * .15f
            val k = smooth(seg(u, .13f, 1f))
            // Primeiro as duas casas, depois a do lado: a curva passa pelo canto do L.
            val tall = abs(ty - fy) > abs(tx - fx)
            val cx = if (tall) fx else tx
            val cy = if (tall) ty else fy
            val a = (1f - k) * (1f - k); val b = 2f * k * (1f - k); val c = k * k
            val fly = sin(PI.toFloat() * seg(u, .13f, 1f))
            PiecePose(a * fx + b * cx + c * tx, a * fy + b * cy + c * ty, 1.05f * fly, dir * (-20f * sin(PI.toFloat() * seg(u, .05f, .6f)) + 17f * sin(PI.toFloat() * seg(u, .5f, 1f))), 1f, 1f - crouch + .06f * fly)
        }
        3 -> { val e = smooth(smooth(u)); PiecePose(fx + (tx - fx) * e, fy + (ty - fy) * e, .03f * arc, dir * 13f * arc, 1f, 1f) }
        4 -> {
            // Aos trancos: ela gruda e solta, duas vezes por casa.
            val teeth = tempo.squares * 2f
            val base = smooth(u)
            val s = base * teeth
            val e = base * .45f + .55f * min(teeth, floor(s) + smooth(s - floor(s))) / teeth
            PiecePose(fx + (tx - fx) * e, fy + (ty - fy) * e, 0f, dir * (-3.5f * seg(u, 0f, .15f) * (1f - seg(u, .7f, 1f)) + sin(s * Tau) * .9f), 1f, 1f)
        }
        5 -> {
            val e = smooth(u)
            val spins = if (tempo.squares >= 4) 2f else 1f
            PiecePose(fx + (tx - fx) * e, fy + (ty - fy) * e, .14f * arc, dir * 4f * arc, cos(Tau * spins * smooth(u)), 1f + .04f * arc)
        }
        else -> { val e = smooth(u); PiecePose(fx + (tx - fx) * e, fy + (ty - fy) * e, .09f * abs(sin(Tau * u)), 8f * sin(Tau * u), 1f, 1f) }
    }
}

/** A torre do roque: espera o rei sair e salta por cima dele. */
internal fun castlePose(tempo: ChessTempo, fx: Float, tx: Float, y: Float, ms: Float): PiecePose {
    val u = seg(ms, tempo.castleStart.toFloat(), tempo.castleLand.toFloat())
    val k = smooth(seg(u, .16f, 1f))
    val crouch = sin(PI.toFloat() * seg(u, 0f, .24f)) * .14f
    return PiecePose(fx + (tx - fx) * k, y, 1.1f * sin(PI.toFloat() * seg(u, .16f, 1f)), 0f, 1f + crouch * .4f, 1f - crouch)
}

/** Quanto da vítima já foi achatado (de 0 a 1) aos [ms]: resiste um pouco e cede de uma vez. */
internal fun crushed(tempo: ChessTempo, ms: Float): Float = seg(ms, tempo.arrive.toFloat(), tempo.burst.toFloat()).pow(1.7f)

/** O balanço de quem acabou de pousar, que morre sozinho: o bispo oscila como pêndulo, a torre para seca, a dama dobra os joelhos. */
internal fun settlePose(type: Int, ms: Float, capture: Boolean, dir: Float): PiecePose {
    if (ms > 900f) return StillPiece
    val a = if (capture) 1.7f else 1f
    fun ring(tau: Float, period: Float) = exp(-ms / tau) * cos(ms / period * Tau)
    return when (type) {
        1 -> { val s = ring(95f, 190f); PiecePose(sx = 1f + .1f * a * s, sy = 1f - .15f * a * s) }
        2 -> { val s = ring(130f, 210f); PiecePose(lift = .06f * a * exp(-ms / 120f) * abs(sin(ms / 90f * PI.toFloat())), rot = dir * 6f * a * s, sy = 1f - .08f * a * exp(-ms / 60f)) }
        3 -> PiecePose(rot = dir * 7f * a * exp(-ms / 210f) * sin(ms / 330f * Tau + .6f), sy = 1f - .06f * a * exp(-ms / 70f))
        4 -> PiecePose(rot = dir * 2.4f * a * exp(-ms / 70f), sx = 1f + .06f * a * exp(-ms / 55f), sy = 1f - .1f * a * exp(-ms / 55f))
        5 -> { val s = ring(150f, 260f); PiecePose(rot = dir * 3f * a * exp(-ms / 160f) * sin(ms / 240f * Tau), sx = 1f + .05f * a * s, sy = 1f - .1f * a * s) }
        else -> { val s = ring(190f, 340f); PiecePose(rot = dir * 2.2f * a * exp(-ms / 200f) * sin(ms / 340f * Tau), sx = 1f + .05f * a * s, sy = 1f - .08f * a * s) }
    }
}

/**
 * A peça escolhida, [ms] depois do toque. Ela se apresenta (o peão dá pulinhos, o cavalo empina, o bispo faz reverência, a torre se
 * desprende tremendo, a dama dá uma volta, o rei se ergue devagar) e depois espera no ar, cada uma com a sua mania.
 */
internal fun selectPose(type: Int, ms: Float): PiecePose {
    val up = seg(ms, 0f, if (type == 6) 430f else 200f)
    val spring = if (type == 6 || type == 4) smooth(up) else 1f - exp(-ms / 80f) * cos(ms / 190f * Tau)
    fun every(period: Float, long: Float, wait: Float = 700f): Float = if (ms < wait) 0f else (((ms - wait) % period) / long).let { if (it < 1f) sin(PI.toFloat() * it) else 0f }
    return when (type) {
        1 -> PiecePose(lift = .07f * spring + .17f * abs(sin(PI.toFloat() * ms / 215f)) * (1f - seg(ms, 200f, 430f)) + .08f * every(1500f, 230f), sy = 1f + .05f * spring)
        2 -> PiecePose(lift = .08f * spring, rot = -20f * sin(PI.toFloat() * seg(ms, 0f, 430f)) - 8f * every(1900f, 420f) + 3f * every(1900f, 420f, 1010f))
        3 -> PiecePose(lift = .1f * spring, rot = 17f * sin(PI.toFloat() * seg(ms, 0f, 400f)) + 3.4f * sin(ms / 1900f * Tau) * seg(ms, 400f, 900f))
        4 -> PiecePose(x = sin(ms * .11f) * .026f * (1f - seg(ms, 60f, 260f)), lift = .08f * spring + .012f * sin(ms / 2600f * Tau))
        5 -> PiecePose(lift = .12f * spring + .025f * sin(ms / 1500f * Tau), sx = cos(Tau * out(seg(ms, 0f, 560f))) * 1f, rot = 1.6f * sin(ms / 2100f * Tau) * seg(ms, 560f, 1000f))
        else -> PiecePose(lift = .1f * spring + .012f * sin(ms / 2400f * Tau), rot = 1.5f * sin(ms / 2800f * Tau) * seg(ms, 430f, 1000f), sy = 1f + .03f * spring)
    }
}

/** A vítima vendo o que vem: encolhe e treme, inclinada para longe do atacante. [fear] vai de 0 a 1. */
internal fun cowerPose(fear: Float, ms: Float, dir: Float): PiecePose =
    PiecePose(x = sin(ms * .14f) * .012f * fear, rot = dir * 5f * fear, sx = 1f + .05f * fear, sy = 1f - .13f * fear)

/** O pulo de quem está a [distance] casas de uma batida, [ms] depois dela: a onda chega depois e mais fraca nas mais longe. */
internal fun rippleLift(distance: Float, ms: Float, force: Float): Float {
    if (distance < .5f || distance > 4.6f) return 0f
    val u = (ms - distance * 34f) / 190f
    return if (u <= 0f || u >= 1f) 0f else force * .13f / distance.pow(.9f) * sin(PI.toFloat() * u)
}

/** A força da batida de cada peça, que decide o tremor, a onda e as rachaduras. */
internal fun strikeForce(type: Int): Float = when (type) { 1 -> .6f; 2 -> 1f; 3 -> .7f; 4 -> 1.6f; 5 -> 1.15f; else -> 1.35f }

/**
 * Um caco da peça. O contorno ([xs], [ys]) está em coordenadas da casa e [cx],[cy] é o centro dele. A física tem chão: [gx],[gy] é a
 * velocidade no plano do tabuleiro, [vz] a de subida e [z0] a altura de onde sai. [curl] entorta o caminho (a dama).
 */
internal class Shard(
    val xs: FloatArray, val ys: FloatArray, val cx: Float, val cy: Float,
    val gx: Float, val gy: Float, val vz: Float, val z0: Float, val spin: Float, val tumble: Float, val curl: Float,
)

internal const val ShardSectors = 8
internal const val ShardRings = 2
internal const val ShardCount = ShardSectors * ShardRings
internal const val ShatterMs = 1300f
private const val Fall = 15f

/**
 * Parte a casa de lado [c] como vidro batido em cima: raios que saem do ponto da batida e anéis irregulares, com os vértices
 * compartilhados, então os cacos montam a peça inteira. [type] é quem esmagou e [ux],[uy] de onde ele veio: o cavalo chuta para a
 * frente, o bispo fatia para os dois lados, a torre espalha rente, a dama joga em espiral, o rei faz chafariz.
 */
internal fun makeShards(c: Float, type: Int, ux: Float, uy: Float): List<Shard> {
    val px = c * .5f
    val py = c * .46f
    val angles = FloatArray(ShardSectors) { (it + .55f * (noise(it + 3.0) - .5f)) * Tau / ShardSectors }
    fun vertex(sector: Int, ring: Int): Pair<Float, Float> {
        val s = sector % ShardSectors
        if (ring == 0) return px to py
        val a = angles[s]
        val r = if (ring == 1) c * (.23f + .1f * noise(s * 3.1 + 7)) else c * .92f
        return (px + cos(a) * r) to (py + sin(a) * r)
    }
    val shards = ArrayList<Shard>(ShardCount)
    for (ring in 0 until ShardRings) for (s in 0 until ShardSectors) {
        val points = if (ring == 0) listOf(vertex(0, 0), vertex(s, 1), vertex(s + 1, 1)) else listOf(vertex(s, ring), vertex(s, ring + 1), vertex(s + 1, ring + 1), vertex(s + 1, ring))
        val xs = FloatArray(points.size) { points[it].first.coerceIn(0f, c) }
        val ys = FloatArray(points.size) { points[it].second.coerceIn(0f, c) }
        shards += thrown(xs, ys, c, shards.size, type, ux, uy)
    }
    return shards
}

/** As lasquinhas que voam junto com os cacos: triângulos pequenos de papel, nas cores da peça. */
internal fun makeChips(c: Float, type: Int, ux: Float, uy: Float): List<Shard> = List(22) { i ->
    val x = c * (.28f + .44f * noise(i * 2.3 + 60)); val y = c * (.2f + .6f * noise(i * 4.1 + 61)); val r = c * (.03f + .035f * noise(i * 1.7 + 62))
    thrown(floatArrayOf(x - r, x + r, x), floatArrayOf(y + r * .7f, y + r * .5f, y - r), c, i + 100, type, ux, uy)
}

private fun thrown(xs: FloatArray, ys: FloatArray, c: Float, i: Int, type: Int, ux: Float, uy: Float): Shard {
    val cx = xs.average().toFloat()
    val cy = ys.average().toFloat()
    val r1 = noise(i * 1.31 + 11)
    val r2 = noise(i * 2.77 + 23)
    val a = atan2(cy - c * .5f, cx - c * .5f) + (r2 - .5f) * .9f
    val speed = c * (1.1f + 1.7f * r1)
    var gx = cos(a) * speed
    var gy = sin(a) * speed
    var vz = 3.2f + 1.7f * r2
    var curl = 0f
    when (type) {
        1 -> { gx *= .75f; gy *= .75f }
        2 -> { gx = gx * .6f + ux * c * (2.4f + 2.2f * r2); gy = gy * .6f + uy * c * (2.4f + 2.2f * r2); vz = 3.4f + 2f * r1 }
        3 -> { val side = if ((cx - c * .5f) * -uy + (cy - c * .5f) * ux >= 0f) 1f else -1f; gx = gx * .4f - uy * side * c * (1.7f + 1.3f * r1); gy = gy * .4f + ux * side * c * (1.7f + 1.3f * r1); vz = 2.8f + 1.4f * r2 }
        4 -> { gx *= 1.75f; gy *= 1.75f; vz = 2.4f + 1.5f * r2 }
        5 -> { gx *= 1.25f; gy *= 1.25f; vz = 3.8f + 1.8f * r2; curl = 2.9f }
        6 -> { gx *= .7f; gy *= .7f; vz = 4.9f + 1.8f * r2 }
    }
    // Ele parte da peça já prensada, então quase rente ao tabuleiro.
    return Shard(xs, ys, cx, cy, gx, gy, vz * c, max(0f, c * .93f - cy) * .16f, (if (i % 2 == 0) 1f else -1f) * (150f + 420f * r1), 5f + 9f * r2, curl)
}

/** Onde um caco está: [x],[y] na tela, [groundY] onde a sombra dele cai, [flip] de 1 (frente) a -1 (verso), [grow] desamassando no começo. */
internal class ShardPose(val x: Float, val y: Float, val groundY: Float, val rotation: Float, val flip: Float, val alpha: Float, val grow: Float)

/** O caco [s] aos [ms] do estouro: sobe, cai, quica até três vezes, escorrega até parar e some. [c] é o lado da casa. */
internal fun shardPose(s: Shard, ms: Float, c: Float): ShardPose {
    val t = max(0f, ms) / 1000f
    val g = Fall * c
    // As batidas no chão: cada quique guarda 42% da velocidade.
    var v = s.vz
    var z = 0f
    var clock = t
    var air = (v + sqrt(v * v + 2f * g * s.z0)) / g
    var from = s.z0
    var bounces = 0
    while (clock > air && bounces < 3) { clock -= air; v = (if (bounces == 0) sqrt(s.vz * s.vz + 2f * g * s.z0) else v) * .42f; from = 0f; air = 2f * v / g; bounces++ }
    val landed = clock > air
    if (!landed) z = max(0f, from + v * clock - .5f * g * clock * clock)
    val slide = (1f - exp(-2.5f * t)) / 2.5f
    val bend = s.curl * slide
    val dx = (s.gx * cos(bend) - s.gy * sin(bend)) * slide
    val dy = (s.gx * sin(bend) + s.gy * cos(bend)) * slide * .82f
    val ground = c * .93f + dy
    val turning = (1f - exp(-3.2f * t)) / 3.2f
    val rest = seg(t, .55f, .85f)
    val fade = seg(t, .92f, ShatterMs / 1000f)
    val flip = cos(s.tumble * turning * 2.2f)
    return ShardPose(s.cx + dx, ground - z - c * .03f, ground, s.spin * turning, flip + (1f - flip) * rest, 1f - fade, .3f + .7f * seg(t, 0f, .09f))
}
