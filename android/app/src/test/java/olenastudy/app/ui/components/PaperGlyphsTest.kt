package olenastudy.app.ui.components

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaperGlyphsTest {
    @Test
    fun `dez digitos e vinte e seis letras, como os SVG do site`() {
        assertEquals("0123456789".toSet(), PaperGlyphs.digits.keys)
        assertEquals(('A'..'Z').toSet(), PaperGlyphs.letters.keys)
    }

    @Test
    fun `digitos trazem as facetas e letras nao`() {
        PaperGlyphs.digits.values.forEach {
            assertNotNull(it.fold)
            assertNotNull(it.edge)
        }
        PaperGlyphs.letters.values.forEach {
            assertEquals(null, it.fold)
            assertEquals(null, it.edge)
        }
    }

    @Test
    fun `todo contorno e uma sequencia de comandos de caminho valida`() {
        val valid = Regex("^[MmLlHhVvCcSsQqTtAaZz0-9eE.,\\-\\s]+$")
        (PaperGlyphs.digits.values + PaperGlyphs.letters.values).forEach {
            assertTrue(it.outline, valid.matches(it.outline))
            assertTrue(it.outline.trim().endsWith("Z"))
        }
    }

    @Test
    fun `contornos geram do svg do site sem diferenca`() {
        // Fonte da verdade: os mesmos arquivos do site. Se o site mudar um glifo, este teste lembra de regerar.
        val digits = File("../../public/paper-digits.svg")
        val letters = File("../../public/paper-monochrome-alphabet.svg")
        if (!digits.exists() || !letters.exists()) return // checkout sem a web ao lado
        val digitText = digits.readText()
        val letterText = letters.readText()
        PaperGlyphs.digits.forEach { (ch, g) -> assertTrue("digito $ch mudou no site", digitText.contains("d=\"${g.outline}\"")) }
        PaperGlyphs.letters.forEach { (ch, g) -> assertTrue("letra $ch mudou no site", letterText.contains("d=\"${g.outline}\"")) }
    }

    @Test
    fun `larguras de letra e digito seguem as proporcoes do site`() {
        assertEquals(26f * 66f / 122f, paperLetterWidth(26f), 0.0001f)
        assertEquals(23f * 66f / 98f, paperDigitWidth(23f), 0.0001f)
    }

    @Test
    fun `largura do titulo soma letras e espaco entre palavras`() {
        val letter = paperLetterWidth(20f)
        // "O Mago e": seis letras em tres palavras, duas folgas entre palavras.
        assertEquals(6 * letter + 2 * 8f, paperTextWidth("O Mago e", 20f, 8f), 0.001f)
    }
}
