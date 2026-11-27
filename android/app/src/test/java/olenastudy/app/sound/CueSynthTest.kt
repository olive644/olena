package olenastudy.app.sound

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CueSynthTest {
    @Test
    fun `as notas de cada efeito sao as do site`() {
        assertEquals(listOf(659, 784, 1046, 1319), Cue.CardReveal.frequencies.toList())
        assertEquals(listOf(587, 740, 880), Cue.AchievementCommon.frequencies.toList())
        assertEquals(listOf(494, 659, 988, 1319), Cue.AchievementUncommon.frequencies.toList())
        assertEquals(listOf(392, 587, 784, 1175, 1568, 2093), Cue.AchievementRare.frequencies.toList())
        assertEquals(listOf(880, 1175, 1568), Cue.AchievementPlace.frequencies.toList())
    }

    @Test
    fun `o ganho segue as rampas exponenciais do site`() {
        assertEquals(0.001, CueSynth.gain(0.0), 1e-9)
        assertEquals(0.28, CueSynth.gain(0.012), 1e-9)
        assertEquals(0.001, CueSynth.gain(0.24), 1e-9)
        assertEquals(0.001, CueSynth.gain(0.25), 1e-9)
        assertEquals(0.0, CueSynth.gain(0.2501), 1e-12)
        assertEquals(0.0, CueSynth.gain(-0.01), 1e-12)
        // Entre o pico e o fim a queda é monotônica.
        var before = CueSynth.gain(0.012)
        for (i in 1..50) {
            val now = CueSynth.gain(0.012 + i * 0.0045)
            assertTrue(now <= before)
            before = now
        }
    }

    @Test
    fun `a duracao e a ultima nota mais o fim dela`() {
        assertEquals(3 * 0.09 + 0.25, CueSynth.durationSeconds(Cue.CardReveal), 1e-9)
        assertEquals(5 * 0.09 + 0.25, CueSynth.durationSeconds(Cue.AchievementRare), 1e-9)
        Cue.entries.forEach {
            val samples = CueSynth.render(it)
            assertEquals(Math.round(CueSynth.durationSeconds(it) * CueSynth.SAMPLE_RATE).toInt(), samples.size)
        }
    }

    @Test
    fun `a onda triangular tem as frequencias e a amplitude esperadas`() {
        assertEquals(0.0, CueSynth.triangle(440, 0.0), 1e-9)
        assertEquals(1.0, CueSynth.triangle(440, 1.0 / (440 * 4)), 1e-9)
        assertEquals(-1.0, CueSynth.triangle(440, 3.0 / (440 * 4)), 1e-9)
    }

    @Test
    fun `nenhum efeito estoura o PCM e todos tem som`() {
        Cue.entries.forEach {
            val peak = CueSynth.peak(CueSynth.render(it))
            assertTrue("$it sem som", peak > 0.05)
            assertTrue("$it estourou", peak <= 1.0)
        }
    }

    @Test
    fun `a renderizacao e determinista e comeca e termina em silencio`() {
        val a = CueSynth.render(Cue.AchievementPlace)
        val b = CueSynth.render(Cue.AchievementPlace)
        assertTrue(a.contentEquals(b))
        assertTrue(kotlin.math.abs(a.first().toInt()) < 40)
        assertTrue(kotlin.math.abs(a.last().toInt()) < 40)
    }
}
