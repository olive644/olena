package olenastudy.app.domain.onboarding

import java.text.Normalizer

data class Institution(val name: String, val city: String, val state: String, val acronym: String) {
    /** Como a web mostra: "NOME · SIGLA" e embaixo "Município · UF". */
    val title: String get() = if (acronym.isNotEmpty()) "$name · $acronym" else name
}

/**
 * Busca de escola ou universidade do onboarding, a mesma de `onboarding-view.tsx`: sem acento nem caixa, o nome (com a
 * sigla) e o município (com a UF) filtram juntos, até 8 resultados. Sem nenhum filtro, a lista recomendada traz a
 * primeira instituição de cada estado.
 */
object InstitutionSearch {
    const val LIMIT = 8

    fun key(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase().trim()

    fun parse(line: String): Institution? {
        val cells = line.split('\t')
        if (cells.size < 3 || cells[0].isEmpty()) return null
        return Institution(cells[0], cells[1], cells[2], cells.getOrElse(3) { "" })
    }

    fun search(lines: Sequence<String>, name: String, city: String): List<Institution> {
        val cityKey = key(city)
        val nameKey = key(name)
        val recommended = city.trim().isEmpty() && name.trim().isEmpty()
        val states = mutableSetOf<String>()
        val found = mutableListOf<Institution>()
        for (line in lines) {
            val item = parse(line) ?: continue
            if (key(item.city + " " + item.state).contains(cityKey) &&
                key(item.name + " " + item.acronym).contains(nameKey) &&
                (!recommended || item.state !in states)
            ) {
                states.add(item.state)
                found.add(item)
                if (found.size == LIMIT) break
            }
        }
        return found
    }
}
