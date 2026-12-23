package olenastudy.app.domain.profile

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import olenastudy.app.domain.focus.FocusFlower
import olenastudy.app.domain.focus.FocusRecord

/** Só [StreakKind.Daily] aparece na tela. As outras são o histórico por modalidade, sem selo próprio. */
enum class StreakKind { Pomodoro, Timer, Mathematics, English, Daily }

data class ProfileStreak(
    val kind: StreakKind,
    val days: Int,
    /** Semana e saldo de gelo da sequência única. */
    val record: DailyStreak? = null,
    val today: java.time.LocalDate? = null,
)

/** Atividades aceitas pelo módulo de prática, nunca tentativas pendentes ou prévias. */
data class PracticeStreakRecord(val kind: StreakKind, val completedAtMs: Long, val answers: Int)

/** Calendário local da web. Nenhum contador separado ou progresso fictício para ilhas futuras. */
object ProfileStreaks {
    fun daily(days: Collection<LocalDate>, today: LocalDate): Int {
        val dates = days.filter { it <= today }.toSet()
        var cursor = if (today in dates) today else today.minusDays(1)
        var count = 0
        while (cursor in dates) { count++; cursor = cursor.minusDays(1) }
        return count
    }

    fun values(
        focus: List<FocusRecord>,
        nowMs: Long,
        zone: ZoneId,
        practice: List<PracticeStreakRecord> = emptyList(),
    ): List<ProfileStreak> {
        fun day(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
        val today = day(nowMs)
        val valid = focus.filter { it.durationMinutes > 0 && it.completedAtMs <= nowMs }
        val pomodoro = daily(valid.filter { it.mode == "pomodoro" }.map { day(it.completedAtMs) }, today)
        val timer = if (FocusFlower.state(valid, nowMs, zone).wilted) 0 else
            daily(valid.filter { it.mode != "pomodoro" }.map { day(it.completedAtMs) }, today)
        fun practiceDays(kind: StreakKind): Int {
            val records = practice.filter { it.kind == kind && it.answers > 0 && it.completedAtMs <= nowMs }
            val last = records.maxOfOrNull { it.completedAtMs } ?: return 0
            if (nowMs - last >= 86_400_000L) return 0
            return daily(records.map { day(it.completedAtMs) }, today)
        }
        return listOf(
            ProfileStreak(StreakKind.Pomodoro, pomodoro), ProfileStreak(StreakKind.Timer, timer),
            ProfileStreak(StreakKind.Mathematics, practiceDays(StreakKind.Mathematics)),
            ProfileStreak(StreakKind.English, practiceDays(StreakKind.English)),
        ).filter { it.days > 0 }
    }
}
