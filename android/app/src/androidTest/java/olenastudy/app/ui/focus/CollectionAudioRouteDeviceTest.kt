package olenastudy.app.ui.focus

import android.media.AudioManager
import android.content.Context
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import olenastudy.app.data.settings.AppPreferences
import olenastudy.app.data.settings.SettingFlags
import olenastudy.app.data.settings.flag
import olenastudy.app.sound.Cue
import olenastudy.app.sound.CuePlayer
import olenastudy.app.sound.collectionAudioAttributes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Verifica o canal real Android, sem tocar som ou alterar volume/configurações. */
@RunWith(AndroidJUnit4::class)
class CollectionAudioRouteDeviceTest {
    @Test fun collection_effects_follow_media_volume_instead_of_system_ringer() {
        assertEquals(AudioManager.STREAM_MUSIC, collectionAudioAttributes().volumeControlStream)
    }

    @Test fun card_effect_reaches_media_without_changing_settings() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val preferences = runBlocking { AppPreferences(context).snapshot.first() }
        assumeTrue("Efeitos sonoros devem estar ativados para esta prova", preferences.flag(SettingFlags.SoundEffects))
        val quietDeadline = SystemClock.uptimeMillis() + 500
        while (audio.isMusicActive && SystemClock.uptimeMillis() < quietDeadline) SystemClock.sleep(10)
        assumeFalse("Outra reprodução de mídia impede isolar o efeito", audio.isMusicActive)
        val mediaVolume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        val systemVolume = audio.getStreamVolume(AudioManager.STREAM_SYSTEM)
        val ringer = audio.ringerMode
        val player = CuePlayer { preferences.flag(SettingFlags.SoundEffects) }
        try {
            player.play(Cue.CardReveal)
            val deadline = SystemClock.uptimeMillis() + 1000
            var active = false
            while (SystemClock.uptimeMillis() < deadline && !active) {
                active = audio.isMusicActive
                if (!active) SystemClock.sleep(10)
            }
            assertTrue("O efeito deve chegar ao canal de mídia", active)
        } finally {
            player.release()
        }
        assertEquals(mediaVolume, audio.getStreamVolume(AudioManager.STREAM_MUSIC))
        assertEquals(systemVolume, audio.getStreamVolume(AudioManager.STREAM_SYSTEM))
        assertEquals(ringer, audio.ringerMode)
    }
}
