package olenastudy.app.data.achievements

/** Matéria praticada nas ilhas, com a família de conquistas de rodadas que serve de brasão dela. */
enum class PracticeSubject(val family: String, val label: String) {
    Mathematics("mathematics-rounds", "Matemática"),
    English("english-rounds", "Inglês"),
    Chess("chess-games", "Xadrez"),
}

/**
 * Item "Práticas" do Perfil: [rounds] é o total de rodadas de matemática e de inglês, [subject] a matéria mais
 * praticada e [crest] o brasão dela, que é a conquista de rodadas mais alta já obtida (ou a primeira, apagada,
 * quando ainda não há nenhuma). [earned] diz se o brasão mostrado foi obtido.
 */
data class PracticeCrest(val subject: PracticeSubject, val crest: AchievementEntry, val earned: Boolean, val rounds: Int)

object PracticeCrests {
    /**
     * Rodadas de uma matéria: o maior contador da família. As obtidas contam a meta inteira e a próxima ainda não
     * obtida guarda o progresso real, então o maior valor é o mais perto do número de verdade.
     */
    fun rounds(subject: PracticeSubject, catalog: List<AchievementEntry>, collection: AchievementCollection): Int =
        catalog.filter { it.family == subject.family }.maxOfOrNull { collection.counter(it) } ?: 0

    /** Nulo só quando o catálogo não tem nenhuma das duas famílias. Empate fica com matemática. */
    fun pick(catalog: List<AchievementEntry>, collection: AchievementCollection): PracticeCrest? {
        val bySubject = PracticeSubject.entries.mapNotNull { subject ->
            val family = catalog.filter { it.family == subject.family }.sortedBy { it.target }
            if (family.isEmpty()) null else Triple(subject, family, rounds(subject, catalog, collection))
        }
        if (bySubject.isEmpty()) return null
        val (subject, family, _) = bySubject.maxWith(compareBy<Triple<PracticeSubject, List<AchievementEntry>, Int>> { it.third }
            .thenByDescending { it.first.ordinal })
        val best = family.lastOrNull { collection.owns(it.id) }
        return PracticeCrest(subject, best ?: family.first(), best != null, bySubject.sumOf { it.third })
    }
}
