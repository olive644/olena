package olenastudy.app.domain.profile

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpressionMotionTest {
    private val mouths = AvatarCatalog.expressions.map { it.mouth }
    private fun frames(mouth: Int) = List(84) { ExpressionMotion.pose(mouth, it / 30f) }

    @Test fun cada_expressao_tem_a_propria_cena() {
        assertEquals("a boca identifica a expressão", mouths.size, mouths.toSet().size)
        assertEquals(mouths.size, mouths.map(::frames).toSet().size)
        mouths.forEach { assertTrue("parada: $it", frames(it).any { pose -> pose != FacePose.Rest }) }
    }

    @Test fun comeca_e_termina_no_rosto_parado() = mouths.forEach {
        assertEquals(FacePose.Rest, ExpressionMotion.pose(it, 0f))
        assertEquals(FacePose.Rest, ExpressionMotion.pose(it, ExpressionMotion.PERIOD - .01f))
        assertEquals(FacePose.Rest, ExpressionMotion.pose(it, ExpressionMotion.PERIOD))
    }

    @Test fun nada_sai_do_rosto_e_nada_da_tranco() = mouths.forEach { mouth ->
        frames(mouth).zipWithNext { a, b ->
            assertTrue(b.lidL in 0f..1f && b.lidR in 0f..1f)
            assertTrue(abs(b.tilt) <= 5f && abs(b.dx) <= 5f && abs(b.dy) <= 6f && b.browL in -8f..6f && b.browR in -8f..6f)
            assertTrue(b.mouthX in .8f..1.45f && b.mouthY in .9f..1.55f)
            assertTrue("tranco na cabeça $mouth", abs(a.tilt - b.tilt) < 2.5f && abs(a.dy - b.dy) < 2.5f)
        }
    }
}
