package olenastudy.app.domain.notifications

/** A saudação conforme a hora do aparelho. */
fun greeting(hour: Int): String = when (hour) {
    in 5..11 -> "Bom dia"
    in 12..17 -> "Boa tarde"
    else -> "Boa noite"
}
