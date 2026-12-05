package olenastudy.app.domain.math

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Paridade com a web. As amostras vêm de scripts/android/export-math-bank.mjs, que roda o código
 * TypeScript real: embaralhamento, partidas simuladas no motor e mesclagens de progresso.
 */
class MathParityTest {
    private val bank = MathBank.parse(File("src/main/assets/math/bank.json").readText())
    private val engine = MathEngine(bank)
    private val json = Json

    private fun resource(name: String) =
        json.parseToJsonElement(javaClass.getResource("/math/$name")!!.readText())

    private fun assertQuestion(expected: JsonObject, actual: MathQuestion, where: String) {
        assertEquals("$where id", expected["id"]!!.jsonPrimitive.content, actual.id)
        assertEquals("$where format", expected["format"]!!.jsonPrimitive.int, actual.format)
        assertEquals("$where expression", expected["expression"]!!.jsonPrimitive.content, actual.expression)
        assertEquals("$where answer", expected["answer"]!!.jsonPrimitive.double, actual.answer, 0.0)
        assertEquals("$where choices", expected["choices"]!!.jsonArray.map { it.jsonPrimitive.double }, actual.choices)
        assertEquals("$where seed", expected["seed"]!!.jsonPrimitive.int, actual.seed)
        assertEquals("$where topic", expected["topic"]!!.jsonPrimitive.content, actual.topic)
        assertEquals("$where budget", expected["budget"]!!.jsonPrimitive.int, actual.budget)
        assertEquals("$where drain", expected["drain"]!!.jsonPrimitive.int, actual.drain)
        assertEquals("$where source", expected["source"]!!.jsonPrimitive.content, actual.source)
        assertEquals("$where difficulty", expected["difficulty"]!!.jsonPrimitive.int, actual.difficulty)
        assertEquals("$where review", expected["review"]!!.jsonPrimitive.content, actual.review)
        expected["phase"]?.let { assertEquals("$where phase", it.jsonPrimitive.content, actual.phase.wire) }
        expected["position"]?.let {
            assertEquals("$where position", if (it is JsonNull) null else it.jsonPrimitive.int, actual.position)
        }
    }

    @Test
    fun embaralhamentoIgualAoDaWeb() {
        val samples = resource("shuffle-samples.json").jsonArray
        assertEquals(400, samples.size)
        for ((i, s) in samples.withIndex()) {
            val o = s.jsonObject
            val q = bank.challengeQuestion(
                o["course"]!!.jsonPrimitive.content, o["level"]!!.jsonPrimitive.int,
                o["index"]!!.jsonPrimitive.int, o["shuffle"]!!.jsonPrimitive.int,
            )
            assertQuestion(o["question"]!!.jsonObject, q, "amostra $i")
        }
    }

    @Test
    fun partidasSimuladasIguaisAsDaWeb() {
        for (run in resource("engine-traces.json").jsonArray) {
            val course = run.jsonObject["course"]!!.jsonPrimitive.content
            var p = emptyMasteryProgress()
            for ((step, item) in run.jsonObject["trace"]!!.jsonArray.withIndex()) {
                val t = item.jsonObject
                val where = "$course passo $step"
                val q = engine.nextMasteryQuestion(course, p)
                assertQuestion(t["question"]!!.jsonObject, q, where)
                val r = engine.assessMastery(
                    course, p, q, t["choice"]!!.jsonPrimitive.double, t["elapsed"]!!.jsonPrimitive.double,
                    t["streak"]!!.jsonPrimitive.int, t["timedOut"]!!.jsonPrimitive.boolean,
                )
                assertEquals("$where correct", t["correct"]!!.jsonPrimitive.boolean, r.correct)
                assertEquals("$where fast", t["fast"]!!.jsonPrimitive.boolean, r.fast)
                assertEquals("$where points", t["points"]!!.jsonPrimitive.int, r.points)
                assertEquals("$where message", t["message"]!!.jsonPrimitive.content, r.message)
                assertEquals("$where streak", t["nextStreak"]!!.jsonPrimitive.int, r.streak)
                val milestone = t["milestone"]!!
                assertEquals(
                    "$where milestone",
                    if (milestone is JsonNull) null
                    else MathMilestone(milestone.jsonObject["topic"]!!.jsonPrimitive.content, milestone.jsonObject["courseComplete"]!!.jsonPrimitive.boolean),
                    r.milestone,
                )
                val outcome = t["finalOutcome"]!!
                assertEquals("$where finalOutcome", if (outcome is JsonNull) null else outcome.jsonPrimitive.content, r.finalOutcome)
                val expected = t["progress"]!!.jsonObject
                assertEquals("$where progress", expected, MathProgressCodec.encode(r.progress))
                assertEquals("$where ordem das chaves", expected.toString(), MathProgressCodec.encode(r.progress).toString())
                assertEquals("$where percent", t["percent"]!!.jsonPrimitive.int, masteryCompletion(r.progress).percent)
                assertTrue("$where valido", validMasteryProgress(r.progress))
                p = r.progress
            }
            assertEquals("$course concluido", 63, p.confirmed)
            assertEquals(100, masteryCompletion(p).percent)
        }
    }

    @Test
    fun mesclagemIgualADaWeb() {
        for ((i, m) in resource("merge-samples.json").jsonArray.withIndex()) {
            val o = m.jsonObject
            val text = JsonObject(mapOf("foundations" to o["a"]!!, "school" to o["b"]!!)).toString()
            val parsed = MathProgressCodec.parseMasteryProgress(text)
            assertEquals("amostra $i valida", o["valid"]!!.jsonPrimitive.boolean, parsed.containsKey("foundations"))
            val merged = mergeMasteryProgress(parsed.getValue("foundations"), parsed.getValue("school"))
            assertEquals("amostra $i", o["merged"]!!.jsonObject, MathProgressCodec.encode(merged))
        }
    }

    @Test
    fun todasAsQuestoesTemExplicacaoQueConfereComAResposta() {
        for (course in bank.courses) for ((level, entries) in course.levels.withIndex()) for ((index, entry) in entries.withIndex()) {
            val lines = entry.explanation!!
            assertTrue("${course.id} $level $index", lines.last().startsWith("Resposta: "))
        }
    }

    @Test
    fun registroInvalidoNaoEntra() {
        assertTrue(MathProgressCodec.parseMasteryProgress("{\"foundations\":{\"level\":9}}").isEmpty())
        assertTrue(MathProgressCodec.parseMasteryProgress("nao e json").isEmpty())
        val ok = MathProgressCodec.encodeAll(mapOf("foundations" to emptyMasteryProgress()))
        assertTrue(MathProgressCodec.parseMasteryProgress(ok).containsKey("foundations"))
        val wrongCourse = JsonObject(mapOf("lua" to MathProgressCodec.encode(emptyMasteryProgress()))).toString()
        assertFalse(MathProgressCodec.parseMasteryProgress(wrongCourse).containsKey("lua"))
    }

    @Test
    fun migraV3ParaV5ComoAWeb() {
        val v3 = "{\"foundations\":{\"level\":0,\"mastery\":3,\"correct\":3,\"best\":40,\"mastered\":0," +
            "\"solved\":[7,0,0,0,0,0],\"seen\":[15,0,0,0,0,0]}}"
        val all = MathProgressCodec.readMathGame(v3, null, null)
        val p = all.getValue("foundations")
        assertEquals(listOf(7, 0, 0, 0, 0, 0), p.solved)
        assertEquals(40, p.best)
        assertEquals(0, p.confirmed)
        assertTrue(validMasteryProgress(p))
    }

    @Test
    fun relogioEReservaComoAWeb() {
        assertEquals(Pair(29, 1), ArcadeClock.questionTiming(6, 1))
        assertEquals(63.0, ArcadeClock.reserve(60.0, true, false, true), 0.0)
        assertEquals(62.0, ArcadeClock.reserve(60.0, true, false, false), 0.0)
        assertEquals(90.0, ArcadeClock.reserve(89.0, true, false, true), 0.0)
        assertEquals(56.0, ArcadeClock.reserve(60.0, false, true, false), 0.0)
        assertEquals(60.0, ArcadeClock.reserve(3.0, false, true, false), 0.0)
        assertEquals(60.0, ArcadeClock.reserve(20.0, true, false, false, final = true), 0.0)
        assertEquals(4, ArcadeClock.xp(18))
        assertEquals(0, ArcadeClock.xp(0))
    }

    @Test
    fun notationMatchesWeb() {
        val samples = resource("notation-samples.json").jsonArray
        assertTrue(samples.size > 2000)
        for (sample in samples) {
            val (input, expected) = sample.jsonArray.map { it.jsonPrimitive.content }
            assertEquals(input, expected, MathNotation.format(input))
        }
    }
}
