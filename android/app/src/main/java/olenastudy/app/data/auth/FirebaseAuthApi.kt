package olenastudy.app.data.auth

import java.net.URLEncoder
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import olenastudy.app.data.network.HttpRequest
import olenastudy.app.data.network.HttpResponse
import olenastudy.app.data.network.HttpTransport
import olenastudy.app.data.network.NetworkException
import olenastudy.app.data.network.NetworkFailure

/** O que o Firebase entrega ao entrar ou renovar. `idToken` fica só em memória; `refreshToken` vai ao cofre. */
class AuthTokens(
    val uid: String,
    val email: String?,
    val idToken: String,
    val refreshToken: String,
    val expiresAtMs: Long,
    /** Verdadeiro só quando esta chamada acabou de criar a conta. */
    val newAccount: Boolean = false,
) {
    override fun toString(): String = "AuthTokens(uid=$uid)"
}

/**
 * Firebase Authentication pela API REST (Identity Toolkit e Secure Token), a mesma conta e o mesmo projeto
 * que a web usa com o SDK. Evita o SDK do Firebase e o plugin google-services: nenhuma dependência nova.
 * Google chega pelo Credential Manager; a credencial é trocada pela mesma sessão Firebase da web.
 */
class FirebaseAuthApi(
    private val config: AccountConfig,
    private val transport: HttpTransport,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun signInWithPassword(email: String, password: String): AccountResult<AuthTokens> {
        if (!config.isComplete) return AccountResult.Err(AccountFailure.NotConfigured)
        val body = buildJsonObject {
            put("email", email)
            put("password", password)
            put("returnSecureToken", true)
        }.toString()
        return when (val response = post("$IDENTITY/accounts:signInWithPassword?key=${enc(config.apiKey)}", body, "application/json")) {
            is AccountResult.Err -> response
            is AccountResult.Ok -> parseSignIn(response.value, refreshing = false)
        }
    }

    /** Cria uma conta de e-mail e senha. E-mail já usado volta como [AccountFailure.EmailInUse]: nada é alterado. */
    suspend fun signUpWithPassword(email: String, password: String): AccountResult<AuthTokens> {
        if (!config.isComplete) return AccountResult.Err(AccountFailure.NotConfigured)
        val body = buildJsonObject {
            put("email", email)
            put("password", password)
            put("returnSecureToken", true)
        }.toString()
        return when (val response = post("$IDENTITY/accounts:signUp?key=${enc(config.apiKey)}", body, "application/json")) {
            is AccountResult.Err -> response
            is AccountResult.Ok -> when (val parsed = parseSignIn(response.value, refreshing = false)) {
                is AccountResult.Err -> parsed
                is AccountResult.Ok -> AccountResult.Ok(parsed.value.asNew())
            }
        }
    }

    /** Grava o nome de uma conta recém-criada, como o `updateProfile` do site. */
    suspend fun updateDisplayName(idToken: String, name: String): AccountResult<Unit> {
        val body = buildJsonObject {
            put("idToken", idToken)
            put("displayName", name)
            put("returnSecureToken", false)
        }.toString()
        return post("$IDENTITY/accounts:update?key=${enc(config.apiKey)}", body, "application/json").map { }
    }

    suspend fun sendEmailVerification(idToken: String): AccountResult<Unit> {
        val body = buildJsonObject {
            put("requestType", "VERIFY_EMAIL")
            put("idToken", idToken)
        }.toString()
        return post("$IDENTITY/accounts:sendOobCode?key=${enc(config.apiKey)}", body, "application/json").map { }
    }

    /** Pede o e-mail de redefinição. Conta inexistente também responde sucesso, para não revelar quem tem conta. */
    suspend fun sendPasswordReset(email: String): AccountResult<Unit> {
        if (!config.isComplete) return AccountResult.Err(AccountFailure.NotConfigured)
        val body = buildJsonObject {
            put("requestType", "PASSWORD_RESET")
            put("email", email)
        }.toString()
        val response: HttpResponse =
            try {
                transport.execute(HttpRequest("POST", "$IDENTITY/accounts:sendOobCode?key=${enc(config.apiKey)}", jsonHeaders("application/json"), body))
            } catch (failure: NetworkException) {
                return AccountResult.Err(failure.toAccountFailure())
            }
        if (response.status in 200..299 || response.body.contains("EMAIL_NOT_FOUND")) return AccountResult.Ok(Unit)
        return AccountResult.Err(errorFor(response))
    }

    suspend fun refresh(refreshToken: String): AccountResult<AuthTokens> {
        if (!config.isComplete) return AccountResult.Err(AccountFailure.NotConfigured)
        val body = "grant_type=refresh_token&refresh_token=${enc(refreshToken)}"
        return when (val response = post("$SECURETOKEN/token?key=${enc(config.apiKey)}", body, "application/x-www-form-urlencoded")) {
            is AccountResult.Err -> response
            is AccountResult.Ok -> parseSignIn(response.value, refreshing = true)
        }
    }

    suspend fun signInWithGoogle(googleIdToken: String, autoCreate: Boolean = true): AccountResult<AuthTokens> {
        if (!config.isComplete) return AccountResult.Err(AccountFailure.NotConfigured)
        if (googleIdToken.isBlank() || googleIdToken.length > 65_536) return AccountResult.Err(AccountFailure.InvalidCredentials)
        val body = buildJsonObject {
            put("postBody", "id_token=${enc(googleIdToken)}&providerId=google.com")
            put("requestUri", config.origin)
            put("returnSecureToken", true)
            put("returnIdpCredential", false)
            // Confirmação de identidade nunca pode criar uma conta nova.
            if (!autoCreate) put("autoCreate", false)
        }.toString()
        return when (val response = post("$IDENTITY/accounts:signInWithIdp?key=${enc(config.apiKey)}", body, "application/json")) {
            is AccountResult.Err -> response
            is AccountResult.Ok -> parseSignIn(response.value, refreshing = false)
        }
    }

    /** Entra com o token que o servidor assina depois do login Discord. */
    suspend fun signInWithCustomToken(token: String): AccountResult<AuthTokens> {
        if (!config.isComplete) return AccountResult.Err(AccountFailure.NotConfigured)
        val body = buildJsonObject {
            put("token", token)
            put("returnSecureToken", true)
        }.toString()
        return when (val response = post("$IDENTITY/accounts:signInWithCustomToken?key=${enc(config.apiKey)}", body, "application/json")) {
            is AccountResult.Err -> response
            is AccountResult.Ok -> {
                // Esta rota não devolve o uid; ele vem de dentro do próprio token.
                val root = try { json.parseToJsonElement(response.value) as? JsonObject } catch (_: IllegalArgumentException) { null }
                val idToken = (root?.get("idToken") as? JsonPrimitive)?.contentOrNull
                val uid = idToken?.let { JwtClaims.parse(it)?.uid }
                if (root == null || uid == null) AccountResult.Err(AccountFailure.InvalidResponse)
                else parseSignIn(JsonObject(root + ("localId" to JsonPrimitive(uid))).toString(), refreshing = false)
            }
        }
    }

    /** Associa o Google à conta do [idToken]. [AccountFailure.EmailInUse]: esse Google já é de outra conta. */
    suspend fun linkGoogle(idToken: String, googleIdToken: String): AccountResult<Unit> {
        val body = buildJsonObject {
            put("idToken", idToken)
            put("postBody", "id_token=${enc(googleIdToken)}&providerId=google.com")
            put("requestUri", config.origin)
            put("returnSecureToken", false)
        }.toString()
        return when (val response = post("$IDENTITY/accounts:signInWithIdp?key=${enc(config.apiKey)}", body, "application/json")) {
            is AccountResult.Err -> response
            is AccountResult.Ok ->
                if (response.value.contains("\"errorMessage\"") || response.value.contains("\"needConfirmation\": true")) AccountResult.Err(AccountFailure.EmailInUse)
                else AccountResult.Ok(Unit)
        }
    }

    suspend fun deleteUser(idToken: String): AccountResult<Unit> {
        val body = buildJsonObject { put("idToken", idToken) }.toString()
        return post("$IDENTITY/accounts:delete?key=${enc(config.apiKey)}", body, "application/json").map { }
    }

    private suspend fun post(url: String, body: String, contentType: String): AccountResult<String> {
        val response: HttpResponse =
            try {
                transport.execute(HttpRequest("POST", url, jsonHeaders(contentType), body))
            } catch (failure: NetworkException) {
                return AccountResult.Err(failure.toAccountFailure())
            }
        if (response.status in 200..299) return AccountResult.Ok(response.body)
        return AccountResult.Err(errorFor(response))
    }

    // O idioma vale para os e-mails de confirmação e de redefinição de senha.
    private fun jsonHeaders(contentType: String) = mapOf("Content-Type" to contentType, "Accept" to "application/json", "X-Firebase-Locale" to "pt-BR")

    private fun AuthTokens.asNew() = AuthTokens(uid, email, idToken, refreshToken, expiresAtMs, newAccount = true)

    /** O Firebase responde `{"error":{"message":"CODIGO : detalhe"}}`. Só o código importa, o texto nunca é mostrado. */
    internal fun errorFor(response: HttpResponse): AccountFailure {
        val code =
            try {
                ((json.parseToJsonElement(response.body).jsonObject["error"] as? JsonObject)?.get("message") as? JsonPrimitive)?.contentOrNull
                    ?.substringBefore(' ')
                    .orEmpty()
            } catch (_: SerializationException) {
                ""
            } catch (_: IllegalArgumentException) {
                ""
            }
        return when {
            code in INVALID_CREDENTIALS -> AccountFailure.InvalidCredentials
            code == "EMAIL_EXISTS" -> AccountFailure.EmailInUse
            code == "WEAK_PASSWORD" || code == "PASSWORD_DOES_NOT_MEET_REQUIREMENTS" -> AccountFailure.WeakPassword
            code == "OPERATION_NOT_ALLOWED" -> AccountFailure.Forbidden
            code == "TOO_MANY_ATTEMPTS_TRY_LATER" -> AccountFailure.TooManyAttempts
            code == "USER_DISABLED" -> AccountFailure.AccountDisabled
            code in SESSION_ENDED -> AccountFailure.SessionExpired
            response.status == 429 -> AccountFailure.TooManyAttempts
            response.status >= 500 -> AccountFailure.Server
            else -> AccountFailure.InvalidResponse
        }
    }

    private fun parseSignIn(text: String, refreshing: Boolean): AccountResult<AuthTokens> {
        return try {
            val root = json.parseToJsonElement(text).jsonObject
            fun str(vararg names: String): String? = names.firstNotNullOfOrNull { (root[it] as? JsonPrimitive)?.contentOrNull }
            // Google com um e-mail que já tem outro método: o Firebase pede confirmação e não entrega sessão.
            if (str("needConfirmation") == "true") return AccountResult.Err(AccountFailure.EmailInUse)
            val idToken = str("idToken", "id_token")
            val refreshToken = str("refreshToken", "refresh_token")
            val uid = str("localId", "user_id")
            val seconds = (root["expiresIn"] ?: root["expires_in"]).let { (it as? JsonPrimitive)?.longOrNull ?: (it as? JsonPrimitive)?.contentOrNull?.toLongOrNull() }
            if (idToken.isNullOrBlank() || refreshToken.isNullOrBlank() || uid.isNullOrBlank() || seconds == null || seconds <= 0) {
                return AccountResult.Err(AccountFailure.InvalidResponse)
            }
            val claims = JwtClaims.parse(idToken) ?: return AccountResult.Err(AccountFailure.InvalidResponse)
            // O uid da resposta e o do token precisam ser o mesmo; conta anônima não entra (o servidor a recusa).
            if (claims.uid != uid) return AccountResult.Err(AccountFailure.InvalidResponse)
            if (claims.anonymous) return AccountResult.Err(if (refreshing) AccountFailure.SessionExpired else AccountFailure.InvalidResponse)
            AccountResult.Ok(AuthTokens(uid, str("email"), idToken, refreshToken, clock() + seconds * 1000, newAccount = str("isNewUser") == "true"))
        } catch (_: SerializationException) {
            AccountResult.Err(AccountFailure.InvalidResponse)
        } catch (_: IllegalArgumentException) {
            AccountResult.Err(AccountFailure.InvalidResponse)
        }
    }

    private fun enc(value: String) = URLEncoder.encode(value, "UTF-8")

    companion object {
        private const val IDENTITY = "https://identitytoolkit.googleapis.com/v1"
        private const val SECURETOKEN = "https://securetoken.googleapis.com/v1"

        // Conta inexistente e senha errada ficam juntas de propósito: não revelar quais e-mails têm conta.
        private val INVALID_CREDENTIALS = setOf("INVALID_LOGIN_CREDENTIALS", "INVALID_PASSWORD", "EMAIL_NOT_FOUND", "INVALID_EMAIL", "MISSING_PASSWORD", "MISSING_EMAIL")
        private val SESSION_ENDED = setOf("TOKEN_EXPIRED", "INVALID_REFRESH_TOKEN", "USER_NOT_FOUND", "INVALID_GRANT_TYPE", "MISSING_REFRESH_TOKEN", "CREDENTIAL_TOO_OLD_LOGIN_AGAIN")
    }
}

fun NetworkException.toAccountFailure(): AccountFailure =
    when (failure) {
        NetworkFailure.Offline -> AccountFailure.Offline
        NetworkFailure.Timeout -> AccountFailure.Timeout
        NetworkFailure.Insecure -> AccountFailure.Insecure
        NetworkFailure.TooLarge -> AccountFailure.InvalidResponse
        NetworkFailure.Other -> AccountFailure.Offline
    }
