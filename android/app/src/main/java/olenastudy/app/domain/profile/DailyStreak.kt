package olenastudy.app.domain.profile

import java.time.LocalDate

/**
 * Sequência única da conta, a mesma regra de `daily-streak.ts`: um dia do calendário conta no máximo uma vez e um
 * dia perdido apaga o fogo e zera a sequência, a não ser que o usuário a descongele: o gelo cobre o dia e não soma.
 */
data class DailyStreak(val days: Set<LocalDate> = emptySet(), val frozen: Set<LocalDate> = emptySet()) {
    data class Status(val count: Int, val activeToday: Boolean, val freezes: Int)

    val freezesLeft: Int get() = (FREEZES - frozen.size).coerceAtLeast(0)

    /** União de dois aparelhos. Atividade vence o gelo, e o congelamento volta ao saldo. */
    operator fun plus(other: DailyStreak): DailyStreak {
        val all = days + other.days
        return DailyStreak(all, frozen + other.frozen - all)
    }

    /** Os dias perdidos até ontem que o usuário ainda pode descongelar. Vazio quando nada se perdeu ou o saldo não cobre todos. */
    fun rescue(today: LocalDate): Set<LocalDate> {
        val last = (days + frozen).filter { it < today }.maxOrNull() ?: return emptySet()
        val missed = mutableSetOf<LocalDate>()
        var day = last.plusDays(1)
        while (day < today) {
            missed += day
            if (missed.size > freezesLeft) return emptySet()
            day = day.plusDays(1)
        }
        return missed
    }

    /** A sequência descongelada: só acontece quando o usuário pede. */
    fun thaw(today: LocalDate): DailyStreak = copy(frozen = frozen + rescue(today))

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
