package olenastudy.app.domain.onboarding

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** O onboarding do Kotlin contra as amostras do código da web (scripts/android/export-onboarding-rules.mjs). */
class OnboardingParityTest {
    private val parity = Json.parseToJsonElement(javaClass.getResource("/onboarding/parity.json")!!.readText()).jsonObject
    private val samples = parity.getValue("samples").jsonArray.map { it.jsonObject }

    private fun answers(array: JsonArray): List<OnboardingAnswer?> =
        array.map { item ->
            when (item) {
                is JsonArray -> OnboardingAnswer.Many(item.map { it.jsonPrimitive.content })
                else -> OnboardingAnswer.One(item.jsonPrimitive.content)
            }
        }

    @Test fun questions_are_the_same_as_the_web() {
        val web = parity.getValue("options").jsonArray.map { list -> list.jsonArray.map { it.jsonPrimitive.content } }
        assertEquals(web, OnboardingConfigurations.OPTIONS)
    }

    @Test fun answers_are_accepted_and_refused_like_the_web() {
        assertTrue(samples.isNotEmpty())
        for (sample in samples) {
            val parsed = OnboardingConfigurations.parse(answers(sample.getValue("answers").jsonArray))
            assertEquals(sample.toString(), sample.getValue("valid").jsonPrimitive.boolean, parsed != null)
        }
    }

    @Test fun ids_and_configurations_match_the_web_for_every_valid_sample() {
        var checked = 0
        for (sample in samples.filter { it.getValue("valid").jsonPrimitive.boolean }) {
            val parsed = OnboardingConfigurations.parse(answers(sample.getValue("answers").jsonArray))!!
            val webId = sample.getValue("id").jsonPrimitive.content
            assertEquals(webId, OnboardingConfigurations.idFor(parsed))
            val ours = OnboardingConfigurations.toJson(OnboardingConfigurations.prepare(parsed, webId))
            assertEquals(sample.toString(), canonical(sample.getValue("configuration")), canonical(ours))
            assertNotNull(OnboardingConfigurations.parseConfiguration(sample.getValue("configuration"), parsed))
            checked++
        }
        assertTrue("amostras válidas conferidas: $checked", checked >= 30)
    }

    @Test fun a_configuration_that_does_not_belong_to_the_answers_is_refused() {
        val valid = samples.filter { it.getValue("valid").jsonPrimitive.boolean }
        val first = OnboardingConfigurations.parse(answers(valid[0].getValue("answers").jsonArray))!!
        val other = valid.map { it.getValue("configuration") }.first {
            canonical((it as JsonObject).filterKeys { key -> key != "id" }.let(::JsonObject)) !=
                canonical((valid[0].getValue("configuration") as JsonObject).filterKeys { key -> key != "id" }.let(::JsonObject))
        }
        assertNull(OnboardingConfigurations.parseConfiguration(other, first))
        assertNull(OnboardingConfigurations.parseConfiguration(JsonNull, first))
    }

    private fun canonical(element: JsonElement): String =
        when (element) {
            is JsonObject -> element.entries.sortedBy { it.key }.joinToString(",", "{", "}") { "\"${it.key}\":${canonical(it.value)}" }
            is JsonArray -> element.joinToString(",", "[", "]") { canonical(it) }
            else -> element.toString()
        }

}
