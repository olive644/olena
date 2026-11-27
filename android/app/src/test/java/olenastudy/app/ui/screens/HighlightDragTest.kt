package olenastudy.app.ui.screens

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HighlightDragTest {
    private val slots = mapOf(
        0 to Rect(0f, 0f, 100f, 100f),
        1 to Rect(110f, 0f, 210f, 100f),
        2 to Rect(220f, 0f, 320f, 100f),
    )
    private val remove = Rect(0f, 200f, 320f, 260f)

    @Test
    fun `o destino e o espaco sob o dedo`() {
        assertEquals(0, HighlightDrop.destination(Offset(50f, 50f), slots, remove, allowRemove = true))
        assertEquals(1, HighlightDrop.destination(Offset(150f, 10f), slots, remove, allowRemove = true))
        assertEquals(2, HighlightDrop.destination(Offset(300f, 99f), slots, remove, allowRemove = false))
    }

    @Test
    fun `fora de todos os destinos nao muda nada`() {
        assertNull(HighlightDrop.destination(Offset(105f, 50f), slots, remove, allowRemove = true))
        assertNull(HighlightDrop.destination(Offset(500f, 500f), slots, remove, allowRemove = true))
        assertNull(HighlightDrop.destination(Offset(50f, 150f), emptyMap(), null, allowRemove = true))
    }

    @Test
    fun `o alvo de remocao so vale quando permitido e existe`() {
        assertEquals(HighlightDrop.REMOVE, HighlightDrop.destination(Offset(100f, 230f), slots, remove, allowRemove = true))
        assertNull(HighlightDrop.destination(Offset(100f, 230f), slots, remove, allowRemove = false))
        assertNull(HighlightDrop.destination(Offset(100f, 230f), slots, null, allowRemove = true))
    }

    @Test
    fun `o alvo de remocao tem prioridade se sobrepor um espaco`() {
        val overlapping = mapOf(0 to Rect(0f, 0f, 100f, 100f))
        assertEquals(HighlightDrop.REMOVE, HighlightDrop.destination(Offset(10f, 10f), overlapping, Rect(0f, 0f, 50f, 50f), allowRemove = true))
        assertEquals(0, HighlightDrop.destination(Offset(80f, 80f), overlapping, Rect(0f, 0f, 50f, 50f), allowRemove = true))
    }

    @Test
    fun `o estado guarda o fantasma e o pouso, e limpar nao apaga o pouso`() {
        val state = HighlightDragState()
        assertFalse(state.dragging)
        state.ghostId = "major-17"
        state.target = 1
        assertTrue(state.dragging)
        state.clear()
        assertFalse(state.dragging)
        assertNull(state.target)
        state.land(2)
        val first = state.landed
        assertEquals(2, first!!.first)
        state.land(2)
        // O contador muda a cada pouso para reiniciar a faisca mesmo no mesmo espaco.
        assertTrue(state.landed!!.second > first.second)
        state.clear()
        assertEquals(2, state.landed!!.first)
    }
}
