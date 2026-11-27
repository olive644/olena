package olenastudy.app.focus

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import olenastudy.app.data.focus.FocusMode
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.domain.focus.Pomodoro
import olenastudy.app.domain.focus.PomodoroConfig
import olenastudy.app.domain.focus.StopwatchState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** O coordenador só observa o controlador único e decide quando iniciar o serviço; não cria sessão. */
class BalloonCoordinatorTest {
    private val job = Job()
    private val scope = CoroutineScope(job + Dispatchers.Unconfined)
    private val now = 1_000_000L

    private class Store(var enabled: Boolean) : BalloonFlagStore {
        var saves = mutableListOf<Boolean>()
        override suspend fun load() = enabled
        override suspend fun save(enabled: Boolean) { this.enabled = enabled; saves += enabled }
    }

    private val snapshot = MutableStateFlow<FocusSnapshot?>(FocusSnapshot(Pomodoro.initial(), PomodoroConfig(), FocusMode.Pomodoro, StopwatchState(), emptyList()))
    private val visible = MutableStateFlow(true)
    private var canDraw = true
    private var starts = 0

    private var snapshotSubscriptions = 0

    private fun coordinator(store: Store) =
        BalloonCoordinator(scope, store, { canDraw }, { snapshotSubscriptions++; snapshot.map { it } }, visible, { now }, { starts++; true })

    private fun running() = snapshot.value!!.copy(pomodoro = Pomodoro.start(Pomodoro.initial(), now))

    @After fun tearDown() = job.cancel()

    @Test fun nothing_starts_while_the_balloon_is_off() {
        val c = coordinator(Store(false)).also { it.start() }
        snapshot.value = running()
        assertEquals(0, starts)
        assertFalse(c.state.value.enabled)
    }

    @Test fun enabled_with_permission_starts_the_service_once_when_the_pomodoro_runs() {
        val store = Store(true)
        coordinator(store).start()
        assertEquals(0, starts)
        snapshot.value = running()
        assertEquals(1, starts)
        // Novas emissões da mesma sessão não iniciam outro serviço.
        snapshot.value = running().copy(records = emptyList())
        assertEquals(1, starts)
    }

    @Test fun session_ending_allows_a_new_start_next_time() {
        coordinator(Store(true)).start()
        snapshot.value = running()
        snapshot.value = FocusSnapshot(Pomodoro.initial(), PomodoroConfig(), FocusMode.Pomodoro, StopwatchState(), emptyList())
        snapshot.value = running()
        assertEquals(2, starts)
    }

    @Test fun permission_revoked_while_closed_turns_the_flag_off_and_reports_it() {
        val store = Store(true)
        canDraw = false
        val c = coordinator(store).also { it.start() }
        assertEquals(BalloonState(false, BalloonStatus.Revoked), c.state.value)
        assertEquals(listOf(false), store.saves)
        snapshot.value = running()
        assertEquals(0, starts)
    }

    @Test fun enabling_without_permission_waits_then_grant_turns_it_on_and_persists() {
        val store = Store(false)
        canDraw = false
        val c = coordinator(store).also { it.start() }
        assertTrue(c.requestEnable())
        assertEquals(BalloonStatus.AwaitingPermission, c.state.value.status)
        canDraw = true
        c.onPermissionResult()
        assertEquals(BalloonState(true, BalloonStatus.On), c.state.value)
        assertEquals(listOf(true), store.saves)
        snapshot.value = running()
        assertEquals(1, starts)
    }

    @Test fun denied_does_not_enable_and_does_not_ask_again_by_itself() {
        val store = Store(false)
        canDraw = false
        val c = coordinator(store).also { it.start() }
        c.requestEnable()
        c.onPermissionResult()
        assertEquals(BalloonState(false, BalloonStatus.Denied), c.state.value)
        assertTrue(store.saves.isEmpty())
        visible.value = false
        visible.value = true
        assertEquals(BalloonStatus.Denied, c.state.value.status)
        c.dismissMessage()
        assertEquals(BalloonState(), c.state.value)
    }

    @Test fun revoking_later_turns_it_off_when_the_app_returns() {
        val store = Store(true)
        val c = coordinator(store).also { it.start() }
        assertEquals(BalloonStatus.On, c.state.value.status)
        canDraw = false
        visible.value = false
        visible.value = true
        assertEquals(BalloonState(false, BalloonStatus.Revoked), c.state.value)
        assertEquals(listOf(false), store.saves)
    }

    @Test fun app_in_background_never_touches_the_controller_and_returning_restarts_the_service() {
        visible.value = false
        coordinator(Store(true)).start()
        snapshot.value = running()
        // Processo acordado só pelo alarme: nem observa o controlador nem tenta iniciar serviço.
        assertEquals(0, snapshotSubscriptions)
        assertEquals(0, starts)
        visible.value = true
        assertEquals(1, snapshotSubscriptions)
        assertEquals(1, starts)
    }

    @Test fun overlay_failure_with_permission_granted_turns_off_as_a_failure_not_a_revocation() {
        val store = Store(true)
        val c = coordinator(store).also { it.start() }
        c.onOverlayFailed()
        assertEquals(BalloonState(false, BalloonStatus.Failed), c.state.value)
        assertEquals(listOf(false), store.saves)
        // Voltar ao app com a permissão ainda concedida não vira "revogada".
        visible.value = false
        visible.value = true
        assertEquals(BalloonStatus.Failed, c.state.value.status)
        c.dismissMessage()
        assertEquals(BalloonState(), c.state.value)
    }

    @Test fun dismissing_the_overlay_keeps_the_service_flag_and_session_and_can_be_shown_again() {
        val store = Store(true)
        val c = coordinator(store).also { it.start() }
        snapshot.value = running()
        assertEquals(1, starts)
        c.dismissOverlay()
        assertTrue(c.overlayDismissed.value)
        // Só a janela some: continua ligado, nada persistido e nenhum segundo serviço.
        assertEquals(BalloonState(true, BalloonStatus.On), c.state.value)
        assertTrue(store.saves.isEmpty())
        assertEquals(1, starts)
        c.showOverlayAgain()
        assertFalse(c.overlayDismissed.value)
        assertEquals(BalloonState(true, BalloonStatus.On), c.state.value)
    }

    @Test fun dismiss_is_ignored_when_the_balloon_is_off_and_cleared_when_it_is_turned_off() {
        val store = Store(false)
        val c = coordinator(store).also { it.start() }
        c.dismissOverlay()
        assertFalse(c.overlayDismissed.value)
        val on = Store(true)
        val d = coordinator(on).also { it.start() }
        d.dismissOverlay()
        assertTrue(d.overlayDismissed.value)
        d.requestDisable()
        assertFalse(d.overlayDismissed.value)
    }

    @Test fun disable_turns_off_and_persists() {
        val store = Store(true)
        val c = coordinator(store).also { it.start() }
        c.requestDisable()
        assertEquals(BalloonState(), c.state.value)
        assertEquals(listOf(false), store.saves)
    }
}
