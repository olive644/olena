package olenastudy.app.data.practice

import java.time.LocalDate
import olenastudy.app.domain.profile.DailyStreak

/**
 * Os dias estudados neste aparelho (qualquer prática, estrada ou questão) e os dias que o usuário mandou descongelar, à espera de a conta
 * confirmar. O fogo acende na hora com eles, mesmo sem conexão. Cada linha tem o dono de quando foi gravada: o de uma conta nunca vale
 * para outra, e o estudado sem login vale para a primeira que entrar.
 */
class StudyDays(private val storage: PracticeStorage) {
    private class Entry(val owner: String?, val frozen: Boolean, val day: LocalDate)

    private fun parse(text: String?): List<Entry> = text.orEmpty().lines().mapNotNull { line ->
        val parts = line.split("|")
        if (parts.size != 3) return@mapNotNull null
        val day = runCatching { LocalDate.parse(parts[2]) }.getOrNull() ?: return@mapNotNull null
        Entry(parts[0].ifEmpty { null }, parts[1] == "f", day)
    }

    private fun serialize(entries: List<Entry>): String? =
        entries.takeLast(LIMIT).joinToString("\n") { "${it.owner.orEmpty()}|${if (it.frozen) "f" else "d"}|${it.day}" }.ifEmpty { null }

    private fun add(days: Set<LocalDate>, frozen: Boolean) {
        val owner = storage.owner()
        storage.update(KEY) { old ->
            val current = parse(old)
            serialize(current + days.sorted().filter { day -> current.none { it.owner == owner && it.frozen == frozen && it.day == day } }.map { Entry(owner, frozen, it) })
        }
    }

    /** Estudou alguma coisa em [day]: o fogo desse dia acende uma vez. */
    fun mark(day: LocalDate = LocalDate.now()) = add(setOf(day), frozen = false)

    /** O usuário descongelou a sequência: [days] ficam cobertos pelo gelo. */
    fun freeze(days: Set<LocalDate>) = add(days, frozen = true)

    fun pending(uid: String?): DailyStreak {
        val mine = parse(storage.raw(KEY)).filter { it.owner == null || it.owner == uid }
        return DailyStreak() + DailyStreak(mine.filterNot { it.frozen }.map { it.day }.toSet(), mine.filter { it.frozen }.map { it.day }.toSet())
    }

    /** Tira da espera o que a sequência da conta [uid] já tem. */
    fun confirmed(uid: String, record: DailyStreak) {
        storage.update(KEY) { old ->
            serialize(parse(old).filterNot { (it.owner == null || it.owner == uid) && (it.day in record.days || (it.frozen && it.day in record.frozen)) })
        }
    }

    companion object {
        const val KEY = "olena.study-days.v1"
        private const val LIMIT = 400
    }
}
