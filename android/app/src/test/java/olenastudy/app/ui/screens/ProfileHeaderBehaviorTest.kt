package olenastudy.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileHeaderBehaviorTest {
    @Test fun scroll_interpolates_mobile_identity() {
        assertEquals(0f, profileCollapseProgress(0, 1000, 168f, false), 0.001f)
        assertEquals(0.25f, profileCollapseProgress(42, 1000, 168f, false), 0.001f)
        assertEquals(0.5f, profileCollapseProgress(84, 1000, 168f, false), 0.001f)
        assertEquals(1f, profileCollapseProgress(168, 1000, 168f, false), 0.001f)
    }

    @Test fun short_page_still_reaches_compact_state() {
        assertEquals(0.5f, profileCollapseProgress(25, 50, 168f, false), 0.001f)
        assertEquals(1f, profileCollapseProgress(50, 50, 168f, false), 0.001f)
        assertEquals(0f, profileCollapseProgress(0, 0, 168f, false), 0.001f)
    }

    @Test fun reduced_motion_switches_after_halfway() {
        assertEquals(0f, profileCollapseProgress(84, 1000, 168f, true), 0.001f)
        assertEquals(1f, profileCollapseProgress(85, 1000, 168f, true), 0.001f)
    }

    @Test fun descriptions_follow_selected_character_and_fallback() {
        assertEquals("Avatar de Poliana", profileAvatarDescription("poliana"))
        assertEquals("Avatar de Ninho", profileAvatarDescription("jairo"))
        assertEquals("Avatar de Olena", profileAvatarDescription("unknown"))
    }
}
