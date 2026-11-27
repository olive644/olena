package olenastudy.app.data.account

import java.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import olenastudy.app.domain.profile.StreakKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountProfileStreaksTest {
    private val now = Instant.parse("2026-11-27T03:30:00Z").toEpochMilli()
    private fun parse(
        focus: String = "[]", practice: String = "[]", days: String? = null,
        accountZone: String? = null, deviceZone: String = "UTC",
        accept: ((List<JsonObject>) -> List<JsonObject>)? = null,
    ) = AccountProfileStreaks.parse(
        AccountStreakItems("accountA", """{"focusSessions":$focus,"practiceActivities":$practice}""", days, accountZone),
        deviceZone, accept,
    )!!
    private fun AccountStreakData.counts(at: Long = now) = valuesFor("accountA", at)!!.streaks.associate { it.kind to it.days }
    private fun focus(at: String, mode: String = "pomodoro", duration: String = "25") =
        """{"id":"focus:$at","subjectId":"a","completedAt":"$at","durationMinutes":$duration,"mode":"$mode"}"""
    private fun activity(id: String, island: String, at: String, answers: String = "1", correct: String = "1") =
        """{"id":"$id","islandId":"$island","completedAt":"$at","answers":$answers,"correct":$correct}"""

    @Test fun `combines workspace completions and legacy dates without creating focus records`() {
        val source = parse(
            focus = "[${focus("2026-11-27T02:00:00Z")}]",
            days = """["2026-11-25","2026-11-26","2026-11-26","2026-11-28","2026-02-30",7]""",
        )
        assertEquals(mapOf(StreakKind.Pomodoro to 2), source.counts())
        assertTrue(source.valuesFor("accountA", now)!!.pending.isEmpty())
    }

    @Test fun `uses Brazilian account zone then Brazilian device then Sao Paulo`() {
        val records = "[${focus("2026-11-26T15:00:00Z")},${focus("2026-11-27T03:10:00Z")}]"
        assertEquals(2, parse(focus = records).counts()[StreakKind.Pomodoro])
        assertEquals(1, parse(focus = records, accountZone = "America/Manaus", deviceZone = "America/Sao_Paulo").counts()[StreakKind.Pomodoro])
        assertEquals("America/Manaus", parse(accountZone = "Europe/London", deviceZone = "America/Manaus").zone.id)
        assertEquals("America/Sao_Paulo", parse(accountZone = "invalid", deviceZone = "UTC").zone.id)
        assertEquals("America/Sao_Paulo", parse(accountZone = "\"America/Manaus\"").zone.id)
    }

    @Test fun `timer from account remains valid after midnight until exact 24h boundary`() {
        val time = Instant.parse("2026-11-27T02:00:00Z").toEpochMilli()
        val source = parse(focus = "[${focus("2026-11-27T02:00:00Z", "timer")}]")
        assertEquals(1, source.counts()[StreakKind.Timer])
        assertEquals(1, source.counts(time + 86_400_000L - 1)[StreakKind.Timer])
        assertFalse(source.counts(time + 86_400_000L).containsKey(StreakKind.Timer))
    }

    @Test fun `filters future timestamps even in the current calendar day`() {
        val source = parse(
            focus = "[${focus("2026-11-27T03:40:00Z")},${focus("2026-11-27T03:40:00Z", "timer")} ]",
            practice = "[${activity("future", "math", "2026-11-27T03:40:00Z")} ]",
        )
        assertTrue(source.counts().isEmpty())
    }

    @Test fun `math reads completed practice activities not rewards or future island names`() {
        val rows = listOf(
            activity("a", "math:foundations", "2026-11-26T15:00:00Z"),
            activity("b", "mathematics", "2026-11-27T03:10:00Z"),
            activity("c", "mathematics-future", "2026-11-25T15:00:00Z"),
            activity("d", "chemistry", "2026-11-25T15:00:00Z"),
        )
        assertEquals(mapOf(StreakKind.Mathematics to 2), parse(practice = rows.joinToString(",", "[", "]")).counts())
    }

    @Test fun `invalid numeric strings attempts and dates never manufacture days`() {
        val source = parse(
            focus = "[${focus("2026-11-27T03:10:00Z", duration = "\"25\"")},${focus("bad")},${focus("2026-11-27T03:10:00Z", duration = "0")} ]",
            practice = "[${activity("a", "math", "2026-11-27T03:10:00Z", "0", "0")},${activity("b", "math", "2026-11-27T03:10:00Z", "1", "2")},${activity("c", "math", "bad")},${activity("unsafe", "math", "2026-11-27T03:10:00Z", "1e100", "1")} ]",
        )
        assertTrue(source.counts().isEmpty())
    }

    @Test fun `unvalidated English is pending even when answers look plausible`() {
        val source = parse(practice = "[${activity("locked", "english", "2026-11-27T03:10:00Z")} ]")
        assertTrue(source.counts().isEmpty())
        assertEquals(setOf(StreakKind.English), source.valuesFor("accountA", now)!!.pending)
    }

    @Test fun `English integration sees all activities and only accepted rows contribute`() {
        val rows = listOf(
            activity("first", "english", "2026-11-26T15:00:00Z"),
            activity("second", "languages", "2026-11-27T03:10:00Z"),
            activity("locked", "english", "2026-11-25T15:00:00Z"),
            activity("math", "math", "2026-11-27T03:10:00Z"),
        )
        // Stub do contrato de aceitação, não simula validação curricular nem prova o módulo Inglês.
        val source = parse(practice = rows.joinToString(",", "[", "]"), accept = { raw ->
            assertEquals(4, raw.size)
            raw.take(2)
        })
        assertEquals(2, source.counts()[StreakKind.English])
        assertTrue(source.valuesFor("accountA", now)!!.pending.isEmpty())
    }

    @Test fun `acceptance cannot inject rows from another payload`() {
        val foreign = Json.parseToJsonElement(activity("foreign", "english", "2026-11-27T03:10:00Z")) as JsonObject
        assertNull(AccountProfileStreaks.parse(AccountStreakItems("accountA", null, null, null), "UTC") { listOf(foreign) })
    }

    @Test fun `does not leak cached results on account switch or signout`() {
        val source = parse(days = """["2026-11-27"]""")
        assertNotNull(source.valuesFor("accountA", now))
        assertNull(source.valuesFor("accountB", now))
        assertNull(source.valuesFor(null, now))
    }

    @Test fun `distinguishes absent account items from unreadable payloads`() {
        assertTrue(AccountProfileStreaks.parse(AccountStreakItems("accountA", null, null, null), "UTC")!!.counts().isEmpty())
        for (bad in listOf("", "null", "[]", "{}", "broken", """{"focusSessions":{}}""", """{"focusSessions":[],"practiceActivities":null}""")) {
            assertNull(bad, AccountProfileStreaks.parse(AccountStreakItems("accountA", bad, null, null), "UTC"))
        }
        assertNull(AccountProfileStreaks.parse(AccountStreakItems("accountA", null, "{}", null), "UTC"))
    }

    @Test fun `active session recovery never becomes completed history`() {
        assertFalse(AccountProfileStreaks.keys.contains("olena.focus-session.v1"))
        val source = AccountProfileStreaks.parse(AccountStreakItems("accountA", """{"focusSessions":[],"running":true,"completed":42,"elapsedMilliseconds":600000}""", null, null), "UTC")!!
        assertTrue(source.counts().isEmpty())
    }
}
