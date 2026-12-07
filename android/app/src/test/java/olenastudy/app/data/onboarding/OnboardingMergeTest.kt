package olenastudy.app.data.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingMergeTest {
    @Test fun an_empty_record_is_the_same_as_no_record_so_nothing_is_written_to_the_account() {
        assertTrue(OnboardingMerge.same("{}", null))
        assertTrue(OnboardingMerge.same("", null))
        assertFalse(OnboardingMerge.same("{\"completed\":true}", null))
    }

    @Test fun a_finished_record_wins_over_an_unfinished_one_in_either_direction() {
        val done = "{\"answers\":[],\"completed\":true}"
        val open = "{\"answers\":[],\"completed\":false}"
        assertEquals(done, OnboardingMerge.merge(null, open, done).value)
        assertEquals(done, OnboardingMerge.merge(null, done, open).value)
    }

    @Test fun field_order_does_not_make_two_records_different() {
        assertTrue(OnboardingMerge.same("{\"a\":1,\"b\":2}", "{\"b\":2,\"a\":1}"))
    }
}
