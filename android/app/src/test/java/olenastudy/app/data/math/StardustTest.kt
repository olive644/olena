package olenastudy.app.data.math

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StardustTest {
    private val ready = MathPlaceRewards(chests = listOf(MathChest("a", unlockAt = 1, opened = false)))

    private fun rolls(vararg values: Double): () -> Double = values.iterator().let { { it.next() } }

    @Test fun cadaPoeiraRendeCartaOuPoeiraEstelarNuncaOsDois() {
        val dust = ready.withOpenedChest("a", 2, rolls(CARD_CHANCE, 0.0)).chests[0]
        assertEquals(STARDUST_MIN, dust.stardust)
        assertTrue(dust.cardIds().isEmpty())
        assertTrue(dust.isCollected())
        assertEquals(STARDUST_MAX, ready.withOpenedChest("a", 2) { 0.999 }.chests[0].stardust)
        val card = ready.withOpenedChest("a", 2) { 0.0 }.chests[0]
        assertNull(card.stardust)
        assertTrue(card.cardIds().isNotEmpty())
    }

    @Test fun abrirDeNovoNaoPagaOutraVez() {
        val opened = ready.withOpenedChest("a", 2, rolls(0.5, 0.0))
        assertEquals(STARDUST_MIN, opened.withOpenedChest("a", 3) { 0.999 }.chests[0].stardust)
        assertNull(ready.chests[0].stardust)
    }

    @Test fun saldoSomaOsRegistrosESobreviveAGravacaoEAMesclagem() {
        val english = MathRewardsCodec.encode(mapOf(MathLocalStore.ENGLISH_COURSE to ready.withOpenedChest("a", 2, rolls(0.5, 0.0))))
        val before = MathRewardsCodec.encode(mapOf(MathLocalStore.ENGLISH_COURSE to ready))
        val after = MathRewardsCodec.encode(mapOf(MathLocalStore.ENGLISH_COURSE to ready.withOpenedChest("a", 2) { 0.999 }))
        assertEquals(STARDUST_MAX + STARDUST_MIN, stardustBalance(after, english, null))
        val merged = MathRewardsMerge.merge(before, before, after).value
        assertEquals(STARDUST_MAX, stardustBalance(merged))
        assertEquals(STARDUST_MAX, stardustBalance(MathRewardsMerge.merge(merged, merged, merged).value))
    }
}
