package olenastudy.app.ui.screens

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectionMotionTest {
    @Test
    fun `quantos brilhos e de que tamanho, como o css do site`() {
        assertEquals(listOf(4, 6, 8, 12), (0..3).map { Glints.count(it) })
        assertEquals(listOf(9f, 11f, 14f, 17f), (0..3).map { Glints.size(it) })
        assertEquals(12, Glints.positions.size)
        assertEquals(listOf(4, 8, 12, 16), (0..3).map { Glints.shape(it).size })
    }

    @Test
    fun `as cores dos brilhos: lendaria alterna amarelo e creme`() {
        assertEquals(Color(0xFF85BD9C), Glints.color(0, 5))
        assertEquals(Color(0xFF85B6FF), Glints.color(1, 0))
        assertEquals(Color(0xFFB99AFF), Glints.color(2, 3))
        assertEquals(Color(0xFFFACC15), Glints.color(3, 0))
        assertEquals(Color(0xFFFFF1B7), Glints.color(3, 1))
    }

    @Test
    fun `o brilho espera o atraso, faz duas voltas de 2,8 s e some`() {
        // Brilho 2 só começa depois de 280 ms.
        assertEquals(0f, Glints.frame(0, 2, 100f).alpha, 0f)
        // No meio da volta (50 %) está no pico: opacidade 0,7 e escala 1 na comum.
        val peak = Glints.frame(0, 0, 1400f)
        assertEquals(.7f, peak.alpha, 1e-4f)
        assertEquals(1f, peak.scale, 1e-4f)
        // No começo e no fim de cada volta fica invisível.
        assertEquals(0f, Glints.frame(0, 0, 0f).alpha, 1e-4f)
        assertEquals(0f, Glints.frame(0, 0, 2800f).alpha, 1e-4f)
        // Depois das duas voltas some de vez.
        assertEquals(0f, Glints.frame(0, 0, 5600f).alpha, 0f)
        assertEquals(2800 * 2 + 140 * 3, Glints.totalMs(0))
        assertEquals(2800 * 2 + 140 * 11, Glints.totalMs(3))
    }

    @Test
    fun `cada raridade se move como o seu keyframe`() {
        val rare = Glints.frame(1, 0, 1400f)
        assertEquals(.8f, rare.alpha, 1e-4f)
        assertEquals(-3f, rare.translateYDp, 1e-4f)
        val epic = Glints.frame(2, 0, 1400f)
        assertEquals(.85f, epic.alpha, 1e-4f)
        assertEquals(25f, epic.rotation, 1e-4f)
        val legendary = Glints.frame(3, 0, 1400f)
        assertEquals(.9f, legendary.alpha, 1e-4f)
        assertEquals(1.2f, legendary.scale, 1e-4f)
        assertEquals(30f, legendary.rotation, 1e-4f)
        assertEquals(-5f, legendary.translateYDp, 1e-4f)
    }

    @Test
    fun `entrada das cartas e das conquistas`() {
        assertEquals(MotionFrame(alpha = 0f, translateYDp = 14f, rotation = -2f), Entrance.arcana(0f))
        assertEquals(MotionFrame(alpha = 1f), Entrance.arcana(1f))
        val achievement = Entrance.achievement(0f)
        assertEquals(22f, achievement.translateYDp, 1e-4f)
        assertEquals(.94f, achievement.scale, 1e-4f)
        val settled = Entrance.achievement(1f)
        assertEquals(1f, settled.alpha, 1e-4f)
        assertEquals(0f, settled.translateYDp, 1e-4f)
        assertEquals(1f, settled.scale, 1e-4f)
    }

    @Test
    fun `troca de etapa: entra de lado, passa de 1,06 e assenta`() {
        val start = TierMotion.art(0f, 36f)
        assertEquals(0f, start.alpha, 1e-4f)
        assertEquals(36f, start.translateXDp, 1e-4f)
        assertEquals(.8f, start.scale, 1e-4f)
        assertEquals(-7f, start.rotation, 1e-4f)
        val mid = TierMotion.art(.6f, 36f)
        assertEquals(1f, mid.alpha, 1e-4f)
        assertEquals(0f, mid.translateXDp, 1e-4f)
        assertEquals(1.06f, mid.scale, 1e-3f)
        assertEquals(2f, mid.rotation, 1e-3f)
        val end = TierMotion.art(1f, -36f)
        assertEquals(1f, end.scale, 1e-3f)
        assertEquals(0f, end.rotation, 1e-3f)
        assertEquals(-36f, TierMotion.art(0f, -36f).translateXDp, 1e-4f)
    }

    @Test
    fun `brilho amarelo e texto da troca de etapa`() {
        assertEquals(0f, TierMotion.glow(0f).alpha, 1e-4f)
        assertEquals(1f, TierMotion.glow(.4f).alpha, 1e-4f)
        assertEquals(0f, TierMotion.glow(1f).alpha, 1e-4f)
        assertEquals(.5f, TierMotion.glow(0f).scale, 1e-4f)
        assertEquals(1.5f, TierMotion.glow(1f).scale, 1e-4f)
        assertEquals(8f, TierMotion.text(0f).translateYDp, 1e-4f)
        assertEquals(0f, TierMotion.text(1f).translateYDp, 1e-4f)
    }

    @Test
    fun `brilho dos selos raros vai e volta em 5 s e o material segue o seu periodo`() {
        val (x0, o0) = Foil.rare(0f)
        assertEquals(0f, x0, 1e-4f)
        assertEquals(.35f, o0, 1e-4f)
        val (x1, o1) = Foil.rare(.5f)
        assertEquals(1f, x1, 1e-4f)
        assertEquals(.9f, o1, 1e-4f)
        assertEquals(0f, Foil.rare(1f).first, 1e-4f)
        assertEquals(5000, Foil.RARE_PERIOD_MS)
        assertEquals(listOf(10_000, 8_000, 6_000, 5_000), listOf("bronze", "silver", "gold", "emerald").map { Foil.material(it)!!.periodMs })
        assertEquals(listOf(.2f, .35f, .55f, .7f), listOf("bronze", "silver", "gold", "emerald").map { Foil.material(it)!!.strength })
        assertEquals(null, Foil.material("platinum"))
    }

    @Test
    fun `fase do material: parada ate 20 por cento, pico em 60 e volta`() {
        val strength = .55f
        assertEquals(0f, Foil.materialPhase(0f, strength).first, 1e-4f)
        assertEquals(strength * .3f, Foil.materialPhase(.1f, strength).second, 1e-4f)
        assertEquals(1f, Foil.materialPhase(.6f, strength).first, 1e-3f)
        assertEquals(strength, Foil.materialPhase(.6f, strength).second, 1e-3f)
        assertEquals(0f, Foil.materialPhase(1f, strength).first, 1e-3f)
        assertTrue(Foil.materialPhase(.8f, strength).first in 0f..1f)
    }
}
