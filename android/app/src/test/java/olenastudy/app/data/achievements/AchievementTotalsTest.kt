package olenastudy.app.data.achievements

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AchievementTotalsTest {
    private val file = AchievementTotals.parse(File("src/main/assets/achievement-catalog.json").readText())!!
    private val tiles = AchievementCatalog.parse(File("src/main/assets/achievements.json").readText())

    @Test
    fun `o total e o ALL_ACHIEVEMENTS do site, nao as familias da galeria`() {
        assertEquals(264, file.total)
        assertEquals(264, file.achievements.size)
        assertEquals(264, file.achievements.map { it.id }.toSet().size)
        assertEquals(59, tiles.size)
    }

    @Test
    fun `as abas somam as conquistas e as familias coincidem com os cartoes da galeria`() {
        assertEquals(57, file.achievements.count { it.tab == "math" })
        assertEquals(74, file.achievements.count { it.tab == "english" })
        assertEquals(85, file.achievements.count { it.tab == "general" })
        listOf("math", "english", "general").forEach { tab ->
            assertEquals("familias de $tab", AchievementCatalog.byTab(tiles, tab).size, file.achievements.filter { it.tab == tab && !it.family.startsWith("fire-") && !it.family.startsWith("road-") }.map { it.family }.toSet().size)
        }
    }

    @Test
    fun `toda conquista tem nome e meta e nenhum texto ficou como numero de catalogo`() {
        file.achievements.forEach {
            assertTrue("sem nome em ${it.id}", it.name.isNotBlank() && !it.name.all { c -> c.isDigit() })
            assertTrue("meta invalida em ${it.id}", it.target > 0)
            assertTrue("descricao invalida em ${it.id}", it.description.isNotBlank() && !it.description.all { c -> c.isDigit() })
        }
    }

    @Test
    fun `total que nao bate com a lista ou texto quebrado vira desconhecido`() {
        assertNull(AchievementTotals.parse("{ nao e json"))
        assertNull(AchievementTotals.parse("""{"total":5,"achievements":[]}"""))
        assertNull(AchievementTotals.parse("""{"total":0,"achievements":[]}"""))
        assertNotNull(AchievementTotals.parse("""{"total":1,"achievements":[{"id":"a","tab":"math","family":"f","name":"n"}]}"""))
    }
}
