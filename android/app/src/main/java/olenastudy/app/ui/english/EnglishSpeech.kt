package olenastudy.app.ui.english

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import olenastudy.app.domain.english.EnglishVoice

/**
 * "Ouvir a fala": voz de Inglês do próprio aparelho (TextToSpeech), só quando o usuário toca e só com voz local
 * instalada (nunca uma voz que precise de rede). Nada sai do aparelho.
 */
class EnglishSpeech(context: Context, private val onAvailability: (Boolean) -> Unit) {
    private var voice: Voice? = null
    private var engine: TextToSpeech? = null

    init {
        engine = TextToSpeech(context.applicationContext) { status ->
            if (status != TextToSpeech.SUCCESS) {
                onAvailability(false)
                return@TextToSpeech
            }
            val all = runCatching { engine?.voices?.toList() }.getOrNull().orEmpty()
            val local = all.filter { !it.isNetworkConnectionRequired && !it.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }
            val chosen = EnglishVoice.choose(local.map { EnglishVoice.Candidate(it.name, it.locale.toLanguageTag(), it == engine?.defaultVoice, true) })
            voice = local.firstOrNull { it.name == chosen?.name }
            onAvailability(voice != null)
        }
    }

    fun speak(text: String) {
        val tts = engine ?: return
        val chosen = voice ?: return
        tts.voice = chosen
        tts.setSpeechRate(0.86f)
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "olena-english")
    }

    fun stop() {
        engine?.stop()
    }

    fun shutdown() {
        engine?.stop()
        engine?.shutdown()
        engine = null
    }
}
