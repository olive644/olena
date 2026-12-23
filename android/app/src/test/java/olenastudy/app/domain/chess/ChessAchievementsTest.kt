package olenastudy.app.domain.chess

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import olenastudy.app.data.achievements.AchievementTotals
import olenastudy.app.ui.plan.ChessIslandStore

class ChessAchievementsTest {
    @Test
    fun nothingEarnedWithoutProgress() {
        assertEquals(emptySet<String>(), ChessAchievements.earned(ChessStats()))
    }

    @Test
    fun eachMetricEarnsItsOwnSteps() {
        val earned = ChessAchievements.earned(ChessStats(wins = 5, games = 4, peakElo = 700, mates = 0))
        assertEquals(setOf("chess-wins-1", "chess-wins-5", "chess-elo-300", "chess-elo-700"), earned)
    }

    @Test
    fun everyStepIsReachable() {
        val all = ChessAchievements.earned(ChessStats(wins = 25, games = 60, peakElo = 1500, mates = 60, checkmates = 25, castles = 30, promotions = 25, forks = 30, pins = 30, defenses = 20, openings = 30, endgames = 20))
        assertEquals(48, all.size)
        assertEquals(ChessAchievements.ids, all)
    }

    @Test
    fun mateGoalFitsTheTrainerBank() {
        assertTrue(ChessIslandStore.mateDrills().size >= ChessAchievements.maxMates)
    }

    @Test
    fun catalogFileKnowsEveryChessId() {
        val text = java.io.File("src/main/assets/achievement-catalog.json").readText()
        val file = AchievementTotals.parse(text)!!
        val chess = file.achievements.filter { it.tab == "chess" }.map { it.id }.toSet()
        assertEquals(ChessAchievements.ids, chess)
    }
}
