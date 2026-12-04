package olenastudy.app.domain.cards

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import olenastudy.app.data.math.MathLocalStore
import org.junit.Assert.assertEquals
import org.junit.Test

/** Compara com src/data/oliver-cards.ts e math-place-rewards.ts (amostras geradas por export-math-bank.mjs). */
class OliverCardsParityTest {
    private val samples = Json.parseToJsonElement(javaClass.getResource("/math/card-draws.json")!!.readText()).jsonObject

    @Test
    fun sameCardOrderAsWeb() {
        assertEquals(samples["ids"]!!.jsonArray.map { it.jsonPrimitive.content }, OliverCards.CARDS)
    }

    @Test
    fun sameDrawsForEveryScore() {
        for (draw in samples["draws"]!!.jsonArray.map { it.jsonObject }) {
            val points = draw["points"]!!.jsonPrimitive.int
            val boost = OliverCards.cardBoost(points.toDouble())
            assertEquals(draw["boost"]!!.jsonPrimitive.double, boost, 1e-12)
            val rolls = draw["rolls"]!!.jsonArray.map { it.jsonPrimitive.double }.toMutableList()
            val expected = draw["cards"]!!.jsonArray.map { it.jsonPrimitive.content }
            assertEquals("pontos $points", expected, OliverCards.draw({ rolls.removeAt(0) }, boost))
        }
    }

    @Test
    fun sameLegendaryChance() {
        for (pair in samples["arcane"]!!.jsonArray) {
            val (points, chance) = pair.jsonArray.map { it.jsonPrimitive.double }
            assertEquals(chance, MathLocalStore.arcaneChestChance(points.toInt()), 1e-12)
        }
    }
}
