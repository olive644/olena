package olenastudy.app.ui.screens

import olenastudy.app.ui.screens.FocusPressSpec as Spec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * O feedback ao apertar os botões do contador segue a web (src/styles.css, "Botões do contador"). Estes testes fixam os
 * números e a geometria do CSS e a regra de "Reduzir movimento"; a aparência final só se confere no aparelho.
 */
class FocusPressEffectTest {
    @Test fun button_and_dial_numbers_match_the_css() {
        // .timer-controls > button:active -> translateY(3px) scale(.94), 60 ms; solto volta em 460 ms.
        assertEquals(3f, Spec.BUTTON_SINK_DP, 0f)
        assertEquals(.94f, Spec.BUTTON_PRESSED_SCALE, 0f)
        assertEquals(60, Spec.BUTTON_PRESS_MS)
        assertEquals(460, Spec.BUTTON_RELEASE_MS)
        // .pomodoro-dial: scale(.955) em 80 ms; volta em 520 ms.
        assertEquals(.955f, Spec.DIAL_PRESSED_SCALE, 0f)
        assertEquals(80, Spec.DIAL_PRESS_MS)
        assertEquals(520, Spec.DIAL_RELEASE_MS)
        // ::after: aparece em scale(.55); solto vai a scale(1.12) rotate(24deg) em 620 ms.
        assertEquals(.55f, Spec.CONFETTI_PRESSED_SCALE, 0f)
        assertEquals(1.12f, Spec.CONFETTI_END_SCALE, 0f)
        assertEquals(24f, Spec.CONFETTI_END_ROTATION, 0f)
        assertEquals(620, Spec.CONFETTI_MS)
    }

    @Test fun scales_go_from_rest_to_the_pressed_value() {
        assertEquals(1f, Spec.buttonScale(0f), 0f)
        assertEquals(.94f, Spec.buttonScale(1f), 1e-6f)
        assertEquals(1f, Spec.dialScale(0f), 0f)
        assertEquals(.955f, Spec.dialScale(1f), 1e-6f)
        // A curva elástica passa do ponto (progresso > 1 ou < 0): a escala acompanha, é o "pulinho".
        assertTrue(Spec.buttonScale(-.2f) > 1f)
        assertTrue(Spec.dialScale(-.2f) > 1f)
    }

    @Test fun confetti_has_the_twelve_papers_of_the_css_in_order() {
        assertEquals(12, Spec.Confetti.size)
        val first = Spec.Confetti[0]
        assertEquals(.50f, first.xPercent, 0f)
        assertEquals(0f, first.yPercent, 0f)
        assertEquals(16f, first.sizeDp, 0f)
        assertEquals(0xFFFFCF4AL, first.color)
        val colors = Spec.Confetti.map { it.color }.toSet()
        assertEquals(setOf(0xFFFFCF4AL, 0xFFF26B5BL, 0xFF62BD67L, 0xFFA78BFAL), colors)
        // Tamanhos do CSS: 12, 14, 15 ou 16 px.
        assertTrue(Spec.Confetti.all { it.sizeDp in listOf(12f, 14f, 15f, 16f) })
    }

    @Test fun confetti_box_is_bigger_than_the_tomato_by_18_percent_sideways_and_14_percent_up_and_down() {
        val box = Spec.confettiBox(250f, 237f)
        assertEquals(-45f, box[0], 1e-3f)
        assertEquals(-33.18f, box[1], 1e-2f)
        assertEquals(340f, box[2], 1e-3f)
        assertEquals(303.36f, box[3], 1e-2f)
    }

    @Test fun piece_positions_follow_the_background_position_percent_rule() {
        val box = Spec.confettiBox(250f, 237f)
        // 96% 28%, 15 px: x = -45 + (340 - 15) * .96, y = -33.18 + (303.36 - 15) * .28.
        val green = Spec.pieceTopLeft(Spec.Confetti[2], box, 15f)
        assertEquals(267f, green[0], 1e-2f)
        assertEquals(47.56f, green[1], 1e-1f)
        // 0%: encostado na esquerda da caixa; 100%: encostado na direita; 100% em y: na base.
        val left = Spec.pieceTopLeft(Spec.Confetti[8], box, 12f)
        assertEquals(box[0], left[0], 1e-3f)
        val right = Spec.pieceTopLeft(Spec.Confetti[3], box, 12f)
        assertEquals(box[0] + box[2], right[0] + 12f, 1e-3f)
        val bottom = Spec.pieceTopLeft(Spec.Confetti[5], box, 16f)
        assertEquals(box[1] + box[3], bottom[1] + 16f, 1e-2f)
    }

    @Test fun every_paper_stays_inside_the_confetti_box_at_any_tomato_size() {
        for ((w, h) in listOf(250f to 237f, 180f to 170f, 96f to 91f)) {
            val box = Spec.confettiBox(w, h)
            Spec.Confetti.forEach { piece ->
                val topLeft = Spec.pieceTopLeft(piece, box, piece.sizeDp)
                assertTrue(topLeft[0] >= box[0] - 1e-3f && topLeft[0] + piece.sizeDp <= box[0] + box[2] + 1e-3f)
                assertTrue(topLeft[1] >= box[1] - 1e-3f && topLeft[1] + piece.sizeDp <= box[1] + box[3] + 1e-3f)
            }
        }
    }

    @Test fun reduce_motion_removes_the_dial_effects_and_makes_the_button_sink_instant() {
        assertTrue(Spec.dialEffectsEnabled(reduceMotion = false))
        assertFalse("sem confete nem mexer no tomate", Spec.dialEffectsEnabled(reduceMotion = true))
        assertEquals(60, Spec.buttonDurationMs(pressed = true, reduceMotion = false))
        assertEquals(460, Spec.buttonDurationMs(pressed = false, reduceMotion = false))
        // A web só zera a transição: o :active continua afundando o botão, na hora.
        assertEquals(0, Spec.buttonDurationMs(pressed = true, reduceMotion = true))
        assertEquals(0, Spec.buttonDurationMs(pressed = false, reduceMotion = true))
    }

    @Test fun tomato_and_confetti_react_when_any_enabled_button_is_down_and_a_disabled_one_never_does() {
        val state = FocusPressState()
        assertFalse(state.anyPressed)
        state.set(0, true)
        assertTrue(state.anyPressed)
        state.set(2, true)
        state.set(0, false)
        assertTrue("outro botão ainda apertado", state.anyPressed)
        state.set(2, false)
        assertFalse(state.anyPressed)
        // Botão desabilitado nunca chama set(id, true): focusPressButton só repassa pressed && enabled.
    }
}
