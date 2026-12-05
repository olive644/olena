package olenastudy.app.ui.math

import androidx.compose.animation.core.LinearEasing
import org.junit.Assert.assertEquals
import org.junit.Test

/** As @keyframes portadas precisam cair nos mesmos valores que o CSS em cada quadro. */
class MathMotionTest {
    @Test
    fun cheerHitsTheCssFrames() {
        val top = cssFrameAt(MathKeyframes.cheer, .4f)
        assertEquals(-8f, top.y, 1e-4f)
        assertEquals(-4f, top.rotate, 1e-4f)
        // aos 70% só sobra o giro: o translateY volta a zero, como no CSS.
        val tilt = cssFrameAt(MathKeyframes.cheer, .7f)
        assertEquals(0f, tilt.y, 1e-4f)
        assertEquals(3f, tilt.rotate, 1e-4f)
        assertEquals(cssFrameAt(MathKeyframes.cheer, 1f).copy(at = 0f), CssFrame(0f))
    }

    @Test
    fun easingAppliesPerSegment() {
        // No meio do trecho 0 a 40%, `ease` já passou de 80% do caminho.
        val mid = cssFrameAt(MathKeyframes.cheer, .2f)
        assertEquals(-8f * CssEase.transform(.5f), mid.y, 1e-4f)
        val linear = cssFrameAt(MathKeyframes.cheer, .2f, LinearEasing)
        assertEquals(-4f, linear.y, 1e-4f)
    }

    @Test
    fun countdownAndHeartsMatchTheWeb() {
        val start = cssFrameAt(MathKeyframes.count, 0f)
        assertEquals(.5f, start.scale, 1e-4f)
        assertEquals(0f, start.alpha, 1e-4f)
        assertEquals(1.12f, cssFrameAt(MathKeyframes.count, .35f).scale, 1e-4f)
        val fallen = cssFrameAt(MathKeyframes.heartLeft, 1f)
        assertEquals(-20f, fallen.x, 1e-4f)
        assertEquals(55f, fallen.y, 1e-4f)
        assertEquals(-35f, fallen.rotate, 1e-4f)
        assertEquals(0f, fallen.alpha, 1e-4f)
    }

    @Test
    fun clockTickUsesSteps() {
        // steps(2, end) em cada trecho: 0, 6, 12, 6 graus a cada quarto de segundo.
        val steps = cssSteps(2)
        assertEquals(0f, cssFrameAt(MathKeyframes.clockTick, .1f, steps).rotate, 1e-4f)
        assertEquals(6f, cssFrameAt(MathKeyframes.clockTick, .3f, steps).rotate, 1e-4f)
        assertEquals(12f, cssFrameAt(MathKeyframes.clockTick, .6f, steps).rotate, 1e-4f)
        assertEquals(6f, cssFrameAt(MathKeyframes.clockTick, .8f, steps).rotate, 1e-4f)
    }
}
