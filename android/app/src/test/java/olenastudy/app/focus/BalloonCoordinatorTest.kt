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
    @Volatile private var starts = 0

    private var snapshotSubscriptions = 0

    private fun coordinator(store: Store) =
        BalloonCoordinator(scope, store, { canDraw }, { snapshotSubscriptions++; snapshot.map { it } }, visible, { now }, { starts++; StartResult.Started })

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

    // ---- Início recusado: tentativas limitadas e falha observável ----

    private val resumed = MutableStateFlow(true)
    @Volatile private var alive = true
    private val results = java.util.concurrent.ConcurrentLinkedQueue<StartResult>()

    private fun retrying(store: Store, delays: List<Long> = listOf(1L, 1L, 1L), resumeWaitMs: Long = 50L) = BalloonCoordinator(
        scope, store, { canDraw }, { snapshot.map { it } }, visible, { now },
        { starts++; results.poll() ?: StartResult.Started },
        appResumed = resumed, isServiceAlive = { alive }, retryDelaysMs = delays, aliveCheckDelayMs = 1, resumeWaitMs = resumeWaitMs,
    )

    private fun awaitUntil(timeoutMs: Long = 3_000, check: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (!check()) {
            if (System.currentTimeMillis() > end) throw AssertionError("tempo esgotado esperando a condição")
            Thread.sleep(5)
        }
    }

    @Test fun a_refused_start_is_retried_and_then_succeeds_without_turning_the_balloon_off() {
        results += listOf(StartResult.Failed("java.lang.IllegalStateException"), StartResult.Failed("java.lang.IllegalStateException"))
        val c = retrying(Store(true)).also { it.start() }
        snapshot.value = running()
        awaitUntil { starts == 3 }
        awaitUntil { c.startFailure.value == null }
        assertTrue("segue ligado", c.state.value.enabled)
        assertEquals(3, starts)
    }

    @Test fun a_start_that_always_fails_is_limited_then_turns_off_with_a_visible_failure() {
        repeat(10) { results += StartResult.Failed("android.app.ForegroundServiceStartNotAllowedException") }
        val store = Store(true)
        val c = retrying(store).also { it.start() }
        snapshot.value = running()
        awaitUntil { c.state.value.status == BalloonStatus.Failed }
        // 1 tentativa + 3 repetições, nunca um laço.
        assertEquals(4, starts)
        assertEquals("android.app.ForegroundServiceStartNotAllowedException", c.startFailure.value)
        assertFalse(c.state.value.enabled)
        assertEquals(listOf(false), store.saves)
    }

    @Test fun a_start_accepted_but_no_service_afterwards_is_treated_as_a_failure_and_retried() {
        alive = false
        val c = retrying(Store(true)).also { it.start() }
        snapshot.value = running()
        awaitUntil { c.state.value.status == BalloonStatus.Failed }
        assertEquals(4, starts)
        assertEquals("service-not-running", c.startFailure.value)
    }

    @Test fun retries_stop_when_the_app_leaves_the_foreground_and_resume_on_return() {
        repeat(10) { results += StartResult.Failed("x") }
        val c = retrying(Store(true), delays = listOf(40L, 40L, 40L)).also { it.start() }
        snapshot.value = running()
        awaitUntil { starts >= 1 }
        visible.value = false
        Thread.sleep(200)
        assertTrue("não repete com o app em segundo plano", starts <= 2)
        assertTrue("e não desliga por isso", c.state.value.enabled)
        // Voltou ao app: nova sequência, já com sucesso.
        results.clear()
        val before = starts
        visible.value = true
        awaitUntil { starts > before }
        awaitUntil { c.startFailure.value == null }
    }

    @Test fun the_start_waits_for_the_activity_to_be_resumed() {
        resumed.value = false
        retrying(Store(true), resumeWaitMs = 500L).also { it.start() }
        snapshot.value = running()
        Thread.sleep(40)
        assertEquals("ainda não elegível: não pede o serviço", 0, starts)
        resumed.value = true
        awaitUntil { starts == 1 }
    }

    @Test fun disable_turns_off_and_persists() {
        val store = Store(true)
        val c = coordinator(store).also { it.start() }
        c.requestDisable()
        assertEquals(BalloonState(), c.state.value)
        assertEquals(listOf(false), store.saves)
    }
}
