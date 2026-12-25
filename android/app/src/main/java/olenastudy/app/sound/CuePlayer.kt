package olenastudy.app.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.concurrent.ConcurrentHashMap
import olenastudy.app.data.settings.AppPreferences
import olenastudy.app.data.settings.SettingFlags
import olenastudy.app.data.settings.flag

/** Efeitos do site usam mídia; o canal do sistema pode ficar mudo no modo vibrar. */
internal fun collectionAudioAttributes(): AudioAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_MEDIA)
    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
    .build()

/**
 * Toca os efeitos de [Cue] só com "Efeitos sonoros" ligado, como `areSoundEffectsEnabled()` do site, lido a cada
 * toque. Sem preferências carregadas fica mudo (nunca toca por engano). Cada efeito vira um [AudioTrack] estático
 * que se libera sozinho depois de tocar.
 */
class CuePlayer(private val enabled: () -> Boolean) {
    /** Observável: vira true quando as preferências já foram lidas e o gate de som é confiável. */
    var ready by mutableStateOf(false)
        internal set
    private val rendered = ConcurrentHashMap<Cue, ShortArray>()
    private val handler = Handler(Looper.getMainLooper())
    private val live = mutableSetOf<AudioTrack>()

    fun play(cue: Cue) {
        if (!enabled()) return
        playSamples(rendered.getOrPut(cue) { CueSynth.render(cue) })
    }

    private val pcm = ConcurrentHashMap<String, ShortArray>()

    /** Efeito sintetizado fora de [Cue], guardado por [key] depois da primeira vez. */
    fun play(key: String, render: () -> ShortArray) {
        if (!enabled()) return
        playSamples(pcm.getOrPut(key, render))
    }

    /** Sintetiza [key] antes da hora (fora da tela principal), para o som sair no quadro certo de uma animação. */
    fun prepare(key: String, render: () -> ShortArray) { if (enabled()) pcm.getOrPut(key, render) }

    /** Solta da memória os efeitos guardados cuja chave começa com [prefix]. */
    fun forget(prefix: String) { pcm.keys.removeAll { it.startsWith(prefix) } }

    private fun playSamples(samples: ShortArray) {
        try {
            val track = AudioTrack.Builder()
                .setAudioAttributes(collectionAudioAttributes())
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(CueSynth.SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(samples.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            if (track.write(samples, 0, samples.size) <= 0) {
                track.release()
                return
            }
            live += track
            track.play()
            handler.postDelayed({ release(track) }, samples.size * 1000L / CueSynth.SAMPLE_RATE + 150)
        } catch (_: Exception) {
            // Sem saída de áudio o app continua funcionando, como o site sem AudioContext.
        }
    }

    private fun release(track: AudioTrack) {
        live.remove(track)
        try {
            track.release()
        } catch (_: Exception) {
        }
    }

    /** Solta tudo o que ainda toca (ao sair da tela). */
    fun release() {
        handler.removeCallbacksAndMessages(null)
        live.toList().forEach(::release)
    }
}

/** O [CuePlayer] da tela, ligado à preferência "Efeitos sonoros" das Configurações e liberado ao sair. */
@Composable
fun rememberCuePlayer(): CuePlayer {
    val context: Context = LocalContext.current
    val preferences by remember { AppPreferences(context.applicationContext).snapshot }.collectAsStateWithLifecycle(null)
    val on by rememberUpdatedState(preferences?.flag(SettingFlags.SoundEffects) ?: false)
    val player = remember { CuePlayer { on } }
    val loaded = preferences != null
    SideEffect { player.ready = loaded }
    DisposableEffect(player) { onDispose { player.release() } }
    return player
}
