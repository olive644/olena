package olenastudy.app.data.account

import java.time.Instant
import java.time.format.DateTimeParseException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.domain.profile.ConnectionsState
import olenastudy.app.domain.profile.SocialPerson

/**
 * Perfil público como a rota /api/profile-social entrega (`SocialProfile` em src/domain/profile-social.ts).
 * Só os campos que o app usa. Os ids de conquistas e cartas chegam como texto; quem os usa filtra pelos catálogos.
 */
data class SocialProfileData(
    val username: String,
    val name: String,
    val avatarId: String,
    val followers: Int,
    val following: Int,
    val followsYou: Boolean,
    val followed: Boolean,
    val shared: Boolean,
    val blocked: Boolean = false,
    /** Conquistas que a conta PUBLICOU no perfil. Nulo = nunca publicou (não é "nenhuma"). */
    val achievements: List<String>? = null,
    val achievementDates: Map<String, Long> = emptyMap(),
    val achievementFavorites: List<String>? = null,
    /** Só os destaques (até 3): o servidor mantém o inventário de cartas privado. */
    val cardFavorites: List<String>? = null,
    val cardDates: Map<String, Long> = emptyMap(),
    val level: Int? = null,
    val coverId: String? = null,
    val details: SocialProfileDetails? = null,
) {
    fun toPerson() = SocialPerson(username, name, avatarId, followsYou, followed, details?.frameId ?: "none")
}

data class SocialConnectionsPage(val kind: String, val owner: String, val people: List<SocialProfileData>, val next: Int?)

data class SocialSuggestion(val person: SocialProfileData, val mutualCount: Int)

data class SocialFeedData(
    val self: SocialProfileData,
    val results: List<SocialProfileData>? = null,
    val connections: SocialConnectionsPage? = null,
    val profile: SocialProfileData? = null,
    val suggestions: List<SocialSuggestion>? = null,
)

/**
 * Lê a resposta do servidor com as mesmas regras de `isProfile` da web (src/data/profile-social.ts). Qualquer
 * perfil inválido na lista de conexões é filtrado, como na web. O envelope e o próprio perfil continuam
 * obrigatórios e inválidos derrubam a resposta: dado inválido não é consertado nem mostrado.
 */
object SocialFeedParser {
    private val json = Json { ignoreUnknownKeys = true }
    private val handle = Regex("^[a-z0-9._]{1,30}$")
    private val isoDate = Regex("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(?:\\.\\d{3})?Z$")
    private const val MAX_PAGE = 50

    /** `photoUrl` da web (/profile-avatars/arquivo) para o id do avatar do app. Desconhecido invalida o perfil, como na web. */
    internal val avatarByFile =
        mapOf(
            "poliana.webp" to "poliana", "oliver.webp" to "oliver", "andreyna.webp" to "andreyna", "jairo.webp" to "jairo",
            "helena.webp" to "helena", "alice.svg" to "alice", "soso-estrelinha.svg" to "soso", "nicolas.svg" to "nicolas",
            "guilherme.svg" to "guilherme", "erick.svg" to "erick", "miau.svg" to "miau", "luizao.svg" to "luizao",
            "anonha-panda.svg" to "anonha", "moguel-porquinho.svg" to "moguel", "leo.svg" to "leo", "teco.webp" to "teco",
        )

    fun parseFeed(text: String): SocialFeedData? =
        try {
            val root = json.parseToJsonElement(text) as? JsonObject
            val self = root?.get("self")?.let { profile(it) }
            val results = (root?.get("results") as? JsonArray)?.map { profile(it) ?: return null }
            val connections = (root?.get("connections") as? JsonObject)?.let { connections(it) ?: return null }
            val visited = root?.get("profile")?.let { profile(it) ?: return null }
            val suggestions = (root?.get("suggestions") as? JsonArray)?.mapNotNull { element ->
                val person = profile(element) ?: return@mapNotNull null
                val mutual = ((element as JsonObject)["mutualCount"] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull
                    ?.takeIf { it >= 0 } ?: return@mapNotNull null
                SocialSuggestion(person, mutual)
            }
            if (self == null) null else SocialFeedData(self, results, connections, visited, suggestions)
        } catch (_: SerializationException) {
            null
        }

    private fun connections(value: JsonObject): SocialConnectionsPage? {
        val kind = (value["kind"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        val owner = (value["owner"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        val people = (value["people"] as? JsonArray) ?: return null
        if (kind != "followers" && kind != "following") return null
        if (owner == null || !handle.matches(owner) || people.size > MAX_PAGE) return null
        // requestSocial filters invalid people only, after validating the page envelope.
        val parsed = people.mapNotNull { profile(it) }
        val next = value["next"]?.let { element ->
            (element as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull ?: return null
        }
        if (next != null && next !in 0..1000) return null
        return SocialConnectionsPage(kind, owner, parsed, next)
    }

    internal fun profile(element: JsonElement): SocialProfileData? {
        val item = element as? JsonObject ?: return null
        fun str(name: String) = (item[name] as? JsonPrimitive)?.takeIf { it.isString }?.content
        fun count(name: String) = (item[name] as? JsonPrimitive)?.intOrNull?.takeIf { it >= 0 }
        fun flag(name: String) = (item[name] as? JsonPrimitive)?.booleanOrNull
        val username = str("username")?.takeIf { handle.matches(it) } ?: return null
        val name = str("name")?.takeIf { it.length <= 80 } ?: return null
        val avatar = str("photoUrl")?.removePrefix("/profile-avatars/")?.let(avatarByFile::get) ?: return null
        val followers = count("followers") ?: return null
        val following = count("following") ?: return null
        val followsYou = flag("followsYou") ?: return null
        val followed = flag("followed") ?: return null
        val shared = flag("shared") ?: return null
        val blocked = if (item.containsKey("blocked")) flag("blocked") ?: return null else false
        val achievements = if (item.containsKey("achievements")) idList(item["achievements"]) ?: return null else null
        val achievementFavorites = if (item.containsKey("achievementFavorites")) idList(item["achievementFavorites"], 3) ?: return null else null
        val cardFavorites = if (item.containsKey("cardFavorites")) idList(item["cardFavorites"], 3) ?: return null else null
        val achievementDates = if (item.containsKey("achievementDates")) dates(item["achievementDates"]) ?: return null else emptyMap()
        val cardDates = if (item.containsKey("cardDates")) dates(item["cardDates"]) ?: return null else emptyMap()
        val details = item["details"]?.let { SocialProfileDetails.parse(it) ?: return null }
        val cover = str("cover")?.takeIf { value -> olenastudy.app.domain.profile.ProfileCosmetics.covers.any { it.id == value } }
        if ("cover" in item && cover == null) return null
        return SocialProfileData(
            username, name, avatar, followers, following, followsYou, followed, shared, blocked,
            achievements, achievementDates, achievementFavorites, cardFavorites, cardDates, details?.level, cover, details,
        )
    }

    private fun idList(element: JsonElement?, max: Int = 1000): List<String>? {
        val array = element as? JsonArray ?: return null
        if (array.size > max) return null
        val ids = array.map { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content ?: return null }
        return if (ids.toSet().size == ids.size) ids else null
    }

    private fun dates(element: JsonElement?): Map<String, Long>? {
        val obj = element as? JsonObject ?: return null
        val result = HashMap<String, Long>()
        for ((id, value) in obj) {
            val text = (value as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
            if (!isoDate.matches(text)) return null
            result[id] = try { Instant.parse(text).toEpochMilli() } catch (_: DateTimeParseException) { return null }
        }
        return result
    }
}

/** Página de conexões do servidor para o estado que a tela entende. Pessoas inválidas já foram recusadas pelo parser. */
fun SocialConnectionsPage.toState(): ConnectionsState.Loaded = ConnectionsState.Loaded(people.map { it.toPerson() }, hasMore = next != null)

/**
 * Resultado da rede para o estado que o diálogo mostra. Sem conta (ou sem configuração) a lista é DESCONHECIDA
 * ([ConnectionsState.SignedOut]); qualquer outra falha é [ConnectionsState.Failed]; só uma página vazia vinda do
 * servidor é uma lista realmente vazia.
 */
fun AccountResult<SocialConnectionsPage>.toConnectionsState(): ConnectionsState =
    when (this) {
        is AccountResult.Ok -> value.toState()
        is AccountResult.Err ->
            connectionsStateFor(failure)
    }
