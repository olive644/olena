package olenastudy.app.focus

import org.junit.Assert.assertEquals
import org.junit.Test

/** Encaixe ao soltar: sempre a borda mais próxima, mantendo o outro eixo. Geometria pura, sem UI. */
class BalloonSnapTest {
    // Tela 400 x 800, balão 100 x 100: o balão vai de x 0..300 e y 0..700.
    private val screen = WindowBounds(0, 0, 400, 800)

    private fun snap(x: Int, y: Int, bounds: WindowBounds = screen) = BalloonPolicy.snapTarget(x, y, 100, 100, bounds)

    @Test fun near_each_edge_goes_to_that_edge_keeping_the_other_axis() {
        assertEquals("esquerda", 0 to 400, snap(30, 400))
        assertEquals("direita", 300 to 200, snap(280, 200))
        assertEquals("topo", 150 to 0, snap(150, 40))
        assertEquals("base", 150 to 700, snap(150, 690))
    }

    @Test fun the_exact_middle_never_stays_in_the_middle() {
        // Centro: esquerda e direita empatam (150), topo e base estão mais longe (350): vence a direita (empate).
        val (x, y) = snap(150, 350)
        assertEquals(300 to 350, x to y)
    }

    @Test fun corners_stay_in_the_corner() {
        assertEquals(0 to 0, snap(0, 0))
        assertEquals(300 to 0, snap(300, 0))
        assertEquals(0 to 700, snap(0, 700))
        assertEquals(300 to 700, snap(300, 700))
    }

    @Test fun ties_follow_the_documented_order_right_then_left_then_top_then_bottom() {
        // Esquerda e topo empatam (100 e 100), a direita está a 200: esquerda vence (horizontal antes de vertical).
        assertEquals(0 to 100, snap(100, 100))
        // Direita e topo empatam (50 e 50): direita vence.
        assertEquals(300 to 50, snap(250, 50))
        // Topo e base empatam (nada horizontal perto): num balão 100 x 100 em tela 1000 x 200, y livre 0..100.
        val wide = WindowBounds(0, 0, 1000, 200)
        assertEquals("topo antes de base", 400 to 0, BalloonPolicy.snapTarget(400, 50, 100, 100, wide))
    }

    @Test fun out_of_range_input_is_clamped_before_measuring() {
        // Fora para a esquerda e muito abaixo: limita a (0, 700); esquerda e base têm distância 0 e a esquerda vence.
        assertEquals(0 to 700, snap(-50, 900))
        assertEquals(300 to 0, snap(999, -999))
    }

    @Test fun system_bars_shrink_the_allowed_area_and_the_edges_follow_it() {
        // Barra de status de 88 px em cima e de 48 px embaixo: área y 88..752, balão 100 x 100 vai de y 88 a 652.
        val withBars = WindowBounds(0, 88, 400, 752)
        assertEquals("topo encosta abaixo da barra de status", 150 to 88, snap(150, 0, withBars))
        assertEquals("base encosta acima da barra de navegação", 150 to 652, snap(150, 700, withBars))
        assertEquals(0 to 300, snap(10, 300, withBars))
    }

    @Test fun window_origin_offset_is_expressed_in_the_bounds() {
        // Origem da janela 88 px abaixo do topo físico: a mesma área física vira y 0..664 em coordenadas da janela.
        val local = WindowBounds(0, 0, 400, 664)
        assertEquals(150 to 564, snap(150, 600, local))
        assertEquals(150 to 0, snap(150, 10, local))
    }

    @Test fun no_free_space_pins_the_balloon_at_the_start_of_the_area() {
        // Balão maior que a área: sem espaço livre, fica no começo, sem coordenadas negativas nem fora da área.
        assertEquals(0 to 0, BalloonPolicy.snapTarget(50, 50, 500, 900, screen))
    }

    @Test fun clamp_with_bounds_respects_the_system_bars() {
        val withBars = WindowBounds(0, 88, 400, 752)
        assertEquals(0 to 88, BalloonPolicy.clamp(-10, 0, 100, 100, withBars))
        assertEquals(300 to 652, BalloonPolicy.clamp(999, 999, 100, 100, withBars))
        // Compatibilidade: a versão com a tela inteira continua igual.
        assertEquals(300 to 700, BalloonPolicy.clamp(999, 999, 100, 100, 400, 800))
    }

    @Test fun fractions_inside_the_area_survive_rotation_and_always_land_on_an_edge() {
        // Retrato 400 x 800 com barras (88 em cima): balão encostado na direita, y no meio do espaço livre.
        val portrait = WindowBounds(0, 88, 400, 752)
        val (px, py) = snap(280, 300, portrait)
        val fx = BalloonPolicy.toFraction(px, 100, portrait.left, portrait.right)
        val fy = BalloonPolicy.toFraction(py, 100, portrait.top, portrait.bottom)
        assertEquals(1f, fx, 0f)
        // Paisagem 800 x 400: restaura por fração e fica de novo na borda direita.
        val landscape = WindowBounds(0, 48, 800, 352)
        val x = BalloonPolicy.fromFraction(fx, 100, landscape.left, landscape.right)
        val y = BalloonPolicy.fromFraction(fy, 100, landscape.top, landscape.bottom)
        assertEquals(700, x)
        assertEquals(landscape, WindowBounds(0, 48, 800, 352))
        assertEquals("continua na borda direita da nova área", x to y, snap(x, y, landscape))
    }

    @Test fun a_legacy_middle_position_restores_on_the_nearest_edge() {
        // Posição antiga guardada no meio (fração .5, .5): ao restaurar, encaixa na borda mais próxima.
        val x = BalloonPolicy.fromFraction(.5f, 100, 0, 400)
        val y = BalloonPolicy.fromFraction(.5f, 100, 0, 800)
        assertEquals(150 to 350, x to y)
        assertEquals(300 to 350, snap(x, y))
    }
}
