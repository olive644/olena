package olenastudy.app.data.account

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.*
import olenastudy.app.data.auth.*
import olenastudy.app.data.network.*

/** [event] marca os avisos de abertura e encerramento, que não são fala de ninguém. */
data class SupportMessage(val id: String, val text: String, val at: Long, val fromTeam: Boolean, val event: Boolean = false)
/** [closedAt] ausente é atendimento aberto. Encerrado não volta: o próximo começa do zero. */
data class SupportConversation(val id: String, val messages: List<SupportMessage>, val closedAt: Long? = null) {
    val closed: Boolean get() = closedAt != null
}
data class SupportFeed(val conversation: SupportConversation?, val discordAvailable: Boolean, val deliveryPending: Boolean)

/** O histórico vem da conta no servidor. Não grava rascunhos ou mensagens em disco. */
class SupportApi(private val config: AccountConfig, private val transport: HttpTransport, private val session: AccountSessionManager) {
    suspend fun read(): AccountResult<SupportFeed> = request(null)

    /** Abre um atendimento novo, também depois de um encerrado, e avisa a equipe no Discord. */
    suspend fun open(): AccountResult<SupportFeed> = request(operation("open"))

    suspend fun close(): AccountResult<SupportFeed> = request(operation("close"))

    /** O servidor exige que o corpo de operação tenha só este campo. */
    private fun operation(name: String) = buildJsonObject { put("operation", name) }.toString()

    suspend fun send(text: String, requestId: String): AccountResult<SupportFeed> {
        if (text.isBlank() || text.length > 2000 || !Regex("^[a-f0-9-]{36}$").matches(requestId)) return AccountResult.Err(AccountFailure.InvalidResponse)
        return request(buildJsonObject { put("text", text.trim()); put("requestId", requestId); put("discordConsent", true) }.toString())
    }

    private suspend fun request(body: String?): AccountResult<SupportFeed> {
        if (!config.isComplete) return AccountResult.Err(AccountFailure.NotConfigured)
        val expectedUid = (session.state.value as? AccountState.SignedIn)?.uid ?: return AccountResult.Err(AccountFailure.NotSignedIn)
        return session.withToken { token ->
            if (token.uid != expectedUid) return@withToken AccountResult.Err(AccountFailure.AccountChanged)
            val response = try {
                transport.execute(HttpRequest(
                    method = if (body == null) "GET" else "POST", url = "${config.apiBase.trimEnd('/')}/api/olena?action=support",
                    headers = mapOf("Authorization" to "Bearer ${token.idToken}", "Origin" to config.origin, "Content-Type" to "application/json"), body = body,
                ))
            } catch (failure: NetworkException) { return@withToken AccountResult.Err(failure.toAccountFailure()) }
            when (response.status) {
                401 -> AccountResult.Err(AccountFailure.SessionExpired)
                403 -> AccountResult.Err(AccountFailure.Forbidden)
                409 -> AccountResult.Err(AccountFailure.Conflict)
                429 -> AccountResult.Err(AccountFailure.RateLimited)
                in 500..599 -> AccountResult.Err(AccountFailure.Server)
                in 200..299 -> parseSupportFeed(response.body)?.let { AccountResult.Ok(it) } ?: AccountResult.Err(AccountFailure.InvalidResponse)
                else -> AccountResult.Err(AccountFailure.InvalidResponse)
            }
        }
    }
}

internal fun parseSupportFeed(body: String): SupportFeed? {
    try {
        val feed = Json.parseToJsonElement(body) as? JsonObject ?: return null
        if ((feed["staff"] as? JsonPrimitive)?.booleanOrNull == null) return null
        fun flag(key: String): Boolean? = if (key !in feed) false else (feed[key] as? JsonPrimitive)?.booleanOrNull
        val available = flag("discordAvailable") ?: return null
        val pending = flag("deliveryPending") ?: return null
        val ticket = feed["ticket"]?.let { value ->
            val record = value as? JsonObject ?: return null
            val id = (record["id"] as? JsonPrimitive)?.contentOrNull?.takeIf { Regex("^[a-f0-9]{64}$").matches(it) } ?: return null
            val messages = record["messages"] as? JsonArray ?: return null
            if (messages.size > 100) return null
            val closedAt = record["closedAt"]?.let { closed ->
                (closed as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull?.takeIf { it >= 0 } ?: return null
            }
            SupportConversation(id, messages.map { item ->
                val message = item as? JsonObject ?: return null
                val messageId = (message["id"] as? JsonPrimitive)?.contentOrNull?.takeIf { Regex("^[a-f0-9-]{36}$").matches(it) } ?: return null
                val text = (message["text"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() && it.length <= 2000 } ?: return null
                val at = (message["at"] as? JsonPrimitive)?.longOrNull?.takeIf { it >= 0 } ?: return null
                val from = (message["from"] as? JsonPrimitive)?.contentOrNull?.takeIf { it == "user" || it == "team" } ?: return null
                SupportMessage(messageId, text, at, from == "team", "event" in message)
            }, closedAt)
        }
        return SupportFeed(ticket, available, pending)
    } catch (_: SerializationException) { return null }
}
