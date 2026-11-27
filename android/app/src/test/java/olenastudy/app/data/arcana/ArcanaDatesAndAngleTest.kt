package olenastudy.app.data.arcana

import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import olenastudy.app.ui.screens.CardAngle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArcanaDatesAndAngleTest {
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val moment = ZonedDateTime.of(2026, 11, 27, 16, 20, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun `data em portugues do Brasil tem ano de quatro digitos`() {
        assertEquals("27/11/2026", ArcanaDates.numeric(moment, Locale.forLanguageTag("pt-BR"), zone))
    }

    @Test
    fun `a data respeita o fuso e nunca tem ano de dois digitos`() {
        val late = ZonedDateTime.of(2026, 1, 2, 23, 50, 0, 0, zone).toInstant().toEpochMilli()
        assertTrue(ArcanaDates.numeric(late, Locale.forLanguageTag("pt-BR"), zone).endsWith("2026"))
        assertTrue(ArcanaDates.numeric(late, Locale.US, zone).endsWith("2026"))
    }

    @Test
    fun `arrasto inclina 0,25 e gira 0,9 por pixel, com a inclinacao limitada a 40 graus`() {
        val a = CardAngle.Centered.dragged(dxPx = 100f, dyPx = -40f)
        assertEquals(10f, a.x, 0.001f)
        assertEquals(90f, a.y, 0.001f)
        assertEquals(40f, CardAngle.Centered.dragged(0f, -1000f).x, 0.001f)
        assertEquals(-40f, CardAngle.Centered.dragged(0f, 1000f).x, 0.001f)
    }

    @Test
    fun `setas inclinam 10 e giram 25 graus`() {
        assertEquals(CardAngle(0f, 25f), CardAngle.Centered.nudged(1, 0))
        assertEquals(CardAngle(10f, 0f), CardAngle.Centered.nudged(0, 1))
        assertEquals(40f, CardAngle(40f, 0f).nudged(0, 1).x, 0.001f)
    }

    @Test
    fun `a frente aparece ate 90 graus e o verso de 90 a 270`() {
        assertTrue(CardAngle(0f, 0f).front)
        assertTrue(CardAngle(0f, 89f).front)
        assertFalse(CardAngle(0f, 91f).front)
        assertFalse(CardAngle(0f, 180f).front)
        assertTrue(CardAngle(0f, 361f).front)
        assertTrue(CardAngle(0f, -45f).front)
    }
}
