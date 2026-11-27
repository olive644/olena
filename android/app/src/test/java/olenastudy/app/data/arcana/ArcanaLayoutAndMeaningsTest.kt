package olenastudy.app.data.arcana

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArcanaLayoutAndMeaningsTest {
    private val cards = ArcanaCatalog.parse(File("src/main/assets/arcana.json").readText())

    @Test
    fun `celular tem tres colunas e tablet cinco, como o css do site`() {
        assertEquals(ArcanaGridSpec(3, 6, 20), ArcanaLayout.grid(360))
        assertEquals(ArcanaGridSpec(3, 6, 20), ArcanaLayout.grid(411))
        assertEquals(ArcanaGridSpec(3, 6, 20), ArcanaLayout.grid(600))
        assertEquals(ArcanaGridSpec(5, 14, 24), ArcanaLayout.grid(601))
        assertEquals(ArcanaGridSpec(5, 14, 24), ArcanaLayout.grid(840))
    }

    @Test
    fun `as 78 cartas se dividem em linhas sem perder nenhuma`() {
        listOf(3, 5).forEach { columns ->
            val rows = ArcanaLayout.rows(cards, columns)
            assertEquals(78, rows.sumOf { it.size })
            assertTrue(rows.dropLast(1).all { it.size == columns })
        }
    }

    @Test
    fun `cada carta traz a arte ink do catalogo atual nas duas resolucoes`() {
        cards.forEach {
            assertTrue("sem arte de ${it.id}", it.art.isNotBlank())
            assertTrue("sem miniatura de ${it.id}", File("src/main/assets/" + ArcanaCatalog.inkPath(it, full = false)).exists())
            assertTrue("sem arte completa de ${it.id}", File("src/main/assets/" + ArcanaCatalog.inkPath(it, full = true)).exists())
            assertTrue("sem significado de ${it.id}", it.meaning.isNotBlank())
            assertTrue("sem personagens de ${it.id}", it.characters.isNotEmpty())
        }
    }

    @Test
    fun `o texto de Waite em portugues cobre as 78 cartas`() {
        val meanings = TarotMeanings.parse(File("src/main/assets/tarot-ptbr.json").readText())
        cards.forEach { assertTrue("sem texto para ${it.id} (${it.apiId})", meanings.containsKey(it.apiId)) }
    }

    @Test
    fun `texto quebrado ou fora do padrao nao vira significado`() {
        assertTrue(TarotMeanings.parse("{ nao e json").isEmpty())
        assertTrue(TarotMeanings.parse("""{"xx99":{"name":"a","upright":"b","reversed":"c","description":"d"}}""").isEmpty())
        assertTrue(TarotMeanings.parse("""{"ar01":{"name":"a","upright":"b"}}""").isEmpty())
        assertEquals(1, TarotMeanings.parse("""{"ar01":{"name":"a","upright":"b","reversed":"c","description":"d"}}""").size)
    }

    @Test
    fun `descricao vira paragrafos sem linhas vazias`() {
        assertEquals(listOf("um", "dois"), TarotMeanings.paragraphs("um\n\n  dois \n"))
    }
}
