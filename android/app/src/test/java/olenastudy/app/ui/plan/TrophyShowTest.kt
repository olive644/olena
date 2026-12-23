package olenastudy.app.ui.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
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
import olenastudy.app.domain.chess.ChessRanks
import olenastudy.app.domain.chess.OlenaXpTiers
import olenastudy.app.domain.chess.TrophyShow
import olenastudy.app.sound.CueSynth
import olenastudy.app.sound.TrophySounds
import olenastudy.app.ui.OlenaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/** A apresentação de troféu novo: quadros parados, sons e, com TROPHY_FRAMES apontando uma pasta, os quadros e o áudio de cada cena. */
class TrophyShowTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false))

    private val all: List<EarnedTrophy> = ChessRanks.all.map { EarnedTrophy.Rank(it) } + (1..OlenaXpTiers.thresholds.size).map { EarnedTrophy.Olena(it) }

    private fun frame(trophy: EarnedTrophy, t: Float, exit: Float, w: Int, h: Int): IntArray {
        val image = ImageBitmap(w, h)
        val (title, name, _) = trophyWords(trophy)
        CanvasDrawScope().draw(Density(w / 393f), LayoutDirection.Ltr, Canvas(image), Size(w.toFloat(), h.toFloat())) { drawTrophyShow(trophy, t, exit, title, name) }
        return IntArray(w * h).also { image.asAndroidBitmap().getPixels(it, 0, w, 0, 0, w, h) }
    }

    private fun sound(trophy: EarnedTrophy): ShortArray {
        val extras = trophyExtras(trophy).size
        return if (trophy is EarnedTrophy.Rank) TrophySounds.rank(trophy.rank.id, extras) else TrophySounds.olena((trophy as EarnedTrophy.Olena).tier, extras)
    }

    @Test fun todo_trofeu_desenha_do_comeco_ao_fim_e_some_na_despedida() {
        for (trophy in all) {
            for (t in listOf(0f, .2f, .6f, 1f, trophyHit(trophy), trophyHit(trophy) + .3f)) frame(trophy, t, 0f, 90, 195)
            assertTrue("$trophy", frame(trophy, trophySettled(trophy), 0f, 90, 195).any { it ushr 24 > 200 })
            assertTrue("$trophy", frame(trophy, trophySettled(trophy), 1f, 90, 195).all { it ushr 24 == 0 })
        }
    }

    @Test fun cada_trofeu_tem_o_seu_som_e_ele_dura_mais_que_a_chegada() {
        val sounds = all.map { sound(it) }
        assertEquals(all.size, sounds.map { it.contentHashCode() }.toSet().size)
        all.zip(sounds).forEach { (trophy, pcm) -> assertTrue("$trophy", pcm.size / CueSynth.SAMPLE_RATE.toFloat() > trophyHit(trophy) + 1.5f) }
    }

    @Test fun as_28_olenas_nascem_de_algum_jeito() = assertEquals(5, (1..28).map { TrophyShow.birth(it) }.toSet().size)

    @Test fun cartela_das_olenas() {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = false) {
                Column(Modifier.background(OlenaTheme.colors.page).size(393.dp, 820.dp).padding(8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    (17..28).chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth()) {
                            row.forEach { tier ->
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    WinsTrophy(tier, 118.dp, still = true)
                                    Lettering(OlenaTierNames[tier - 1], OlenaTheme.colors.text, OlenaTheme.colors.muted.copy(alpha = .3f), 22.dp, Modifier.fillMaxWidth(), Alignment.Center)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test fun cena_final_com_texto_e_botao() {
        paparazzi.snapshot { OlenaTheme(darkTheme = false) { Box(Modifier.size(393.dp, 852.dp)) { TrophyEarnedContent(EarnedTrophy.Olena(27), { 3.2f }, { 0f }) {} } } }
    }

    @Test fun grava_os_quadros() {
        val out = System.getenv("TROPHY_FRAMES")
        assumeTrue(out != null)
        val w = 432
        val h = 936
        val picks: List<EarnedTrophy> = ChessRanks.all.map { EarnedTrophy.Rank(it) } + listOf(3, 10, 17, 28, 27).map { EarnedTrophy.Olena(it) }
        picks.forEachIndexed { n, trophy ->
            val dir = File(out, "%02d".format(n)).apply { mkdirs() }
            val stay = trophyHit(trophy) + 2.1f
            // TROPHY_SOUND=1 regrava só o áudio, sobre quadros já prontos.
            val soundOnly = System.getenv("TROPHY_SOUND") == "1"
            val frames = ((stay + TrophyShow.EXIT + .15f) * 30).toInt()
            if (!soundOnly) for (i in 0 until frames) {
                val t = i / 30f
                val pixels = frame(trophy, t, ((t - stay) / TrophyShow.EXIT).coerceIn(0f, 1f), w, h)
                val image = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
                // Por baixo da cena, o creme da tela do app.
                for (p in pixels.indices) {
                    val a = pixels[p] ushr 24
                    fun mix(shift: Int, under: Int) = (((pixels[p] shr shift) and 255) * a + under * (255 - a)) / 255
                    pixels[p] = (mix(16, 255) shl 16) or (mix(8, 249) shl 8) or mix(0, 239)
                }
                image.setRGB(0, 0, w, h, pixels, 0, w)
                ImageIO.write(image, "png", File(dir, "%04d.png".format(i)))
            }
            val mix = IntArray(frames * CueSynth.SAMPLE_RATE / 30)
            sound(trophy).forEachIndexed { i, v -> if (i < mix.size) mix[i] += v.toInt() }
            val from = (stay * CueSynth.SAMPLE_RATE).toInt()
            TrophySounds.shelve().forEachIndexed { i, v -> if (from + i < mix.size) mix[from + i] += v.toInt() }
            val bytes = ByteArray(mix.size * 2)
            mix.forEachIndexed { i, v -> val s = v.coerceIn(-32768, 32767); bytes[i * 2] = s.toByte(); bytes[i * 2 + 1] = (s shr 8).toByte() }
            val format = AudioFormat(CueSynth.SAMPLE_RATE.toFloat(), 16, 1, true, false)
            AudioSystem.write(AudioInputStream(ByteArrayInputStream(bytes), format, mix.size.toLong()), AudioFileFormat.Type.WAVE, File(dir, "som.wav"))
        }
    }
}
