package olenastudy.app.domain.profile

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class DailyStreakTest {
    private fun day(number: Int) = LocalDate.of(2026, 12, number)
    private fun days(vararg numbers: Int) = numbers.map(::day).toSet()

    @Test fun contaUmPorDiaESegueVivaAteOFimDoDiaSeguinte() {
        val record = DailyStreak(days(10, 11))
        assertEquals(DailyStreak.Status(2, true, 2), record.status(day(11)))
        assertEquals(2, record.status(day(12)).count)
        assertEquals(0, record.status(day(13)).count)
    }

    @Test fun gastaOGeloSemSomarODiaCongelado() {
        val settled = DailyStreak(days(10, 11)).settle(day(13))
        assertEquals(days(12), settled.frozen)
        assertEquals(DailyStreak.Status(2, false, 1), settled.status(day(13)))
        assertEquals(settled, settled.settle(day(13)))
    }

    @Test fun semSaldoParaTodosNaoGastaNenhum() {
        val record = DailyStreak(days(1))
        assertEquals(record, record.settle(day(5)))
    }

    @Test fun atividadeDeOutroAparelhoDevolveOGelo() {
        val merged = DailyStreak(days(10), days(11)) + DailyStreak(days(11))
        assertEquals(DailyStreak(days(10, 11)), merged)
    }
}
