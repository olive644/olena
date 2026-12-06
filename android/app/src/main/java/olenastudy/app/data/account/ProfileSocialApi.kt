package olenastudy.app.data.account

import java.net.URLEncoder
import kotlinx.serialization.json.JsonPrimitive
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
    val body = buildJsonObject {
        put("action", "share")
        put("enabled", self.shared)
        if (self.shared) {
            put("name", self.name)
            put("photoUrl", "/profile-avatars/$photo")
            self.coverId?.let { put("cover", it) }
        }
        put("expectedUsername", self.username)
        put("achievements", kotlinx.serialization.json.JsonArray(ids.sorted().map(::JsonPrimitive)))
        put("achievementDates", kotlinx.serialization.json.JsonObject(ids.sorted().mapNotNull { id -> dates[id]?.let { id to JsonPrimitive(java.time.Instant.ofEpochMilli(it).toString()) } }.toMap()))
    }.toString()
    return sendShare(body)
}

private const val MAX_PUBLISHED = 400
