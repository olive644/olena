package olenastudy.app.domain.practice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticeIslandsTest {
    @Test
    fun `o catalogo tem as nove ilhas do site, numeradas e com ids unicos`() {
        assertEquals((1..10).toList(), PracticeIslands.catalog.map { it.number })
        assertEquals(10, PracticeIslands.catalog.map { it.id }.toSet().size)
    }

    @Test
    fun `o carrossel mostra so Ingles e Matematica, nessa ordem`() {
        assertEquals(listOf("english", "mathematics", "chess"), PracticeIslands.all.map { it.id })
    }

    @Test
    fun `o carrossel abre em Matematica`() {
        assertEquals("mathematics", PracticeIslands.all[PracticeIslands.startIndex].id)
    }

    @Test
    fun `textos e posicao do retrato sao os do site`() {
        val math = PracticeIslands.all[PracticeIslands.startIndex]
        assertEquals("Picos dos Padrões", math.title)
        assertEquals("Das primeiras contas à matemática básica do dia a dia.", math.description)
        assertEquals(0.54f, math.travelerLeft)
        assertEquals(0.45f, math.travelerTop)
        val english = PracticeIslands.all.first()
        assertEquals(0.41f, english.travelerLeft)
        assertEquals(0.36f, english.travelerTop)
        assertTrue(PracticeIslands.catalog.none { it.title.isBlank() || it.description.isBlank() })
    }
}
