package olenastudy.app.data.account

import java.net.URLEncoder
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import olenastudy.app.data.auth.AccountConfig
import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountSessionManager
import olenastudy.app.data.auth.AccountState
import olenastudy.app.data.auth.toAccountFailure
import olenastudy.app.data.network.HttpRequest
import olenastudy.app.data.network.HttpResponse
import olenastudy.app.data.network.HttpTransport
import olenastudy.app.data.network.NetworkException

/** O item de recompensas da conta como estava na leitura: o texto (ou nada) e a ETag para a gravação condicional. */
data class RemoteRewards(val text: String?, val etag: String)

enum class RemoteWrite { Sent, Changed }

/** Leitura e gravação do registro de Matemática da conta. Separado em interface para testar o sincronizador sem rede. */
interface MathRewardsRemote {
    suspend fun read(uid: String, localKey: String): AccountResult<RemoteRewards>

    /** Grava só se o item ainda é o da leitura ([etag]); [RemoteWrite.Changed] quando outro aparelho gravou antes. */
    suspend fun write(uid: String, localKey: String, text: String, etag: String): AccountResult<RemoteWrite>
}

/**
 * Grava `users/{uid}/stateV2/items/k_…` (helena.mathPlaceRewards.v1 e helena.mathGame.v5) com If-Match: nunca baixa nem regrava o estado
 * inteiro da conta, e uma gravação de outro aparelho no meio devolve 412 em vez de ser apagada. Depois avança o
 * `updatedAt`, o campo que a web escuta para baixar e mesclar o que mudou. As regras do banco limitam `users/$uid`
 * ao dono e validam chave, tipo e tamanho; aqui o uid do token tem de ser o da conta ativa a cada passo.
 */
class FirebaseMathRewardsRemote(
    private val config: AccountConfig,
    private val transport: HttpTransport,
    private val session: AccountSessionManager,
    private val clock: () -> Long = System::currentTimeMillis,
    private val allowedKeys: Set<String> = ALLOWED_KEYS,
    private val maxItemChars: Int = MAX_ITEM_CHARS,
    private val cache: AccountStateCache? = null,
) : MathRewardsRemote {
    private val json = Json { ignoreUnknownKeys = true }

    private fun isOwner(uid: String) = UID.matches(uid) && (session.state.value as? AccountState.SignedIn)?.uid == uid

    private suspend fun <T> owned(uid: String, block: suspend (base: String, auth: String) -> AccountResult<T>): AccountResult<T> {
        if (!isOwner(uid)) return AccountResult.Err(AccountFailure.AccountChanged)
        if (!config.isComplete) return AccountResult.Err(AccountFailure.NotConfigured)
        return session.withToken { token ->
            if (token.uid != uid || !isOwner(uid)) return@withToken AccountResult.Err(AccountFailure.AccountChanged)
            val base = "${config.databaseUrl.trimEnd('/')}/users/$uid/stateV2"
            try {
                block(base, "auth=${URLEncoder.encode(token.idToken, "UTF-8")}")
            } catch (failure: NetworkException) {
                AccountResult.Err(failure.toAccountFailure())
            }
        }
    }

    private fun itemUrl(base: String, auth: String, localKey: String) = "$base/items/${AccountStateKeys.wire(localKey)}.json?$auth"

    override suspend fun read(uid: String, localKey: String): AccountResult<RemoteRewards> =
        if (cache == null) download(uid, localKey) else cache.single(localKey) { download(uid, localKey) }

    private suspend fun download(uid: String, localKey: String): AccountResult<RemoteRewards> = owned(uid) { base, auth ->
        if (localKey !in allowedKeys) return@owned AccountResult.Err(AccountFailure.InvalidResponse)
        val stamp = cache?.stamp(uid) { AccountStateCache.fetchStamp(transport, base, auth) }
        if (stamp != null) cache?.get(uid, localKey, stamp)?.let { return@owned AccountResult.Ok(RemoteRewards(it.text, it.etag ?: AccountStateCache.NO_ETAG)) }
        val response = transport.execute(HttpRequest("GET", itemUrl(base, auth, localKey), mapOf("X-Firebase-ETag" to "true", "Accept" to "application/json")))
        if (response.status != 200) return@owned failure(response)
        val etag = etagOf(response) ?: return@owned AccountResult.Err(AccountFailure.InvalidResponse)
        val text = try {
            when (val value = json.parseToJsonElement(response.body)) {
                is JsonNull -> null
                is JsonPrimitive -> if (value.isString) value.content else return@owned AccountResult.Err(AccountFailure.InvalidResponse)
                else -> return@owned AccountResult.Err(AccountFailure.InvalidResponse)
            }
        } catch (_: SerializationException) {
            return@owned AccountResult.Err(AccountFailure.InvalidResponse)
        }
        if (stamp != null) cache?.put(uid, localKey, stamp, text, etag)
        AccountResult.Ok(RemoteRewards(text, etag))
    }

    override suspend fun write(uid: String, localKey: String, text: String, etag: String): AccountResult<RemoteWrite> = owned(uid) { base, auth ->
        if (localKey !in allowedKeys) return@owned AccountResult.Err(AccountFailure.InvalidResponse)
        if (etag == AccountStateCache.NO_ETAG) {
            // A cópia serve para mostrar, não para gravar: quem chamou lê de novo, agora do banco e com a etiqueta.
            cache?.forget(uid, localKey)
            return@owned AccountResult.Ok(RemoteWrite.Changed)
        }
        if (text.length > maxItemChars || !validEtag(etag)) return@owned AccountResult.Err(AccountFailure.InvalidResponse)
        // updatedAt atual: a gravação nova precisa ficar depois dele para a web perceber a mudança.
        val stamp = transport.execute(HttpRequest("GET", "$base/updatedAt.json?$auth", mapOf("Accept" to "application/json")))
        if (stamp.status != 200) return@owned failure(stamp)
        val current = runCatching { (json.parseToJsonElement(stamp.body) as? JsonPrimitive)?.longOrNull }.getOrNull()
        val updatedAt = maxOf(clock().coerceIn(0, MAX_SAFE), (current ?: 0L) + 1)
        if (!isOwner(uid)) return@owned AccountResult.Err(AccountFailure.AccountChanged)
        val body = JsonPrimitive(text).toString()
        if (current == null) {
            // Conta sem estado ainda (nunca abriu o site): cria o nó com versão e data junto com o item.
            val patch = JsonObject(mapOf(
                "version" to JsonPrimitive(2),
                "updatedAt" to JsonPrimitive(updatedAt),
                "items/${AccountStateKeys.wire(localKey)}" to JsonPrimitive(text),
            ))
            val created = transport.execute(HttpRequest("PATCH", "$base.json?$auth&print=silent", mapOf("Content-Type" to "application/json"), patch.toString(), discardSuccessfulBody = true))
            return@owned if (created.status in 200..299) AccountResult.Ok(RemoteWrite.Sent) else failure(created)
        }
        // Esquecida antes de enviar: se a resposta se perder, a próxima leitura confere no banco o que ficou gravado.
        cache?.forget(uid, localKey)
        // Firebase recusa print=silent com If-Match: confirma pelo status e descarta o eco.
        val write = transport.execute(HttpRequest("PUT", itemUrl(base, auth, localKey), mapOf("Content-Type" to "application/json", "If-Match" to etag), body, discardSuccessfulBody = true))
        when {
            write.status == 412 -> return@owned AccountResult.Ok(RemoteWrite.Changed)
            write.status !in 200..299 -> return@owned failure(write)
        }
        if (!isOwner(uid)) return@owned AccountResult.Err(AccountFailure.AccountChanged)
        val bump = transport.execute(HttpRequest("PATCH", "$base.json?$auth&print=silent", mapOf("Content-Type" to "application/json"),
            JsonObject(mapOf("updatedAt" to JsonPrimitive(updatedAt))).toString(), discardSuccessfulBody = true))
        if (bump.status !in 200..299) return@owned failure(bump)
        cache?.wrote(uid, localKey, text, current, updatedAt)
        AccountResult.Ok(RemoteWrite.Sent)
    }

    private fun failure(response: HttpResponse): AccountResult<Nothing> = AccountResult.Err(when {
        response.status == 401 -> if (response.body.contains("Permission denied", true)) AccountFailure.Forbidden else AccountFailure.SessionExpired
        response.status == 403 -> AccountFailure.Forbidden
        response.status == 429 -> AccountFailure.RateLimited
        response.status >= 500 -> AccountFailure.Server
        else -> AccountFailure.InvalidResponse
    })

    internal companion object {
        val UID = Regex("^[A-Za-z0-9]{1,128}$")
        const val MAX_SAFE = 9_007_199_254_740_991L

        /** Só estas chaves do estado da conta são gravadas por aqui: recompensas e progresso das fases de Matemática, e o perfil (só o campo do livro de XP muda). */
        val ALLOWED_KEYS = setOf(
            AccountStateKeys.MATH_REWARDS, "helena.mathGame.v5", AccountStateKeys.PROFILE,
            AccountStateKeys.ENGLISH_REWARDS, "helena.englishProgress.v1", "olena.english.device.v1", "helena.onboarding.v1",
        )

        /** Teto das regras do banco para um item comum (5 000 000 caracteres). */
        const val MAX_ITEM_CHARS = 5_000_000

        fun etagOf(response: HttpResponse): String? =
            response.headers.entries.firstOrNull { it.key.equals("ETag", true) }?.value?.takeIf(::validEtag)

        /** Repete a ETag do servidor como veio; sem curingas, listas ou caracteres de controle. Aceita a de item vazio. */
        fun validEtag(value: String): Boolean {
            if (value.length !in 3..1024) return false
            if (value == "null_etag") return true
            if (value.startsWith('"') && value.endsWith('"')) return value.substring(1, value.lastIndex).all { it.code in 33..126 && it != '"' }
            return Regex("^[A-Za-z0-9+/]{27}=$").matches(value)
        }
    }
}
