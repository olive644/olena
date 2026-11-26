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

/** Toca os efeitos com SoundPool, sem segurar o áudio do aparelho além do necessário. */
class FocusSounds(context: Context, enabled: () -> Boolean = { true }) {
    private val pool: SoundPool =
        SoundPool.Builder()
            .setMaxStreams(2)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .build()
    private val ids = FocusSound.entries.associateWith { pool.load(context, it.res, 1) }

    private val gate = FocusSoundGate(enabled) { sound -> ids[sound]?.let { pool.play(it, 1f, 1f, 1, 0, 1f) } }

    fun play(sound: FocusSound) = gate.play(sound)

    fun release() = pool.release()
}
