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

    @Test fun tablet_geometry_matches_css_endpoints_and_midpoint() {
        val expanded = wideProfileGeometry(840f, 0f)
        assertEquals(560f, expanded.coverHeight, 0.001f)
        assertEquals(174f, expanded.avatarTop, 0.001f)
        assertEquals(144f, expanded.avatarSize, 0.001f)
        val middle = wideProfileGeometry(840f, 0.5f)
        assertEquals(348f, middle.coverHeight, 0.001f)
        assertEquals(130f, middle.artHeight, 0.001f)
        assertEquals(47f, middle.avatarLeft, 0.001f)
        assertEquals(218f, middle.bioTop, 0.001f)
        val compact = wideProfileGeometry(840f, 1f)
        assertEquals(136f, compact.coverHeight, 0.001f)
        assertEquals(154f, compact.nameLeft, 0.001f)
        assertEquals(24f, compact.bioLeft, 0.001f)
        assertEquals(108f, compact.bioTop, 0.001f)
        assertEquals(500f, compact.bioWidth, 0.001f)
    }

    @Test fun desktop_geometry_and_breakpoints_match_css() {
        assertEquals(62f, wideProfileGeometry(899f, 1f).avatarLeft, 0.001f)
        assertEquals(24f, wideProfileGeometry(900f, 1f).avatarLeft, 0.001f)
        assertEquals(136f, wideProfileGeometry(1050f, 1f).coverHeight, 0.001f)
        assertEquals(88f, wideProfileGeometry(1051f, 1f).coverHeight, 0.001f)
        val compact = wideProfileGeometry(1200f, 1f)
        assertEquals(120f, compact.nameLeft, 0.001f)
        assertEquals(18f, compact.bioTop, 0.001f)
        assertEquals(356f, compact.bioWidth, 0.001f)
        assertEquals(18f, compact.networksTop, 0.001f)
        assertEquals(0f, compact.secondaryAlpha, 0.001f)
    }
}
