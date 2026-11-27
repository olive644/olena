package olenastudy.app.data.account

import java.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import olenastudy.app.domain.profile.StreakKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

private fun englishFixture(): JsonObject = Json.parseToJsonElement(
    requireNotNull(EnglishStreakAcceptanceTest::class.java.getResourceAsStream("/account/english-accepted-cases.json")) {
        "Run scripts/generate-english-streak-fixtures.mjs against the web sources."
    }.bufferedReader().use { it.readText() },
).jsonObject

@RunWith(Parameterized::class)
class EnglishStreakAcceptanceDifferentialTest(private val name: String, private val case: JsonObject) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{0}")
        fun cases(): List<Array<Any>> = englishFixture().getValue("cases").jsonArray.map { value ->
            val case = value.jsonObject
            arrayOf(case.getValue("name").jsonPrimitive.content, case)
        }
    }

    @Test fun `accepted rows and their order match actual web output`() {
        val activities = case.getValue("activities").jsonArray.map { it.jsonObject }
        val expected = case.getValue("acceptedIndices").jsonArray.map { it.jsonPrimitive.int }
        val accepted = EnglishStreakAcceptance.accepted(activities)
        assertEquals(name, expected, accepted.map { activities.indexOf(it) })
        accepted.forEach { row -> assertSame(activities[activities.indexOf(row)], row) }
    }
}

class EnglishStreakAcceptanceTest {
    @Test fun `minimal curriculum metadata matches exports from web`() {
        val fixture = englishFixture()
        assertEquals(fixture.getValue("bankSizes").jsonArray.map { it.jsonPrimitive.int }, EnglishStreakAcceptance.bankSizes)
        assertEquals(fixture.getValue("legacyA1Units").jsonArray.map { it.jsonPrimitive.int }, EnglishStreakAcceptance.legacyA1Units)
    }

    @Test fun `real callback resolves English pending but leaves future filtering to account adapter`() {
        val case = englishFixture().getValue("cases").jsonArray.map { it.jsonObject }
            .single { it.getValue("name").jsonPrimitive.content.startsWith("future-is-accepted") }
        val activities = case.getValue("activities").jsonArray.map { it.jsonObject }
        val accepted = EnglishStreakAcceptance.accepted(activities)
        assertTrue(accepted.any { it.getValue("completedAt").jsonPrimitive.content.startsWith("2099-") })
        val workspace = JsonObject(mapOf("focusSessions" to JsonArray(emptyList()), "practiceActivities" to JsonArray(activities))).toString()
        val source = AccountProfileStreaks.parse(AccountStreakItems("one", workspace, null, "America/Sao_Paulo"), "UTC", EnglishStreakAcceptance::accepted)!!
        val now = Instant.parse("2026-11-26T03:30:00Z").toEpochMilli()
        val values = source.valuesFor("one", now)!!
        assertTrue(values.pending.isEmpty())
        assertEquals(1, values.streaks.single { it.kind == StreakKind.English }.days)
        assertTrue(source.valuesFor("one", now + 86_400_000L)!!.streaks.isEmpty())
    }

    @Test fun `does not retain solved review seen or confirmation between calls or accounts`() {
        val case = englishFixture().getValue("cases").jsonArray.map { it.jsonObject }
            .single { it.getValue("name").jsonPrimitive.content.startsWith("mastery-twenty") }
        val activities = case.getValue("activities").jsonArray.map { it.jsonObject }
        assertTrue(EnglishStreakAcceptance.accepted(activities).isNotEmpty())
        assertTrue(EnglishStreakAcceptance.accepted(listOf(activities.last())).isEmpty())
        assertEquals(EnglishStreakAcceptance.accepted(activities), EnglishStreakAcceptance.accepted(activities))
    }
}
