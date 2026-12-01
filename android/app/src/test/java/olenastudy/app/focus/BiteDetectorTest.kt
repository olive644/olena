package olenastudy.app.focus

import olenastudy.app.data.focus.FocusMode
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.domain.focus.FocusPhase
import olenastudy.app.domain.focus.Pomodoro
import olenastudy.app.domain.focus.PomodoroConfig
import olenastudy.app.domain.focus.StopwatchState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BiteDetectorTest {
    @Test fun bites_only_on_the_next_stage_while_running() {
        val d = BiteDetector()
        assertFalse("primeira olhada nunca morde", d.onStage(3, running = true))
        assertFalse("mesmo estágio", d.onStage(3, running = true))
        assertTrue("estágio seguinte", d.onStage(4, running = true))
        assertFalse("de novo no mesmo", d.onStage(4, running = true))
    }

    @Test fun a_jump_or_a_reset_never_bites() {
        val d = BiteDetector()
        d.onStage(1, running = true)
        assertFalse("salto de 1 para 5 (voltou ao app no meio do tempo)", d.onStage(5, running = true))
        assertFalse("reiniciou: volta ao estágio 0", d.onStage(0, running = true))
        assertTrue("e a próxima mordida do novo ciclo conta", d.onStage(1, running = true))
    }

    @Test fun paused_never_bites_but_keeps_tracking_so_resuming_does_not_fire_a_stale_bite() {
        val d = BiteDetector()
        d.onStage(2, running = true)
        assertFalse("pausado", d.onStage(3, running = false))
        // Ao retomar já no estágio 3, não há mordida velha para tocar.
        assertFalse(d.onStage(3, running = true))
        assertTrue(d.onStage(4, running = true))
    }

    private fun snapshot(remainingMs: Long, running: Boolean, deadline: Long?, phase: FocusPhase = FocusPhase.Focus) = FocusSnapshot(
        Pomodoro.initial().copy(running = running, deadlineMs = deadline, remainingMs = remainingMs, phase = phase),
        PomodoroConfig(), FocusMode.Pomodoro, StopwatchState(), emptyList(),
    )

    @Test fun next_bite_is_the_time_left_until_the_next_eighth_of_the_session() {
        val now = 1_000_000L
        val total = 25 * 60_000L
        // 25:00 restantes, estágio 0: a primeira mordida vem quando faltarem 7/8 = 21:52,5, ou seja, em 3:07,5.
        val start = snapshot(total, running = true, deadline = now + total)
        assertEquals(total / 8, nextBiteInMs(start, now))
        // No meio exato (estágio 4), a próxima mordida vem daqui a 1/8 do total.
        val middle = snapshot(total / 2, running = true, deadline = now + total / 2)
        assertEquals(total / 8, nextBiteInMs(middle, now))
        // Um segundo antes da mordida 5: falta 1 s.
        val almost = snapshot(total * 3 / 8 + 1_000, running = true, deadline = now + total * 3 / 8 + 1_000)
        assertEquals(1_000L, nextBiteInMs(almost, now))
    }

    @Test fun no_next_bite_when_paused_on_a_break_or_on_the_last_stage() {
        val now = 1_000_000L
        assertNull(nextBiteInMs(snapshot(600_000, running = false, deadline = null), now))
        assertNull(nextBiteInMs(snapshot(600_000, running = true, deadline = now + 600_000, phase = FocusPhase.ShortBreak), now))
        assertNull("estágio 8 (só o miolo)", nextBiteInMs(snapshot(0, running = true, deadline = now), now))
    }
}

class BiteLedgerTest {
    private val cycle = BiteKey(FocusPhase.Focus, completed = 0, durationMinutes = 25)

    @Test fun balloon_then_screen_on_the_same_bite_sounds_only_once() {
        val ledger = BiteLedger()
        // O balão toca a mordida 3 com o app em segundo plano; a tela estava um estágio atrás e, ao voltar, vê 2 -> 3.
        assertTrue("serviço toca a mordida 3", ledger.tryPlay(cycle, 3))
        assertFalse("a tela não repete a 3", ledger.tryPlay(cycle, 3))
        // A mordida seguinte, da tela, soa uma vez; se o serviço também a vir, não repete.
        assertTrue(ledger.tryPlay(cycle, 4))
        assertFalse(ledger.tryPlay(cycle, 4))
    }

    @Test fun screen_then_balloon_on_the_same_bite_sounds_only_once() {
        val ledger = BiteLedger()
        assertTrue(ledger.tryPlay(cycle, 1))
        assertFalse(ledger.tryPlay(cycle, 1))
    }

    @Test fun restarting_the_phase_resets_so_the_new_cycle_bites_again() {
        val ledger = BiteLedger()
        ledger.tryPlay(cycle, 1)
        ledger.tryPlay(cycle, 2)
        // Reiniciar: quem olha vê o estágio 0 e o livro zera.
        ledger.observe(cycle, 0)
        assertTrue("1ª mordida do novo ciclo é legítima", ledger.tryPlay(cycle, 1))
    }

    @Test fun a_new_cycle_key_never_suppresses_a_legitimate_bite() {
        val ledger = BiteLedger()
        ledger.tryPlay(cycle, 5)
        // Outro foco concluído, outra duração ou outra fase: ciclo novo.
        assertTrue(ledger.tryPlay(cycle.copy(completed = 1), 1))
        assertTrue(ledger.tryPlay(cycle.copy(completed = 1, durationMinutes = 50), 1))
        assertTrue(ledger.tryPlay(BiteKey(FocusPhase.ShortBreak, 1, 5), 1))
    }

    @Test fun observing_a_later_stage_of_the_same_cycle_does_not_reset() {
        val ledger = BiteLedger()
        ledger.tryPlay(cycle, 3)
        ledger.observe(cycle, 3)
        ledger.observe(cycle, 4)
        assertFalse("a 3 continua tocada", ledger.tryPlay(cycle, 3))
    }

    @Test fun biteKey_follows_phase_completed_and_duration_of_the_snapshot() {
        val s = FocusSnapshot(
            Pomodoro.initial().copy(completed = 2, durationMinutes = 30), PomodoroConfig(), FocusMode.Pomodoro, StopwatchState(), emptyList(),
        )
        assertEquals(BiteKey(FocusPhase.Focus, 2, 30), biteKey(s))
    }
}
