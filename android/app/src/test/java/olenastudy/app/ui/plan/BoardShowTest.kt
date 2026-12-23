package olenastudy.app.ui.plan

import android.graphics.BitmapFactory
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.ImageIO
import javax.sound.sampled.AudioFileFormat
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import kotlin.math.abs
import kotlin.math.sin
import olenastudy.app.domain.chess.ChessTempo
import olenastudy.app.domain.chess.Move
import olenastudy.app.domain.chess.Position
import olenastudy.app.domain.chess.Sq
import olenastudy.app.sound.ChessSounds
import olenastudy.app.sound.CueSynth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/** O tabuleiro em movimento: poses, sons e, com BOARD_FRAMES apontando uma pasta, os quadros e o áudio de cada cena. */
class BoardShowTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false))

    private val sprites by lazy { (1..6).flatMap { listOf(it, -it) }.associateWith { BitmapFactory.decodeResource(paparazzi.context.resources, pieceSprite(it)).asImageBitmap() } }

    private fun tempos() = sequence {
        for (type in 1..6) for (squares in 1..7) for (capture in listOf(false, true)) for (dropped in listOf(false, true)) yield(ChessTempo(type, squares, capture, dropped, false))
    }

    @Test fun toda_peca_sai_da_casa_dela_e_pousa_certinha_na_outra() {
        for (tempo in tempos()) for (victim in 1..6) {
            val a = flightPose(tempo, 1f, 6f, 4f, 3f, 0f, victim)
            assertEquals("${tempo.type}", 1f, a.x, .02f); assertEquals(6f, a.y, .02f)
            val b = flightPose(tempo, 1f, 6f, 4f, 3f, (if (tempo.capture) tempo.burst else tempo.arrive) + 1000f, victim)
            assertEquals(PiecePose(4f, 3f), b)
        }
    }

    @Test fun quem_captura_bate_no_topo_da_vitima_sem_pulo_na_emenda() {
        for (tempo in tempos().filter { it.capture }) {
            val before = flightPose(tempo, 1f, 6f, 4f, 3f, tempo.arrive - .1f, -3)
            val at = flightPose(tempo, 1f, 6f, 4f, 3f, tempo.arrive.toFloat(), -3)
            assertEquals("${tempo.type}", pieceTop(3), at.lift, .01f)
            assertEquals("${tempo.type}", at.lift, before.lift, .02f)
            assertTrue(crushed(tempo, tempo.burst.toFloat()) == 1f && crushed(tempo, tempo.arrive.toFloat()) == 0f)
        }
    }

    @Test fun cada_par_de_captura_tem_o_seu_som_e_ele_cobre_a_queda_dos_cacos() {
        val sounds = (1..6).flatMap { a -> (1..6).map { v -> ChessTempo(a, 2, true, false, false).let { it to ChessSounds.capture(it, v) } } }
        assertEquals(36, sounds.map { it.second.contentHashCode() }.toSet().size)
        sounds.forEach { (tempo, pcm) -> assertTrue(pcm.size * 1000L / CueSynth.SAMPLE_RATE > tempo.burst + 1000) }
        // A batida mais forte cai no aperto ou no estouro, nunca antes.
        sounds.forEach { (tempo, pcm) -> val loudest = pcm.indices.maxBy { abs(pcm[it].toInt()) } * 1000L / CueSynth.SAMPLE_RATE; assertTrue("${tempo.type}: $loudest de ${tempo.arrive}", loudest in tempo.arrive - 5..tempo.burst + 120) }
        assertEquals(6, (1..6).map { ChessSounds.move(ChessTempo(it, 2, false, false, false)).contentHashCode() }.toSet().size)
    }

    /** Um som de captura morre: o último terço tem bem menos força que o estouro. Vidro e sino somando toques já viraram um zumbido aqui. */
    @Test fun nenhuma_captura_fica_zumbindo() {
        for (a in 1..6) for (v in 1..6) {
            val tempo = ChessTempo(a, 2, true, false, false)
            val pcm = ChessSounds.capture(tempo, v)
            fun power(from: Int, to: Int) = kotlin.math.sqrt((from until to).sumOf { pcm[it].toDouble() * pcm[it] } / (to - from))
            val at = tempo.burst * CueSynth.SAMPLE_RATE / 1000
            val left = power(at + CueSynth.SAMPLE_RATE, at + CueSynth.SAMPLE_RATE * 5 / 4) / power(at, at + CueSynth.SAMPLE_RATE / 5)
            // A coroa do rei ainda rola nessa hora, por isso a folga.
            assertTrue("$a sobre $v: $left", left < .2)
        }
    }

    private inner class Stage(fen: String, val width: Int) {
        var board = Position.fromFen(fen).board
        val motion = BoardMotion().apply { cell = width / 8f }
        var selected = -1; var selectMs = 0f; var targets = emptySet<Int>()
        fun draw(): IntArray {
            val image = ImageBitmap(width, width)
            val d = width / 393f
            CanvasDrawScope().draw(Density(d), LayoutDirection.Ltr, Canvas(image), Size(width.toFloat(), width.toFloat())) {
                drawRect(Color(0xFFFFF9EF))
                drawBoardScene(BoardLook(board, false, selected, selectMs, targets, null, -1, null, 0f, 1f, 0f, 1f, false), motion, sprites, d)
            }
            return IntArray(width * width).also { image.asAndroidBitmap().getPixels(it, 0, width, 0, 0, width, width) }
        }
    }

    private class Scene(val name: String, val fen: String, val move: String, val drag: Boolean = false)

    private val scenes = listOf(
        Scene("peao-esmaga-cavalo", "r1bqkb1r/pppp1ppp/2n5/3np3/2P5/5N2/PP1PPPPP/RNBQKB1R w - - 0 1", "c4d5"),
        Scene("cavalo-esmaga-peao", "r1bqkb1r/pppp1ppp/2n2n2/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w - - 0 1", "f3e5"),
        Scene("bispo-esmaga-cavalo", "r1bqkb1r/pppp1ppp/2n2n2/1B2p3/4P3/5N2/PPPP1PPP/RNBQK2R w - - 0 1", "b5c6"),
        Scene("torre-esmaga-dama", "4k3/ppp2ppp/8/3q4/8/8/PPP2PPP/3RK3 w - - 0 1", "d1d5"),
        Scene("dama-esmaga-torre", "4k3/ppp2ppp/8/r7/8/2N5/PPP2PPP/3QK2r w - - 0 1", "d1h1"),
        Scene("rei-esmaga-bispo", "4k3/ppp2ppp/8/8/3b4/3K4/PPP2PPP/8 w - - 0 1", "d3d4"),
        Scene("lances-sem-captura", "r3k2r/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w - - 0 1", "e2e4 g1f3 f1c4 e1g1 f1e1 d1e2"),
        Scene("arrastar-e-esmagar", "r1bqkb1r/pppp1ppp/2n2n2/4p3/2B1P3/8/PPPP1PPP/RNBQK1NR w - - 0 1", "c4f7", drag = true),
    )

    @Test fun toda_cena_desenha_do_comeco_ao_fim() {
        for (scene in scenes) film(scene, 120, 9) { _, _ -> }
    }

    /** Roda a cena a [fps] quadros por segundo e devolve o áudio dela. */
    private fun film(scene: Scene, width: Int, fps: Int, frame: (Int, IntArray) -> Unit): IntArray {
        val stage = Stage(scene.fen, width)
        val cues = mutableListOf<Pair<Float, ShortArray>>()
        var clock = 0f
        var n = 0
        fun roll(ms: Float, set: (Float) -> Unit) { val from = clock; while (n * 1000f / fps < from + ms) { set(n * 1000f / fps - from); frame(n, stage.draw()); n++ }; clock += ms }
        val moves = scene.move.split(" ").map { Move(Sq.parse(it.take(2)), Sq.parse(it.drop(2))) }
        roll(250f) {}
        for (move in moves) {
            val m = stage.motion
            // Os destinos vêm do motor quando a peça já pode andar ali; senão, só a casa do lance.
            stage.targets = setOf(move.to); stage.selected = move.from
            var release: Offset? = null
            roll(if (moves.size > 1) 650f else 1000f) { stage.selectMs = it }
            if (scene.drag) {
                val a = m.squareTopLeft(move.from); val b = m.squareTopLeft(move.to)
                var visited = false
                var last = a
                roll(1700f) { t ->
                    val k = (t / 1500f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
                    val p = a + (b - a) * k + Offset(sin(k * 6.28f) * width * .12f, 0f)
                    m.swing += (((p.x - last.x) / m.cell * fps * 3.4f).coerceIn(-26f, 26f) - m.swing) * .3f
                    last = p; m.dragMs = t
                    val hover = if (k > .86f) move.to else -1
                    if (hover >= 0 && !visited) { visited = true; cues += clock + t to ChessSounds.catch(3, 0) }
                    m.drag = Drag(stage.board[move.from], move.from, p, hover)
                }
                release = last; m.drag = null
            }
            stage.selected = -1; stage.targets = emptySet()
            val plan = planMove(stage.board, move)
            val tempo = tempoOf(plan, release != null)
            cues += clock to if (tempo.capture) ChessSounds.capture(tempo, abs(plan.victim)) else ChessSounds.move(tempo)
            val before = stage.board
            val after = before.copyOf().also { b -> if (plan.victimSquare >= 0) b[plan.victimSquare] = 0; plan.slides.forEach { b[it.from] = 0 }; plan.slides.forEach { b[it.to] = it.piece } }
            roll(tempo.total + if (moves.size > 1) 450f else 1500f) { t -> m.showAt(before, move, t, release); stage.board = if (t < tempo.total) before else after }
            m.act = null; m.after = null; stage.board = after
        }
        val mix = IntArray((clock / 1000f * CueSynth.SAMPLE_RATE).toInt())
        for ((at, pcm) in cues) { val from = (at / 1000f * CueSynth.SAMPLE_RATE).toInt(); pcm.forEachIndexed { i, v -> if (from + i < mix.size) mix[from + i] += v.toInt() } }
        return mix
    }

    @Test fun grava_os_quadros() {
        val out = System.getenv("BOARD_FRAMES")
        assumeTrue(out != null)
        val w = 540
        scenes.filter { System.getenv("BOARD_ONLY")?.let { o -> o in it.name } ?: true }.forEach { scene ->
            val dir = File(out, scene.name).apply { mkdirs() }
            val soundOnly = System.getenv("BOARD_SOUND") == "1"
            val mix = film(scene, if (soundOnly) 16 else w, 60) { i, pixels ->
                if (soundOnly) return@film
                val image = BufferedImage(w, w, BufferedImage.TYPE_INT_RGB)
                image.setRGB(0, 0, w, w, pixels, 0, w)
                ImageIO.write(image, "bmp", File(dir, "%04d.bmp".format(i)))
            }
            val bytes = ByteArray(mix.size * 2)
            mix.forEachIndexed { i, v -> val s = v.coerceIn(-32768, 32767); bytes[i * 2] = s.toByte(); bytes[i * 2 + 1] = (s shr 8).toByte() }
            AudioSystem.write(AudioInputStream(ByteArrayInputStream(bytes), AudioFormat(CueSynth.SAMPLE_RATE.toFloat(), 16, 1, true, false), mix.size.toLong()), AudioFileFormat.Type.WAVE, File(dir, "som.wav"))
        }
    }
}
