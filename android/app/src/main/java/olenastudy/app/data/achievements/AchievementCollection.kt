package olenastudy.app.data.achievements

/**
 * CONTRATO de dados reais das Conquistas (obtidas, progresso e destaques da conta).
 *
 * Hoje o app Android não tem fonte real para isso, então a galeria usa [Empty]: toda conquista aparece
 * "Bloqueada" com progresso zero e nada é concedido, nem pela interface. Uma fonte real entrega o mesmo que o site
 * calcula (`mathAchievements(...)` mais o histórico de gerais e de inglês) e as favoritas do perfil
 * (`achievementFavorites`).
 */
data class AchievementCollection(
    /** Conquistas realmente obtidas: id para o instante (em ms) da obtenção, ou nulo se a data não foi registrada. */
    val earned: Map<String, Long?> = emptyMap(),
    /** Valor atual da métrica de cada conquista ainda não obtida (por exemplo 7 de 25 contas). */
    val progress: Map<String, Int> = emptyMap(),
    /** Favoritas guardadas no perfil: nulo = nunca escolheu (o site sugere as três primeiras); [] = removeu todas. */
    val storedFavorites: List<String>? = null,
) {
    fun owns(id: String): Boolean = earned.containsKey(id)

    fun earnedAtMs(id: String): Long? = earned[id]

    val earnedIds: Set<String> get() = earned.keys

    /** Valor mostrado no contador: o progresso real, ou a meta inteira se já foi obtida, ou zero. */
    fun counter(entry: AchievementEntry): Int = progress[entry.id] ?: if (owns(entry.id)) entry.target else 0

    /** Favoritas efetivas: guardadas (ou sugeridas pelas famílias) que são obtidas, sem repetir, até três. */
    fun favorites(catalog: List<AchievementEntry>): List<String> =
        AchievementFavorites.effective(storedFavorites, earnedIds, AchievementFamilies.representatives(catalog, earnedIds).map { it.id })

    companion object {
        /** Sem fonte real de dados: nada obtido, nada favorito. */
        val Empty = AchievementCollection()
    }
}

/** Agrupamento da galeria em famílias, igual a `achievementFamilies` do site (achievement-presentation.ts). */
object AchievementFamilies {
    /**
     * Uma conquista por família: a última obtida (as etapas seguem a ordem do catálogo) ou, sem nenhuma, a primeira.
     * As famílias com conquistas obtidas vêm primeiro; a ordem do catálogo se mantém dentro de cada grupo.
     */
    fun representatives(catalog: List<AchievementEntry>, earned: Set<String>): List<AchievementEntry> =
        catalog.groupBy { it.family }.values
            .map { items -> items.lastOrNull { it.id in earned } ?: items.first() }
            .sortedByDescending { it.id in earned }

    /** As etapas da família de [entry], na ordem do catálogo (a "Etapas da conquista" da inspeção). */
    fun tiers(catalog: List<AchievementEntry>, entry: AchievementEntry): List<AchievementEntry> = catalog.filter { it.family == entry.family }

    /** Representantes de uma aba ("math", "english" ou "general"). */
    fun visible(catalog: List<AchievementEntry>, earned: Set<String>, tab: String): List<AchievementEntry> =
        representatives(catalog, earned).filter { it.tab == tab }
}

/** Regras dos destaques de conquistas, as de `changeFavorite` e `placeAchievementFavorite` do site. */
object AchievementFavorites {
    const val MAX = 3

    /** Lista ausente sugere as primeiras obtidas; a guardada só vale para obtidas, sem repetir, até três. */
    fun effective(stored: List<String>?, earned: Set<String>, suggestion: List<String>): List<String> =
        (stored ?: suggestion.filter { it in earned }).filter { it in earned }.distinct().take(MAX)

    sealed interface Change {
        data class Updated(val favorites: List<String>) : Change

        /** Só conquistas obtidas podem ser destacadas; a interface nunca concede. */
        data object NotEarned : Change

        /** "Você pode destacar até três conquistas. Remova uma para escolher outra." */
        data object TooMany : Change
    }

    /** Botão de estrela: destaca ou remove [id]. */
    fun toggle(current: List<String>, id: String, earned: Set<String>): Change {
        if (id !in earned) return Change.NotEarned
        val next = if (id in current) current - id else current + id
        return if (next.size > MAX) Change.TooMany else Change.Updated(next)
    }

    /** Remove [id] (o X do espaço de destaque). */
    fun remove(current: List<String>, id: String): List<String> = current.filter { it != id }

    /**
     * Coloca [id] no espaço [slot] (0 a 2). Como no site, se os três espaços estão cheios a conquista nova substitui a
     * daquele espaço; se já estava nos destaques, só troca de lugar. Não obtidas não entram.
     */
    fun place(current: List<String>, id: String, slot: Int, earned: Set<String>): List<String> {
        if (id !in earned) return current
        val next = current.filter { it != id }.toMutableList()
        val index = slot.coerceIn(0, minOf(2, next.size))
        if (next.size == MAX) next.removeAt(index)
        next.add(index, id)
        return next.take(MAX)
    }
}

/** Grade da galeria de Conquistas (math-achievements.css): 3 colunas até 650 px, 5 acima. */
data class AchievementGridSpec(val columns: Int, val columnGapDp: Int, val rowGapDp: Int, val artMaxDp: Int)

object AchievementLayout {
    const val PHONE_MAX_WIDTH_DP = 650

    fun grid(widthDp: Int): AchievementGridSpec =
        if (widthDp <= PHONE_MAX_WIDTH_DP) AchievementGridSpec(columns = 3, columnGapDp = 10, rowGapDp = 24, artMaxDp = 116)
        else AchievementGridSpec(columns = 5, columnGapDp = 14, rowGapDp = 28, artMaxDp = 140)
}
