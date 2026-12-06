package olenastudy.app.data.english

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import olenastudy.app.domain.english.EnglishSpeechAudio
import java.util.concurrent.Executors

/** Resultado de abrir o microfone. */
enum class MicStart { Started, NoPermission, Failed }

/**
 * Prática de fala de Inglês: tudo acontece no aparelho. O áudio fica só em memória (nunca em disco nem na rede), a
 * transcrição só serve para conferir a frase e some ao trocar de questão. Esta interface existe para os testes
 * trocarem o microfone e o modelo por versões de mentira.
 */
interface EnglishSpeechEngine {
    /** A biblioteca nativa existe neste aparelho (arm64 e x86_64). Sem ela só há a alternativa de palavras. */
    val supported: Boolean

    /** O reconhecedor já está carregado na memória. */
    val loaded: Boolean

    /** Carrega o modelo que vem dentro do app, sem rede. Falso se o aparelho não suporta ou o modelo está corrompido. */
    suspend fun load(): Boolean

    fun start(): MicStart

    /** Texto do que foi dito até agora (prévia), ou vazio se ainda não há áudio novo suficiente. */
    suspend fun partial(): String

    /** Há quantos milissegundos não se ouve voz, ou -1 se ainda não houve voz nenhuma nesta gravação. */
    fun silenceMs(): Long

    /** Para o microfone e devolve o texto final. Vazio quando não houve fala. */
    suspend fun finish(): String

    /** Para tudo e descarta o áudio, sem transcrever. */
    fun cancel()

    fun release()
}

/** Whisper tiny.en (pesos dentro do app) pelo sherpa-onnx. Toda chamada ao reconhecedor passa por uma só thread (ele não é reentrante). */
class SherpaSpeechEngine(private val context: Context) : EnglishSpeechEngine {
    private val executor = Executors.newSingleThreadExecutor { Thread(it, "english-speech") }
    private val worker: CoroutineDispatcher = executor.asCoroutineDispatcher()
    private var recognizer: OfflineRecognizer? = null
    private var recorder: AudioRecord? = null
    private var captureThread: Thread? = null
    private val lock = Any()
    private var captured = FloatArray(0)
    private var size = 0
    private var lastPartialSize = 0
    private var noise = 0f
    private var voiceEnd = -1
    @Volatile private var recording = false

    override val supported: Boolean = runCatching {
        android.os.Build.SUPPORTED_ABIS.any { it == "arm64-v8a" || it == "x86_64" } && Class.forName("com.k2fsa.sherpa.onnx.OfflineRecognizer") != null
    }.getOrDefault(false)

    override val loaded: Boolean get() = recognizer != null

    override suspend fun load(): Boolean = withContext(worker) {
        if (recognizer != null) return@withContext true
        if (!supported) return@withContext false
        runCatching {
            recognizer = OfflineRecognizer(
                context.assets,
                OfflineRecognizerConfig(
                    featConfig = FeatureConfig(sampleRate = EnglishSpeechAudio.SAMPLE_RATE, featureDim = 80),
                    modelConfig = OfflineModelConfig(
                        whisper = OfflineWhisperModelConfig(encoder = "$ASSET_DIR/tiny.en-encoder.int8.onnx", decoder = "$ASSET_DIR/tiny.en-decoder.int8.onnx", language = "en", task = "transcribe"),
                        tokens = "$ASSET_DIR/tiny.en-tokens.txt",
                        numThreads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4),
                        provider = "cpu",
                    ),
                ),
            )
        }.isSuccess
    }

    @SuppressLint("MissingPermission")
    override fun start(): MicStart {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return MicStart.NoPermission
        cancel()
        return try {
            val minimum = AudioRecord.getMinBufferSize(EnglishSpeechAudio.SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            if (minimum <= 0) return MicStart.Failed
            val record = AudioRecord(
                MediaRecorder.AudioSource.MIC, EnglishSpeechAudio.SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minimum, EnglishSpeechAudio.SAMPLE_RATE),
            )
            if (record.state != AudioRecord.STATE_INITIALIZED) { record.release(); return MicStart.Failed }
            synchronized(lock) { captured = FloatArray(EnglishSpeechAudio.SAMPLE_RATE * 13); size = 0; lastPartialSize = 0; noise = 0f; voiceEnd = -1 }
            recorder = record
            recording = true
            record.startRecording()
            captureThread = Thread {
                val buffer = ShortArray(1600)
                while (recording) {
                    val n = record.read(buffer, 0, buffer.size)
                    if (n <= 0) break
                    synchronized(lock) {
                        // Captura de até 12 s (o resto do buffer só absorve o fim da última leitura).
                        if (size + n <= captured.size && size < EnglishSpeechAudio.SAMPLE_RATE * MAX_SECONDS) {
                            for (i in 0 until n) captured[size + i] = buffer[i] / 32768f
                            size += n
                            var squares = 0.0
                            for (i in 0 until n) squares += (buffer[i] / 32768.0) * (buffer[i] / 32768.0)
                            val level = Math.sqrt(squares / n).toFloat()
                            noise = if (noise == 0f) level else minOf(noise, level)
                            if (level > maxOf(0.02f, noise * 4)) voiceEnd = size
                        }
                    }
                }
            }.also { it.start() }
            MicStart.Started
        } catch (_: Exception) {
            stopCapture()
            MicStart.Failed
        }
    }

    private fun stopCapture() {
        recording = false
        captureThread?.join(500)
        captureThread = null
        recorder?.let { runCatching { it.stop() }; it.release() }
        recorder = null
    }

    override fun silenceMs(): Long = synchronized(lock) { if (voiceEnd < 0) -1L else (size - voiceEnd) * 1000L / EnglishSpeechAudio.SAMPLE_RATE }

    private fun snapshot(): FloatArray = synchronized(lock) { captured.copyOf(size) }

    private suspend fun transcribe(audio: FloatArray): String = withContext(worker) {
        val engine = recognizer ?: return@withContext ""
        if (!EnglishSpeechAudio.hasVoice(audio)) return@withContext ""
        val stream = engine.createStream()
        try {
            stream.acceptWaveform(EnglishSpeechAudio.prepare(audio), EnglishSpeechAudio.SAMPLE_RATE)
            engine.decode(stream)
            engine.getResult(stream).text.trim()
        } finally {
            stream.release()
        }
    }

    override suspend fun partial(): String {
        val audio = snapshot()
        // Só vale a pena decodificar de novo com pelo menos 0,3 s de áudio novo.
        if (audio.size - lastPartialSize < EnglishSpeechAudio.SAMPLE_RATE * 3 / 10) return ""
        lastPartialSize = audio.size
        return transcribe(audio)
    }

    override suspend fun finish(): String {
        stopCapture()
        return transcribe(snapshot())
    }

    override fun cancel() {
        stopCapture()
        synchronized(lock) { size = 0; lastPartialSize = 0 }
    }

    override fun release() {
        cancel()
        val engine = recognizer
        recognizer = null
        // Libera na mesma thread que usou o reconhecedor.
        executor.execute { runCatching { engine?.release() } }
        executor.shutdown()
    }

    companion object {
        /** Limite de uma gravação, como na web. */
        const val MAX_SECONDS = 12

        /** Pasta dos pesos dentro dos assets (baixados e conferidos pelo build, ver build.gradle.kts). */
        private const val ASSET_DIR = "english-voice"
    }
}
