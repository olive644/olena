package olenastudy.app.ui.screens

import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StreakDetailPositionTest {
    private val provider = StreakDetailPositionProvider(gap = 10, margin = 16)

    @Test fun opens_below_with_css_gap_when_there_is_room() {
        val position = provider.calculatePosition(IntRect(16, 100, 220, 148),
            IntSize(360, 800), LayoutDirection.Ltr, IntSize(280, 180))
        assertEquals(16, position.x)
        assertEquals(158, position.y)
    }

    @Test fun final_line_opens_above_without_crossing_window_edges() {
        for (width in listOf(360, 411)) {
            for (height in listOf(480, 800)) {
                for (detailHeight in listOf(180, 360)) {
                    val position = provider.calculatePosition(IntRect(width - 216, height - 64, width - 16, height - 16),
                        IntSize(width, height), LayoutDirection.Ltr, IntSize(280, detailHeight))
                    assertTrue(position.x >= 16)
                    assertTrue(position.x + 280 <= width - 16)
                    assertTrue(position.y >= 16)
                    assertTrue(position.y + detailHeight <= height - 16)
                    assertTrue(position.y + detailHeight <= height - 74)
                }
            }
        }
    }

    @Test fun oversized_available_region_clamps_instead_of_using_negative_coordinates() {
        val position = provider.calculatePosition(IntRect(0, 180, 180, 224),
            IntSize(360, 480), LayoutDirection.Ltr, IntSize(280, 448))
        assertEquals(16, position.x)
        assertEquals(16, position.y)
    }

    @Test fun rtl_aligns_to_anchor_end_before_clamping() {
        val position = provider.calculatePosition(IntRect(180, 50, 320, 94),
            IntSize(411, 800), LayoutDirection.Rtl, IntSize(240, 180))
        assertEquals(80, position.x)
        assertEquals(104, position.y)
    }
}
