package olenastudy.app.ui.math

import olenastudy.app.data.math.MathChest
import olenastudy.app.data.math.MathPlaceRewards
import olenastudy.app.data.math.withOpenedChest
import olenastudy.app.data.math.withRevealedCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CosmicDustOpeningTest {
    @Test fun rarity_follows_the_site() {
        assertEquals(3, CosmicOpening.rarityOf("major-17"))
        assertEquals(2, CosmicOpening.rarityOf("major-05"))
        assertEquals(0, CosmicOpening.rarityOf("cups-03"))
        assertEquals(2, CosmicOpening.rank(listOf("cups-03", "major-01")))
        assertEquals("Lendária", CosmicOpening.tones[3].name)
    }

    @Test fun shown_rarity_climbs_one_step_per_tap_and_never_passes_the_real_one() {
        assertEquals(0, CosmicOpening.shown(rank = 3, taps = 0, dustDone = false, flippedRarity = null))
        assertEquals(1, CosmicOpening.shown(3, 2, false, null))
        assertEquals(2, CosmicOpening.shown(3, 3, false, null))
        assertEquals(3, CosmicOpening.shown(3, 4, false, null))
        assertEquals(0, CosmicOpening.shown(0, 3, false, null))
        assertEquals(0, CosmicOpening.shown(2, 4, true, flippedRarity = 0))
        assertEquals(2, CosmicOpening.shown(2, 4, true, null))
    }

    @Test fun only_a_ready_closed_chest_opens_and_draws_cards() {
        val rewards = MathPlaceRewards(
            chests = listOf(MathChest("a", unlockAt = 100, opened = false), MathChest("b", unlockAt = 900, opened = false)),
            rounds = mapOf("a" to 200),
        )
        val opened = rewards.withOpenedChest("a", now = 500, random = { 0.1 })
        val a = opened.chests[0]
        assertTrue(a.opened)
        assertEquals(0, a.revealed)
        assertTrue(a.cardIds().isNotEmpty())
        assertFalse(rewards.withOpenedChest("b", now = 500, random = { 0.1 }).chests[1].opened)
        // 0.1 cai na chance de carta. Abrir de novo não sorteia outras cartas.
        assertEquals(a.cards, opened.withOpenedChest("a", 600) { 0.9 }.chests[0].cards)
    }

    @Test fun arcane_chest_keeps_the_star_and_reveal_counts_up_to_the_end() {
        val star = MathChest("s", unlockAt = 1, opened = false, kind = "arcane", arcana = "major-17")
        val opened = MathPlaceRewards(chests = listOf(star)).withOpenedChest("s", 10) { 0.1 }
        assertEquals(listOf("major-17"), opened.chests[0].cardIds())
        val revealed = opened.withRevealedCard("s", 20)
        assertEquals(1, revealed.chests[0].revealed)
        assertEquals(listOf<Long?>(20), revealed.chests[0].revealedAt)
        assertTrue(revealed.chests[0].isCollected())
        assertEquals(revealed, revealed.withRevealedCard("s", 30))
    }
}
