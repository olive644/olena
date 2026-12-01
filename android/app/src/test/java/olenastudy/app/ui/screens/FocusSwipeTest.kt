package olenastudy.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class FocusSwipeTest {
    @Test fun small_or_cancelled_gestures_do_not_change_mode() {
        for (distance in listOf(0f, 30f, -30f, 55f)) assertEquals(0, focusSwipeDirection(distance, 56f, false))
    }

    @Test fun deliberate_swipes_work_in_both_directions() {
        assertEquals(1, focusSwipeDirection(-100f, 56f, false))
        assertEquals(-1, focusSwipeDirection(100f, 56f, false))
    }

    @Test fun an_active_session_cannot_be_bypassed_by_swiping() {
        assertEquals(0, focusSwipeDirection(-200f, 56f, true))
        assertEquals(0, focusSwipeDirection(200f, 56f, true))
    }
}
