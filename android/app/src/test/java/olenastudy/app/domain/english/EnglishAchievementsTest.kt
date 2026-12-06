package olenastudy.app.domain.english

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** As metas de Inglês do app são as mesmas da galeria do site e os contadores seguem a regra de `englishAchievements`. */
class EnglishAchievementsTest {
    private fun ledger(solvedPerPart: Int = 0, confirmed: Boolean = false) =
        List(8) { EnglishPartRecord((0 until solvedPerPart).toSet(), confirmed) }

    @Test fun goal_ids_match_the_gallery_catalog() {
        val file = listOf("src/main/assets/achievement-catalog.json", "app/src/main/assets/achievement-catalog.json").map(::File).first { it.exists() }
        val catalog = Json.parseToJsonElement(file.readText()).jsonObject["achievements"]?.jsonArray
            ?: Json.parseToJsonElement(file.readText()).jsonArray
        val english = catalog.map { it.jsonObject }.filter { it["tab"]?.jsonPrimitive?.content == "english" }.map { it["id"]!!.jsonPrimitive.content }.toSet()
        assertEquals(english, EnglishAchievements.ids)
    }

    @Test fun answers_rounds_and_days_are_counted() {
        var stats = EnglishStats()
        stats = stats.add(0, "english:arcade:a", 1, 1, false, "2026-12-01")
        stats = stats.add(0, "english:arcade:a", 1, 0, false, "2026-12-01")
        stats = stats.add(1, "english:arcade:b", 1, 1, false, "2026-12-02")
        assertEquals(2, stats.rounds)
        assertEquals(2, stats.correct)
        assertEquals(setOf("2026-12-01", "2026-12-02"), stats.days)
        assertEquals(listOf(1, 1), stats.partCorrect.take(2))
        val earned = EnglishAchievements.earned(stats, null)
        assertTrue("english-rounds-1" in earned && "english-correct-1" in earned && "english-days-1" in earned)
        assertFalse("english-rounds-5" in earned)
    }

    @Test fun a_perfect_round_needs_five_answers_all_right_and_a_finished_round() {
        var stats = EnglishStats()
        repeat(5) { stats = stats.add(0, "english:arcade:p", 1, 1, false, "2026-12-01") }
        assertEquals(0, stats.perfect)
        stats = stats.complete("english:arcade:p")
        assertEquals(1, stats.perfect)
        assertTrue("english-perfect-1" in EnglishAchievements.earned(stats, null))
        // Uma rodada com erro nunca é perfeita, e fechar a anterior não perde a perfeita.
        stats = stats.add(0, "english:arcade:q", 1, 0, true, "2026-12-01")
        assertEquals(1, stats.perfect)
        assertEquals(2, stats.rounds)
        // Confirmação de cinco certas é perfeita ao ser registrada.
        assertEquals(2, EnglishStats().add(0, "english:arcade:f", 5, 5, true, "2026-12-01").let { it.add(0, "english:arcade:g", 5, 5, true, "2026-12-01") }.perfect)
    }

    @Test fun variety_and_confirmed_parts_come_from_the_ledger() {
        val earned = EnglishAchievements.earned(EnglishStats(), ledger(solvedPerPart = 13, confirmed = true))
        assertTrue("english-variety-100" in earned)
        assertTrue("english-parts-8" in earned && "english-part-3" in earned)
        assertTrue("english-part-0-variety-25".let { it !in earned })
        assertTrue("english-part-0-correct-20" !in earned)
        assertTrue("english-part-2-variety-25" !in EnglishAchievements.earned(EnglishStats(), ledger(24)))
        assertTrue("english-part-2-variety-25" in EnglishAchievements.earned(EnglishStats(), ledger(25)))
    }

    @Test fun per_part_correct_goals_use_that_parts_counter() {
        val stats = EnglishStats(partCorrect = List(8) { if (it == 2) 20 else 0 })
        val earned = EnglishAchievements.earned(stats, null)
        assertTrue("english-part-2-correct-20" in earned)
        assertFalse("english-part-3-correct-20" in earned)
    }

    @Test fun stamping_dates_new_goals_once_and_never_removes_old_ones() {
        val first = EnglishAchievements.stamp(EnglishStats().add(0, "r", 1, 1, false, "2026-12-01"), null, 1000)
        assertEquals(1000L, first.earnedAt["english-correct-1"])
        val again = EnglishAchievements.stamp(first.copy(correct = 10), null, 2000)
        assertEquals(1000L, again.earnedAt["english-correct-1"])
        assertEquals(2000L, again.earnedAt["english-correct-10"])
        assertTrue(first.earnedAt.keys.all { it in again.earnedAt })
    }

    @Test fun codec_round_trips_and_ignores_garbage() {
        val stats = EnglishAchievements.stamp(
            EnglishStats().add(3, "english:arcade:z", 2, 1, false, "2026-12-03"), null, 5000,
        )
        assertEquals(stats, EnglishStatsCodec.parse(EnglishStatsCodec.serialize(stats)))
        assertEquals(EnglishStats(), EnglishStatsCodec.parse("não é json"))
        assertEquals(EnglishStats(), EnglishStatsCodec.parse("[1,2]"))
        assertEquals(emptyMap<String, Long>(), EnglishStatsCodec.parse("""{"earnedAt":{"fake-id":1}}""").earnedAt)
    }
}
