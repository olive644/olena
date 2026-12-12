package olenastudy.app.data.auth

import java.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull

/**
 * Configuração do projeto Firebase e do servidor do site. As chaves `apiKey`, `projectId` e `databaseUrl`
 * são públicas por definição (docs/ACCOUNT_SYNC_SETUP.md: a proteção vem da autenticação e das regras do
 * banco), mas não ficam no repositório: entram no build por propriedades do Gradle. Sem elas o app
 * funciona como hoje e a conta diz "não configurada".
 */
data class AccountConfig(
    val apiKey: String,
    val projectId: String,
    val databaseUrl: String,
    /** Servidor das rotas /api. O domínio sem www redireciona (308), e redirecionar levaria o token a outro endereço. */
    val apiBase: String = DEFAULT_API_BASE,
    /** Origem aceita pelo servidor (profileAllowedOrigins). O servidor recusa qualquer outra com 403. */
    val origin: String = DEFAULT_ORIGIN,
) {
    val isComplete: Boolean
        get() = apiKey.isNotBlank() && projectId.isNotBlank() && databaseUrl.startsWith("https://") && apiBase.startsWith("https://")

    companion object {
        const val DEFAULT_API_BASE = "https://www.olenastudy.com.br"
        const val DEFAULT_ORIGIN = "https://www.olenastudy.com.br"

        /** Sem nenhuma chave: a conta fica indisponível, sem tentar rede. */
        val Missing = AccountConfig(apiKey = "", projectId = "", databaseUrl = "")
    }
}

/** Por que uma operação da conta não deu certo. O app mostra texto próprio de cada um, nunca a mensagem crua do servidor. */
enum class AccountFailure {
    /** Faltam as chaves do Firebase no build. */
    NotConfigured,

    /** Não há conta conectada neste aparelho. */
    NotSignedIn,
    Offline,
    Timeout,

    /** E-mail ou senha não conferem (o app não diz qual dos dois, para não revelar quem tem conta). */
    InvalidCredentials,

    /** Já existe conta com este e-mail. Nada nela foi alterado. */
    EmailInUse,

    /** A senha nova não atende à política da conta. */
    WeakPassword,
    TooManyAttempts,
    AccountDisabled,

    /** O login deste aparelho não vale mais: é preciso entrar de novo. */
    SessionExpired,

    /** Falta definir o nome de usuário no perfil (a web também exige, resposta 409). */
    NeedsHandle,

    /** O servidor recusou (origem, bloqueio ou conta sem permissão). */
    Forbidden,

    /** O servidor recusou porque o dado mudou ou foi encerrado (409): leia de novo antes de agir. */
    Conflict,
    RateLimited,
    Server,

    /** Resposta fora do formato combinado com o site: descartada, nunca consertada. */
    InvalidResponse,

    /** A conta ativa mudou durante a operação: o resultado não é entregue. */
    AccountChanged,

    /** Conexão insegura (certificado inválido ou endereço sem HTTPS). */
    Insecure,
}

sealed interface AccountResult<out T> {
    data class Ok<T>(val value: T) : AccountResult<T>

    data class Err(val failure: AccountFailure) : AccountResult<Nothing>
}

inline fun <T, R> AccountResult<T>.map(transform: (T) -> R): AccountResult<R> =
    when (this) {
        is AccountResult.Ok -> AccountResult.Ok(transform(value))
        is AccountResult.Err -> this
    }

/** Um ID token válido agora, preso à conta (uid) que o recebeu. Nunca é gravado em disco. */
class AccountToken(val uid: String, val idToken: String) {
    // toString não pode vazar o token em log ou mensagem de erro.
    override fun toString(): String = "AccountToken(uid=$uid)"
}

/** Dados lidos do próprio ID token (sem verificar assinatura: quem verifica é o servidor). */
data class JwtClaims(val uid: String, val anonymous: Boolean, val expiresAtSeconds: Long?) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(token: String): JwtClaims? {
            val parts = token.split('.')
            if (parts.size != 3) return null
            return try {
                val payload = json.parseToJsonElement(String(Base64.getUrlDecoder().decode(parts[1]), Charsets.UTF_8)).jsonObject
                val uid = (payload["user_id"] as? JsonPrimitive)?.contentOrNull ?: (payload["sub"] as? JsonPrimitive)?.contentOrNull
                if (uid.isNullOrBlank()) return null
                val provider = ((payload["firebase"] as? JsonObject)?.get("sign_in_provider") as? JsonPrimitive)?.contentOrNull
                JwtClaims(uid, anonymous = provider == "anonymous", expiresAtSeconds = (payload["exp"] as? JsonPrimitive)?.longOrNull)
            } catch (_: IllegalArgumentException) {
                null
            } catch (_: kotlinx.serialization.SerializationException) {
                null
            }
        }
    }
}
