package olenastudy.app.ui.plan

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp

/** Os ícones do xadrez: dica, desfazer e desistir nos botões, e o cronômetro de cada lado nos relógios. */
internal enum class ActionKind { Hint, Undo, Resign, ClockYou, ClockOlena, LevelEasy, LevelNormal, LevelHard }

/**
 * O recorte dos ícones originais do app (lâmpada, seta de reiniciar, cronômetro): forma grossa de pontas retas, cor lisa, um
 * reflexo claro na quina de cima e a espessura de papel mostrada por uma cópia escura deslocada para baixo e para a direita.
 */
internal fun DrawScope.chunky(path: Path, face: Color, side: Color, lit: Color, depth: Float = 5f) {
    for (i in depth.toInt() downTo 1) withTransform({ translate(i * .75f, i.toFloat()) }) { drawPath(path, side) }
    drawPath(path, face)
    val b = path.getBounds()
    clipPath(path) {
        drawPath(Path().apply { moveTo(b.left, b.top); lineTo(b.left + b.width * .7f, b.top); lineTo(b.left, b.top + b.height * .7f); close() }, lit.copy(alpha = .55f))
    }
}

private fun poly(vararg p: Float) = Path().apply { moveTo(p[0], p[1]); for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1]); close() }

private val Graphite = Color(0xFF3A3345)

@Composable
internal fun PaperActionIcon(kind: ActionKind, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        withTransform({ scale(this.size.width / 100f, this.size.height / 100f, Offset.Zero) }) {
            when (kind) {
                ActionKind.Hint -> {
                    // Lâmpada amarela de oito lados com a haste e a base roxas, como a das telas de boas-vindas.
                    chunky(poly(50f, 4f, 76f, 14f, 87f, 40f, 76f, 64f, 64f, 74f, 36f, 74f, 24f, 64f, 13f, 40f, 24f, 14f), Color(0xFFFFD21F), Color(0xFFB88A00), Color(0xFFFFF3A8), 5f)
                    chunky(poly(44f, 38f, 56f, 38f, 56f, 66f, 44f, 66f), Color(0xFF7C3AED), Color(0xFF4E1D9C), Color(0xFFB794F6), 2f)
                    chunky(poly(34f, 76f, 66f, 76f, 60f, 90f, 40f, 90f), Color(0xFF7C3AED), Color(0xFF4E1D9C), Color(0xFFB794F6), 3f)
                }
                ActionKind.Undo -> {
                    // Seta de voltar turquesa, de pontas retas, no mesmo corte da seta de reiniciar.
                    val body = Path().apply {
                        addPath(poly(4f, 34f, 36f, 4f, 36f, 64f))
                        addPath(poly(30f, 24f, 64f, 24f, 88f, 40f, 90f, 64f, 70f, 82f, 38f, 82f, 38f, 62f, 62f, 62f, 70f, 56f, 66f, 44f, 30f, 44f))
                    }
                    chunky(body, Color(0xFF14B8A6), Color(0xFF0B6B61), Color(0xFF8DF3E6), 5f)
                }
                ActionKind.Resign -> {
                    // Bandeira coral num mastro de grafite, com a ponta cortada em V.
                    chunky(poly(18f, 6f, 28f, 6f, 28f, 94f, 18f, 94f), Graphite, Color(0xFF1A1620), Color(0xFF7B7188), 3f)
                    chunky(poly(28f, 10f, 88f, 22f, 66f, 40f, 88f, 58f, 28f, 68f), Color(0xFFFF6B57), Color(0xFFA8321F), Color(0xFFFFB3A6), 5f)
                }
                ActionKind.LevelEasy -> {
                    // Broto verde: duas folhas de pontas retas numa haste.
                    chunky(poly(46f, 58f, 54f, 58f, 54f, 94f, 46f, 94f), Color(0xFF2E7D32), Color(0xFF1B4D1F), Color(0xFF7CC47F), 2f)
                    chunky(poly(48f, 66f, 14f, 46f, 22f, 12f, 52f, 40f), Color(0xFF4CAF50), Color(0xFF2E7D32), Color(0xFFB5EBB7), 4f)
                    chunky(poly(52f, 62f, 86f, 42f, 80f, 8f, 50f, 36f), Color(0xFF66BB6A), Color(0xFF2E7D32), Color(0xFFC4F0C6), 4f)
                }
                ActionKind.LevelNormal -> {
                    // Escudo azul com uma estrela amarela no meio.
                    chunky(poly(50f, 4f, 88f, 18f, 84f, 58f, 50f, 96f, 16f, 58f, 12f, 18f), Color(0xFF3B82F6), Color(0xFF1D4ED8), Color(0xFFA5CBFF), 5f)
                    chunky(poly(50f, 24f, 58f, 42f, 76f, 44f, 62f, 56f, 66f, 74f, 50f, 64f, 34f, 74f, 38f, 56f, 24f, 44f, 42f, 42f), Color(0xFFFACC15), Color(0xFFB28C0B), Color(0xFFFFF0A1), 2f)
                }
                ActionKind.LevelHard -> {
                    // Coroa coral com joias amarelas nas pontas.
                    chunky(poly(8f, 84f, 8f, 28f, 32f, 52f, 50f, 12f, 68f, 52f, 92f, 28f, 92f, 84f), Color(0xFFFF6B57), Color(0xFFA8321F), Color(0xFFFFB3A6), 5f)
                    chunky(poly(8f, 70f, 92f, 70f, 92f, 86f, 8f, 86f), Color(0xFFFF8A78), Color(0xFFA8321F), Color(0xFFFFD0C7), 3f)
                    chunky(poly(44f, 4f, 56f, 4f, 56f, 18f, 44f, 18f), Color(0xFFFACC15), Color(0xFFB28C0B), Color(0xFFFFF0A1), 2f)
                }
                ActionKind.ClockYou, ActionKind.ClockOlena -> {
                    // Cronômetro de seis lados como o do plano de estudos: corpo na cor do lado e mostrador creme.
                    val you = kind == ActionKind.ClockYou
                    val body = if (you) Color(0xFFFACC15) else Color(0xFF7C3AED)
                    val deep = if (you) Color(0xFFB28C0B) else Color(0xFF4E1D9C)
                    val shine = if (you) Color(0xFFFFE98A) else Color(0xFFB794F6)
                    chunky(poly(40f, 2f, 60f, 2f, 60f, 14f, 40f, 14f), body, deep, shine, 3f)
                    chunky(poly(50f, 12f, 84f, 30f, 84f, 68f, 50f, 88f, 16f, 68f, 16f, 30f), body, deep, shine, 5f)
                    drawPath(poly(50f, 24f, 72f, 36f, 72f, 62f, 50f, 76f, 28f, 62f, 28f, 36f), Color(0xFFFFF1C9))
                    drawPath(poly(47f, 34f, 54f, 34f, 54f, 52f, 66f, 58f, 62f, 64f, 47f, 56f), Graphite)
                }
            }
        }
    }
}

/** O "!" do xeque: barra e ponto de pontas retas em vermelho, com a mesma espessura de papel dos ícones. Sem círculo. */
internal fun DrawScope.drawCheckMark(center: Offset, c: Float, scale: Float) {
    if (scale <= 0f) return
    val u = c / 100f
    withTransform({ translate(center.x, center.y); scale(scale, scale, Offset.Zero) }) {
        withTransform({ scale(u, u, Offset.Zero) }) {
            val red = Color(0xFFE23D55)
            chunky(poly(-11f, -32f, 11f, -32f, 7f, 6f, -7f, 6f), red, Color(0xFF7A0F25), Color(0xFFFFB0BA), 5f)
            chunky(poly(-8f, 13f, 8f, 13f, 8f, 29f, -8f, 29f), red, Color(0xFF7A0F25), Color(0xFFFFB0BA), 5f)
        }
    }
}
