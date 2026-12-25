package olenastudy.app.domain.achievements

import java.io.File
import olenastudy.app.data.achievements.AchievementTotals
import olenastudy.app.domain.plan.PlanSession
import olenastudy.app.domain.plan.PlanStep
import olenastudy.app.domain.plan.StudyPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrailAchievementsTest {
    private fun plan(id: String, subject: String, sessions: Int = 2) =
        StudyPlan(id, subject, topics = listOf("a"), sessions = List(sessions) { PlanSession("$id-$it", "2026-12-23", "a", last = it == sessions - 1) })

    @Test fun os_ids_e_as_metas_sao_os_do_catalogo() {
        val file = requireNotNull(AchievementTotals.parse(File("src/main/assets/achievement-catalog.json").readText()))
        val trail = file.achievements.filter { it.family.startsWith("fire-") || it.family.startsWith("road-") }
        assertEquals(TrailAchievements.ids, trail.map { it.id }.toSet())
        trail.forEach { entry ->
            assertEquals(entry.id, entry.target, entry.id.substringAfterLast('-').toInt())
            listOf("ach-art", "ach-art-thumb").forEach { assertTrue(entry.art, File("src/main/assets/$it/general/${entry.art}.webp").exists()) }
        }
    }

    @Test fun cada_meta_so_vale_quando_alcancada() {
        assertEquals(emptySet<String>(), TrailAchievements.earned(TrailStats()))
        assertEquals(setOf("fire-legend-50", "fire-days-5", "fire-days-25"), TrailAchievements.earned(TrailStats(streak = 50, days = 99)))
        assertEquals(TrailAchievements.ids, TrailAchievements.earned(TrailStats(500, 300, 1, 100, 300, 120, 20, 10)))
    }

    @Test fun o_diario_das_estradas_so_cresce_mesmo_apagando_a_estrada() {
        assertEquals(TrailStats(), RoadLog.stats(RoadLog.merge(null, listOf(plan("a", "chess")))))
        var road = plan("a", "chess")
        for (index in 0..1) road.sessions[index].steps.forEach { road = road.complete(index, it) }
        val log = RoadLog.merge(null, listOf(road, plan("b", "law").complete(0, PlanStep.Practice)))
        val stats = TrailStats(steps = road.sessions.sumOf { it.steps.size } + 1, stops = 2, roads = 1, subjects = 2)
        assertEquals(stats, RoadLog.stats(log))
        assertEquals(stats, RoadLog.stats(RoadLog.merge(log, emptyList())))
        assertEquals("refazer a estrada não apaga o que já foi feito", stats, RoadLog.stats(RoadLog.merge(log, listOf(plan("a", "chess")))))
    }
}
