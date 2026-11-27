package olenastudy.app.data.account

import kotlinx.serialization.json.*
import olenastudy.app.data.auth.*
import olenastudy.app.data.network.*

sealed interface HandleReply {
    data class Claimed(val username: String, val verified: Boolean) : HandleReply
    data object Unavailable : HandleReply
}

/** Registro do próprio @, como src/data/profile-handle.ts. Ler não reserva um nome. */
class ProfileHandleApi(private val config: AccountConfig, private val transport: HttpTransport, private val session: AccountSessionManager) {
    suspend fun read(): AccountResult<HandleReply> = request(null)

    suspend fun reserve(username: String): AccountResult<HandleReply> {
        val normalized = username.trim().lowercase(java.util.Locale.ROOT)
        if (!HANDLE.matches(normalized)) return AccountResult.Err(AccountFailure.InvalidResponse)
        return request(normalized)
    }

    private suspend fun request(username: String?): AccountResult<HandleReply> = session.withToken { token ->
        if (!config.isComplete) return@withToken AccountResult.Err(AccountFailure.NotConfigured)
        val response = try {
            transport.execute(HttpRequest(
                if (username == null) "GET" else "POST", "${config.apiBase.trimEnd('/')}/api/profile-handle",
                mapOf("Authorization" to "Bearer ${token.idToken}", "Origin" to config.origin, "Content-Type" to "application/json", "Accept" to "application/json"),
                username?.let { buildJsonObject { put("username", it) }.toString() },
            ))
        } catch (failure: NetworkException) { return@withToken AccountResult.Err(failure.toAccountFailure()) }
        when (response.status) {
            in 200..299 -> {
                val parsed = parse(response.body)
                if (parsed == null || username != null && parsed.username != username) AccountResult.Err(AccountFailure.InvalidResponse)
                else AccountResult.Ok(parsed)
            }
            409 -> AccountResult.Ok(HandleReply.Unavailable)
            401 -> AccountResult.Err(AccountFailure.SessionExpired)
            403 -> AccountResult.Err(AccountFailure.Forbidden)
            429 -> AccountResult.Err(AccountFailure.RateLimited)
            in 500..599 -> AccountResult.Err(AccountFailure.Server)
            else -> AccountResult.Err(AccountFailure.InvalidResponse)
        }
    }

    private fun parse(body: String): HandleReply.Claimed? = try {
        val value = Json.parseToJsonElement(body) as? JsonObject
        val name = (value?.get("username") as? JsonPrimitive)?.takeIf { it.isString }?.content
        val verified = (value?.get("creks") as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull
        if (name == null || !HANDLE.matches(name) || verified == null) null else HandleReply.Claimed(name, verified)
    } catch (_: IllegalArgumentException) { null }

    private companion object { val HANDLE = Regex("^[a-z0-9._]{0,30}$") }
}
