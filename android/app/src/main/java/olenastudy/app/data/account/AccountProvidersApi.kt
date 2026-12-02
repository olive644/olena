package olenastudy.app.data.account

import kotlinx.serialization.json.*
import olenastudy.app.data.auth.*
import olenastudy.app.data.network.*

/** Como a conta entra: métodos associados (`providerData` do site) e se o e-mail foi confirmado. Só leitura. */
data class AccountProviders(val google: Boolean, val password: Boolean, val emailVerified: Boolean, val googleLabel: String?)

/** Leitura dos métodos de acesso pelo Identity Toolkit (`accounts:lookup`), o mesmo serviço que o Firebase Auth do site consulta. */
class AccountProvidersApi(private val config: AccountConfig, private val transport: HttpTransport, private val session: AccountSessionManager) {
    suspend fun read(): AccountResult<AccountProviders> = session.withToken { token ->
        if (!config.isComplete) return@withToken AccountResult.Err(AccountFailure.NotConfigured)
        val response = try {
            transport.execute(HttpRequest(
                "POST", "https://identitytoolkit.googleapis.com/v1/accounts:lookup?key=${java.net.URLEncoder.encode(config.apiKey, "UTF-8")}",
                mapOf("Content-Type" to "application/json", "Accept" to "application/json"),
                buildJsonObject { put("idToken", token.idToken) }.toString(),
            ))
        } catch (failure: NetworkException) { return@withToken AccountResult.Err(failure.toAccountFailure()) }
        when (response.status) {
            in 200..299 -> parse(response.body)?.let { AccountResult.Ok(it) } ?: AccountResult.Err(AccountFailure.InvalidResponse)
            401, 400 -> AccountResult.Err(AccountFailure.SessionExpired)
            429 -> AccountResult.Err(AccountFailure.RateLimited)
            in 500..599 -> AccountResult.Err(AccountFailure.Server)
            else -> AccountResult.Err(AccountFailure.InvalidResponse)
        }
    }

    private fun parse(body: String): AccountProviders? = try {
        val user = (((Json.parseToJsonElement(body) as? JsonObject)?.get("users") as? JsonArray)?.firstOrNull()) as? JsonObject ?: return null
        val infos = (user["providerUserInfo"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
        fun text(o: JsonObject, key: String) = (o[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
        val google = infos.firstOrNull { text(it, "providerId") == "google.com" }
        AccountProviders(
            google = google != null,
            password = infos.any { text(it, "providerId") == "password" },
            emailVerified = (user["emailVerified"] as? JsonPrimitive)?.booleanOrNull == true,
            googleLabel = google?.let { text(it, "displayName") ?: text(it, "email") },
        )
    } catch (_: IllegalArgumentException) { null }
}
