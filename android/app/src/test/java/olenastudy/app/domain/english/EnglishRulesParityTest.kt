package olenastudy.app.domain.english

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** As regras de Inglês do Kotlin contra as amostras geradas pelo código da web (scripts/android/export-english-rules.mjs). */
class EnglishRulesParityTest {
    private val rules = EnglishRules(File("src/main/assets/english/rules.json").readText())
    private val samples = Json.parseToJsonElement(javaClass.getResource("/english/parity.json")!!.readText()).jsonObject
    private fun ints(array: JsonArray) = array.map { it.jsonPrimitive.int }

    @Test fun eight_parts_in_the_web_order() {
        assertEquals(listOf(0, 1, 2, 3, 6, 4, 7, 5), rules.partOrder)
        assertEquals(8, rules.partCount)
    }

    @Test fun confirmations_match_the_web() {
        samples.getValue("confirmations").jsonArray.forEachIndexed { part, seeds ->
            seeds.jsonArray.forEachIndexed { seed, expected -> assertEquals("parte $part, semente $seed", ints(expected.jsonArray), rules.confirmation(part, seed)) }
        }
    }

    @Test fun readiness_matches_the_web() {
        samples.getValue("ready").jsonArray.forEachIndexed { part, expected ->
            val all = (0 until rules.bankSize(part)).toList()
            val actual = listOf(rules.learningReady(part, all), rules.learningReady(part, all.take(40)), rules.learningReady(part, emptyList()))
            assertEquals("parte $part", expected.jsonArray.map { it.jsonPrimitive.boolean }, actual)
        }
    }

    @Test fun word_order_is_the_same_scramble_as_the_web() {
        for (item in samples.getValue("scrambles").jsonArray) {
            val phrase = item.jsonObject.getValue("phrase").jsonPrimitive.content
            assertEquals(phrase, ints(item.jsonObject.getValue("order").jsonArray), EnglishRules.scrambledWordOrder(phrase))
        }
    }

    @Test fun answer_keys_expand_only_unambiguous_contractions() {
        for (item in samples.getValue("keys").jsonArray) {
            val value = item.jsonObject.getValue("value").jsonPrimitive.content
            assertEquals(value, item.jsonObject.getValue("key").jsonPrimitive.content, EnglishRules.answerKey(value))
        }
    }

    @Test fun part_gates_match_the_web() {
        for (item in samples.getValue("unlock").jsonArray) {
            val part = item.jsonObject.getValue("part").jsonPrimitive.int
            item.jsonObject.getValue("open").jsonArray.forEachIndexed { previous, open ->
                val confirmed = List(8) { it == previous }
                assertEquals("parte $part com $previous confirmada", open.jsonPrimitive.boolean, rules.partUnlocked(confirmed, part))
            }
        }
    }

    @Test fun a1_coverage_matches_the_web() {
        val web = samples.getValue("a1Coverage").jsonArray
        val all = rules.a1Coverage(0 until 240)
        assertEquals(ints(web[0].jsonObject.getValue("units").jsonArray), all.units)
        assertEquals(web[0].jsonObject.getValue("ready").jsonPrimitive.boolean, all.ready)
        val few = rules.a1Coverage(listOf(0, 1, 2, 130))
        assertEquals(ints(web[1].jsonObject.getValue("units").jsonArray), few.units)
        assertFalse(few.ready)
    }

    @Test fun ledger_is_a_union_that_never_loses_progress_and_reads_garbage_as_empty() {
        val a = EnglishLedger.parse("{\"english\":[{\"solved\":[3,1,1,2000,-4],\"confirmed\":false}]}", 8)!!
        assertEquals(setOf(1, 3), a[0].solved)
        val b = listOf(EnglishPartRecord(setOf(7), true))
        val merged = EnglishLedger.merge(a, b, 8)!!
        assertEquals(setOf(1, 3, 7), merged[0].solved)
        assertTrue(merged[0].confirmed)
        assertEquals(8, merged.size)
        assertEquals(null, EnglishLedger.parse("não é json", 8))
        assertEquals(null, EnglishLedger.parse("{\"english\":\"x\"}", 8))
        assertEquals("{\"english\":[{\"solved\":[1,3,7],\"confirmed\":true}," + List(7) { "{\"solved\":[],\"confirmed\":false}" }.joinToString(",") + "]}", EnglishLedger.serialize(merged))
    }

    @Test fun percentages_follow_the_web_formula() {
        val six = List(8) { EnglishPartRecord(emptySet(), it in listOf(0, 1, 2, 3, 6, 4)) }
        val progress = EnglishProgress(rules, six)
        assertEquals(75, progress.overall)
        assertEquals(100, progress.partPercent(0))
        assertEquals(0, progress.partPercent(5))
        assertEquals(4, EnglishProgress(rules, listOf(EnglishPartRecord((0 until 4).toSet()))).partPercent(0))
        assertEquals(99, EnglishProgress(rules, listOf(EnglishPartRecord((0 until 130).toSet()))).partPercent(0))
        assertFalse(EnglishProgress(rules, null).unlocked(1))
        assertTrue(EnglishProgress(rules, listOf(EnglishPartRecord(emptySet(), true))).unlocked(1))
    }
    private val course = EnglishCourse.parse(
        File("src/main/assets/english/english-v4.json").readText(),
        File("src/main/assets/english/english-a1-v1.json").readText(),
        rules,
    )!!

    @Test fun questions_are_assembled_like_the_web() {
        samples.getValue("questions").jsonArray.forEachIndexed { part, list ->
            for (web in list.jsonArray) {
                val o = web.jsonObject
                val id = o.getValue("id").jsonPrimitive.int
                val q = EnglishQuestions.question(course, rules, part, id)
                val where = "parte $part, id $id"
                assertEquals(where, o.getValue("kind").jsonPrimitive.content, q.kind)
                assertEquals(where, o.getValue("phrase").jsonPrimitive.content, q.phrase)
                assertEquals(where, o.getValue("prompt").jsonPrimitive.content, q.prompt)
                assertEquals(where, o.getValue("answer").jsonPrimitive.content, q.answer)
                assertEquals(where, o.getValue("options").jsonArray.map { it.jsonPrimitive.content }, q.options)
                assertEquals(where, o.getValue("meaning").jsonPrimitive.content, q.meaning)
                assertEquals(where, o.getValue("replyMeaning").jsonPrimitive.content, q.replyMeaning)
                assertEquals(where, o.getValue("explanation").jsonPrimitive.content, q.explanation)
                assertEquals(where, o.getValue("focus").jsonPrimitive.content, q.focus)
                assertEquals(where, o.getValue("level").jsonPrimitive.int, q.level)
            }
        }
    }

    @Test fun reply_meanings_match_the_web() {
        for (item in samples.getValue("replyMeanings").jsonArray) {
            val o = item.jsonObject
            val expected = o["meaning"]?.takeIf { it !is kotlinx.serialization.json.JsonNull }?.jsonPrimitive?.content
            assertEquals(expected, EnglishQuestions.replyMeaning(course, o.getValue("part").jsonPrimitive.int, o.getValue("value").jsonPrimitive.content))
        }
    }

    @Test fun the_adaptive_selection_matches_the_web() {
        for (item in samples.getValue("selections").jsonArray) {
            val input = item.jsonObject.getValue("input").jsonObject
            val selection = EnglishSelection(
                curriculum = input["curriculum"]?.jsonPrimitive?.int,
                part = input["part"]?.jsonPrimitive?.int,
                solved = ints(input.getValue("solved").jsonArray),
                recent = input.getValue("recent").jsonArray.map { EnglishEvidence(it.jsonObject.getValue("id").jsonPrimitive.int, it.jsonObject.getValue("correct").jsonPrimitive.boolean) },
                exclude = ints(input.getValue("exclude").jsonArray),
            )
            val web = item.jsonObject.getValue("next").jsonObject
            val next = EnglishAdaptive.next(rules, selection)
            val where = "parte ${selection.part}, currículo ${selection.curriculum}, entrada $input"
            assertEquals(where, web.getValue("id").jsonPrimitive.int, next.id)
            assertEquals(where, web.getValue("difficulty").jsonPrimitive.int, next.difficulty)
            assertEquals(where, web.getValue("recovery").jsonPrimitive.boolean, next.recovery)
        }
    }

    @Test fun the_bundled_content_loads_and_has_every_bank() {
        assertEquals(8, course.parts.size)
        assertEquals(120, course.a1!!.tasks.size)
        assertEquals(6, course.a1!!.units.size)
    }
}
