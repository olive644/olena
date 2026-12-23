package olenastudy.app.domain.plan

/** A IA na nuvem vale uma vez por conta a cada 24 horas. O servidor aplica o mesmo limite. */
object AiLimit {
    const val DAY = 24 * 60 * 60 * 1000L

    /** Quanto falta para voltar, em milissegundos. Zero quando está liberada. */
    fun wait(usedAt: Long?, now: Long): Long =
        if (usedAt == null) 0L else (usedAt + DAY - now).coerceIn(0L, DAY)

    fun message(wait: Long): String {
        val hours = (wait + 3_599_999L) / 3_600_000L
        return "Você já usou a Olena hoje. Escolha um dos assuntos que já existem. Ela volta em $hours h."
    }
}
