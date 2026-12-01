package olenastudy.app.focus

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForegroundTrackerTest {
    @Test fun starts_hidden_and_follows_started_activities() {
        val tracker = ForegroundTracker()
        assertFalse(tracker.visible.value)
        tracker.onActivityStarted()
        assertTrue(tracker.visible.value)
        tracker.onActivityStopped()
        assertFalse(tracker.visible.value)
    }

    @Test fun stays_visible_until_the_last_activity_stops() {
        val tracker = ForegroundTracker()
        tracker.onActivityStarted()
        tracker.onActivityStarted()
        tracker.onActivityStopped()
        assertTrue(tracker.visible.value)
        tracker.onActivityStopped()
        assertFalse(tracker.visible.value)
    }

    @Test fun stray_stop_never_goes_negative() {
        val tracker = ForegroundTracker()
        tracker.onActivityStopped()
        tracker.onActivityStopped()
        assertFalse(tracker.visible.value)
        tracker.onActivityStarted()
        assertTrue(tracker.visible.value)
    }
}

class ForegroundTrackerResumedTest {
    @Test fun resumed_is_stricter_than_visible() {
        val tracker = ForegroundTracker()
        tracker.onActivityStarted()
        assertTrue(tracker.visible.value)
        assertFalse("iniciada, mas ainda não em primeiro plano", tracker.resumed.value)
        tracker.onActivityResumed()
        assertTrue(tracker.resumed.value)
        tracker.onActivityPaused()
        assertFalse(tracker.resumed.value)
        assertTrue("ainda visível até parar", tracker.visible.value)
    }

    @Test fun stray_pause_never_goes_negative() {
        val tracker = ForegroundTracker()
        tracker.onActivityPaused()
        tracker.onActivityResumed()
        assertTrue(tracker.resumed.value)
    }
}
