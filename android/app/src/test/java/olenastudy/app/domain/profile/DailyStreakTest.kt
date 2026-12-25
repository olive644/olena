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

    @Test fun umDiaSemEstudarZeraEOGeloSoEntraQuandoOUsuarioPede() {
        val record = DailyStreak(days(10, 11))
        assertEquals(DailyStreak.Status(0, false, 2), record.status(day(13)))
        assertEquals(days(12), record.rescue(day(13)))
        val thawed = record.thaw(day(13))
        assertEquals(days(12), thawed.frozen)
        assertEquals(DailyStreak.Status(2, false, 1), thawed.status(day(13)))
        assertEquals(emptySet<LocalDate>(), thawed.rescue(day(13)))
    }

    @Test fun quemJaEstudouHojeAindaPodeDescongelarOntem() {
        val record = DailyStreak(days(10, 11, 13))
        assertEquals(1, record.status(day(13)).count)
        assertEquals(3, record.thaw(day(13)).status(day(13)).count)
        // No dia seguinte a chance passou: o fogo novo segue sozinho.
        assertEquals(emptySet<LocalDate>(), record.rescue(day(14)))
    }

    @Test fun semSaldoParaTodosNaoHaOQueDescongelar() {
        val record = DailyStreak(days(1))
        assertEquals(emptySet<LocalDate>(), record.rescue(day(5)))
        assertEquals(record, record.thaw(day(5)))
        assertEquals(emptySet<LocalDate>(), DailyStreak().rescue(day(5)))
    }

    @Test fun atividadeDeOutroAparelhoDevolveOGelo() {
        val merged = DailyStreak(days(10), days(11)) + DailyStreak(days(11))
        assertEquals(DailyStreak(days(10, 11)), merged)
    }
}
