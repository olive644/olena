package olenastudy.app.ui.plan

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import olenastudy.app.domain.chess.ChessTempo
import olenastudy.app.domain.chess.Move
import olenastudy.app.domain.chess.Sq
import olenastudy.app.ui.components.drawPaperCoordinate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** A peça que o dedo carrega: o canto dela no Canvas e a casa de onde saiu. */
internal class Drag(val piece: Int, val from: Int, val position: Offset, val hover: Int)

/** Um lance em andamento: as peças que andam e de onde cada uma saiu, em casas (coluna e linha da tela). */
internal class Act(val plan: MovePlan, val tempo: ChessTempo, val starts: List<Offset>, val ends: List<Offset>)

/** O que sobra de um lance depois que a peça pousou: o balanço dela, e, numa captura, os cacos. */
internal class Aftermath(
    val square: Int, val piece: Int, val dir: Float, val squares: Int, val quiet: Boolean,
    val victimSquare: Int, val victim: Int, val shards: List<Shard>, val chips: List<Shard>,
)

/**
 * O que está em movimento no tabuleiro. A tela chama [animate] antes de aplicar o lance no motor: a posição antiga continua desenhada
 * enquanto a peça anda, e só então a nova aparece. Nada aqui decide ou aplica um lance. Tudo o que se vê é função de [actMs] e
 * [afterMs], então um quadro pode ser montado à mão com [showAt].
 */
@Stable
internal class BoardMotion(private val scope: kotlinx.coroutines.CoroutineScope? = null) {
    var origin by mutableStateOf(Offset.Zero)
    var cell by mutableFloatStateOf(0f)
    var act by mutableStateOf<Act?>(null)
    var actMs by mutableFloatStateOf(0f)
    var after by mutableStateOf<Aftermath?>(null)
    var afterMs by mutableFloatStateOf(0f)
    var plain by mutableFloatStateOf(-1f)
    var drag by mutableStateOf<Drag?>(null)
    var dragMs by mutableFloatStateOf(0f)

    /** O balanço da peça na mão, em graus: o pé fica para trás de quem puxa. */
    var swing by mutableFloatStateOf(0f)
    var refused by mutableIntStateOf(-1)
    var refusedMs by mutableFloatStateOf(0f)
    var busy by mutableStateOf(false)
        private set
    private var afterJob: kotlinx.coroutines.Job? = null

    /** Quem joga com as roxas vê o tabuleiro do lado delas. */
    var flipped by mutableStateOf(false)
    private fun column(square: Int) = if (flipped) 7 - Sq.file(square) else Sq.file(square)
    private fun row(square: Int) = if (flipped) Sq.rank(square) else 7 - Sq.rank(square)

    fun squareTopLeft(square: Int) = origin + Offset(column(square) * cell, row(square) * cell)

    /** A casa sob o ponto [p], dado em coordenadas do Canvas; -1 fora do tabuleiro. */
    fun squareAt(p: Offset): Int {
        if (cell <= 0f) return -1
        val col = ((p.x - origin.x) / cell).let { if (it < 0f) -1 else it.toInt() }
        val row = ((p.y - origin.y) / cell).let { if (it < 0f) -1 else it.toInt() }
        return if (col !in 0..7 || row !in 0..7) -1 else if (flipped) Sq.of(7 - col, row) else Sq.of(col, 7 - row)
    }

    private fun spot(square: Int) = Offset(column(square).toFloat(), row(square).toFloat())

    private fun actOf(board: IntArray, move: Move, release: Offset?): Act {
        val plan = planMove(board, move)
        val starts = plan.slides.mapIndexed { i, s -> if (i == 0 && release != null) (release - origin) / cell else spot(s.from) }
        return Act(plan, tempoOf(plan, release != null), starts, plan.slides.map { spot(it.to) })
    }

    private fun aftermathOf(act: Act): Aftermath {
        val way = act.ends[0] - spot(act.plan.slides[0].from)
        val length = max(.01f, way.getDistance())
        val dir = if (way.x >= 0f) 1f else -1f
        val type = act.tempo.type
        val broken = act.plan.victimSquare >= 0
        return Aftermath(
            act.plan.slides[0].to, act.plan.slides[0].piece, dir, act.tempo.squares, act.tempo.dropped, act.plan.victimSquare, act.plan.victim,
            if (broken) makeShards(cell, type, way.x / length, way.y / length) else emptyList(),
            if (broken) makeChips(cell, type, way.x / length, way.y / length) else emptyList(),
        )
    }

    /** Monta o quadro de [ms] do lance [move] sem animar nada: para as imagens e os vídeos de teste. */
    fun showAt(board: IntArray, move: Move, ms: Float, release: Offset? = null) {
        val shown = actOf(board, move, release)
        val end = if (shown.tempo.capture) shown.tempo.burst else shown.tempo.arrive
        act = if (ms < shown.tempo.total) shown else null
        actMs = ms
        after = if (ms >= end && ms < end + ChessTempo.AFTER) aftermathOf(shown) else null
        afterMs = ms - end
    }

    /**
     * Anima [move] sobre o tabuleiro de antes dele, no ritmo de [ChessTempo]. Com [release] a peça parte de onde o dedo a soltou. Com
     * [reduce], só uma troca de 80 ms, sem salto nem cacos.
     */
    suspend fun animate(board: IntArray, move: Move, reduce: Boolean, release: Offset? = null) {
        if (cell <= 0f) return
        val now = actOf(board, move, release)
        busy = true
        try {
            drag = null
            swing = 0f
            act = now
            if (reduce) {
                actMs = 0f
                Animatable(0f).animateTo(1f, tween(80, easing = LinearEasing)) { plain = value }
                return
            }
            actMs = 0f
            coroutineScope {
                launch { Animatable(0f).animateTo(now.tempo.total.toFloat(), tween(now.tempo.total, easing = LinearEasing)) { actMs = value } }
                launch {
                    delay((if (now.tempo.capture) now.tempo.burst else now.tempo.arrive).toLong())
                    val left = aftermathOf(now)
                    suspend fun fade() {
                        after = left
                        Animatable(0f).animateTo(ChessTempo.AFTER.toFloat(), tween(ChessTempo.AFTER, easing = LinearEasing)) { afterMs = value }
                        after = null
                    }
                    afterMs = 0f
                    val outer = scope
                    if (outer == null) fade() else { afterJob?.cancel(); afterJob = outer.launch { fade() } }
                }
            }
        } finally {
            act = null
            plain = -1f
            busy = false
        }
    }

    /** Devolve a peça arrastada à casa de origem: ela volta esticando como elástico e balança a cabeça ("não"). */
    suspend fun returnDrag(reduce: Boolean) {
        val d = drag ?: return
        busy = true
        try {
            val home = squareTopLeft(d.from)
            val start = d.position
            val far = min(1f, (home - start).getDistance() / (cell * 4f).coerceAtLeast(1f))
            Animatable(0f).animateTo(1f, tween(if (reduce) 80 else (190 + 110 * far).toInt(), easing = LinearEasing)) {
                val e = 1f - (1f - value) * (1f - value) * (1f - value)
                swing *= .86f
                drag = Drag(d.piece, d.from, start + (home - start) * e, -1)
            }
        } finally {
            drag = null
            swing = 0f
            busy = false
        }
        if (!reduce) refuse(d.from)
    }

    /** A peça de [square] nega com o corpo: não pode ir, ou não tem lance. */
    fun refuse(square: Int) {
        val outer = scope ?: return
        outer.launch {
            refused = square
            Animatable(0f).animateTo(420f, tween(420, easing = LinearEasing)) { refusedMs = value }
            if (refused == square) refused = -1
        }
    }

    /**
     * Enquanto a peça está na mão, ela pende do dedo como um peso: uma mola puxa o pé para baixo e a velocidade do dedo o deixa para
     * trás. As pesadas balançam pouco e devagar, as leves chicoteiam.
     */
    suspend fun hang() {
        val type = abs(drag?.piece ?: return)
        val stiff = when (type) { 4 -> 210f; 6 -> 150f; 3 -> 90f; 2 -> 120f; 1 -> 200f; else -> 130f }
        val reach = when (type) { 4 -> 9f; 6 -> 13f; 3 -> 26f; 2 -> 22f; 1 -> 20f; else -> 20f }
        var last = 0L
        var x = drag?.position?.x ?: 0f
        var speed = 0f
        var turn = 0f
        dragMs = 0f
        while (true) withFrameNanos { now ->
            val d = drag ?: return@withFrameNanos
            if (last == 0L) { last = now; return@withFrameNanos }
            val dt = ((now - last) / 1e9f).coerceIn(.001f, .034f)
            last = now
            dragMs += dt * 1000f
            speed += ((d.position.x - x) / dt / cell.coerceAtLeast(1f) - speed) * min(1f, dt * 16f)
            x = d.position.x
            val target = (speed * 3.4f).coerceIn(-reach, reach)
            turn += ((target - swing) * stiff - turn * sqrt(stiff) * .62f) * dt
            swing = (swing + turn * dt).coerceIn(-34f, 34f)
        }
    }

    /** Cancela tudo na hora: arraste, lance e cacos. */
    fun cancel() {
        drag = null
        swing = 0f
        afterJob?.cancel()
        after = null
        act = null
        refused = -1
    }
}

/** O que o desenho do tabuleiro precisa além do movimento: a posição, as marcas e os relógios. */
internal class BoardLook(
    val board: IntArray, val night: Boolean, val selected: Int, val selectMs: Float, val targets: Set<Int>, val last: Move?,
    val checkSquare: Int, val hint: Move?, val hintPulse: Float, val hintReveal: Float, val tremble: Float, val badge: Float, val reduce: Boolean,
)

private const val Foot = .947f

private fun lighter(b: Float) = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(b, 0f, 0f, 0f, 0f, 0f, b, 0f, 0f, 0f, 0f, 0f, b, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))

private val ShadowTint = ColorFilter.tint(Color(0xFF17151C), BlendMode.SrcIn)

private fun seg(t: Float, a: Float, b: Float) = ((t - a) / (b - a)).coerceIn(0f, 1f)

private fun DrawScope.sprite(image: ImageBitmap, topLeft: Offset, cell: Float, alpha: Float = 1f, filter: ColorFilter? = null) {
    val scale = cell / SpriteHeight
    withTransform({
        translate(topLeft.x + (cell - SpriteWidth * scale) / 2f, topLeft.y)
        scale(scale, scale, Offset.Zero)
    }) { drawImage(image, Offset.Zero, alpha = alpha, colorFilter = filter) }
}

/** A sombra no tabuleiro: a própria peça, achatada no chão. Quanto mais alta ela está, mais longe, maior e mais fraca é a sombra. */
private fun DrawScope.groundShadow(image: ImageBitmap, ground: Offset, c: Float, pose: PiecePose, strength: Float = .34f) {
    val h = pose.lift.coerceIn(0f, 1.6f)
    val foot = Offset(ground.x + c * (.5f + .12f * h), ground.y + c * (Foot + .05f * h))
    val wide = 1f + .16f * h
    withTransform({
        translate(c * .12f * h, c * .05f * h)
        rotate(pose.rot * .5f, foot)
        scale(pose.sx * wide, .3f + .05f * h, foot)
    }) { sprite(image, ground, c, (strength * (1f - .42f * h)).coerceAtLeast(.08f), ShadowTint) }
}

/** Desenha a peça na [pose], com o pé fixo como eixo. [ground] é o canto da casa (ou do ponto) onde ela está. */
private fun DrawScope.posed(image: ImageBitmap, ground: Offset, c: Float, pose: PiecePose, alpha: Float = 1f, filter: ColorFilter? = null) {
    val at = Offset(ground.x, ground.y - pose.lift * c)
    val foot = Offset(at.x + c / 2f, at.y + c * Foot)
    withTransform({ rotate(pose.rot, foot); scale(pose.sx, pose.sy, foot) }) { sprite(image, at, c, alpha, filter) }
}

/** O tabuleiro inteiro em um instante. [d] é a densidade, para os traços finos. */
internal fun DrawScope.drawBoardScene(look: BoardLook, motion: BoardMotion, sprites: Map<Int, ImageBitmap>, d: Float) {
    val c = motion.cell
    if (c <= 0f) return
    val act = motion.act
    val after = motion.after
    val afterMs = motion.afterMs
    val drag = motion.drag
    val still = look.reduce
    val hitType = after?.let { abs(it.piece) } ?: 0
    val force = if (after != null && after.victimSquare >= 0) strikeForce(hitType) else 0f
    // O tranco: o tabuleiro desce com a batida e volta, em vez de sacudir para todo lado.
    val jolt = if (after == null || still) 0f else when {
        force > 0f -> force * 5f * d * exp(-afterMs / 75f) * cos(afterMs / 58f * PI.toFloat())
        hitType == 4 -> 1.3f * d * exp(-afterMs / 60f) * cos(afterMs / 50f * PI.toFloat())
        else -> 0f
    }
    withTransform({ translate(jolt * .25f * (after?.dir ?: 0f), jolt) }) {
        for (sq in 0..63) {
            val tl = motion.squareTopLeft(sq)
            val file = Sq.file(sq)
            val rk = Sq.rank(sq)
            drawSquare(tl, c, (file + rk) % 2 == 0, look.night)
            // Como nos tabuleiros digitais: o número no canto da coluna a e a letra no canto da fileira 1, bem pequenos.
            val face = if ((file + rk) % 2 == 0) Color(0xFFFFF4D9) else Color(0xFF7C4DC4)
            val gh = c * .2f
            val gw = gh * 66f / 98f
            if (file == (if (motion.flipped) 7 else 0)) drawPaperCoordinate('1' + rk, tl.x + c * .07f, tl.y + c * .06f, gh, face)
            if (rk == (if (motion.flipped) 7 else 0)) drawPaperCoordinate('a' + file, tl.x + c - gw - c * .07f, tl.y + c - gh - c * .06f, gh, face)
        }
        for (sq in 0..63) {
            val tl = motion.squareTopLeft(sq)
            val last = look.last
            if (last != null && (sq == last.from || sq == last.to)) {
                drawRect(Color(0xFF6D28D9).copy(alpha = .10f), tl, Size(c, c))
                drawRect(Color(0xFF6D28D9).copy(alpha = .20f), tl, Size(c, c), style = Stroke(d))
            }
            val hint = look.hint
            if (hint != null && (sq == hint.from || sq == hint.to)) drawHintSquare(tl, c, d, sq == hint.to, look.hintPulse)
            if (sq == look.checkSquare) drawCheckSquare(tl, c)
            if (sq in look.targets) {
                // Os destinos abrem em leque, dos mais perto da peça para os mais longe; o que está sob ela afunda e fecha os cantos.
                val apart = if (look.selected in 0..63) max(abs(Sq.file(sq) - Sq.file(look.selected)), abs(Sq.rank(sq) - Sq.rank(look.selected))) else 0
                val k = if (still) 1f else seg(look.selectMs, 40f + apart * 34f, 210f + apart * 34f)
                val open = if (k >= 1f) 1f else 1f + 2.4f * (k - 1f) * (k - 1f) * (k - 1f) + 1.4f * (k - 1f) * (k - 1f)
                val over = drag?.hover == sq
                if (over) {
                    drawRect(Color(0xFFFACC15).copy(alpha = .3f), tl, Size(c, c))
                    drawRect(Color(0xFF4B2373).copy(alpha = .28f), tl, Size(c, c * .07f))
                    drawRect(Color(0xFF4B2373).copy(alpha = .2f), tl, Size(c * .05f, c))
                    drawRect(Color.White.copy(alpha = .4f), tl + Offset(0f, c * .95f), Size(c, c * .05f))
                }
                val s = open * if (over) .84f + .03f * sin(motion.dragMs / 90f) else 1f
                if (s > .02f) withTransform({ scale(s, s, tl + Offset(c / 2f, c / 2f)) }) { drawDestinationCorners(tl, c) }
            }
        }
        // O rastro da peça que está andando, por baixo de tudo.
        if (act != null && !still) trail(act, motion, c, d)
        if (after != null && after.victimSquare >= 0 && !still) crater(motion.squareTopLeft(after.square), c, d, force, afterMs, hitType, after, sprites, motion)

        // Os cacos que caem atrás de quem esmagou ficam atrás dele; os da frente são desenhados por último.
        if (after != null && after.victimSquare >= 0 && !still) sprites[after.victim]?.let { debris(it, motion.squareTopLeft(after.victimSquare), c, after, afterMs, true) }
        val moving = act?.plan?.slides?.map { it.from }?.toSet().orEmpty()
        val center = after?.square?.takeIf { force > 0f }
        for (sq in 0..63) {
            val piece = look.board[sq]
            if (piece == 0 || sq in moving || drag?.from == sq || act?.plan?.victimSquare == sq) continue
            // Depois do estouro o tabuleiro novo ainda pode não ter chegado: a peça que chegou é desenhada pelo lance.
            val image = sprites[piece] ?: continue
            val tl = motion.squareTopLeft(sq)
            val type = abs(piece)
            when {
                still -> sprite(image, tl, c)
                sq == motion.refused && sq != look.selected -> {
                    val k = motion.refusedMs / 420f
                    val no = sin(k * 3f * 2f * PI.toFloat()) * (1f - k)
                    posed(image, tl, c, PiecePose(x = 0f, rot = 9f * no).let { it.copy(sx = 1f - .06f * abs(no)) }, filter = null)
                }
                after != null && sq == after.square && piece == after.piece && act == null && sq != look.selected -> {
                    val pose = settlePose(type, afterMs, after.victimSquare >= 0, after.dir)
                    if (pose.lift > .01f) groundShadow(image, tl, c, pose)
                    posed(image, tl, c, pose)
                }
                sq == look.checkSquare -> posed(image, tl, c, PiecePose(rot = sin(look.tremble + 1f) * 1.8f), filter = null)
                sq == look.selected && drag == null -> {
                    val pose = selectPose(type, look.selectMs)
                    groundShadow(image, tl, c, pose, .4f)
                    val glow = 1f + .22f * (1f - seg(look.selectMs, 40f, 260f))
                    posed(image, tl + Offset(pose.x * c, 0f), c, pose, filter = if (glow > 1.01f) lighter(glow) else null)
                }
                drag?.hover == sq -> {
                    // A peça ameaçada pela que está na mão se encolhe.
                    val away = if (drag.position.x + c / 2f <= tl.x + c / 2f) 1f else -1f
                    val pose = cowerPose(1f, motion.dragMs, away)
                    posed(image, tl + Offset(pose.x * c, 0f), c, pose)
                }
                center != null -> {
                    val dx = (Sq.file(sq) - Sq.file(center)).toFloat() * if (motion.flipped) -1f else 1f
                    val dy = (Sq.rank(sq) - Sq.rank(center)).toFloat()
                    val lift = rippleLift(sqrt(dx * dx + dy * dy), afterMs, force)
                    if (lift <= 0f) sprite(image, tl, c) else { val pose = PiecePose(lift = lift, rot = lift * 28f * (if (dx >= 0f) 1f else -1f)); groundShadow(image, tl, c, pose); posed(image, tl, c, pose) }
                }
                else -> sprite(image, tl, c)
            }
        }
        if (look.selected in 0..63 && drag?.from != look.selected) {
            // Os cantos da casa escolhida chegam de fora e travam.
            val k = if (still) 1f else seg(look.selectMs, 0f, 170f)
            val s = 1f + .5f * (1f - k) * (1f - k)
            val tl = motion.squareTopLeft(look.selected)
            withTransform({ scale(s, s, tl + Offset(c / 2f, c / 2f)) }) { drawSelectionCorners(tl, c, d, .2f + .8f * k) }
        }
        if (act != null) {
            if (still) {
                val k = motion.plain.coerceIn(0f, 1f)
                sprites[act.plan.victim]?.let { sprite(it, motion.squareTopLeft(act.plan.victimSquare), c, 1f - k) }
                for (s in act.plan.slides) sprites[s.piece]?.let { sprite(it, motion.squareTopLeft(s.to), c, .6f + .4f * k) }
            } else flights(act, motion, sprites, c)
        }
        if (drag != null) sprites[drag.piece]?.let { inHand(it, drag, motion, c, still) }
        if (after != null && !still) {
            if (after.victimSquare >= 0) sprites[after.victim]?.let { debris(it, motion.squareTopLeft(after.victimSquare), c, after, afterMs, false) }
            else if (!after.quiet || hitType == 4) dust(motion.squareTopLeft(after.square), c, hitType, afterMs)
        }
        // O "!" sobre a cabeça da peça em xeque.
        if (look.checkSquare in 0..63 && act == null) {
            val tl = motion.squareTopLeft(look.checkSquare)
            drawCheckMark(tl + Offset(c * .5f, -c * .12f - c * .05f * (if (still) 0f else abs(sin(look.tremble * .5f)))), c, look.badge)
        }
        val hint = look.hint
        if (hint != null && act == null) {
            val half = Offset(c / 2f, c / 2f)
            drawHintArrow(motion.squareTopLeft(hint.from) + half, motion.squareTopLeft(hint.to) + half, c, look.hintReveal)
        }
    }
}

/** A peça na mão: alta, maior, pendurada pela cabeça, com a sombra no ponto do tabuleiro onde ela cairia. */
private fun DrawScope.inHand(image: ImageBitmap, drag: Drag, motion: BoardMotion, c: Float, still: Boolean) {
    if (still) { sprite(image, drag.position + Offset(0f, c * .1f), c, .28f, ShadowTint); sprite(image, drag.position, c); return }
    val up = seg(motion.dragMs, 0f, 150f).let { 1f - (1f - it) * (1f - it) }
    groundShadow(image, drag.position, c, PiecePose(lift = .75f * up, rot = motion.swing), .5f)
    val at = drag.position - Offset(0f, c * .24f * up)
    val grip = at + Offset(c / 2f, c * .16f)
    // Puxada depressa, ela estica no sentido do movimento.
    val pull = min(.1f, abs(motion.swing) * .004f)
    withTransform({ rotate(motion.swing, grip); scale((1f + .2f * up) * (1f - pull * .6f), (1f + .2f * up) * (1f + pull), grip) }) { sprite(image, at, c) }
}

/** Quem está andando, e a vítima debaixo dela: com medo, prensada até virar papel e, no estouro, nada. */
private fun DrawScope.flights(act: Act, motion: BoardMotion, sprites: Map<Int, ImageBitmap>, c: Float) {
    val ms = motion.actMs
    val tempo = act.tempo
    val dir = if (act.ends[0].x >= act.starts[0].x) 1f else -1f
    if (tempo.capture && ms < tempo.burst) sprites[act.plan.victim]?.let { image ->
        val tl = motion.squareTopLeft(act.plan.victimSquare)
        if (ms < tempo.arrive) {
            val pose = cowerPose(seg(ms / tempo.arrive, .25f, .6f), ms, dir)
            posed(image, tl + Offset(pose.x * c, 0f), c, pose)
        } else {
            val k = crushed(tempo, ms)
            // Prensada: perde altura e escorre para os lados, tremendo enquanto resiste.
            posed(image, tl + Offset(sin(ms * .3f) * c * .012f * (1f - k), 0f), c, PiecePose(sx = 1.05f + .5f * k, sy = .87f - .75f * k), filter = lighter(1f + .5f * k))
        }
    }
    for ((i, slide) in act.plan.slides.withIndex()) {
        val image = sprites[slide.piece] ?: continue
        val from = act.starts[i]
        val to = act.ends[i]
        val pose = if (i == 0) flightPose(tempo, from.x, from.y, to.x, to.y, ms, act.plan.victim) else castlePose(tempo, from.x, to.x, to.y, ms)
        val ground = motion.origin + Offset(pose.x * c, pose.y * c)
        groundShadow(image, ground, c, pose, .42f)
        // Solta do dedo ela ainda está grande e assenta no tamanho certo.
        val grown = if (i == 0 && tempo.dropped) 1f + .2f * (1f - seg(ms, 0f, 130f)) else 1f
        posed(image, ground, c, pose.copy(sx = pose.sx * grown, sy = pose.sy * grown), filter = if (pose.sx < 0f) lighter(.78f) else null)
    }
}

/** O que cada peça deixa no caminho: a torre, o sulco do arrasto; o bispo, o corte da lâmina; a dama, os recortes dela mesma. */
private fun DrawScope.trail(act: Act, motion: BoardMotion, c: Float, d: Float) {
    val tempo = act.tempo
    if (tempo.dropped || tempo.capture || tempo.castle) return
    val u = seg(motion.actMs, 0f, tempo.arrive.toFloat())
    val a = act.starts[0]
    val b = act.ends[0]
    val pose = flightPose(tempo, a.x, a.y, b.x, b.y, motion.actMs, 0)
    val foot = Offset(c / 2f, c * .86f)
    val from = motion.origin + Offset(a.x * c, a.y * c) + foot
    val to = motion.origin + Offset(pose.x * c, pose.y * c) + foot
    val way = to - from
    val long = way.getDistance()
    if (long < 2f) return
    val n = Offset(-way.y / long, way.x / long)
    val fade = 1f - seg(u, .72f, 1f)
    when (tempo.type) {
        3 -> {
            val w = c * .11f
            drawPath(Path().apply { moveTo(from.x, from.y); lineTo(to.x + n.x * w, to.y + n.y * w); lineTo(to.x, to.y); close() }, Color(0xFFFFFDF7).copy(alpha = .75f * fade))
            drawPath(Path().apply { moveTo(from.x, from.y); lineTo(to.x - n.x * w, to.y - n.y * w); lineTo(to.x, to.y); close() }, Color(0xFF6D28D9).copy(alpha = .4f * fade))
        }
        4 -> for (side in listOf(-1f, 1f)) {
            val shift = n * (side * c * .24f)
            drawLine(Color(0xFF4B2373).copy(alpha = .3f * fade), from + shift, to + shift, 3.2f * d)
            drawLine(Color.White.copy(alpha = .4f * fade), from + shift + Offset(0f, 2.4f * d), to + shift + Offset(0f, 2.4f * d), 1.2f * d)
        }
        5 -> {
            val gold = act.plan.slides[0].piece > 0
            for (k in 1..3) {
                val before = flightPose(tempo, a.x, a.y, b.x, b.y, motion.actMs - 46f * k, 0)
                if (motion.actMs < 46f * k) continue
                val p = motion.origin + Offset(before.x * c, before.y * c) + Offset(c / 2f, c * (.5f - before.lift))
                val r = c * (.3f - .05f * k)
                val turn = before.sx
                drawPath(Path().apply { moveTo(p.x, p.y - r); lineTo(p.x + r * .7f * turn, p.y); lineTo(p.x, p.y + r); lineTo(p.x - r * .7f * turn, p.y); close() }, (if (gold) Color(0xFFFACC15) else Color(0xFF7C3AED)).copy(alpha = (.42f - .1f * k) * fade))
            }
        }
    }
}

/** O chão da batida: a casa rachada em facetas que passam para as vizinhas e a vítima, agora um recorte chato de papel, que some. */
private fun DrawScope.crater(tl: Offset, c: Float, d: Float, force: Float, ms: Float, type: Int, after: Aftermath, sprites: Map<Int, ImageBitmap>, motion: BoardMotion) {
    val center = tl + Offset(c * .5f, c * .82f)
    val grown = 1f - (1f - seg(ms, 0f, 110f)).let { it * it }
    val fade = 1f - seg(ms, 520f, 1150f)
    if (fade > 0f) {
        // Rasgos de papel: largos na batida, em ponta na outra ponta, com a borda de baixo clara como toda dobra do app.
        val rays = 5 + (force * 2f).toInt()
        for (i in 0 until rays) {
            val seed = abs(sin((i + 1) * 12.9898f) * 43758.547f) % 1f
            val a = (i + .35f * seed) * 2f * PI.toFloat() / rays + .3f
            val u = Offset(cos(a), sin(a) * .62f)
            val n = Offset(-u.y, u.x)
            val reach = c * (.34f + .2f * force) * (.72f + .5f * seed) * grown
            val w = c * (.035f + .02f * force)
            val bend = center + u * (reach * .5f) + n * (w * 1.3f * if (i % 2 == 0) 1f else -1f)
            val tip = center + u * reach
            fun tear(shift: Offset, color: Color) = drawPath(Path().apply {
                moveTo(center.x + n.x * w + shift.x, center.y + n.y * w + shift.y); lineTo(bend.x + n.x * w * .6f + shift.x, bend.y + n.y * w * .6f + shift.y); lineTo(tip.x + shift.x, tip.y + shift.y)
                lineTo(bend.x - n.x * w * .6f + shift.x, bend.y - n.y * w * .6f + shift.y); lineTo(center.x - n.x * w + shift.x, center.y - n.y * w + shift.y); close()
            }, color)
            tear(Offset(0f, 1.4f * d), Color.White.copy(alpha = .6f * fade))
            tear(Offset.Zero, Color(0xFF4B2373).copy(alpha = .8f * fade))
        }
    }
    val flat = 1f - seg(ms, 260f, 760f)
    if (flat > 0f) sprites[after.victim]?.let { posed(it, motion.squareTopLeft(after.victimSquare), c, PiecePose(sx = 1.55f + .1f * seg(ms, 0f, 90f), sy = .12f), .85f * flat) }
    // A lâmina do bispo: o corte atravessa a casa no instante do estouro.
    if (type == 3 && ms < 170f) {
        val k = ms / 170f
        val s = after.dir
        val a = center + Offset(-s * c * 1.1f, c * .55f)
        val b = center + Offset(s * c * 1.1f, -c * 1.25f)
        val w = c * .13f * (1f - k)
        drawPath(Path().apply { moveTo(a.x, a.y); lineTo(center.x - w, center.y - c * .35f - w); lineTo(b.x, b.y); lineTo(center.x + w, center.y - c * .35f + w); close() }, Color(0xFFFFFDF7).copy(alpha = 1f - k))
    }
}

/** Os cacos da vítima com a sombra de cada um no tabuleiro, e as lasquinhas de papel. O verso do caco é papel liso e escuro. */
private fun DrawScope.debris(image: ImageBitmap, tl: Offset, c: Float, after: Aftermath, ms: Float, behind: Boolean) {
    val violet = after.victim < 0
    val tones = if (violet) listOf(Color(0xFF7C3AED), Color(0xFFC5A4EF), Color(0xFF4E1D9C)) else listOf(Color(0xFFFACC15), Color(0xFFFFF0A1), Color(0xFFB28C0B))
    val back = if (violet) Color(0xFF3B1A78) else Color(0xFF9A7408)
    val scale = c / SpriteHeight
    val inset = (c - SpriteWidth * scale) / 2f
    fun outline(s: Shard) = Path().apply { moveTo(s.xs[0] - s.cx, s.ys[0] - s.cy); for (i in 1 until s.xs.size) lineTo(s.xs[i] - s.cx, s.ys[i] - s.cy); close() }
    for ((i, s) in after.chips.withIndex()) {
        val p = shardPose(s, ms, c)
        if (p.alpha <= 0f || (p.groundY < c * .93f) != behind) continue
        withTransform({ translate(tl.x + p.x, tl.y + p.y); rotate(p.rotation * 1.6f, Offset.Zero); scale(p.flip * p.grow, p.grow, Offset.Zero) }) { drawPath(outline(s), if (p.flip < 0f) back else tones[i % 3], alpha = p.alpha) }
    }
    for (s in after.shards) {
        val p = shardPose(s, ms, c)
        if (p.alpha <= 0f || (p.groundY < c * .93f) != behind) continue
        val high = ((p.groundY - p.y) / c).coerceIn(0f, 1.6f)
        val path = outline(s)
        clipShard(path, tl.x + p.x + c * .08f * high, tl.y + p.groundY, p, .3f) { shadowOf(image, s, inset, scale, .26f * p.alpha * (1f - .45f * high), ShadowTint) }
        clipShard(path, tl.x + p.x, tl.y + p.y, p, 1f) {
            shadowOf(image, s, inset, scale, p.alpha, if (p.flip < 0f) ColorFilter.tint(back, BlendMode.SrcIn) else null)
        }
    }
}

private inline fun DrawScope.clipShard(path: Path, x: Float, y: Float, p: ShardPose, squash: Float, crossinline draw: DrawScope.() -> Unit) =
    withTransform({ translate(x, y); scale(1f, squash, Offset.Zero); rotate(p.rotation, Offset.Zero); scale(p.flip * p.grow, p.grow, Offset.Zero) }) { clipPath(path) { draw() } }

private fun DrawScope.shadowOf(image: ImageBitmap, s: Shard, inset: Float, scale: Float, alpha: Float, filter: ColorFilter?) =
    withTransform({ translate(-s.cx + inset, -s.cy); scale(scale, scale, Offset.Zero) }) { drawImage(image, Offset.Zero, alpha = alpha, colorFilter = filter) }

/** O pouso comum: flocos baixos de papel que saem de debaixo do pé, muitos na torre e no rei, quatro cascos no cavalo. */
private fun DrawScope.dust(tl: Offset, c: Float, type: Int, ms: Float) {
    val k = seg(ms, 0f, if (type == 4) 420f else 320f)
    if (k >= 1f) return
    val count = when (type) { 4 -> 10; 6 -> 8; 2 -> 8; 1 -> 4; else -> 6 }
    val e = 1f - (1f - k) * (1f - k)
    for (i in 0 until count) {
        val seed = abs(sin((i + 1) * 78.233f) * 43758.547f) % 1f
        val side = if (i % 2 == 0) -1f else 1f
        val reach = c * (.2f + (.16f + .26f * seed) * e)
        val p = tl + Offset(c * .5f + side * reach, c * .93f - c * (.05f + .13f * seed) * sin(PI.toFloat() * k))
        val r = c * (.03f + .035f * seed) * (1f - k)
        drawPath(Path().apply { moveTo(p.x - r, p.y + r * .6f); lineTo(p.x + r * .2f, p.y - r); lineTo(p.x + r, p.y + r * .6f); close() }, if (i % 3 == 0) Color(0xFFFFFDF7) else Color(0xFFC9B48C))
    }
}
