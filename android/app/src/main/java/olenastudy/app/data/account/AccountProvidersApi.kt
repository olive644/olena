package olenastudy.app.data.account

import kotlinx.serialization.json.*
import olenastudy.app.data.auth.*
import olenastudy.app.data.network.*

/** Métodos de acesso da conta, como a resposta de `/api/olena?action=account-auth&step=methods` do site. */
data class AccountProviders(val google: Boolean, val password: Boolean, val discordLinked: Boolean, val discordName: String?)

/** Leitura dos métodos associados e e-mail de redefinição de senha, como `account-access-panel.tsx`. */
class AccountProvidersApi(private val config: AccountConfig, private val transport: HttpTransport, private val session: AccountSessionManager) {
    suspend fun read(): AccountResult<AccountProviders> = session.withToken { token ->
        if (!config.isComplete) return@withToken AccountResult.Err(AccountFailure.NotConfigured)
        val response = try {
            transport.execute(HttpRequest(
                "POST", "${config.apiBase.trimEnd('/')}/api/olena?action=account-auth&step=methods",
                mapOf("Authorization" to "Bearer ${token.idToken}", "Origin" to config.origin, "Accept" to "application/json"),
                null,
            ))
        } catch (failure: NetworkException) { return@withToken AccountResult.Err(failure.toAccountFailure()) }
        when (response.status) {
            in 200..299 -> parse(response.body)?.let { AccountResult.Ok(it) } ?: AccountResult.Err(AccountFailure.InvalidResponse)
            401 -> AccountResult.Err(AccountFailure.SessionExpired)
            403 -> AccountResult.Err(AccountFailure.Forbidden)
            429 -> AccountResult.Err(AccountFailure.RateLimited)
            in 500..599 -> AccountResult.Err(AccountFailure.Server)
            else -> AccountResult.Err(AccountFailure.InvalidResponse)
        }
    }

    /** `sendPasswordResetEmail` do Firebase (Identity Toolkit `accounts:sendOobCode`, PASSWORD_RESET). */
    suspend fun sendPasswordReset(email: String): AccountResult<Unit> {
        if (!config.isComplete) return AccountResult.Err(AccountFailure.NotConfigured)
        val response = try {
            transport.execute(HttpRequest(
                "POST", "https://identitytoolkit.googleapis.com/v1/accounts:sendOobCode?key=${java.net.URLEncoder.encode(config.apiKey, "UTF-8")}",
                mapOf("Content-Type" to "application/json", "Accept" to "application/json"),
                buildJsonObject { put("requestType", "PASSWORD_RESET"); put("email", email) }.toString(),
            ))
        } catch (failure: NetworkException) { return AccountResult.Err(failure.toAccountFailure()) }
        return when (response.status) {
            in 200..299 -> AccountResult.Ok(Unit)
            429 -> AccountResult.Err(AccountFailure.RateLimited)
            in 500..599 -> AccountResult.Err(AccountFailure.Server)
            else -> AccountResult.Err(AccountFailure.InvalidResponse)
        }
    }

    private fun parse(body: String): AccountProviders? = try {
        val root = Json.parseToJsonElement(body) as? JsonObject ?: return null
        val discord = root["discord"] as? JsonObject ?: return null
        val linked = (discord["linked"] as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull ?: return null
        AccountProviders(
            google = (root["google"] as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull == true,
            password = (root["password"] as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull == true,
            discordLinked = linked,
            discordName = (discord["name"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.take(80),
        )
    } catch (_: IllegalArgumentException) { null }
}
