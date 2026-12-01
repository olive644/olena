package olenastudy.app.ui.screens

import olenastudy.app.data.achievements.AchievementCollection
import olenastudy.app.data.achievements.AchievementEntry
import olenastudy.app.data.arcana.ArcanaCard
import olenastudy.app.data.arcana.ArcanaCollection
import org.junit.Assert.*
import org.junit.Test

/** Example collections only. Never reads or grants account items. */
class ProfileShareDetailsTest {
    private val cards = (0..4).map { ArcanaCard("major-%02d".format(it), "Example $it", 0, "Comum", "major") }
    private val achievements = (1..5).map { AchievementEntry("rounds-$it", "math", "example-family-$it", name = "Example $it") }

    @Test fun `no account data means no role level or highlights`() {
        val details = ProfileShareDetails.Empty
        assertTrue(details.cards.isEmpty()); assertTrue(details.achievements.isEmpty()); assertTrue(details.labels.isEmpty())
        assertNull(details.level); assertEquals(960, details.pngHeight)
    }

    @Test fun `requested favorites do not grant unowned cards or achievements`() {
        val details = ProfileShareDetails.fromCollections(
            ArcanaCollection(storedFavorites = listOf(cards[0].id)), cards,
            AchievementCollection(storedFavorites = listOf(achievements[0].id)), achievements,
        )
        assertTrue(details.cards.isEmpty()); assertTrue(details.achievements.isEmpty())
    }

    @Test fun `explicit empty favorites stay empty despite owned items`() {
        val details = ProfileShareDetails.fromCollections(
            ArcanaCollection(cards.associate { it.id to null }, emptyList()), cards,
            AchievementCollection(achievements.associate { it.id to null }, storedFavorites = emptyList()), achievements,
        )
        assertTrue(details.cards.isEmpty()); assertTrue(details.achievements.isEmpty()); assertEquals(960, details.pngHeight)
    }

    @Test fun `unset favorites suggest at most three actually obtained catalog entries`() {
        val details = ProfileShareDetails.fromCollections(
            ArcanaCollection(cards.associate { it.id to null }), cards,
            AchievementCollection(achievements.associate { it.id to null }), achievements,
        )
        assertEquals(cards.take(3), details.cards); assertEquals(achievements.take(3), details.achievements)
        assertEquals(1160, details.pngHeight)
    }

    @Test fun `favorite order is preserved while duplicates and unknown entries are omitted`() {
        val selected = listOf(cards[2].id, cards[2].id, "unknown", cards[0].id)
        val details = ProfileShareDetails.fromCollections(ArcanaCollection(cards.associate { it.id to null }, selected), cards)
        assertEquals(listOf(cards[2], cards[0]), details.cards)
    }

    @Test fun `missing catalog never fabricates an image or a placeholder grant`() {
        val details = ProfileShareDetails.fromCollections(ArcanaCollection(mapOf("unknown" to null), listOf("unknown")))
        assertTrue(details.cards.isEmpty()); assertEquals(960, details.pngHeight)
        assertTrue(details.unavailableHighlights)
        assertFalse(ProfileShareDetails.fromCollections(ArcanaCollection(mapOf("unknown" to null), emptyList())).unavailableHighlights)
    }

    @Test fun `labels and level require explicit inputs and never grant by display identity`() {
        val details = ProfileShareDetails.fromCollections(labels = listOf(ProfileShareLabel.Creks, ProfileShareLabel.Dev, ProfileShareLabel.Creks), level = 12)
        assertEquals(listOf(ProfileShareLabel.Creks, ProfileShareLabel.Dev), details.labels); assertEquals(12, details.level)
        assertNull(ProfileShareDetails.fromCollections(level = 0).level)
        assertNull(ProfileShareDetails.fromCollections(level = -1).level)
    }

    @Test fun `explicit verified handle lookup matches web role labels and unknown handles have none`() {
        assertEquals(listOf(ProfileShareLabel.Creks, ProfileShareLabel.Dev, ProfileShareLabel.BetaTester, ProfileShareLabel.Galaxia), ProfileShareLabel.forAccountUsername("oliver644"))
        assertEquals(listOf(ProfileShareLabel.Galaxia, ProfileShareLabel.BetaTester), ProfileShareLabel.forAccountUsername("dreyxnn"))
        assertTrue(ProfileShareLabel.forAccountUsername("unknown.example").isEmpty())
        assertTrue(ProfileShareLabel.forAccountUsername("OlenaStudy").isEmpty())
    }
}
