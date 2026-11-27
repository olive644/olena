package olenastudy.app.data.arcana

/**
 * Grade da galeria de Arcano, a do site (profile-cards.css): até 600 px de largura são 3 colunas com folga de
 * 6 px entre colunas e 20 px entre linhas; acima disso, 5 colunas com 14 px e 24 px. A miniatura nunca passa de
 * 150 px de largura (`.profile-cards__miniature`).
 */
data class ArcanaGridSpec(val columns: Int, val columnGapDp: Int, val rowGapDp: Int, val tileMaxWidthDp: Int = 150)

object ArcanaLayout {
    /** Limite do celular no CSS do site (`@media (max-width: 600px)`). */
    const val PHONE_MAX_WIDTH_DP = 600

    /** [widthDp] é a largura disponível da janela (360 e 411 dp são celular; tablet cai nas 5 colunas). */
    fun grid(widthDp: Int): ArcanaGridSpec =
        if (widthDp <= PHONE_MAX_WIDTH_DP) ArcanaGridSpec(columns = 3, columnGapDp = 6, rowGapDp = 20)
        else ArcanaGridSpec(columns = 5, columnGapDp = 14, rowGapDp = 24)

    /** Divide as cartas em linhas da grade; a última linha pode ter menos itens (as sobras ficam vazias). */
    fun <T> rows(items: List<T>, columns: Int): List<List<T>> = items.chunked(columns.coerceAtLeast(1))
}
