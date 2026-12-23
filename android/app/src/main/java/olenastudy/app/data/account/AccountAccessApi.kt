package olenastudy.app.data.account

import android.content.Context
import java.net.URI
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import olenastudy.app.data.auth.AccountConfig
import olenastudy.app.data.auth.toAccountFailure
import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountSessionManager
import olenastudy.app.data.auth.AccountState
import olenastudy.app.data.auth.AccountToken
import olenastudy.app.data.auth.FirebaseAuthApi
import olenastudy.app.data.network.HttpRequest
import olenastudy.app.data.network.HttpResponse
import olenastudy.app.data.network.HttpTransport
import olenastudy.app.data.network.NetworkException

/** O pedido de login Discord em andamento. O segredo nunca sai do aparelho antes da troca. */
data class DiscordAttempt(val secret: String, val link: Boolean, val expectedUid: String?)

interface DiscordAttempts {
    fun save(attempt: DiscordAttempt)

    /** Lê e apaga: cada volta do Discord vale uma vez. */
    fun take(): DiscordAttempt?
}

/** Guardado em disco porque o Android pode encerrar o app enquanto o navegador está aberto. */
class PreferencesDiscordAttempts(context: Context, private val clock: () -> Long = System::currentTimeMillis) : DiscordAttempts {
    private val prefs = context.applicationContext.getSharedPreferences("discord_attempt", Context.MODE_PRIVATE)

    override fun save(attempt: DiscordAttempt) {
        prefs.edit().putString("secret", attempt.secret).putBoolean("link", attempt.link).putString("uid", attempt.expectedUid).putLong("at", clock()).apply()
    }

    override fun take(): DiscordAttempt? {
        val secret = prefs.getString("secret", null) ?: return null
        val attempt = DiscordAttempt(secret, prefs.getBoolean("link", false), prefs.getString("uid", null))
        val age = clock() - prefs.getLong("at", 0)
        prefs.edit().clear().apply()
        return attempt.takeIf { isFresh(age) }
    }

    companion object {
        /** O servidor guarda o pedido por 10 minutos. Depois disso o segredo não serve mais e não fica valendo aqui. */
        fun isFresh(ageMs: Long): Boolean = ageMs in 0..15 * 60_000L
    }
}

/**
 * Segurança da conta feita no próprio app: associar e desvincular métodos, encerrar sessões e excluir
 * a conta, com as mesmas rotas que o site usava. Ver docs/ANDROID_ACCOUNT_ACCESS.md.
 */
class AccountAccessApi(
    private val config: AccountConfig,
    private val transport: HttpTransport,
    private val session: AccountSessionManager,
    private val auth: FirebaseAuthApi,
    private val attempts: DiscordAttempts,
    private val random: () -> ByteArray = { ByteArray(32).also { SecureRandom().nextBytes(it) } },
) {
    private val base get() = config.apiBase.trimEnd('/')

    /** O login deste aparelho é recente o bastante para uma ação sensível? */
    suspend fun isRecent(): Boolean = session.withToken { token ->
        post("$base/api/olena?action=account-auth&step=recent", token)
    }.let { it is AccountResult.Ok && field(it.value, "recent")?.booleanOrNull == true }

    suspend fun revokeSessions(): AccountResult<Unit> = session.withToken { token ->
        post("$base/api/olena?action=account-auth&step=revoke-sessions", token).discard()
    }

    /** [provider] é "google" ou "discord". [AccountFailure.Conflict]: era o único método da conta. */
    suspend fun unlink(provider: String): AccountResult<Unit> = session.withToken { token ->
        post("$base/api/olena?action=account-auth&step=unlink-$provider", token).discard()
    }

    suspend fun linkGoogle(googleIdToken: String): AccountResult<Unit> =
        session.withToken { token -> auth.linkGoogle(token.idToken, googleIdToken) }

    /** Devolve o endereço de autorização do Discord para abrir no navegador. */
    suspend fun startDiscord(link: Boolean): AccountResult<String> {
        if (!config.isComplete) return AccountResult.Err(AccountFailure.NotConfigured)
        val secret = encode(random())
        val challenge = encode(MessageDigest.getInstance("SHA-256").digest(secret.toByteArray()))
        val url = "$base/api/olena?action=account-auth&step=start&app=$challenge"
        val signedIn = session.state.value as? AccountState.SignedIn
        val response =
            if (link) session.withToken { post(url, it) }
            else post(url, null)
        if (response is AccountResult.Err) return response
        val authorize = field((response as AccountResult.Ok).value, "url")?.contentOrNull
        val valid = authorize != null && runCatching {
            val uri = URI(authorize)
            uri.scheme == "https" && uri.host == "discord.com" && uri.path == "/oauth2/authorize"
        }.getOrDefault(false)
        if (!valid) return AccountResult.Err(AccountFailure.InvalidResponse)
        attempts.save(DiscordAttempt(secret, link, signedIn?.uid))
        return AccountResult.Ok(authorize!!)
    }

    /** Volta do navegador. Devolve se o método foi associado (verdadeiro) ou se foi só um login. */
    suspend fun finishDiscord(code: String): AccountResult<Boolean> {
        // Qualquer app ou página pode abrir este endereço: um código malformado não gasta o pedido em andamento.
        if (!CodePattern.matches(code)) return AccountResult.Err(AccountFailure.InvalidResponse)
        val attempt = attempts.take() ?: return AccountResult.Err(AccountFailure.Forbidden)
        val url = "$base/api/olena?action=account-auth&step=exchange&code=${URLEncoder.encode(code, "UTF-8")}"
        val extra = mapOf("x-olena-app-secret" to attempt.secret)
        val response =
            if (attempt.link) session.withToken { post(url, it, extra) }
            else post(url, null, extra)
        if (response is AccountResult.Err) return response
        val token = field((response as AccountResult.Ok).value, "token")?.contentOrNull
            ?: return AccountResult.Err(AccountFailure.InvalidResponse)
        return when (val entered = session.signInWithCustomToken(token, attempt.expectedUid)) {
            is AccountResult.Err -> entered
            is AccountResult.Ok -> AccountResult.Ok(attempt.link)
        }
    }

    /**
     * Apaga o @, os estudos da nuvem e a conta, nessa ordem, como `deleteAccountEverywhere` do site.
     * Quem chama confirma a identidade antes e limpa o aparelho depois do sucesso.
     */
    suspend fun deleteAccount(): AccountResult<Unit> = session.withToken { token ->
        val handle = send(HttpRequest("DELETE", "$base/api/profile-handle", headers(token), null))
        if (handle is AccountResult.Err) return@withToken handle
        val data = send(
            HttpRequest(
                "DELETE",
                "${config.databaseUrl.trimEnd('/')}/users/${token.uid}.json?auth=${URLEncoder.encode(token.idToken, "UTF-8")}",
                mapOf("Accept" to "application/json"),
                null,
            ),
        )
        if (data is AccountResult.Err) return@withToken data
        val deleted = auth.deleteUser(token.idToken)
        if (deleted is AccountResult.Err) return@withToken deleted
        // A conta já não existe: falha na limpeza do método associado não desfaz a exclusão.
        post("$base/api/olena?action=account-auth&step=cleanup", token)
        AccountResult.Ok(Unit)
    }

    private fun headers(token: AccountToken?, extra: Map<String, String> = emptyMap()) = buildMap {
        put("Origin", config.origin)
        put("Accept", "application/json")
        if (token != null) put("Authorization", "Bearer ${token.idToken}")
        putAll(extra)
    }

    private suspend fun post(url: String, token: AccountToken?, extra: Map<String, String> = emptyMap()): AccountResult<String> =
        send(HttpRequest("POST", url, headers(token, extra), null))

    private suspend fun send(request: HttpRequest): AccountResult<String> {
        val response: HttpResponse =
            try {
                transport.execute(request)
            } catch (failure: NetworkException) {
                return AccountResult.Err(failure.toAccountFailure())
            }
        // 401 aqui costuma ser "login antigo": não encerra a sessão, só pede confirmação.
        return when (response.status) {
            in 200..299 -> AccountResult.Ok(response.body)
            401, 403 -> AccountResult.Err(AccountFailure.Forbidden)
            409 -> AccountResult.Err(AccountFailure.Conflict)
            429 -> AccountResult.Err(AccountFailure.RateLimited)
            in 500..599 -> AccountResult.Err(AccountFailure.Server)
            else -> AccountResult.Err(AccountFailure.InvalidResponse)
        }
    }

    private fun AccountResult<String>.discard(): AccountResult<Unit> = when (this) {
        is AccountResult.Ok -> AccountResult.Ok(Unit)
        is AccountResult.Err -> this
    }

    private fun field(body: String, name: String): JsonPrimitive? =
        try {
            (Json.parseToJsonElement(body) as? JsonObject)?.get(name) as? JsonPrimitive
        } catch (_: IllegalArgumentException) {
            null
        }

    private companion object {
        val CodePattern = Regex("[A-Za-z0-9_-]{43}")
    }

    private fun encode(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
}
