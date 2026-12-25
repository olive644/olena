package olenastudy.app.data.achievements

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AchievementCollectionTest {
    private val catalog = AchievementTotals.parse(File("src/main/assets/achievement-catalog.json").readText())!!.achievements

    private fun entry(id: String, family: String, tab: String = "math", target: Int = 1) =
        AchievementEntry(id = id, tab = tab, family = family, name = id, target = target)

    private val small = listOf(
        entry("a-1", "a", target = 1), entry("a-2", "a", target = 5), entry("a-3", "a", target = 10),
        entry("b-1", "b", "english"), entry("c-1", "c", "general"), entry("c-2", "c", "general"),
    )

    @Test
    fun `sem fonte real nada e obtido, o progresso e zero e nao ha favoritas`() {
        val empty = AchievementCollection.Empty
        assertTrue(empty.earnedIds.isEmpty())
        assertFalse(empty.owns("a-1"))
        assertEquals(0, empty.counter(small.first()))
        assertTrue(empty.favorites(small).isEmpty())
    }

    @Test
    fun `a familia mostra a ultima etapa obtida ou a primeira, e as obtidas vem primeiro`() {
        assertEquals(listOf("a-1", "b-1", "c-1"), AchievementFamilies.representatives(small, emptySet()).map { it.id })
        assertEquals(listOf("c-2", "a-1", "b-1"), AchievementFamilies.representatives(small, setOf("c-1", "c-2")).map { it.id })
        assertEquals(listOf("a-2", "b-1", "c-1"), AchievementFamilies.representatives(small, setOf("a-1", "a-2")).map { it.id })
    }

    @Test
    fun `no catalogo do site ha 79 familias e as abas somam 17, 22, 28 e 12`() {
        val reps = AchievementFamilies.representatives(catalog, emptySet())
        assertEquals(79, reps.size)
        assertEquals(17, AchievementFamilies.visible(catalog, emptySet(), "math").size)
        assertEquals(22, AchievementFamilies.visible(catalog, emptySet(), "english").size)
        assertEquals(28, AchievementFamilies.visible(catalog, emptySet(), "general").size)
        assertEquals(12, AchievementFamilies.visible(catalog, emptySet(), "chess").size)
    }

    @Test
    fun `as etapas de uma familia seguem a ordem do catalogo`() {
        assertEquals(listOf("a-1", "a-2", "a-3"), AchievementFamilies.tiers(small, small[1]).map { it.id })
        val rounds = catalog.first { it.id == "rounds-5" }
        assertEquals(listOf(1, 5, 10, 25, 50, 100), AchievementFamilies.tiers(catalog, rounds).map { it.target })
    }

    @Test
    fun `contador usa o progresso real, a meta se obtida ou zero`() {
        val c = AchievementCollection(earned = mapOf("a-1" to null), progress = mapOf("a-2" to 3))
        assertEquals(1, c.counter(small[0]))
        assertEquals(3, c.counter(small[1]))
        assertEquals(0, c.counter(small[2]))
    }

    @Test
    fun `favoritas sugeridas sao as tres primeiras familias obtidas, e a lista vazia fica vazia`() {
        val earned = mapOf("a-1" to 1L, "b-1" to 2L, "c-1" to null, "c-2" to 3L)
        assertEquals(listOf("a-1", "b-1", "c-2"), AchievementCollection(earned = earned).favorites(small))
        assertTrue(AchievementCollection(earned = earned, storedFavorites = emptyList()).favorites(small).isEmpty())
        assertEquals(listOf("b-1"), AchievementCollection(earned = earned, storedFavorites = listOf("zz", "b-1", "b-1")).favorites(small))
    }

    @Test
    fun `so conquistas obtidas podem ser destacadas e o limite e tres`() {
        val earned = setOf("a", "b", "c", "d")
        assertEquals(AchievementFavorites.Change.NotEarned, AchievementFavorites.toggle(emptyList(), "x", earned))
        assertEquals(AchievementFavorites.Change.Updated(listOf("a")), AchievementFavorites.toggle(emptyList(), "a", earned))
        assertEquals(AchievementFavorites.Change.Updated(listOf("a", "c")), AchievementFavorites.toggle(listOf("a", "b", "c"), "b", earned))
        assertEquals(AchievementFavorites.Change.TooMany, AchievementFavorites.toggle(listOf("a", "b", "c"), "d", earned))
    }

    @Test
    fun `colocar num espaco substitui quando esta cheio e so troca de lugar se ja era destaque`() {
        val earned = setOf("a", "b", "c", "d")
        assertEquals(listOf("a", "b", "d"), AchievementFavorites.place(listOf("a", "b", "c"), "d", 2, earned))
        assertEquals(listOf("d", "b", "c"), AchievementFavorites.place(listOf("a", "b", "c"), "d", 0, earned))
        assertEquals(listOf("c", "a", "b"), AchievementFavorites.place(listOf("a", "b", "c"), "c", 0, earned))
        assertEquals(listOf("a", "d"), AchievementFavorites.place(listOf("a"), "d", 9, earned))
        assertEquals(listOf("a"), AchievementFavorites.place(listOf("a"), "x", 0, earned))
        assertEquals(listOf("a", "c"), AchievementFavorites.remove(listOf("a", "b", "c"), "b"))
    }

    @Test
    fun `grade tem 3 colunas ate 650 dp e 5 acima, como o css do site`() {
        assertEquals(AchievementGridSpec(3, 10, 24, 116), AchievementLayout.grid(360))
        assertEquals(AchievementGridSpec(3, 10, 24, 116), AchievementLayout.grid(650))
        assertEquals(AchievementGridSpec(5, 14, 28, 140), AchievementLayout.grid(651))
    }

    @Test
    fun `toda conquista tem a arte completa e a miniatura da aba`() {
        catalog.forEach {
            assertTrue("sem arte de ${it.id}", File("src/main/assets/ach-art/${it.tab}/${it.art}.webp").exists())
            assertTrue("sem miniatura de ${it.id}", File("src/main/assets/ach-art-thumb/${it.tab}/${it.art}.webp").exists())
        }
    }
}
