package olenastudy.app.domain.math

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * Movimento das ilhas animadas: as funções puras de src/domain/place-rig.ts e
 * src/domain/island-motion.ts, com as mesmas contas. O recorte das partes não roda no app: ele vem
 * pronto de scripts/android/export-place-sprites.mjs, que executa o código da web.
 */
object PlaceMotion {
    const val CYCLE_SECONDS = 6.0
    private const val TAU = PI * 2

    /** Onda de um eixo: `amp` em pixels da arte (ou radianos, ou fração de escala). */
    data class Wave(val amp: Double, val oneSided: Boolean = false, val shift: Double = 0.0)

    data class Motion(
        val period: Double,
        val phase: Double,
        val dx: Wave? = null,
        val dy: Wave? = null,
        val rot: Wave? = null,
        val scaleX: Wave? = null,
        val scaleY: Wave? = null,
    )

    data class Pose(val dx: Double, val dy: Double, val rot: Double, val sx: Double, val sy: Double)

    data class Piece(
        val period: Double,
        val phase: Double,
        val offsetX: Double,
        val amplitudeX: Double,
        val offsetY: Double,
        val amplitudeY: Double,
        val scale: Double,
    )

    data class Spark(val x: Double, val y: Double, val radius: Double, val phase: Double, val period: Double, val part: Int)

    data class Mote(val x: Double, val y: Double, val size: Double, val phase: Double, val sway: Double, val rise: Double)

    data class MoteState(val x: Double, val y: Double, val alpha: Double)

    data class GroupPose(val bob: Double, val rotation: Double, val scale: Double)

    private fun waveValue(wave: Wave?, turns: Double): Double {
        if (wave == null) return 0.0
        val angle = TAU * (turns + wave.shift)
        val unit = if (wave.oneSided) (1 - cos(angle)) / 2 else sin(angle)
        return wave.amp * unit
    }

    /** partPose: pose da parte no instante [t] (s), com o envelope [k] de 0 a 1. */
    fun partPose(motion: Motion, t: Double, k: Double = 1.0): Pose {
        val turns = t / motion.period + motion.phase
        return Pose(
            dx = k * waveValue(motion.dx, turns),
            dy = k * waveValue(motion.dy, turns),
            rot = k * waveValue(motion.rot, turns),
            sx = 1 + k * waveValue(motion.scaleX, turns),
            sy = 1 + k * waveValue(motion.scaleY, turns),
        )
    }

    /** movePoint: onde um pixel da arte vai parar com uma pose. */
    fun movePoint(pose: Pose, pivotX: Double, pivotY: Double, x: Double, y: Double): Pair<Double, Double> {
        val ux = (x - pivotX) * pose.sx
        val uy = (y - pivotY) * pose.sy
        val c = cos(pose.rot)
        val s = sin(pose.rot)
        return (pivotX + pose.dx + ux * c - uy * s) to (pivotY + pose.dy + ux * s + uy * c)
    }

    /** pieceOffset: deslocamento da peça solta, já multiplicado pelo envelope. */
    fun pieceOffset(piece: Piece, t: Double, k: Double = 1.0): Pair<Double, Double> {
        val angle = TAU * t / piece.period + piece.phase
        return k * piece.scale * (piece.offsetX + piece.amplitudeX * sin(angle + 1.3)) to
            k * piece.scale * (piece.offsetY + piece.amplitudeY * sin(angle))
    }

    fun groupPose(t: Double, k: Double = 1.0) = GroupPose(
        bob = -9 * k * sin(TAU * t / CYCLE_SECONDS),
        rotation = 0.0035 * k * sin(TAU * t / CYCLE_SECONDS + 1.2),
        scale = 1 + 0.004 * k * sin(TAU * t / 3),
    )

    /** `groupDelta` da web: quanto o ponto (x, y) da arte, em pixels da arte, anda quando a ilha inteira balança (pivô em 50% e 87,5%). */
    fun groupDelta(t: Double, k: Double, size: Double, x: Double, y: Double): Pair<Double, Double> {
        val pose = groupPose(t, k)
        val unit = size / 800
        val cx = size * 0.5
        val cy = size * 0.875
        val rx = (x - cx) * pose.scale
        val ry = (y - cy) * pose.scale
        val c = cos(pose.rotation)
        val s = sin(pose.rotation)
        return Pair(cx + rx * c - ry * s - x, cy + rx * s + ry * c + pose.bob * unit - y)
    }

    /** Pulso do brilho dourado, de 0 a 1, a cada 3 s. */
    fun glowPulse(t: Double): Double = 0.5 - 0.5 * cos(TAU * t / 3)

    /** Progresso do reflexo de luz (0 a 1) ou nulo fora da janela em que ele passa. */
    fun sweepProgress(t: Double): Double? {
        val u = ((t % CYCLE_SECONDS) + CYCLE_SECONDS) % CYCLE_SECONDS / CYCLE_SECONDS
        val start = 0.5
        val end = 0.78
        if (u <= start || u >= end) return null
        val k = (u - start) / (end - start)
        return k * k * (3 - 2 * k)
    }

    fun sparkIntensity(spark: Spark, t: Double): Double = max(0.0, sin(TAU * (t / spark.period + spark.phase))).pow(8)

    fun moteState(mote: Mote, t: Double): MoteState {
        val u = (((t / CYCLE_SECONDS + mote.phase) % 1) + 1) % 1
        return MoteState(
            x = mote.x + mote.sway * sin(TAU * (u * 1.5 + mote.phase)),
            y = mote.y - mote.rise * u,
            alpha = sin(PI * u).pow(1.4) * 0.95,
        )
    }

    /** Envelope que sobe em 0,7 s quando a ilha fica ativa e desce em 0,45 s quando sai. */
    fun stepEnvelope(current: Double, active: Boolean, deltaSeconds: Double): Double {
        val target = if (active) 1.0 else 0.0
        val rate = if (active) 1 / 0.7 else 1 / 0.45
        val next = current + sign(target - current) * rate * deltaSeconds
        return if (abs(target - next) < rate * deltaSeconds) target else max(0.0, min(1.0, next))
    }
}
