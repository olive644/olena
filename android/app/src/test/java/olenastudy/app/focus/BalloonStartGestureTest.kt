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

/** Estado puro: o que o gesto de iniciar/retomar o Pomodoro faz com o balão. */
class BalloonStartGestureTest {
    private val off = BalloonState()

    @Test fun already_on_just_shows_the_balloon_again() {
        val on = BalloonState(true, BalloonStatus.On)
        val r = on.onPomodoroStartGesture(canDraw = true)
        assertEquals(on, r.state)
        assertEquals(StartGestureAction.ShowAgain, r.action)
    }

    @Test fun off_with_permission_already_granted_turns_on_without_asking() {
        val r = off.onPomodoroStartGesture(canDraw = true)
        assertEquals(BalloonState(true, BalloonStatus.On), r.state)
        assertEquals(StartGestureAction.ShowAgain, r.action)
    }

    @Test fun off_without_permission_asks_once_through_the_explicit_gesture() {
        val r = off.onPomodoroStartGesture(canDraw = false)
        assertEquals(BalloonState(false, BalloonStatus.AwaitingPermission), r.state)
        assertEquals(StartGestureAction.AskPermission, r.action)
        // Enquanto espera a tela do sistema, outro gesto não pede de novo.
        assertEquals(StartGestureAction.None, r.state.onPomodoroStartGesture(canDraw = false).action)
    }

    @Test fun denied_or_unsupported_never_asks_again_by_itself_and_the_countdown_goes_on_without_balloon() {
        val denied = BalloonState(false, BalloonStatus.Denied)
        val r = denied.onPomodoroStartGesture(canDraw = false)
        assertEquals(denied, r.state)
        assertEquals(StartGestureAction.None, r.action)
        val unsupported = BalloonState(false, BalloonStatus.Unsupported)
        assertEquals(StartGestureAction.None, unsupported.onPomodoroStartGesture(canDraw = false).action)
    }

    @Test fun denied_earlier_but_granted_manually_since_turns_on() {
        val r = BalloonState(false, BalloonStatus.Denied).onPomodoroStartGesture(canDraw = true)
        assertEquals(BalloonState(true, BalloonStatus.On), r.state)
    }

    @Test fun revoked_or_failed_before_asks_again_at_the_explicit_gesture() {
        assertEquals(StartGestureAction.AskPermission, BalloonState(false, BalloonStatus.Revoked).onPomodoroStartGesture(false).action)
        assertEquals(StartGestureAction.AskPermission, BalloonState(false, BalloonStatus.Failed).onPomodoroStartGesture(false).action)
    }

    @Test fun grant_and_return_leaves_it_on_and_denial_leaves_it_denied() {
        val asking = off.onPomodoroStartGesture(canDraw = false).state
        assertEquals(BalloonState(true, BalloonStatus.On), asking.permissionResult(canDraw = true))
        assertEquals(BalloonState(false, BalloonStatus.Denied), asking.permissionResult(canDraw = false))
    }
}

/** Ativação pelo gesto de iniciar/retomar o Pomodoro no coordenador: com permissão, sem, negada e dispensado. */
class BalloonStartGestureCoordinatorTest {
    private val job = Job()
    private val scope = CoroutineScope(job + Dispatchers.Unconfined)
    private val now = 1_000_000L

    private class Store(var enabled: Boolean) : BalloonFlagStore {
        val saves = mutableListOf<Boolean>()
        override suspend fun load() = enabled
        override suspend fun save(enabled: Boolean) { this.enabled = enabled; saves += enabled }
    }

    private val snapshot = MutableStateFlow<FocusSnapshot?>(
        FocusSnapshot(Pomodoro.initial(), PomodoroConfig(), FocusMode.Pomodoro, StopwatchState(), emptyList()),
    )
    private val visible = MutableStateFlow(true)
    private var canDraw = true
    @Volatile private var starts = 0

    private fun coordinator(store: Store) =
        BalloonCoordinator(scope, store, { canDraw }, { snapshot.map { it } }, visible, { now }, { starts++; StartResult.Started }, aliveCheckDelayMs = 1)

    private fun startCountdown() {
        snapshot.value = snapshot.value!!.copy(pomodoro = Pomodoro.start(Pomodoro.initial(), now))
    }

    @After fun tearDown() = job.cancel()

    @Test fun starting_with_permission_enables_without_asking_and_the_service_starts_with_the_running_session() {
        val store = Store(false)
        val c = coordinator(store).also { it.start() }
        assertFalse("não pede permissão com ela concedida", c.onPomodoroStartGesture())
        assertEquals(BalloonState(true, BalloonStatus.On), c.state.value)
        assertEquals(listOf(true), store.saves)
        startCountdown()
        assertEquals(1, starts)
    }

    @Test fun starting_without_permission_asks_once_and_a_grant_on_return_enables_and_starts_the_service() {
        canDraw = false
        val store = Store(false)
        val c = coordinator(store).also { it.start() }
        // A contagem já corre (o gesto de iniciar a liga); o balão ainda não existe.
        startCountdown()
        assertTrue("pede a tela de permissão pelo gesto", c.onPomodoroStartGesture())
        assertEquals(BalloonStatus.AwaitingPermission, c.state.value.status)
        assertEquals(0, starts)
        canDraw = true
        c.onPermissionResult()
        assertEquals(BalloonState(true, BalloonStatus.On), c.state.value)
        assertEquals("ao conceder e voltar o serviço funciona", 1, starts)
    }

    @Test fun denied_keeps_the_countdown_without_balloon_and_does_not_ask_again_on_the_next_start() {
        canDraw = false
        val store = Store(false)
        val c = coordinator(store).also { it.start() }
        assertTrue(c.onPomodoroStartGesture())
        c.onPermissionResult()
        assertEquals(BalloonState(false, BalloonStatus.Denied), c.state.value)
        startCountdown()
        assertEquals("sem balão, a contagem segue", 0, starts)
        assertFalse("não repete o pedido sozinho", c.onPomodoroStartGesture())
        assertEquals(BalloonStatus.Denied, c.state.value.status)
        assertTrue("nada persistido", store.saves.isEmpty())
    }

    @Test fun a_dismissed_balloon_comes_back_only_by_the_explicit_start_gesture_not_by_other_means() {
        val store = Store(true)
        val c = coordinator(store).also { it.start() }
        c.dismissOverlay()
        assertTrue(c.overlayDismissed.value)
        // Pausa/retoma pela notificação mexe só no controlador: o dispensado continua dispensado.
        startCountdown()
        assertTrue(c.overlayDismissed.value)
        // Iniciar/retomar no app (gesto explícito) o mostra de novo, sem pedir permissão.
        assertFalse(c.onPomodoroStartGesture())
        assertFalse(c.overlayDismissed.value)
        assertEquals(BalloonState(true, BalloonStatus.On), c.state.value)
    }

    @Test fun enabling_by_the_gesture_never_grants_the_permission_by_code() {
        canDraw = false
        val c = coordinator(Store(false)).also { it.start() }
        c.onPomodoroStartGesture()
        assertFalse("a permissão continua negada até a pessoa conceder na tela do sistema", canDraw)
        assertFalse(c.state.value.enabled)
    }
}
