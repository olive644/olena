package olenastudy.app.domain.profile

import java.time.Instant
import java.time.ZoneId
import olenastudy.app.domain.focus.FocusRecord
import org.junit.Assert.*
import org.junit.Test

class ProfileStreaksTest {
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val now = Instant.parse("2026-11-27T15:00:00Z").toEpochMilli()
    private fun record(ago: Long, mode: String = "pomodoro", minutes: Int = 25) = FocusRecord(now - ago * 86_400_000L, minutes, mode)
    private fun days(records: List<FocusRecord>, kind: StreakKind) = ProfileStreaks.values(records, now, zone).find { it.kind == kind }?.days ?: 0

    @Test fun emptyHasNoInventedPractice() { assertTrue(ProfileStreaks.values(emptyList(), now, zone).isEmpty()) }
    @Test fun duplicatesDoNotInflateAndModesRemainSeparate() {
        val records = listOf(record(0), record(0), record(1), record(0, "timer"))
        assertEquals(2, days(records, StreakKind.Pomodoro)); assertEquals(1, days(records, StreakKind.Timer))
    }
    @Test fun yesterdayKeepsPomodoroButNotWiltedTimer() {
        val records = listOf(record(1), record(2), record(1, "timer"))
        assertEquals(2, days(records, StreakKind.Pomodoro)); assertEquals(0, days(records, StreakKind.Timer))
    }
    @Test fun gapsFutureAndZeroNeverCount() {
        assertEquals(1, days(listOf(record(0), record(2), record(-1), record(1, minutes = 0)), StreakKind.Pomodoro))
    }
    @Test fun localMidnightAndLeapDay() {
        val time = Instant.parse("2024-03-01T02:59:59Z").toEpochMilli()
        val records = listOf(FocusRecord(time, 1), FocusRecord(time - 86_400_000L, 1))
        assertEquals(2, ProfileStreaks.values(records, time, zone).single().days)
        assertTrue(ProfileStreaks.values(records, time + 1000, zone).isEmpty())
    }
    @Test fun futurePracticeUsesAcceptedActivityAndExpiresAt24Hours() {
        val records = listOf(
            PracticeStreakRecord(StreakKind.Mathematics, now - 1, 1),
            PracticeStreakRecord(StreakKind.Mathematics, now - 86_400_000L, 1),
            PracticeStreakRecord(StreakKind.English, now - 86_400_000L, 5),
            PracticeStreakRecord(StreakKind.English, now, 0),
            PracticeStreakRecord(StreakKind.English, now + 1, 5),
        )
        assertEquals(listOf(ProfileStreak(StreakKind.Mathematics, 2)), ProfileStreaks.values(emptyList(), now, zone, records))
    }
}
