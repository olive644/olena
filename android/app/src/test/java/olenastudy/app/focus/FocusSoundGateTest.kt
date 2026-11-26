package olenastudy.app.focus

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import olenastudy.app.data.settings.SettingFlags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusSoundGateTest {
    private fun gate(enabled: () -> Boolean, played: MutableList<FocusSound>) = FocusSoundGate(enabled) { played += it }

    @Test
    fun `desligado nenhum dos quatro sons toca`() {
        val played = mutableListOf<FocusSound>()
        val gate = gate({ false }, played)
        FocusSound.entries.forEach(gate::play)
        assertTrue(played.isEmpty())
    }

    @Test
    fun `ligado os quatro sons tocam como antes`() {
        val played = mutableListOf<FocusSound>()
        val gate = gate({ true }, played)
        FocusSound.entries.forEach(gate::play)
        assertEquals(listOf(FocusSound.Start, FocusSound.Pause, FocusSound.Restart, FocusSound.Bite), played)
    }

    @Test
    fun `a preferencia e lida a cada toque e vale logo apos mudar`() {
        val played = mutableListOf<FocusSound>()
        var on = true
        val gate = gate({ on }, played)
        gate.play(FocusSound.Start)
        on = false
        gate.play(FocusSound.Pause)
        gate.play(FocusSound.Bite)
        on = true
        gate.play(FocusSound.Restart)
        assertEquals(listOf(FocusSound.Start, FocusSound.Restart), played)
    }

    @Test
    fun `os quatro efeitos do site continuam e a mordida nao some`() {
        assertEquals(listOf("Start", "Pause", "Restart", "Bite"), FocusSound.entries.map { it.name })
    }

    @Test
    fun `preferencia padrao e ligada, desligada silencia e ainda nao carregada fica muda`() {
        val key = booleanPreferencesKey(SettingFlags.SoundEffects.name)
        assertTrue(soundEffectsEnabled(mutablePreferencesOf()))
        assertTrue(soundEffectsEnabled(mutablePreferencesOf(key to true)))
        assertFalse(soundEffectsEnabled(mutablePreferencesOf(key to false)))
        assertFalse(soundEffectsEnabled(null))
    }
}
