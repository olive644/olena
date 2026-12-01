package olenastudy.app.ui.screens

import java.io.File
import java.time.ZoneId
import olenastudy.app.data.achievements.AchievementTotals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareImagesTest {
    private val catalog = AchievementTotals.parse(File("src/main/assets/achievement-catalog.json").readText())!!.achievements

    @Test
    fun `o card tem o tamanho e os nomes de arquivo do site`() {
        assertEquals(1080, ShareImages.WIDTH)
        assertEquals(1350, ShareImages.HEIGHT)
        assertEquals("olenastudy-arcano-major-17.png", ShareImages.arcanaFileName("major-17"))
        assertEquals("olena-conquista-rounds-5.png", ShareImages.achievementFileName("rounds-5"))
    }

    @Test
    fun `todo tema das conquistas tem cores e fundo de compartilhar`() {
        val themes = catalog.map { it.theme }.toSet()
        assertEquals(setOf("english", "mathematics", "focus", "notebooks", "friends", "routine"), themes)
        themes.forEach {
            assertTrue("sem fundo de $it", File("src/main/res/drawable/art_share_bg_$it.xml").exists())
            assertTrue(ShareImages.theme(it).label.isNotBlank())
        }
    }

    @Test
    fun `cores e rotulos dos temas sao os do site`() {
        assertEquals("Inglês", ShareImages.theme("english").label)
        assertEquals(0xFF147D89.toInt(), ShareImages.theme("english").face)
        assertEquals(0xFF10505F.toInt(), ShareImages.theme("english").depth)
        assertEquals("Rotina", ShareImages.theme("routine").label)
        assertEquals(0xFFB67415.toInt(), ShareImages.theme("routine").face)
        // Tema desconhecido cai em matemática, nunca em erro.
        assertEquals("Matemática", ShareImages.theme("zzz").label)
    }

    @Test
    fun `a data usa ano de quatro digitos e nada quando nao ha registro`() {
        assertNull(ShareImages.dateText(null))
        val text = ShareImages.dateText(java.time.ZonedDateTime.of(2026, 11, 27, 12, 0, 0, 0, ZoneId.systemDefault()).toInstant().toEpochMilli())!!
        assertTrue(text, text.contains("2026"))
    }

    @Test
    fun `o provedor de arquivos expoe so a pasta temporaria de compartilhar`() {
        val xml = File("src/main/res/xml/share_paths.xml").readText()
        assertTrue(xml.contains("<cache-path name=\"share\" path=\"share/\""))
        assertEquals(1, Regex("<cache-path").findAll(xml).count())
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("androidx.core.content.FileProvider"))
        assertTrue(manifest.contains("android:exported=\"false\""))
        assertTrue(manifest.contains("android:grantUriPermissions=\"true\""))
    }

    @Test
    fun `fundos vetoriais tem o tamanho do card`() {
        File("src/main/res/drawable").listFiles { f -> f.name.startsWith("art_share_bg_") }!!.forEach {
            val text = it.readText()
            assertTrue(it.name, text.contains("android:viewportWidth=\"1080\"") && text.contains("android:viewportHeight=\"1350\""))
        }
    }
}
