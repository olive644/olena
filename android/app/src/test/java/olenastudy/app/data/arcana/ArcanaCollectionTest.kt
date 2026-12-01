package olenastudy.app.data.arcana

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArcanaCollectionTest {
    private val order = listOf("major-00", "major-01", "major-02", "major-03", "cups-01")
    private val owned = setOf("major-00", "major-02", "cups-01")

    @Test
    fun `sem fonte real nada e obtido nem favorito`() {
        val empty = ArcanaCollection.Empty
        assertEquals(0, empty.ownedCount)
        assertFalse(empty.owns("major-00"))
        assertTrue(empty.favorites(order).isEmpty())
    }

    @Test
    fun `lista ausente sugere as primeiras obtidas na ordem do catalogo, ate tres`() {
        val collection = ArcanaCollection(earned = mapOf("cups-01" to null, "major-02" to 5L, "major-00" to 1L, "major-03" to null))
        assertEquals(listOf("major-00", "major-02", "major-03"), collection.favorites(order))
    }

    @Test
    fun `lista vazia guardada fica vazia e nao volta a sugerir`() {
        val collection = ArcanaCollection(earned = mapOf("major-00" to null), storedFavorites = emptyList())
        assertTrue(collection.favorites(order).isEmpty())
    }

    @Test
    fun `favorita guardada que nao e obtida some e repetidas caem`() {
        val stored = listOf("major-01", "major-00", "major-00", "cups-01")
        assertEquals(listOf("major-00", "cups-01"), ArcanaFavorites.effective(stored, owned, order))
    }

    @Test
    fun `so cartas obtidas podem ser destacadas`() {
        assertEquals(FavoriteChange.NotOwned, ArcanaFavorites.toggle(emptyList(), "major-01", owned))
        assertEquals(FavoriteChange.Updated(listOf("major-00")), ArcanaFavorites.toggle(emptyList(), "major-00", owned))
    }

    @Test
    fun `tocar de novo remove e o limite e de tres`() {
        val all = setOf("a", "b", "c", "d")
        assertEquals(FavoriteChange.Updated(listOf("a", "c")), ArcanaFavorites.toggle(listOf("a", "b", "c"), "b", all))
        assertEquals(FavoriteChange.TooMany, ArcanaFavorites.toggle(listOf("a", "b", "c"), "d", all))
    }

    @Test
    fun `remover nao mexe nas outras`() {
        assertEquals(listOf("a", "c"), ArcanaFavorites.remove(listOf("a", "b", "c"), "b"))
        assertEquals(listOf("a"), ArcanaFavorites.remove(listOf("a"), "x"))
    }

    @Test
    fun `reordenar troca de lugar sem perder nenhuma`() {
        val all = setOf("a", "b", "c", "d")
        assertEquals(FavoriteChange.Updated(listOf("c", "a", "b")), ArcanaFavorites.place(listOf("a", "b", "c"), "c", 0, all))
        assertEquals(FavoriteChange.Updated(listOf("b", "c", "a")), ArcanaFavorites.place(listOf("a", "b", "c"), "a", 2, all))
    }

    @Test
    fun `colocar de fora com tres cheios substitui a do espaco, e nao entra quem nao e obtida`() {
        val all = setOf("a", "b", "c", "d")
        assertEquals(FavoriteChange.Updated(listOf("a", "d", "c")), ArcanaFavorites.place(listOf("a", "b", "c"), "d", 1, all))
        assertEquals(FavoriteChange.Updated(listOf("a", "d")), ArcanaFavorites.place(listOf("a"), "d", 5, all))
        assertEquals(FavoriteChange.NotOwned, ArcanaFavorites.place(listOf("a"), "z", 0, all))
    }
}
