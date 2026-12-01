package olenastudy.app.focus

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.annotation.RawRes
import androidx.datastore.preferences.core.Preferences
import olenastudy.app.R
import olenastudy.app.data.settings.SettingFlags
import olenastudy.app.data.settings.flag

/** Os quatro efeitos do Pomodoro do site: começar, pausar, reiniciar e a mordida do tomate. */
enum class FocusSound(@RawRes val res: Int) {
    Start(R.raw.pomodoro_comecar),
    Pause(R.raw.pomodoro_pausar),
    Restart(R.raw.pomodoro_reiniciar),
    Bite(R.raw.pomodoro_mordida),
}

/** Lê "Efeitos sonoros" das Configurações. Sem preferências ainda carregadas, fica mudo (nunca toca por engano). */
fun soundEffectsEnabled(preferences: Preferences?): Boolean = preferences?.flag(SettingFlags.SoundEffects) ?: false

/**
 * Porta única dos quatro efeitos: só encaminha ao [output] quando "Efeitos sonoros" está ligado,
 * como o site faz com areSoundEffectsEnabled() em pomodoro-sfx.ts. A preferência é lida a cada toque.
 */
class FocusSoundGate(private val enabled: () -> Boolean, private val output: (FocusSound) -> Unit) {
    fun play(sound: FocusSound) {
        if (enabled()) output(sound)
    }
}

/**
 * Por qual canal os efeitos saem: o de MÍDIA (STREAM_MUSIC), como o <audio> do site (pomodoro-sfx.ts). Antes usava
 * USAGE_ASSISTANCE_SONIFICATION, que o Android manda para o canal de sistema/notificação: com o aparelho em vibrar ou
 * silencioso esse canal fica mudo e os quatro efeitos sumiam, mesmo com "Efeitos sonoros" ligado e a mídia no volume.
 * Nunca muda o volume nem o modo do aparelho: só escolhe o canal que a pessoa já controla como mídia.
 */
internal object FocusSoundRoute {
    const val USAGE = AudioAttributes.USAGE_MEDIA
    const val CONTENT_TYPE = AudioAttributes.CONTENT_TYPE_SONIFICATION
}

/**
 * Controla quando um efeito pode tocar: o SoundPool carrega os arquivos de forma assíncrona, e pedir o som antes de o
 * carregamento terminar perde o toque em silêncio (play devolve 0). Aqui o pedido feito antes de carregar fica
 * guardado e toca quando o carregamento termina, se ainda for recente ([maxWaitMs]). Um pedido por som: pedir várias
 * vezes antes de carregar não empilha toques.
 */
class SoundLoadTracker(private val clock: () -> Long, private val maxWaitMs: Long = 1_500L) {
    private val loaded = HashSet<Int>()
    private val pending = HashMap<Int, Long>()

    /** Verdadeiro se o som já carregou e pode tocar agora; senão guarda o pedido para quando carregar. */
    @Synchronized
    fun request(sampleId: Int): Boolean {
        if (sampleId in loaded) return true
        pending[sampleId] = clock()
        return false
    }

    /** O som terminou de carregar. Verdadeiro se havia um pedido recente à espera e ele deve tocar agora. */
    @Synchronized
    fun onLoaded(sampleId: Int): Boolean {
        loaded += sampleId
        val requestedAt = pending.remove(sampleId) ?: return false
        return clock() - requestedAt <= maxWaitMs
    }
}

/** Toca os efeitos com SoundPool pelo canal de mídia, sem segurar o áudio do aparelho além do necessário. */
class FocusSounds(context: Context, private val enabled: () -> Boolean = { true }) {
    private val tracker = SoundLoadTracker(System::currentTimeMillis)
    private val pool: SoundPool =
        SoundPool.Builder()
            .setMaxStreams(2)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(FocusSoundRoute.USAGE)
                    .setContentType(FocusSoundRoute.CONTENT_TYPE)
                    .build(),
            )
            .build()

    init {
        // Antes de carregar: o som pedido cedo demais toca assim que o arquivo termina de carregar.
        pool.setOnLoadCompleteListener { loadedPool, sampleId, status ->
            if (status == 0 && tracker.onLoaded(sampleId) && enabled()) loadedPool.play(sampleId, 1f, 1f, 1, 0, 1f)
        }
    }

    private val ids = FocusSound.entries.associateWith { pool.load(context, it.res, 1) }

    private val gate = FocusSoundGate(enabled) { sound ->
        ids[sound]?.let { id -> if (tracker.request(id)) pool.play(id, 1f, 1f, 1, 0, 1f) }
    }

    fun play(sound: FocusSound) = gate.play(sound)

    fun release() = pool.release()
}
