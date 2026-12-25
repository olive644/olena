package olenastudy.app.ui.screens

import olenastudy.app.data.achievements.AchievementCollection
import olenastudy.app.data.achievements.AchievementEntry
import olenastudy.app.data.arcana.ArcanaCard
import olenastudy.app.data.arcana.ArcanaCollection
import org.junit.Assert.*
import org.junit.Test

/** Example collections only. Never reads or grants account items. */
class ProfileShareDetailsTest {
    @Test fun `labels and level require explicit inputs and never grant by display identity`() {
        assertTrue(ProfileShareDetails.Empty.labels.isEmpty()); assertNull(ProfileShareDetails.Empty.level)
        val details = ProfileShareDetails(listOf(ProfileShareLabel.Creks, ProfileShareLabel.Dev, ProfileShareLabel.Creks), 12)
        assertEquals(listOf(ProfileShareLabel.Creks, ProfileShareLabel.Dev), details.labels); assertEquals(12, details.level)
        assertNull(ProfileShareDetails(level = 0).level); assertNull(ProfileShareDetails(level = -1).level)
    }

    @Test fun `explicit verified handle lookup matches web role labels and unknown handles have none`() {
        assertEquals(listOf(ProfileShareLabel.Creks, ProfileShareLabel.Dev, ProfileShareLabel.BetaTester, ProfileShareLabel.Galaxia), ProfileShareLabel.forAccountUsername("oliver644"))
        assertEquals(listOf(ProfileShareLabel.Galaxia, ProfileShareLabel.BetaTester), ProfileShareLabel.forAccountUsername("dreyxnn"))
        assertTrue(ProfileShareLabel.forAccountUsername("unknown.example").isEmpty())
        assertTrue(ProfileShareLabel.forAccountUsername("OlenaStudy").isEmpty())
    }
}
