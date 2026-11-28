package olenastudy.app.data.account

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.SequenceInputStream
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import olenastudy.app.data.network.NetworkException
import olenastudy.app.data.network.NetworkFailure
import org.junit.Assert.*
import org.junit.Test

class WorkspaceStreakProjectionTest {
    private fun rest(inner: String): ByteArray = JsonPrimitive(inner).toString().toByteArray(Charsets.UTF_8)
    private fun project(inner: String, limits: WorkspaceProjectionLimits = WorkspaceProjectionLimits()): String =
        WorkspaceStreakProjection.readRest(rest(inner).inputStream(), limits)!!
    private fun largeNotes(length: Int, tail: String = "\",\"focusSessions\":[]}"): InputStream {
        val prefix = JsonPrimitive("{\"notes\":\"").toString().dropLast(1).toByteArray()
        val suffix = JsonPrimitive(tail).toString().drop(1).toByteArray()
        val filler = object : InputStream() {
            var remaining = length
            override fun read(): Int = if (remaining-- > 0) 'x'.code else -1
            override fun read(buffer: ByteArray, offset: Int, count: Int): Int {
                if (remaining <= 0) return -1
                val size = minOf(count, remaining)
                buffer.fill('x'.code.toByte(), offset, offset + size)
                remaining -= size
                return size
            }
        }
        return SequenceInputStream(java.util.Collections.enumeration(listOf(ByteArrayInputStream(prefix), filler, ByteArrayInputStream(suffix))))
    }
    private fun tooLarge(block: () -> Unit) {
        try { block(); fail("expected bounded refusal") }
        catch (failure: NetworkException) { assertEquals(NetworkFailure.TooLarge, failure.failure) }
    }
    private fun invalid(block: () -> Unit) {
        try { block(); fail("expected invalid response") }
        catch (_: WorkspaceProjectionFormatException) { }
    }

    @Test fun `projects only fields used by focus and practice acceptance`() {
        val input = """{"notes":[{"text":"PRIVATE NOTE","assets":["PRIVATE ASSET"]}],"focusSessions":[{"id":"f","subjectId":"private","completedAt":"2026-11-27T03:00:00Z","durationMinutes":2.5,"mode":"timer","note":"PRIVATE"}],"practiceActivities":[{"id":"p","islandId":"english","islandName":"Private label","answers":1,"correct":1,"completedAt":"2026-11-27T03:00:00Z","englishAttempt":{"curriculum":4,"area":"english","part":0,"mode":"practice","questions":[0],"correctQuestions":[0],"text":"PRIVATE QUESTION"}}]}"""
        val result = project(input)
        assertFalse(result.contains("PRIVATE"))
        assertFalse(result.contains("subjectId"))
        val values = Json.parseToJsonElement(result).jsonObject
        assertEquals(setOf("focusSessions", "practiceActivities"), values.keys)
        assertEquals("2.5", values.getValue("focusSessions").jsonArray[0].jsonObject.getValue("durationMinutes").jsonPrimitive.content)
        assertEquals(1, EnglishStreakAcceptance.accepted(values.getValue("practiceActivities").jsonArray.map { it.jsonObject }).size)
    }

    @Test fun `reads over old one MB limit without retaining discarded note`() {
        assertEquals("""{"focusSessions":[]}""", WorkspaceStreakProjection.readRest(largeNotes(3_000_000)))
    }

    @Test fun `reads full twenty million character contract with bounded output and refuses next character`() {
        val overhead = "{\"notes\":\"".length + "\",\"focusSessions\":[]}".length
        val filler = 20_000_000 - overhead
        assertEquals("""{"focusSessions":[]}""", WorkspaceStreakProjection.readRest(largeNotes(filler)))
        tooLarge { WorkspaceStreakProjection.readRest(largeNotes(filler + 1)) }
    }

    @Test fun `counts actual UTF8 wire bytes independently of decoded UTF16 units`() {
        val input = """{"ignored":"á🍅","focusSessions":[]}"""
        val bytes = rest(input)
        assertNotNull(WorkspaceStreakProjection.readRest(bytes.inputStream(), WorkspaceProjectionLimits(wireBytes = bytes.size.toLong(), workspaceChars = input.length)))
        tooLarge { WorkspaceStreakProjection.readRest(bytes.inputStream(), WorkspaceProjectionLimits(wireBytes = bytes.size.toLong() - 1)) }
        tooLarge { WorkspaceStreakProjection.readRest(bytes.inputStream(), WorkspaceProjectionLimits(workspaceChars = input.length - 1)) }
    }

    @Test fun `handles escaped REST characters escaped property names and escaped nested strings`() {
        val input = """{"\u0066ocusSessions":[{"id":"a\"b\\c\n\t\uD83C\uDF45","completedAt":"2026-11-27T03:00:00Z","durationMinutes":1}],"notes":"x\"y"}"""
        val projected = Json.parseToJsonElement(project(input)).jsonObject
        val original = Json.parseToJsonElement(input).jsonObject
        assertEquals(original.getValue("focusSessions"), projected.getValue("focusSessions"))
        val escapedEnvelope = buildString {
            append('"'); input.forEach { append("\\u" + it.code.toString(16).padStart(4, '0')) }; append('"')
        }
        assertEquals(project(input), WorkspaceStreakProjection.readRest(escapedEnvelope.byteInputStream()))
    }

    @Test fun `distinguishes actual REST null from string null and wrong envelopes`() {
        assertNull(WorkspaceStreakProjection.readRest(" \n null\t".byteInputStream()))
        for (body in listOf("", "{}", "[]", "false", "7", "null true", "\"{}\"null", "\"unterminated")) invalid {
            WorkspaceStreakProjection.readRest(body.byteInputStream())
        }
        invalid { project("null") }
        invalid { project("[]") }
    }

    @Test fun `validates discarded JSON instead of returning partial success`() {
        for (inner in listOf(
            """{"focusSessions":[],"notes":[1,]}""", """{"focusSessions":[],"notes":{"a":}}""",
            """{"focusSessions":[],"notes":00}""", """{"focusSessions":[],"notes":1.}""",
            """{"focusSessions":[],"notes":1e}""", """{"focusSessions":[],"notes":tru}""",
            """{"focusSessions":[],"notes":"\q"}""", """{"focusSessions":[],"notes":"\uZZZZ"}""",
            """{"focusSessions":[],"notes":"unterminated}""", """{"focusSessions":[]} []""",
        )) invalid { project(inner) }
    }

    @Test fun `enforces depth for discarded and selected values`() {
        assertEquals("""{"focusSessions":[]}""", project("""{"notes":[0],"focusSessions":[]}""", WorkspaceProjectionLimits(depth = 3)))
        tooLarge { project("""{"notes":[[0]],"focusSessions":[]}""", WorkspaceProjectionLimits(depth = 3)) }
        tooLarge { project("""{"focusSessions":[{"id":[[[0]]]}]}""", WorkspaceProjectionLimits(depth = 4)) }
    }

    @Test fun `enforces rows projection row and retained node budgets without truncation`() {
        tooLarge { project("""{"focusSessions":[{},{},{}]}""", WorkspaceProjectionLimits(rows = 2)) }
        val one = """{"focusSessions":[{"id":"one"}]}"""
        val projected = project(one)
        assertEquals(projected, project(one, WorkspaceProjectionLimits(projectedChars = projected.length, rowChars = """{"id":"one"}""".length, nodes = 4)))
        tooLarge { project(one, WorkspaceProjectionLimits(projectedChars = projected.length - 1)) }
        tooLarge { project(one, WorkspaceProjectionLimits(rowChars = """{"id":"one"}""".length - 1)) }
        tooLarge { project(one, WorkspaceProjectionLimits(nodes = 3)) }
    }

    @Test fun `unknown huge property names are skipped and duplicate known keys retain last wins semantics`() {
        val inner = """{"${"k".repeat(10_000)}":"ignored","focusSessions":[{"durationMinutes":3,"durationMinutes":5}],"focusSessions":[]}"""
        assertEquals(JsonArray(emptyList()), Json.parseToJsonElement(project(inner)).jsonObject["focusSessions"])
    }

    @Test fun `wrong shapes cannot become valid English through fallback`() {
        val inner = """{"focusSessions":[],"practiceActivities":[{"id":"one","islandId":"english","completedAt":"2026-11-27T03:00:00Z","answers":1,"correct":1,"englishA1Attempt":{"notes":"discard"},"englishAttempt":{"curriculum":4,"area":"english","part":0,"mode":"practice","questions":[0],"correctQuestions":[0]}}]}"""
        val activities = Json.parseToJsonElement(project(inner)).jsonObject.getValue("practiceActivities").jsonArray.map { it.jsonObject }
        assertTrue(EnglishStreakAcceptance.accepted(activities).isEmpty())
        assertEquals(JsonObject(emptyMap()), activities.single()["englishA1Attempt"])
    }

    @Test fun `projection preserves all twelve differential English acceptance examples`() {
        val stream = javaClass.getResourceAsStream("/account/english-accepted-cases.json")!!
        val cases = Json.parseToJsonElement(stream.bufferedReader().use { it.readText() }).jsonObject.getValue("cases").jsonArray
        for (case in cases) {
            val original = case.jsonObject.getValue("activities").jsonArray.map { it.jsonObject }
            val workspace = JsonObject(mapOf("focusSessions" to JsonArray(emptyList()), "practiceActivities" to JsonArray(original))).toString()
            val projected = Json.parseToJsonElement(project(workspace)).jsonObject.getValue("practiceActivities").jsonArray.map { it.jsonObject }
            assertEquals(case.jsonObject.getValue("name").toString(),
                EnglishStreakAcceptance.accepted(original).map { original.indexOf(it) },
                EnglishStreakAcceptance.accepted(projected).map { projected.indexOf(it) })
        }
    }

    @Test fun `account streak adapter produces identical values before and after projection`() {
        val original = """{"notes":"discard","focusSessions":[{"id":"f1","mode":"timer","durationMinutes":2,"completedAt":"2026-11-27T03:00:00Z"},{"id":"f2","mode":"pomodoro","durationMinutes":25,"completedAt":"2026-11-26T03:00:00Z"}],"practiceActivities":[{"id":"m1","islandId":"math:1","answers":1,"correct":1,"completedAt":"2026-11-27T03:00:00Z"},{"id":"e1","islandId":"english","answers":1,"correct":1,"completedAt":"2026-11-27T03:00:00Z","englishAttempt":{"curriculum":4,"area":"english","part":0,"mode":"practice","questions":[0],"correctQuestions":[0]}},{"id":"future","islandId":"math:1","answers":1,"correct":1,"completedAt":"2026-11-29T03:00:00Z"}]}"""
        fun parse(workspace: String) = AccountProfileStreaks.parse(
            AccountStreakItems("uid1", workspace, "[]", "America/Sao_Paulo"),
            "America/Sao_Paulo", EnglishStreakAcceptance::accepted,
        )!!
        val now = java.time.Instant.parse("2026-11-27T04:00:00Z").toEpochMilli()
        val before = parse(original)
        val after = parse(project(original))
        assertEquals(before.valuesFor("uid1", now), after.valuesFor("uid1", now))
        assertEquals(4, after.valuesFor("uid1", now)!!.streaks.size)
        assertNull(after.valuesFor("otherUid", now))
    }
}
