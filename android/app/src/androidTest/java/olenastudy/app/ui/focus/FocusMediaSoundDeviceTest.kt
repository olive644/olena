package olenastudy.app.ui.focus

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import olenastudy.app.data.settings.AppPreferences
import olenastudy.app.focus.FocusSound
import olenastudy.app.focus.FocusSounds
import olenastudy.app.focus.soundEffectsEnabled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Exercita o SoundPool real, sem iniciar sessão nem alterar volume, modo ou preferências. */
@RunWith(AndroidJUnit4::class)
class FocusMediaSoundDeviceTest {
    @Test fun first_effect_reaches_media_without_changing_audio_settings() = checkEffect(FocusSound.Start)

    @Test fun finish_effect_reaches_media_without_changing_audio_settings() = checkEffect(FocusSound.Restart)

    @Test fun balloon_bite_reaches_media_without_changing_audio_settings() = checkEffect(FocusSound.Bite)

    private fun checkEffect(effect: FocusSound) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val preferences = runBlocking { AppPreferences(context).snapshot.first() }
        assumeTrue("A preferência de efeitos precisa estar ligada", soundEffectsEnabled(preferences))
        // O servidor de áudio pode levar um instante para publicar o release do caso anterior.
        val quietDeadline = SystemClock.uptimeMillis() + 300
        while (audio.isMusicActive && SystemClock.uptimeMillis() < quietDeadline) SystemClock.sleep(10)
        assumeFalse("Outra mídia impediria identificar nosso efeito", audio.isMusicActive)
        val volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        val ringer = audio.ringerMode
        assumeTrue("Mídia deve ter volume para a conferência física", volume > 0)
        val sounds = FocusSounds(context) { soundEffectsEnabled(preferences) }
        try {
            // Pede antes de esperar o carregamento, cobrindo também o primeiro toque.
            sounds.play(effect)
            val deadline = SystemClock.uptimeMillis() + 2_000
            var active = false
            while (SystemClock.uptimeMillis() < deadline && !active) {
                active = audio.isMusicActive
                if (!active) SystemClock.sleep(10)
            }
            assertTrue("O primeiro efeito deve chegar ao fluxo de mídia", active)
        } finally {
            sounds.release()
        }
        assertEquals("Volume preservado", volume, audio.getStreamVolume(AudioManager.STREAM_MUSIC))
        assertEquals("Modo de toque preservado", ringer, audio.ringerMode)
    }
}
