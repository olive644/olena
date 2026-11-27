package olenastudy.app.focus

import android.media.AudioAttributes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Regressão "Pomodoro sem nenhum som": canal de mídia e o primeiro toque antes do carregamento. */
class FocusSoundsRouteTest {
    @Test fun effects_go_through_the_media_channel_not_the_system_one() {
        assertEquals(AudioAttributes.USAGE_MEDIA, FocusSoundRoute.USAGE)
        // USAGE_ASSISTANCE_SONIFICATION vai para o canal de sistema, mudo em vibrar/silencioso: foi a causa do sumiço.
        assertNotEquals(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION, FocusSoundRoute.USAGE)
        assertEquals(AudioAttributes.CONTENT_TYPE_SONIFICATION, FocusSoundRoute.CONTENT_TYPE)
    }

    @Test fun a_request_before_the_sound_is_loaded_is_kept_and_plays_when_it_loads() {
        var now = 1_000L
        val tracker = SoundLoadTracker({ now })
        assertFalse("ainda não carregou: guarda o pedido", tracker.request(7))
        now += 300
        assertTrue("carregou: toca o pedido guardado", tracker.onLoaded(7))
        // Depois de carregado, pedir toca na hora e não sobra pedido guardado.
        assertTrue(tracker.request(7))
        assertFalse(tracker.onLoaded(7))
    }

    @Test fun a_stale_request_is_dropped_instead_of_playing_late() {
        var now = 1_000L
        val tracker = SoundLoadTracker({ now }, maxWaitMs = 1_500)
        tracker.request(3)
        now += 5_000
        assertFalse("pedido velho demais não toca atrasado", tracker.onLoaded(3))
        assertTrue("mas o som fica carregado para os próximos", tracker.request(3))
    }

    @Test fun repeated_requests_before_loading_play_once() {
        val tracker = SoundLoadTracker({ 1_000L })
        tracker.request(5)
        tracker.request(5)
        tracker.request(5)
        assertTrue(tracker.onLoaded(5))
        assertFalse("não empilha toques", tracker.onLoaded(5))
    }

    @Test fun a_sound_loading_without_a_request_does_not_play() {
        val tracker = SoundLoadTracker({ 1_000L })
        assertFalse(tracker.onLoaded(9))
        assertTrue(tracker.request(9))
    }

    @Test fun each_sound_is_tracked_on_its_own() {
        val tracker = SoundLoadTracker({ 1_000L })
        tracker.onLoaded(1)
        assertTrue(tracker.request(1))
        assertFalse("o som 2 ainda não carregou", tracker.request(2))
        assertTrue(tracker.onLoaded(2))
    }
}
