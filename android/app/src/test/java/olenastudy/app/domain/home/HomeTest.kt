package olenastudy.app.domain.home

import java.time.Instant
import java.time.ZoneId
import olenastudy.app.domain.practice.PracticeActivities
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeTest {
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val now = Instant.parse("2026-12-10T18:00:00Z").toEpochMilli()
    private val hour = 3_600_000L
    private val courses = listOf("foundations", "school", "advanced")

    private fun math(at: Long, course: String = "school") = PracticeActivities.math("m$at", course, "Escola", true, null, at)
    private fun english(at: Long, part: Int = 3) = PracticeActivities.englishPractice("e$at", part, 1, true, at)

    @Test
    fun `resumo guarda o curso e a parte mais recentes`() {
        val summary = PracticeSummary.of(listOf(math(now - 3 * hour, "foundations"), math(now - hour, "advanced"), english(now - 2 * hour, 5)))
        assertEquals(2, summary.mathTimes.size)
        assertEquals("advanced", summary.latestMath?.second)
        assertEquals(5, summary.latestEnglish?.second)
    }

    @Test
    fun `sequencia apaga depois de 24 horas sem pratica`() {
        val alive = PracticeHero.priority(PracticeSummary.of(listOf(math(now - 23 * hour))), now, zone)
        assertEquals(1, alive.math.streak)
        assertEquals(60, alive.math.minutesLeft)
        val dead = PracticeHero.priority(PracticeSummary.of(listOf(math(now - 24 * hour))), now, zone)
        assertEquals(0, dead.math.streak)
    }

    @Test
    fun `carrossel abre no ingles quando a sequencia dele e maior`() {
        val summary = PracticeSummary.of(listOf(english(now - hour), english(now - 25 * hour), math(now - hour)))
        assertTrue(PracticeHero.priority(summary, now, zone).preferEnglish)
    }

    @Test
    fun `sequencia que esta para apagar passa na frente da maior`() {
        val summary = PracticeSummary.of(listOf(english(now - hour), english(now - 25 * hour), math(now - 23 * hour - hour / 2)))
        assertFalse(PracticeHero.priority(summary, now, zone).preferEnglish)
    }

    @Test
    fun `atalho leva a pratica mais recente`() {
        val summary = PracticeSummary.of(listOf(math(now - 2 * hour, "advanced"), english(now - hour, 4)))
        assertEquals(IslandChoice.English(4), LastIsland.of(summary, now, null, courses))
    }

    @Test
    fun `entrada mais nova que a pratica vence`() {
        val summary = PracticeSummary.of(listOf(math(now - 2 * hour, "advanced"), english(now - hour, 4)))
        assertEquals(IslandChoice.Mathematics("advanced"), LastIsland.of(summary, now, EnteredIsland(false, null, now - 60_000), courses))
    }

    @Test
    fun `sem nada o atalho abre a primeira ilha de matematica`() {
        assertEquals(IslandChoice.Mathematics("foundations"), LastIsland.of(PracticeSummary(), now, null, courses))
    }
}
