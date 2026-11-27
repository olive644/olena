package olenastudy.app.ui.focus

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.serialization.json.*
import olenastudy.app.data.account.EnglishStreakAcceptance
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Mesmo oráculo TS sintético no Android, incluindo ordenação e datas; não usa a conta real. */
@RunWith(AndroidJUnit4::class)
class EnglishStreakCorpusDeviceTest {
    @Test fun accepted_activities_match_the_web_corpus_on_android() {
        val json = InstrumentationRegistry.getInstrumentation().context.assets
            .open("account/english-accepted-cases.json").bufferedReader().use { it.readText() }
        val cases = Json.parseToJsonElement(json).jsonObject.getValue("cases").jsonArray
        for (entry in cases) {
            val case = entry.jsonObject
            val rows = case.getValue("activities").jsonArray.map { it.jsonObject }
            val expected = case.getValue("acceptedIndices").jsonArray.map { it.jsonPrimitive.int }
            val actual = EnglishStreakAcceptance.accepted(rows).map { accepted -> rows.indexOfFirst { it === accepted } }
            assertEquals(case.getValue("name").jsonPrimitive.content, expected, actual)
        }
    }
}
