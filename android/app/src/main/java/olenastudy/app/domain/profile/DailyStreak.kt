package olenastudy.app.domain.profile

import java.time.LocalDate

/**
 * Sequência única da conta, a mesma regra de `daily-streak.ts`: um dia do calendário conta no máximo uma vez e um
 * dia perdido pode ser coberto por um congelamento, que é gasto sozinho, segura a sequência e não soma um dia.
 */
data class DailyStreak(val days: Set<LocalDate> = emptySet(), val frozen: Set<LocalDate> = emptySet()) {
    data class Status(val count: Int, val activeToday: Boolean, val freezes: Int)

    val freezesLeft: Int get() = (FREEZES - frozen.size).coerceAtLeast(0)

    /** União de dois aparelhos. Atividade vence o gelo, e o congelamento volta ao saldo. */
    operator fun plus(other: DailyStreak): DailyStreak {
        val all = days + other.days
        return DailyStreak(all, frozen + other.frozen - all)
    }

    /** Gasta o gelo nos dias perdidos até ontem. Sem saldo para todos, nenhum é gasto. */
    fun settle(today: LocalDate): DailyStreak {
        val last = (days + frozen).filter { it < today }.maxOrNull() ?: return this
        val missed = mutableListOf<LocalDate>()
        var day = last.plusDays(1)
        while (day < today) {
            missed += day
            if (missed.size > freezesLeft) return this
            day = day.plusDays(1)
        }
        return if (missed.isEmpty()) this else copy(frozen = frozen + missed)
    }

    fun status(today: LocalDate): Status {
        val covered = days + frozen
        var cursor = if (today in covered) today else today.minusDays(1)
        var count = 0
        while (cursor in covered) {
            if (cursor in days) count++
            cursor = cursor.minusDays(1)
        }
        return Status(count, today in days, freezesLeft)
    }

    companion object {
        /** Saldo inicial. A loja de moedas, quando existir, soma os comprados a este valor. */
        const val FREEZES = 2
    }
}
