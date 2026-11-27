package olenastudy.app.focus

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import olenastudy.app.data.focus.FocusMode
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.domain.focus.Pomodoro
import olenastudy.app.domain.focus.PomodoroConfig
import olenastudy.app.domain.focus.StopwatchState
import org.junit.Assert.*
import org.junit.Test

class TimerNotificationPolicyTest {
    private val initial = FocusSnapshot(Pomodoro.initial(), PomodoroConfig(), FocusMode.Timer, StopwatchState(), emptyList())

    @Test fun only_running_or_paused_timer_keeps_the_notification() {
        assertFalse(TimerNotificationPolicy.active(null))
        assertFalse(TimerNotificationPolicy.active(initial))
        assertTrue(TimerNotificationPolicy.active(initial.copy(stopwatch = StopwatchState(running = true, startedAtMs = 100))))
        val paused = initial.copy(stopwatch = StopwatchState(accumulatedMs = 30_000))
        assertTrue(TimerNotificationPolicy.active(paused))
        assertFalse(TimerNotificationPolicy.active(paused.copy(mode = FocusMode.Pomodoro)))
    }

    @Test fun count_up_base_preserves_accumulated_time_across_pause_and_resume() {
        val running = StopwatchState(running = true, startedAtMs = 10_000, accumulatedMs = 60_000)
        assertEquals(25_000L, timerChronometerBase(running, nowMs = 25_000, uptimeMs = 100_000))
        assertEquals(40_000L, timerChronometerBase(StopwatchState(accumulatedMs = 60_000), 25_000, 100_000))
    }

    @Test fun starts_without_any_overlay_gate_and_keeps_paused_session_in_background() {
        val job = Job()
        try {
            val state = MutableStateFlow<FocusSnapshot?>(initial)
            val resumed = MutableStateFlow(true)
            var starts = 0
            var stops = 0
            val coordinator = TimerNotificationCoordinator(CoroutineScope(job + Dispatchers.Unconfined), state, resumed, { starts++; true }, { stops++ })
            coordinator.start()
            coordinator.start()
            assertEquals(0, starts)
            state.value = initial.copy(stopwatch = StopwatchState(running = true, startedAtMs = 10))
            assertEquals(1, starts)
            resumed.value = false
            state.value = initial.copy(stopwatch = StopwatchState(accumulatedMs = 20_000))
            assertEquals(1, starts)
            assertEquals(1, stops)
            resumed.value = true
            assertEquals(2, starts)
            state.value = initial
            assertEquals(2, stops)
        } finally { job.cancel() }
    }

    @Test fun never_starts_from_background_and_reports_a_failed_foreground_start() {
        val job = Job()
        try {
            val state = MutableStateFlow<FocusSnapshot?>(initial.copy(stopwatch = StopwatchState(running = true)))
            val resumed = MutableStateFlow(false)
            var starts = 0
            val coordinator = TimerNotificationCoordinator(CoroutineScope(job + Dispatchers.Unconfined), state, resumed, { starts++; false }, {})
            coordinator.start()
            assertEquals(0, starts)
            resumed.value = true
            assertEquals(1, starts)
            assertTrue(coordinator.failed.value)
            state.value = initial
            assertFalse(coordinator.failed.value)
        } finally { job.cancel() }
    }
}
