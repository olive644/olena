package olenastudy.app.data.achievements

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticeCrestTest {
    private val catalog = AchievementTotals.parse(File("src/main/assets/achievement-catalog.json").readText())!!.achievements

    @Test
    fun `o catalogo real tem os brasoes de rodadas de matematica e de ingles`() {
        assertEquals(listOf(1, 5, 10, 25, 50, 100), catalog.filter { it.family == "mathematics-rounds" }.map { it.target })
        assertEquals(listOf(1, 5, 10, 25, 50, 100), catalog.filter { it.family == "english-rounds" }.map { it.target })
    }

    @Test
    fun `mostra o brasao da materia mais praticada, na etapa mais alta obtida`() {
        // Inglês: 1, 5 e 10 obtidas, 17 rodadas rumo a 25. Matemática: só a primeira, 3 rumo a 5.
        val collection = AchievementCollection(
            earned = mapOf("rounds-1" to null, "english-rounds-1" to null, "english-rounds-5" to null, "english-rounds-10" to null)
                .filterKeys { id -> catalog.any { it.id == id } },
            progress = mapOf("rounds-5" to 3, "english-rounds-25" to 17).filterKeys { id -> catalog.any { it.id == id } },
        )
        val englishIds = catalog.filter { it.family == "english-rounds" }.map { it.id }
        assertTrue("ids de inglês esperados: $englishIds", "english-rounds-10" in englishIds && "english-rounds-25" in englishIds)
        val crest = PracticeCrests.pick(catalog, collection)!!
        assertEquals(PracticeSubject.English, crest.subject)
        assertEquals("english-rounds-10", crest.crest.id)
        assertTrue(crest.earned)
        assertEquals(17 + 3, crest.rounds)
    }

    @Test
    fun `sem pratica mostra o primeiro brasao de matematica, apagado, e zero rodadas`() {
        val crest = PracticeCrests.pick(catalog, AchievementCollection.Empty)
        assertNotNull(crest)
        assertEquals(PracticeSubject.Mathematics, crest!!.subject)
        assertEquals("rounds-1", crest.crest.id)
        assertFalse(crest.earned)
        assertEquals(0, crest.rounds)
    }

    @Test
    fun `catalogo sem as familias de rodadas nao inventa brasao`() {
        assertNull(PracticeCrests.pick(catalog.filter { !it.family.endsWith("-rounds") && it.family != "chess-games" }, AchievementCollection.Empty))
    }
}
