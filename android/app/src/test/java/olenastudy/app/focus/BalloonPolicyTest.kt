package olenastudy.app.focus

import olenastudy.app.data.focus.FocusMode
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.domain.focus.Pomodoro
import olenastudy.app.domain.focus.PomodoroConfig
import olenastudy.app.domain.focus.StopwatchState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BalloonPolicyTest {
    private val now = 1_000_000L
    private fun snapshot(mode: FocusMode = FocusMode.Pomodoro, pomodoro: olenastudy.app.domain.focus.PomodoroState = Pomodoro.initial()) =
        FocusSnapshot(pomodoro, PomodoroConfig(), mode, StopwatchState(), emptyList())

    @Test fun idle_untouched_pomodoro_has_no_balloon() {
        assertFalse(BalloonPolicy.sessionActive(snapshot(), now))
        assertFalse(BalloonPolicy.sessionActive(null, now))
    }

    @Test fun running_pomodoro_before_the_deadline_is_active() {
        val running = Pomodoro.start(Pomodoro.initial(), now)
        assertTrue(BalloonPolicy.sessionActive(snapshot(pomodoro = running), now + 1_000))
    }

    @Test fun paused_with_progress_is_active_but_paused_untouched_is_not() {
        val paused = Pomodoro.pause(Pomodoro.start(Pomodoro.initial(), now), now + 60_000)
        assertTrue(BalloonPolicy.sessionActive(snapshot(pomodoro = paused), now + 120_000))
        assertFalse(BalloonPolicy.sessionActive(snapshot(pomodoro = Pomodoro.restartPhase(paused)), now + 120_000))
    }

    @Test fun expired_running_pomodoro_is_not_active_so_the_balloon_goes_away() {
        val running = Pomodoro.start(Pomodoro.initial(), now)
        val deadline = running.deadlineMs!!
        assertTrue(BalloonPolicy.sessionActive(snapshot(pomodoro = running), deadline - 1))
        assertFalse(BalloonPolicy.sessionActive(snapshot(pomodoro = running), deadline))
    }

    @Test fun stopwatch_mode_never_has_a_balloon() {
        val running = Pomodoro.start(Pomodoro.initial(), now)
        assertFalse(BalloonPolicy.sessionActive(snapshot(FocusMode.Timer, running), now + 1_000))
    }

    @Test fun service_needs_all_three_and_overlay_only_with_the_app_in_the_background() {
        assertTrue(BalloonPolicy.runService(true, true, true))
        assertFalse(BalloonPolicy.runService(false, true, true))
        assertFalse(BalloonPolicy.runService(true, false, true))
        assertFalse(BalloonPolicy.runService(true, true, false))
        assertTrue(BalloonPolicy.showOverlay(true, appVisible = false))
        assertFalse(BalloonPolicy.showOverlay(true, appVisible = true))
        assertFalse(BalloonPolicy.showOverlay(false, appVisible = false))
        // Dispensado no X: a janela some mesmo com o serviço rodando e o app em segundo plano.
        assertFalse(BalloonPolicy.showOverlay(true, appVisible = false, dismissed = true))
        assertTrue(BalloonPolicy.showOverlay(true, appVisible = false, dismissed = false))
    }

    @Test fun loop_sleeps_at_least_one_second_when_nothing_is_on_screen() {
        // Overlay escondido (app à frente) ou Pomodoro pausado: sem repintar, 1 s.
        assertEquals(1_000L, BalloonPolicy.nextTickDelayMs(overlayShown = false, running = true, remainingMs = 600_500))
        assertEquals(1_000L, BalloonPolicy.nextTickDelayMs(overlayShown = true, running = false, remainingMs = 600_500))
    }

    @Test fun visible_counter_wakes_only_at_the_next_displayed_second() {
        // Faltam 12,3 s: o relógio (arredonda para cima) muda em 300 ms.
        assertEquals(320L, BalloonPolicy.nextTickDelayMs(true, true, 12_300))
        // Exatamente em segundo cheio: o próximo valor só em 1 s, nunca menos que isso por volta.
        assertEquals(1_000L, BalloonPolicy.nextTickDelayMs(true, true, 12_000))
        // Nunca passa de 1 s, nunca é zero ou negativo.
        for (r in listOf(1L, 999L, 1_000L, 1_001L, 600_999L)) {
            val d = BalloonPolicy.nextTickDelayMs(true, true, r)
            assertTrue("remaining=$r delay=$d", d in 21L..1_000L)
        }
    }

    @Test fun permission_check_is_spaced_out_and_slower_when_hidden() {
        assertEquals(2_000L, BalloonPolicy.permissionCheckEveryMs(overlayShown = true))
        assertEquals(5_000L, BalloonPolicy.permissionCheckEveryMs(overlayShown = false))
    }

    @Test fun dismiss_target_hit_uses_screen_coordinates_with_slack() {
        // Alvo 72 x 72 em (200, 1500), folga de 16.
        assertTrue(BalloonDismiss.hit(236f, 1536f, 200, 1500, 272, 1572, 16))
        assertTrue(BalloonDismiss.hit(190f, 1490f, 200, 1500, 272, 1572, 16))
        assertTrue(BalloonDismiss.hit(288f, 1588f, 200, 1500, 272, 1572, 16))
        assertFalse(BalloonDismiss.hit(183f, 1536f, 200, 1500, 272, 1572, 16))
        assertFalse(BalloonDismiss.hit(236f, 1400f, 200, 1500, 272, 1572, 16))
        assertFalse(BalloonDismiss.hit(236f, 1600f, 200, 1500, 272, 1572, 16))
    }

    @Test fun notification_tomato_stage_matches_the_dial_at_start_middle_and_end() {
        fun stageAt(remainingMs: Long) = BalloonPolicy.tomatoStage(snapshot(pomodoro = Pomodoro.initial().copy(remainingMs = remainingMs)), 0)
        assertEquals(0, stageAt(25 * 60_000L))
        assertEquals(4, stageAt(12 * 60_000L + 30_000L))
        assertEquals(7, stageAt(90_000L))
        // Pausa: o tomate volta ao estágio 0, como no dial.
        val breakState = Pomodoro.initial().copy(phase = olenastudy.app.domain.focus.FocusPhase.ShortBreak, remainingMs = 60_000L)
        assertEquals(0, BalloonPolicy.tomatoStage(snapshot(pomodoro = breakState), 0))
    }

    @Test fun dismiss_target_rect_is_bottom_center_and_never_the_top_left_corner() {
        // Tela 1080 x 2340, alvo 198 px (72 dp a 2,75), margem 198 px: centrado e a 198 px da borda de baixo.
        val rect = BalloonDismiss.targetRect(1080, 2340, 198, 198)
        assertEquals(BalloonDismiss.PxRect(441, 1944, 639, 2142), rect)
        // Um arremesso rápido para o canto superior esquerdo logo no início NÃO acerta o alvo.
        assertFalse(BalloonDismiss.hit(10f, 10f, rect.left, rect.top, rect.right, rect.bottom, 44))
        assertTrue(BalloonDismiss.hit(540f, 2043f, rect.left, rect.top, rect.right, rect.bottom, 44))
        // Em paisagem o alvo acompanha a nova tela.
        val landscape = BalloonDismiss.targetRect(2340, 1080, 198, 198)
        assertEquals(BalloonDismiss.PxRect(1071, 684, 1269, 882), landscape)
    }

    @Test fun clamp_keeps_the_balloon_fully_on_screen() {
        assertEquals(0 to 0, BalloonPolicy.clamp(-50, -9, 100, 100, 400, 800))
        assertEquals(300 to 700, BalloonPolicy.clamp(999, 999, 100, 100, 400, 800))
        assertEquals(120 to 340, BalloonPolicy.clamp(120, 340, 100, 100, 400, 800))
        assertEquals(0 to 0, BalloonPolicy.clamp(50, 50, 500, 500, 400, 400))
    }

    @Test fun fraction_survives_rotation() {
        val fx = BalloonPolicy.toFraction(300, 100, 400)
        val fy = BalloonPolicy.toFraction(350, 100, 800)
        assertEquals(1f, fx, 0f)
        assertEquals(.5f, fy, .001f)
        // Girou: tela 800 x 400.
        assertEquals(700, BalloonPolicy.fromFraction(fx, 100, 800))
        assertEquals(150, BalloonPolicy.fromFraction(fy, 100, 400))
        assertEquals(0f, BalloonPolicy.toFraction(10, 500, 400), 0f)
    }

    @Test fun permission_flow_grant_deny_revoke() {
        val off = BalloonState()
        // Com permissão liga na hora.
        assertEquals(BalloonState(true, BalloonStatus.On), off.requestEnable(canDraw = true))
        // Sem permissão: espera a tela do sistema; nada liga.
        val waiting = off.requestEnable(canDraw = false)
        assertEquals(BalloonState(false, BalloonStatus.AwaitingPermission), waiting)
        // Concedida no retorno: liga sem reiniciar.
        assertEquals(BalloonState(true, BalloonStatus.On), waiting.permissionResult(canDraw = true))
        // Negada: fica desligado com mensagem, sem pedir de novo.
        val denied = waiting.permissionResult(canDraw = false)
        assertEquals(BalloonState(false, BalloonStatus.Denied), denied)
        assertEquals(denied, denied.permissionResult(canDraw = false))
        // Retorno sem ter pedido (ex.: app voltou do segundo plano) não liga nada.
        assertEquals(off, off.permissionResult(canDraw = true))
        // Revogada depois: desliga e avisa.
        val on = BalloonState(true, BalloonStatus.On)
        assertEquals(on, on.refresh(canDraw = true))
        assertEquals(BalloonState(false, BalloonStatus.Revoked), on.refresh(canDraw = false))
        assertEquals(off, on.disable())
        assertEquals(BalloonState(false, BalloonStatus.Unsupported), waiting.unsupported())
        // Janela recusada com a permissão ainda concedida: falha própria, nunca "revogada".
        assertEquals(BalloonState(false, BalloonStatus.Failed), on.overlayFailed())
        assertEquals(BalloonState(false, BalloonStatus.Failed), BalloonState(false, BalloonStatus.Failed).refresh(canDraw = true))
    }
}
