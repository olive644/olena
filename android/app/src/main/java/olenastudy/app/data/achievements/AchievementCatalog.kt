package olenastudy.app.data.achievements

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** Cartão da galeria de Conquistas do site: uma família de conquistas com o próximo nível a alcançar. */
@Serializable
data class AchievementTile(
    val id: String,
    val name: String,
    /** "common", "uncommon" ou "rare", que define a cor do rótulo. */
    val rarity: String,
    val rarityLabel: String,
    /** "atual/meta", por exemplo "0/25". */
    val progress: String,
    val extra: String = "",
    /** "math", "english" ou "general", a aba da galeria. */
    val tab: String,
    val index: Int = 0,
) {
    val current: String get() = progress.substringBefore('/')
    val target: String get() = progress.substringAfter('/', "")
}

object AchievementCatalog {
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(AchievementTile.serializer())

    /** JSON exportado do próprio site (galeria de Conquistas, estado bloqueado). Texto inválido vira lista vazia. */
    fun parse(text: String): List<AchievementTile> =
        try {
            json.decodeFromString(serializer, text)
        } catch (_: Exception) {
            emptyList()
        }

    fun load(context: Context): List<AchievementTile> =
        parse(context.assets.open("achievements.json").bufferedReader().use { it.readText() })

    fun byTab(all: List<AchievementTile>, tab: String): List<AchievementTile> = all.filter { it.tab == tab }.sortedBy { it.index }
}

/**
 * Uma conquista individual do catálogo do site (`ALL_ACHIEVEMENTS` em src/domain/math-achievements.ts). A galeria
 * agrupa as conquistas em famílias ([AchievementTile]); o total do perfil conta as conquistas, não as famílias.
 */
@Serializable
data class AchievementEntry(
    val id: String,
    /** "math", "english" ou "general". */
    val tab: String,
    /** Família da galeria (`achievementFamily` do site). */
    val family: String,
    val theme: String = "",
    val name: String,
    val description: String = "",
    val target: Int = 0,
    val metric: String? = null,
    val rarity: String? = null,
    val tier: String? = null,
    /** Material do nível das conquistas gerais ("Bronze", "Prata", "Ouro", "Esmeralda"). */
    val material: String? = null,
    /** Ilha de matemática da conquista e o título dela. */
    val course: String? = null,
    val courseTitle: String? = null,
    /** Nome-base do arquivo da arte (assets/ach-art e ach-art-thumb, pasta da aba). */
    val art: String = "",
    /** Altura (em unidades do SVG de 160) onde o número da meta é desenhado sobre a placa. */
    val numberY: Float = 115f,
)

/** Arquivo `achievement-catalog.json`, exportado do catálogo atual da web: o total e as conquistas. */
@Serializable
data class AchievementCatalogFile(val total: Int, val achievements: List<AchievementEntry>)

/**
 * TOTAL de conquistas do app, igual a `ALL_ACHIEVEMENTS.length` do site (187 em 27/11/2026). É o dado para o cabeçalho
 * "Conquistas n / total" do Perfil. Não use `AchievementCatalog.load(...).size`: aquilo são as 59 famílias da galeria.
 */
object AchievementTotals {
    private val json = Json { ignoreUnknownKeys = true }

    /** Texto inválido, sem lista ou com total que não bate com a lista vira nulo (total desconhecido, nunca inventado). */
    fun parse(text: String): AchievementCatalogFile? =
        try {
            json.decodeFromString(AchievementCatalogFile.serializer(), text).takeIf { it.total == it.achievements.size && it.total > 0 }
        } catch (_: Exception) {
            null
        }

    fun load(context: Context): AchievementCatalogFile? =
        try {
            parse(context.assets.open("achievement-catalog.json").bufferedReader().use { it.readText() })
        } catch (_: Exception) {
            null
        }

    /** Total de conquistas ou nulo se o catálogo não pôde ser lido. */
    fun total(context: Context): Int? = load(context)?.total
}
