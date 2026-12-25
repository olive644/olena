package olenastudy.app.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import olenastudy.app.domain.qr.QrMatrix
import olenastudy.app.ui.plan.drawQrOlena

private val QrInk = Color(0xFF292432)
private val QrPurple = Color(0xFF51259B)
private val QrCream = Color(0xFFFFF9EF)

/** Altura do QR da Olena para cada unidade de largura: as orelhas passam do quadrado. */
internal const val OLENA_QR_RATIO = 1.18f

/**
 * O QR code da Olena: a cabeça roxa de papel, com orelhas, estrela e patinhas, segura a folha creme do código. As células são recortes
 * que se juntam às vizinhas (as pontas soltas são chanfradas) e os três cantos são gatinhos. No centro, o busto da Olena. As áreas que a
 * câmera lê continuam na posição, na proporção e com o contraste do padrão, e a margem clara de 4 células é mantida.
 */
internal fun DrawScope.drawOlenaQr(matrix: QrMatrix) {
    val u = size.width / 100f
    fun poly(color: Color, vararg p: Float, dy: Float = 0f) = drawPath(Path().apply {
        moveTo(p[0] * u, (p[1] + dy) * u)
        for (i in 2 until p.size step 2) lineTo(p[i] * u, (p[i + 1] + dy) * u)
        close()
    }, color)
    val head = floatArrayOf(5f, 27f, 10f, 1f, 33f, 13f, 67f, 13f, 90f, 1f, 95f, 27f, 99f, 38f, 99f, 98f, 88f, 112f, 12f, 112f, 1f, 98f, 1f, 38f)
    poly(Color(0xFF331170), *head, dy = 5f)
    poly(Color(0xFF4C1D95), *head, dy = 3f)
    poly(Color(0xFF6D28D9), *head)
    clipRect(right = size.width / 2f) { poly(Color(0xFF8B5CF6), *head) }
    poly(Color(0xFFC4B5FD), 10f, 20f, 13f, 7f, 25f, 14f)
    poly(Color(0xFFA779EF), 90f, 20f, 87f, 7f, 75f, 14f)
    // A folha do código, com a dobra no canto.
    poly(Color(0xFF4C1D95), 7f, 21f, 93f, 21f, 93f, 108f, 7f, 108f)
    poly(QrCream, 7f, 20f, 93f, 20f, 93f, 106f, 7f, 106f)

    val count = matrix.size
    val cell = 86f * u / (count + 8)
    val left = 7f * u + cell * 4f
    val top = 20f * u + cell * 4f
    fun finder(row: Int, column: Int) = (row < 7 && column < 7) || (row < 7 && column >= count - 7) || (row >= count - 7 && column < 7)
    // O busto ocupa um quadrado ímpar de células no centro, abaixo do que a correção M recupera.
    val hole = (count * .22f).toInt().let { if (it % 2 == 0) it + 1 else it }
    val first = (count - hole) / 2
    fun dark(row: Int, column: Int): Boolean {
        if (row !in 0 until count || column !in 0 until count || finder(row, column)) return false
        if (row in first until first + hole && column in first until first + hole) return false
        return matrix.dark(row, column)
    }
    for (row in 0 until count) for (column in 0 until count) {
        if (!dark(row, column)) continue
        val x = left + column * cell
        val y = top + row * cell
        val up = dark(row - 1, column)
        val down = dark(row + 1, column)
        val before = dark(row, column - 1)
        val after = dark(row, column + 1)
        val c = cell * .3f
        // Um fio de sobra fecha a emenda entre células vizinhas.
        val r = x + cell + if (after) cell * .04f else 0f
        val b = y + cell + if (down) cell * .04f else 0f
        drawPath(Path().apply {
            if (up || before) moveTo(x, y) else { moveTo(x, y + c); lineTo(x + c, y) }
            if (up || after) lineTo(r, y) else { lineTo(r - c, y); lineTo(r, y + c) }
            if (down || after) lineTo(r, b) else { lineTo(r, b - c); lineTo(r - c, b) }
            if (down || before) lineTo(x, b) else { lineTo(x + c, b); lineTo(x, b - c) }
            close()
        }, if ((row + column * 2) % 5 < 2) QrPurple else QrInk)
    }
    for ((column, row) in listOf(0 to 0, count - 7 to 0, 0 to count - 7)) {
        val x = left + column * cell
        val y = top + row * cell
        fun box(inset: Float, color: Color) = drawRect(color, Offset(x + cell * inset, y + cell * inset), Size(cell * (7 - inset * 2), cell * (7 - inset * 2)))
        fun tri(color: Color, vararg p: Float) = drawPath(Path().apply {
            moveTo(x + p[0] * cell, y + p[1] * cell); lineTo(x + p[2] * cell, y + p[3] * cell); lineTo(x + p[4] * cell, y + p[5] * cell); close()
        }, color)
        if (row == 0) {
            // As orelhas dos dois gatinhos de cima ficam na margem, longe do que é lido.
            tri(QrPurple, 0f, .1f, .5f, -1.7f, 2.4f, .1f)
            tri(QrPurple, 4.6f, .1f, 6.5f, -1.7f, 7f, .1f)
        }
        box(0f, QrPurple)
        box(1f, QrCream)
        box(2f, QrInk)
        tri(Color(0xFF3F1F7A), 2f, 2f, 5f, 2f, 2f, 5f)
    }
    val side = hole * cell
    withTransform({
        translate(left + first * cell + side * .02f, top + first * cell + side * .02f)
        scale(side * .96f / 78f, side * .96f / 78f, Offset.Zero)
        translate(-11f, 0f)
    }) { drawQrOlena() }

    // As patinhas que seguram a folha.
    for (x in listOf(19f, 67f)) {
        poly(Color(0xFF4C1D95), x, 107f, x + 3f, 103.6f, x + 11f, 103.6f, x + 14f, 107f, x + 13f, 115f, x + 1f, 115f)
        poly(Color(0xFFC4B5FD), x, 105.6f, x + 3f, 102.6f, x + 11f, 102.6f, x + 14f, 105.6f, x + 13f, 112.6f, x + 1f, 112.6f)
        poly(Color(0xFFA779EF), x + 7f, 102.6f, x + 11f, 102.6f, x + 14f, 105.6f, x + 13f, 112.6f, x + 7f, 112.6f)
        poly(Color(0xFF6D28D9), x + 4f, 106.4f, x + 5f, 106.4f, x + 5f, 111f, x + 4f, 111f)
        poly(Color(0xFF6D28D9), x + 9f, 106.4f, x + 10f, 106.4f, x + 10f, 111f, x + 9f, 111f)
    }
}
