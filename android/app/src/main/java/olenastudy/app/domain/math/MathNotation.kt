package olenastudy.app.domain.math

/** Porte de src/domain/math-notation.ts: só apresentação, nunca calcula a expressão. */
object MathNotation {
    private const val SUPER = "⁰¹²³⁴⁵⁶⁷⁸⁹"
    private const val SUB = "₀₁₂₃₄₅₆₇₈₉"

    private fun sup(digits: String) = digits.map { c ->
        when (c) {
            '−', '-' -> '⁻'
            '+' -> '⁺'
            else -> SUPER[c - '0']
        }
    }.joinToString("")

    private fun sub(digits: String) = digits.map { c ->
        when (c) {
            '−', '-' -> '₋'
            '+' -> '₊'
            else -> SUB[c - '0']
        }
    }.joinToString("")

    fun format(original: String): String {
        if (Regex("\\^[−+-]?\\d+[A-Za-z]").containsMatchIn(original)) {
            return "$original (expoente ambíguo: falta delimitar onde termina)"
        }
        val hasDerivative = Regex("[A-Za-z][′']\\(").containsMatchIn(original)
        var text = original
            .replace(Regex("\\bsqrt\\(([^()]+)\\)")) { m ->
                val argument = m.groupValues[1]
                if (Regex("^[A-Za-z0-9]+$").matches(argument)) "√$argument" else "√($argument)"
            }
            .replace(Regex("\\b([A-Za-z])\\^\\(1/2\\)"), "√$1")
            .replace(Regex("_([−+-]?\\d+)")) { sub(it.groupValues[1]) }
            .replace(Regex("\\^([−+-]?\\d+[.,]\\d+)"), "^($1)")
            .replace(Regex("\\^(?:\\(([−+-]?\\d+)\\)|([−+-]?\\d+)(?![\\dA-Za-z]|[.,]\\d))")) { m ->
                sup(m.groupValues[1].ifEmpty { m.groupValues[2] })
            }
            .replace(Regex("\\^([A-Za-z]+)"), "^($1)")
            .replace(Regex("(\\d)(?=[xyzt√])"), "$1 · ")
            .replace(Regex("\\b([xyzt])(?=[xyzt]\\b)"), "$1 · ")
        if (hasDerivative) {
            text = text.replace(Regex("\\b([A-Za-z])\\(([-−]?\\d+(?:[.,+]\\d+)*|[a-wyz])\\)")) { "${it.value} (valor da função)" }
        }
        text = text
            .replace(Regex("\\b([A-Za-z])[′']\\(([-−]?\\d+(?:[.,]\\d+)?)\\)(\\s*=\\s*)?")) { m ->
                val label = "derivada de ${m.groupValues[1]}, calculada em x=${m.groupValues[2]}"
                if (m.groupValues[3].isNotEmpty()) "$label: " else "($label)"
            }
            .replace(Regex("\\b([A-Za-z])[′']\\(([A-Za-z])\\)"), "$1'($2) (derivada de $1)")
        return text
    }
}
