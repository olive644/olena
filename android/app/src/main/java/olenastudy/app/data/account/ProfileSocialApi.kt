package olenastudy.app.data.account

import olenastudy.app.domain.notifications.SystemUpdate
import java.time.Instant
import java.net.URLEncoder
import java.time.LocalDate
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import olenastudy.app.domain.profile.DailyStreak
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import olenastudy.app.data.auth.AccountConfig
import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountSessionManager
import olenastudy.app.data.auth.AccountToken
import olenastudy.app.data.auth.toAccountFailure
import olenastudy.app.data.network.HttpRequest
import olenastudy.app.data.network.HttpResponse
import olenastudy.app.data.network.HttpTransport
import olenastudy.app.data.network.NetworkException

/** Ações de conexão aceitas pela rota. São as mesmas `SocialAction` que a web envia. */
enum class ConnectionActionName(val wire: String) {
    Follow("follow"),
    Unfollow("unfollow"),
    RemoveFollower("remove-follower"),
    Block("block"),
    Unblock("unblock"),
}

/**
 * Cliente de /api/profile-social: o mesmo contrato da web (src/data/profile-social.ts, requestSocial), com
 * Bearer do ID token e a origem aceita pelo servidor. Cada chamada usa o token da conta ativa e entrega
 * `AccountChanged` se a conta mudar no meio. Leituras repetem uma vez numa falha de rede; ações nunca repetem
 * (seguir ou bloquear duas vezes), como a web.
 */
class ProfileSocialApi(
    private val config: AccountConfig,
    private val transport: HttpTransport,
    private val session: AccountSessionManager,
) {
    suspend fun feed(): AccountResult<SocialFeedData> = read("")

    /** Apenas o perfil publicado. Nunca consulta o workspace nem o perfil privado de outra conta. */
    suspend fun profile(username: String): AccountResult<SocialProfileData> {
        val handle = username.trim().removePrefix("@").lowercase(java.util.Locale.ROOT)
        if (!Regex("^[a-z0-9._]{1,30}$").matches(handle)) return AccountResult.Err(AccountFailure.InvalidResponse)
        return when (val result = read("username=${enc(handle)}")) {
            is AccountResult.Err -> result
            is AccountResult.Ok -> result.value.profile?.takeIf { it.username == handle }
                ?.let { AccountResult.Ok(it) } ?: AccountResult.Err(AccountFailure.InvalidResponse)
        }
    }

    suspend fun connections(kind: String, owner: String, offset: Int = 0): AccountResult<SocialConnectionsPage> {
        if (kind != "followers" && kind != "following") return AccountResult.Err(AccountFailure.InvalidResponse)
        if (offset !in 0..MAX_OFFSET) return AccountResult.Err(AccountFailure.InvalidResponse)
        return when (val result = read("username=${enc(owner)}&list=$kind&offset=$offset")) {
            is AccountResult.Err -> result
            is AccountResult.Ok -> {
                val page = result.value.connections
                // A resposta precisa ser da lista pedida, não de outra: senão é descartada.
                if (page == null || page.kind != kind || page.owner != owner) AccountResult.Err(AccountFailure.InvalidResponse) else AccountResult.Ok(page)
            }
        }
    }

    /** Busca por nome ou @. O servidor aceita de 2 a 80 caracteres de letras, números, espaço e `._'-`. */
    suspend fun search(query: String): AccountResult<List<SocialProfileData>> {
        val text = query.trim().removePrefix("@").lowercase(java.util.Locale.ROOT)
        if (!SEARCH.matches(text)) return AccountResult.Err(AccountFailure.InvalidResponse)
        return when (val result = read("search=${enc(text)}")) {
            is AccountResult.Err -> result
            is AccountResult.Ok -> AccountResult.Ok(result.value.results ?: emptyList())
        }
    }

    /** Seguir, deixar de seguir ou remover seguidor. Devolve o feed novo, como a rota. */
    suspend fun act(action: ConnectionActionName, username: String): AccountResult<SocialFeedData> {
        val body = buildJsonObject {
            put("action", action.wire)
            put("username", username)
        }.toString()
        return session.withToken { token -> send(token, "POST", "rewards=1", body, retry = false) }
    }

    /** Publica o resumo recente de estudo desta conta; o servidor limita quantas vezes. */
    suspend fun publishActivities(): AccountResult<SocialFeedData> =
        post(buildJsonObject { put("action", "publish-activities") }.toString())

    suspend fun setActivitySharing(enabled: Boolean): AccountResult<SocialFeedData> =
        post(buildJsonObject {
            put("action", "activity-privacy")
            put("enabled", enabled)
        }.toString())

    suspend fun markRead(): AccountResult<SocialFeedData> = post(buildJsonObject { put("action", "read") }.toString())

    suspend fun like(username: String, activityId: String, liked: Boolean): AccountResult<SocialFeedData> =
        post(buildJsonObject {
            put("action", "like-activity")
            put("username", username)
            put("activityId", activityId)
            put("liked", liked)
        }.toString())

    private suspend fun post(body: String): AccountResult<SocialFeedData> =
        session.withToken { token -> send(token, "POST", "rewards=1", body, retry = false) }

    /** Lista pública de novidades, a mesma do sino da web. Sem token. Nulo quando não deu para consultar. */
    suspend fun systemUpdates(): List<SystemUpdate>? {
        if (!config.isComplete) return null
        return try {
            val reply = transport.execute(HttpRequest("GET", "${config.apiBase.trimEnd('/')}/system-updates.json",
                headers = mapOf("Accept" to "application/json")))
            if (reply.status !in 200..299) return null
            (kotlinx.serialization.json.Json.parseToJsonElement(reply.body) as? JsonArray)?.mapNotNull { element ->
                val row = element as? kotlinx.serialization.json.JsonObject ?: return@mapNotNull null
                fun text(name: String) = (row[name] as? JsonPrimitive)?.content
                SystemUpdate(
                    id = text("id")?.toIntOrNull() ?: return@mapNotNull null,
                    version = text("version") ?: return@mapNotNull null,
                    title = text("title")?.take(200) ?: return@mapNotNull null,
                    date = text("date")?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() } ?: return@mapNotNull null,
                )
            }
        } catch (_: NetworkException) {
            null
        } catch (_: kotlinx.serialization.SerializationException) {
            null
        }
    }

    /** Sequência em dupla. [today] é a data local: o servidor conta os dias por ela. */
    suspend fun friendStreaks(today: LocalDate): AccountResult<SocialFeedData> = read("streaks=1&today=$today")

    /** Envia os dias recentes desta conta; o servidor só guarda quando há dupla ou convite. */
    suspend fun syncStreak(record: DailyStreak, today: LocalDate): AccountResult<SocialFeedData> {
        fun recent(days: Set<LocalDate>) = JsonArray(days.filter { it <= today }.sorted().takeLast(60).map { JsonPrimitive(it.toString()) })
        val body = buildJsonObject {
            put("action", "streak-sync")
            put("days", recent(record.days))
            put("frozen", recent(record.frozen))
            put("today", today.toString())
        }.toString()
        return session.withToken { token -> send(token, "POST", "rewards=1&streaks=1", body, retry = false) }
    }

    /** [action]: invite, accept, end ou nudge. */
    suspend fun streakAct(action: String, username: String, today: LocalDate): AccountResult<SocialFeedData> {
        val body = buildJsonObject {
            put("action", "streak-$action")
            put("username", username)
            put("today", today.toString())
        }.toString()
        return session.withToken { token -> send(token, "POST", "rewards=1&streaks=1", body, retry = false) }
    }

    /** O ranking global (`practice`: todas as práticas, `chess`: só xadrez): os 10 primeiros e a posição desta conta. */
    suspend fun leaderboard(board: String): AccountResult<Leaderboard> {
        if (board != "practice" && board != "chess") return AccountResult.Err(AccountFailure.InvalidResponse)
        if (!config.isComplete) return AccountResult.Err(AccountFailure.NotConfigured)
        return session.withToken { token ->
            val request = HttpRequest("GET", "${config.apiBase.trimEnd('/')}/api/profile-social?leaderboard=$board",
                headers = mapOf("Authorization" to "Bearer ${token.idToken}", "Origin" to config.origin, "Accept" to "application/json"))
            try {
                val reply = transport.execute(request)
                if (reply.status !in 200..299) AccountResult.Err(failureFor(reply.status))
                else parseLeaderboard(reply.body)?.takeIf { it.board == board }?.let { AccountResult.Ok(it) } ?: AccountResult.Err(AccountFailure.InvalidResponse)
            } catch (failure: NetworkException) { AccountResult.Err(failure.toAccountFailure()) }
        }
    }

    /** A liga semanal desta conta. O servidor só entrega a sala em que ela está; nulo dentro do Ok é "ainda não entrou em nenhuma". */
    suspend fun league(): AccountResult<OlenaLeague?> {
        if (!config.isComplete) return AccountResult.Err(AccountFailure.NotConfigured)
        return session.withToken { token ->
            val request = HttpRequest("GET", "${config.apiBase.trimEnd('/')}/api/profile-social?league=1",
                headers = mapOf("Authorization" to "Bearer ${token.idToken}", "Origin" to config.origin, "Accept" to "application/json"))
            try {
                val reply = transport.execute(request)
                if (reply.status !in 200..299) AccountResult.Err(failureFor(reply.status)) else parseLeague(reply.body)
            } catch (failure: NetworkException) { AccountResult.Err(failure.toAccountFailure()) }
        }
    }

    /** Envia o corpo de um `share` (nunca repete). Usado por [publishAchievements]. */
    internal suspend fun sendShare(body: String): AccountResult<SocialFeedData> = session.withToken { token -> send(token, "POST", "rewards=1", body, retry = false) }

    /** Denuncia explicita, mesma rota de suporte da web. Nao repete POST automaticamente. */
    suspend fun report(username: String, reason: String, requestId: String): AccountResult<Unit> {
        if (!Regex("^[a-z0-9._]{1,30}$").matches(username) || reason.trim().length !in 10..1200 ||
            !Regex("^[0-9a-fA-F-]{36}$").matches(requestId)) return AccountResult.Err(AccountFailure.InvalidResponse)
        if (!config.isComplete) return AccountResult.Err(AccountFailure.NotConfigured)
        return session.withToken { token ->
            val request = HttpRequest("POST", "${config.apiBase.trimEnd('/')}/api/olena?action=support",
                headers = mapOf("Authorization" to "Bearer ${token.idToken}", "Origin" to config.origin,
                    "Content-Type" to "application/json", "Accept" to "application/json"),
                body = buildJsonObject {
                    put("text", "Denúncia de usuário @$username\n${reason.trim()}")
                    put("requestId", requestId)
                }.toString())
            try {
                val reply = transport.execute(request)
                if (reply.status !in 200..299) AccountResult.Err(failureFor(reply.status)) else {
                    val obj = runCatching { kotlinx.serialization.json.Json.parseToJsonElement(reply.body) }
                        .getOrNull() as? kotlinx.serialization.json.JsonObject
                    if ((obj?.get("staff") as? kotlinx.serialization.json.JsonPrimitive)?.content in listOf("true", "false"))
                        AccountResult.Ok(Unit) else AccountResult.Err(AccountFailure.InvalidResponse)
                }
            } catch (failure: NetworkException) { AccountResult.Err(failure.toAccountFailure()) }
        }
    }

    private suspend fun read(query: String): AccountResult<SocialFeedData> =
        session.withToken { token -> send(token, "GET", if (query.isEmpty()) "rewards=1" else "$query&rewards=1", null, retry = true) }

    private suspend fun send(token: AccountToken, method: String, query: String, body: String?, retry: Boolean): AccountResult<SocialFeedData> {
        if (!config.isComplete) return AccountResult.Err(AccountFailure.NotConfigured)
        val request =
            HttpRequest(
                method = method,
                url = "${config.apiBase.trimEnd('/')}/api/profile-social?$query",
                headers = buildMap {
                    put("Authorization", "Bearer ${token.idToken}")
                    put("Origin", config.origin)
                    put("Accept", "application/json")
                    if (body != null) put("Content-Type", "application/json")
                },
                body = body,
            )
        val response: HttpResponse =
            try {
                try {
                    transport.execute(request)
                } catch (failure: NetworkException) {
                    if (!retry) throw failure
                    transport.execute(request)
                }
            } catch (failure: NetworkException) {
                return AccountResult.Err(failure.toAccountFailure())
            }
        if (response.status !in 200..299) return AccountResult.Err(failureFor(response.status))
        val feed = SocialFeedParser.parseFeed(response.body) ?: return AccountResult.Err(AccountFailure.InvalidResponse)
        return AccountResult.Ok(feed)
    }

    internal fun failureFor(status: Int): AccountFailure =
        when (status) {
            401 -> AccountFailure.SessionExpired
            403 -> AccountFailure.Forbidden
            409 -> AccountFailure.NeedsHandle
            429 -> AccountFailure.RateLimited
            in 500..599 -> AccountFailure.Server
            else -> AccountFailure.InvalidResponse
        }

    private fun enc(value: String) = URLEncoder.encode(value, "UTF-8")

    private companion object {
        const val MAX_OFFSET = 1000
        val SEARCH = Regex("^[\\p{L}\\p{M}\\p{N} ._'-]{2,80}$")
    }
}

/**
 * Publica no perfil as conquistas de Inglês que o app calculou (ação `share` da rota, a mesma que a web usa). A rota
 * SUBSTITUI a lista publicada, então o envio é sempre a lista atual da conta mais as novas: nada é removido. O resto
 * do `share` é repetido igual ao que a conta já tem (compartilhamento, nome, personagem e capa), para não mudar o
 * perfil público por engano. Detalhes, cartas e favoritas não são enviados e a rota os mantém.
 */
suspend fun ProfileSocialApi.publishAchievements(self: SocialProfileData, ids: Set<String>, dates: Map<String, Long>): AccountResult<SocialFeedData> {
    val published = self.achievements.orEmpty().toSet()
    if (!ids.containsAll(published) || ids.size > MAX_PUBLISHED) return AccountResult.Err(AccountFailure.InvalidResponse)
    val photo = SocialFeedParser.avatarByFile.entries.firstOrNull { it.value == self.avatarId }?.key
    if (self.shared && photo == null) return AccountResult.Err(AccountFailure.InvalidResponse)
    fun build(wire: Boolean) = buildJsonObject {
        put("action", "share")
        put("enabled", self.shared)
        if (self.shared) {
            put("name", self.name)
            put("photoUrl", "/profile-avatars/$photo")
            self.coverId?.let { put("cover", it) }
        }
        put("expectedUsername", self.username)
        val sorted = ids.sorted()
        if (wire) {
            // Lista grande: o formato compacto v3 do servidor (token público de cada id e diferença exata em ms da data mais antiga).
            val at = sorted.mapNotNull { dates[it] }.minOrNull() ?: 0L
            val items = sorted.joinToString(",") { id -> achievementToken(id) + "." + (dates[id]?.let { (it - at).toString(36) } ?: "") }
            put("achievementWire", kotlinx.serialization.json.JsonObject(mapOf("v" to JsonPrimitive(3), "at" to JsonPrimitive(at), "items" to JsonPrimitive(items))))
        } else {
            put("achievements", kotlinx.serialization.json.JsonArray(sorted.map(::JsonPrimitive)))
            put("achievementDates", kotlinx.serialization.json.JsonObject(sorted.mapNotNull { id -> dates[id]?.let { id to JsonPrimitive(java.time.Instant.ofEpochMilli(it).toString()) } }.toMap()))
        }
    }.toString()
    // O pedido da API tem teto de 4096 bytes: coleções grandes vão no formato compacto.
    val literal = build(false)
    return sendShare(if (literal.toByteArray().size <= MAX_REQUEST_BYTES) literal else build(true))
}

/** O token público de um id de conquista (FNV-1a de 32 bits em base 36), o mesmo de `achievement-wire.ts`. */
internal fun achievementToken(id: String): String {
    var value = -2128831035
    for (ch in id) value = (value xor ch.code) * 16777619
    return java.lang.Long.toString(value.toLong() and 0xFFFFFFFFL, 36)
}

private const val MAX_REQUEST_BYTES = 4096

private const val MAX_PUBLISHED = 400

/** Uma linha do ranking global. */
data class LeaderboardEntry(val rank: Int, val username: String, val name: String, val photoUrl: String, val cover: String?, val xp: Long,
    val avatar: olenastudy.app.domain.profile.AvatarComposition? = null)

/** O ranking de uma lista (`practice` ou `chess`), com a posição e o XP desta conta quando ela aparece nele. */
data class Leaderboard(val board: String, val entries: List<LeaderboardEntry>, val mineRank: Int?, val mineXp: Long?)

/** Lê a resposta do ranking do servidor; qualquer coisa fora do formato vira nulo. */
internal fun parseLeaderboard(text: String): Leaderboard? = try {
    val root = kotlinx.serialization.json.Json.parseToJsonElement(text) as? kotlinx.serialization.json.JsonObject
    val board = root?.get("leaderboard") as? kotlinx.serialization.json.JsonObject
    val name = (board?.get("board") as? JsonPrimitive)?.takeIf { it.isString }?.content
    val rows = board?.get("entries") as? JsonArray
    if (board == null || name == null || rows == null) null else {
        fun text(o: kotlinx.serialization.json.JsonObject, key: String) = (o[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
        val entries = rows.map { row ->
            val o = row as? kotlinx.serialization.json.JsonObject ?: return null
            LeaderboardEntry(
                rank = (o["rank"] as? JsonPrimitive)?.content?.toIntOrNull() ?: return null,
                username = text(o, "username") ?: return null, name = text(o, "name") ?: return null,
                photoUrl = text(o, "photoUrl") ?: return null, cover = text(o, "cover"),
                xp = (o["xp"] as? JsonPrimitive)?.content?.toLongOrNull() ?: return null,
                avatar = olenastudy.app.domain.profile.AvatarComposition.decode(text(o, "avatar")),
            )
        }
        val mine = board["mine"] as? kotlinx.serialization.json.JsonObject
        Leaderboard(name, entries, (mine?.get("rank") as? JsonPrimitive)?.content?.toIntOrNull(), (mine?.get("xp") as? JsonPrimitive)?.content?.toLongOrNull())
    }
} catch (_: Exception) { null }

/**
 * Publica o XP da conta (todas as práticas e só o de xadrez) para os rankings globais, com o nome, o personagem padrão e a capa de [self]
 * (é o que liga o perfil público de quem criou a conta no app). O servidor limita o salto por envio. Junto vão o
 * personagem ([avatar], quando mudou) e o resumo do balão. Sem XP nenhum, só o personagem e o resumo são enviados. Um servidor que ainda
 * não conhece os dois recusa o pedido inteiro: nesse caso o XP segue sozinho.
 */
suspend fun ProfileSocialApi.publishXp(
    self: SocialProfileData, practice: Long, chess: Long,
    avatar: olenastudy.app.domain.profile.AvatarComposition? = null, showcase: ProfileShowcase? = null,
): AccountResult<SocialFeedData> {
    if (self.username.isBlank() || self.name.isBlank() || practice < 0 || chess < 0 || chess > practice || practice > 10_000_000L) return AccountResult.Err(AccountFailure.InvalidResponse)
    val photo = SocialFeedParser.avatarByFile.entries.firstOrNull { it.value == self.avatarId }?.key ?: return AccountResult.Err(AccountFailure.InvalidResponse)
    fun body(look: Boolean) = buildJsonObject {
        put("action", "share")
        put("enabled", true)
        put("name", self.name)
        put("photoUrl", "/profile-avatars/$photo")
        self.coverId?.let { put("cover", it) }
        put("expectedUsername", self.username)
        if (practice > 0) put("xp", kotlinx.serialization.json.JsonObject(mapOf("practice" to JsonPrimitive(practice), "chess" to JsonPrimitive(chess))))
        if (look) {
            avatar?.let { put("avatar", it.encode()) }
            showcase?.day?.let { day ->
                put("showcase", kotlinx.serialization.json.JsonObject(mapOf(
                    "streak" to JsonPrimitive(showcase.streak.coerceIn(0, 3650)), "day" to JsonPrimitive(day.toString()), "elo" to JsonPrimitive(showcase.elo.coerceIn(0, 4000)))))
            }
        }
    }.toString()
    val sent = sendShare(body(look = true))
    val old = (sent as? AccountResult.Err)?.failure == AccountFailure.InvalidResponse && (avatar != null || showcase != null)
    return if (old && practice > 0) sendShare(body(look = false)) else sent
}
