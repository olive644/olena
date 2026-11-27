package olenastudy.app.focus

import olenastudy.app.focus.BalloonDrag.Result
import org.junit.Assert.assertEquals
import org.junit.Test

class BalloonDragTest {
    private fun drag() = BalloonDrag(slopPx = 8)

    @Test fun small_movement_then_release_is_a_tap() {
        val d = drag()
        d.down(100f, 100f, 50, 60)
        assertEquals(Result.None, d.move(104f, 103f, 100, 100, 400, 800))
        assertEquals(Result.Tap, d.up())
    }

    @Test fun moving_past_the_slop_drags_with_the_finger_in_screen_coordinates() {
        val d = drag()
        d.down(100f, 100f, 50, 60)
        assertEquals(Result.Moved(90, 160, started = true), d.move(140f, 200f, 100, 100, 400, 800))
        // Depois de passar da folga, qualquer deslocamento conta (inclusive voltar perto do início).
        assertEquals(Result.Moved(52, 60, started = false), d.move(102f, 100f, 100, 100, 400, 800))
        assertEquals(Result.DragEnd, d.up())
    }

    @Test fun drag_never_leaves_the_screen() {
        val d = drag()
        d.down(100f, 100f, 50, 60)
        assertEquals(Result.Moved(0, 0, started = true), d.move(-900f, -900f, 100, 100, 400, 800))
        assertEquals(Result.Moved(300, 700, started = false), d.move(9000f, 9000f, 100, 100, 400, 800))
    }

    @Test fun releasing_after_a_drag_is_not_a_tap_so_the_app_does_not_open() {
        val d = drag()
        d.down(0f, 0f, 0, 0)
        d.move(50f, 50f, 100, 100, 400, 800)
        assertEquals(Result.DragEnd, d.up())
        assertEquals(Result.None, d.up())
    }

    @Test fun cancel_ends_a_drag_without_a_tap() {
        val d = drag()
        d.down(0f, 0f, 0, 0)
        assertEquals(Result.None, d.cancel())
        d.down(0f, 0f, 0, 0)
        d.move(50f, 0f, 100, 100, 400, 800)
        assertEquals(Result.DragEnd, d.cancel())
    }

    @Test fun only_the_first_move_past_the_slop_is_marked_started_so_the_x_appears_once() {
        val d = drag()
        d.down(0f, 0f, 0, 0)
        assertEquals(Result.None, d.move(3f, 3f, 100, 100, 400, 800))
        assertEquals(Result.Moved(20, 0, started = true), d.move(20f, 0f, 100, 100, 400, 800))
        assertEquals(Result.Moved(40, 0, started = false), d.move(40f, 0f, 100, 100, 400, 800))
    }

    @Test fun move_without_down_is_ignored() {
        assertEquals(Result.None, drag().move(10f, 10f, 100, 100, 400, 800))
    }
}
