package olenastudy.app.domain.english

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Porte dos testes da web (`english-speech-audio.test.ts`). */
class EnglishSpeechAudioTest {
    private val rate = EnglishSpeechAudio.SAMPLE_RATE

    private fun capture(lead: Double, tone: Double, tail: Double, amplitude: Double, dc: Double = 0.0, noise: Double = 0.0): FloatArray {
        val out = FloatArray(Math.round((lead + tone + tail) * rate).toInt())
        var seed = 7L
        fun random(): Double { seed = (seed * 1664525 + 1013904223) and 0xFFFFFFFFL; return (seed / 4294967296.0 - 0.5) * 2 }
        for (n in out.indices) {
            val t = n.toDouble() / rate
            val speaking = t >= lead && t < lead + tone
            out[n] = (dc + noise * random() + if (speaking) amplitude * sin(2 * PI * 220 * (t - lead)) else 0.0).toFloat()
        }
        return out
    }

    private fun peak(x: FloatArray) = x.maxOfOrNull { abs(it) } ?: 0f

    @Test fun cuts_the_silence_around_the_voice_keeping_a_short_margin_and_padding() {
        val input = capture(0.9, 1.2, 1.0, 0.3, noise = 0.002)
        val out = EnglishSpeechAudio.prepare(input)
        val seconds = out.size.toDouble() / rate
        assertTrue(seconds > 1.2 + 0.56 + 0.6 - 0.1)
        assertTrue(seconds < 1.2 + 0.56 + 0.6 + 0.1)
        assertTrue(out.size < input.size * 0.8)
    }

    @Test fun raises_a_quiet_phone_recording_without_exceeding_full_scale() {
        val out = EnglishSpeechAudio.prepare(capture(0.5, 1.0, 1.0, 0.03, noise = 0.0005))
        assertTrue(peak(out) > 0.85f)
        assertTrue(peak(out) <= 0.9f + 1e-6f)
    }

    @Test fun limits_the_gain_so_background_noise_is_never_turned_into_speech() {
        val out = EnglishSpeechAudio.prepare(capture(0.5, 1.0, 1.0, 0.004, noise = 0.0002))
        assertTrue(peak(out) <= 0.004f * 1.1f * 31.6f)
        assertTrue(peak(out) < 0.9f)
    }

    @Test fun a_loud_recording_is_not_louder_and_a_constant_offset_is_removed() {
        val out = EnglishSpeechAudio.prepare(capture(0.4, 1.0, 0.6, 0.95, dc = 0.02))
        assertTrue(peak(out) <= 0.9f + 1e-6f)
        assertTrue(abs(out.average()) < 0.01)
    }

    @Test fun silence_and_tiny_inputs_come_back_as_copies() {
        val silence = FloatArray(rate)
        val out = EnglishSpeechAudio.prepare(silence)
        assertNotSame(silence, out)
        assertTrue(out.size == silence.size && peak(out) == 0f)
        val tiny = floatArrayOf(0.1f, 0.2f, 0.3f)
        val copy = EnglishSpeechAudio.prepare(tiny)
        assertNotSame(tiny, copy)
        assertArrayEquals(tiny, copy, 0f)
    }

    @Test fun does_not_modify_the_captured_buffer() {
        val input = capture(0.6, 0.8, 0.8, 0.2)
        val before = input.copyOf()
        EnglishSpeechAudio.prepare(input)
        assertArrayEquals(before, input, 0f)
    }

    @Test fun keeps_a_quiet_opening_word_before_a_much_louder_remainder() {
        val input = FloatArray(rate * 3)
        for (n in 8000 until 16000) input[n] = (0.006 * sin(2 * PI * 210 * n / rate)).toFloat()
        for (n in 20000 until 36000) input[n] = (0.3 * sin(2 * PI * 210 * n / rate)).toFloat()
        val out = EnglishSpeechAudio.prepare(input)
        val firstVoice = out.indexOfFirst { abs(it) > 0.01f }
        // 300 ms de silêncio, 280 ms de margem e então a palavra baixa: o começo dela precisa sobreviver.
        assertTrue(firstVoice >= 0 && firstVoice.toDouble() / rate < 0.65)
        assertTrue(out.size.toDouble() / rate > 2.6)
    }
}
