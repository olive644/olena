package olenastudy.app.data.practice

import java.time.LocalDate
import olenastudy.app.domain.profile.DailyStreak
import org.junit.Assert.assertEquals
import org.junit.Test

class StudyDaysTest {
    private class Memory(var owner: String? = null) : PracticeStorage {
        val items = HashMap<String, String>()
        override fun raw(key: String) = items[key]
        override fun update(key: String, change: (String?) -> String?): Boolean {
            val next = change(items[key])
            if (next == null) items.remove(key) else items[key] = next
            return true
        }
        override fun owner() = owner
    }

    private val monday = LocalDate.of(2026, 12, 21)

    @Test fun acendeUmaVezPorDia() {
        val memory = Memory("ana")
        val days = StudyDays(memory)
        repeat(3) { days.mark(monday) }
        assertEquals(DailyStreak(setOf(monday)), days.pending("ana"))
        assertEquals(1, memory.items.getValue(StudyDays.KEY).lines().size)
    }

    @Test fun oDiaDeUmaContaNuncaValeParaOutra() {
        val memory = Memory("ana")
        val days = StudyDays(memory)
        days.mark(monday)
        assertEquals(DailyStreak(), days.pending("bia"))
        memory.owner = null
        days.mark(monday.plusDays(1))
        assertEquals(setOf(monday.plusDays(1)), days.pending("bia").days)
    }

    @Test fun saiDaEsperaSoQuandoAContaConfirma() {
        val days = StudyDays(Memory("ana"))
        days.mark(monday)
        days.freeze(setOf(monday.minusDays(1)))
        days.confirmed("ana", DailyStreak(setOf(monday)))
        assertEquals(DailyStreak(emptySet(), setOf(monday.minusDays(1))), days.pending("ana"))
        days.confirmed("ana", DailyStreak(setOf(monday), setOf(monday.minusDays(1))))
        assertEquals(DailyStreak(), days.pending("ana"))
    }
}
