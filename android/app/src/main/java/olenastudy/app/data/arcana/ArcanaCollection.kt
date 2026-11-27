package olenastudy.app.data.arcana

/**
 * CONTRATO de dados reais do Arcano (cartas obtidas e favoritas da conta).
 *
 * Hoje o app Android não tem fonte real para isso, então a galeria usa [Empty]: todas as cartas aparecem como
 * "Ainda não obtida" e nada é concedido, nem pela interface. Quando houver uma fonte real (leitura do mesmo
 * armazenamento do site: `oliverCollection()` e `oliverCardDates()` para as obtidas, `cardFavorites` do perfil
 * para as favoritas), basta entregar um [ArcanaCollection] à tela; as regras abaixo já valem.
 */
data class ArcanaCollection(
    /** Cartas realmente obtidas: id da carta para o instante (em ms) da obtenção, ou nulo se a data não foi registrada. */
    val earned: Map<String, Long?> = emptyMap(),
    /**
     * Favoritas guardadas no perfil. Nulo = a pessoa nunca escolheu (o site sugere as três primeiras obtidas);
     * lista vazia = removeu de propósito e fica vazia, como no site.
     */
    val storedFavorites: List<String>? = null,
) {
    fun owns(id: String): Boolean = earned.containsKey(id)

    fun earnedAtMs(id: String): Long? = earned[id]

    val ownedCount: Int get() = earned.size

    /** Favoritas efetivas, na ordem do catálogo quando só há sugestão. */
    fun favorites(catalogOrder: List<String>): List<String> =
        ArcanaFavorites.effective(storedFavorites, earned.keys, catalogOrder)

    companion object {
        /** Sem fonte real de dados: nada obtido, nada favorito. */
        val Empty = ArcanaCollection()
    }
}

/** Resultado de tentar destacar ou remover uma carta dos destaques do perfil. */
sealed interface FavoriteChange {
    data class Updated(val favorites: List<String>) : FavoriteChange

    /** Só cartas obtidas podem ser destacadas: a interface nunca concede nem simula posse. */
    data object NotOwned : FavoriteChange

    /** O perfil mostra no máximo três cartas. */
    data object TooMany : FavoriteChange
}

/** Regras dos destaques, as mesmas de `effectiveFavorites` e `favorite()` do site (domain/arcana-profile.ts). */
object ArcanaFavorites {
    const val MAX = 3

    /** Lista ausente sugere as primeiras obtidas; lista guardada só vale para cartas obtidas, sem repetir, até três. */
    fun effective(stored: List<String>?, owned: Set<String>, suggestion: List<String>): List<String> =
        (stored ?: suggestion.filter { it in owned })
            .filter { it in owned }
            .distinct()
            .take(MAX)

    /** Destaca ou remove [id], como o botão de estrela da carta. */
    fun toggle(current: List<String>, id: String, owned: Set<String>): FavoriteChange {
        if (id !in owned) return FavoriteChange.NotOwned
        val next = if (id in current) current - id else current + id
        return if (next.size > MAX) FavoriteChange.TooMany else FavoriteChange.Updated(next)
    }

    /** Remove [id] dos destaques (soltar sobre o alvo de remoção). Nunca mexe nas outras. */
    fun remove(current: List<String>, id: String): List<String> = current.filter { it != id }

    /**
     * Coloca [id] na posição [slot] (0 a 2), como `placeAchievementFavorite` do site (que também serve às cartas): se já
     * estava nos destaques, só troca de lugar; vindo de fora com os três espaços cheios, SUBSTITUI a carta daquele espaço.
     * Cartas não obtidas não entram.
     */
    fun place(current: List<String>, id: String, slot: Int, owned: Set<String>): FavoriteChange {
        if (id !in owned) return FavoriteChange.NotOwned
        val next = current.filter { it != id }.toMutableList()
        val index = slot.coerceIn(0, minOf(MAX - 1, next.size))
        if (next.size == MAX) next.removeAt(index)
        next.add(index, id)
        return FavoriteChange.Updated(next.take(MAX))
    }
}
