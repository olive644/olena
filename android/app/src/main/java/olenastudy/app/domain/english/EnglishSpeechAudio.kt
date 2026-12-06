package olenastudy.app.domain.english

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Preparo do áudio capturado antes do Whisper (porte de `english-speech-audio.ts`). O modelo foi treinado com fala em
 * volume normal e sem longos silêncios: celular com volume baixo, ruído antes da fala e o silêncio do fim pioram a
 * transcrição (inclusive o "Thank you." inventado). Só cortamos as pontas sem voz e ajustamos o ganho. O áudio
 * continua em memória, no aparelho.
 */
object EnglishSpeechAudio {
    const val SAMPLE_RATE = 16_000
    private const val FRAME = 320 // 20 ms
    private const val MARGIN = 14 // quadros mantidos antes e depois da voz (280 ms)
    private const val PAD = 4800 // 300 ms de silêncio nas duas pontas
    private const val MAX_GAIN = 31.6f // +30 dB, para não transformar ruído de fundo em fala
    private const val TARGET_PEAK = 0.9f

    private fun percentile(sorted: FloatArray, p: Double) = sorted[min(sorted.size - 1, (sorted.size * p).toInt())]

    private class Voice(val mean: Float, val first: Int, val last: Int, val frames: Int)

    /** Onde há voz: quadros de 20 ms acima de um limiar que acompanha o ruído de fundo. Nulo se não houver. */
    private fun voice(input: FloatArray): Voice? {
        val frames = input.size / FRAME
        if (frames < 4) return null
        var sum = 0.0
        for (sample in input) sum += sample
        val mean = (sum / input.size).toFloat()
        val energy = FloatArray(frames)
        for (f in 0 until frames) {
            var squares = 0.0
            for (n in f * FRAME until (f + 1) * FRAME) {
                val d = input[n] - mean
                squares += d * d
            }
            energy[f] = sqrt(squares / FRAME).toFloat()
        }
        val sorted = energy.sortedArray()
        val floor = percentile(sorted, 0.15)
        val loud = percentile(sorted, 0.95)
        val threshold = max(max(floor * 3, loud * 0.01f), 1e-4f)
        val first = energy.indexOfFirst { it > threshold }
        if (first < 0) return null
        var last = first
        for (f in frames - 1 downTo first + 1) {
            if (energy[f] > threshold) { last = f; break }
        }
        return Voice(mean, first, last, frames)
    }

    /** Há alguma fala no trecho? Silêncio puro não vai ao modelo (o Whisper inventaria texto). */
    fun hasVoice(input: FloatArray) = voice(input) != null

    /** Devolve uma cópia sem desvio contínuo, sem silêncio nas pontas e com o volume normalizado. */
    fun prepare(input: FloatArray): FloatArray {
        val v = voice(input) ?: return input.copyOf()
        val from = max(0, v.first - MARGIN) * FRAME
        val to = min(v.frames, v.last + 1 + MARGIN) * FRAME
        var peak = 1e-9f
        for (n in from until to) peak = max(peak, abs(input[n] - v.mean))
        val gain = min(TARGET_PEAK / peak, MAX_GAIN)
        val output = FloatArray(PAD + (to - from) + PAD)
        for (n in from until to) output[PAD + n - from] = ((input[n] - v.mean) * gain).coerceIn(-1f, 1f)
        return output
    }
}
