package olenastudy.app.data.account

import kotlinx.serialization.json.*
import olenastudy.app.data.auth.*
import olenastudy.app.data.network.*

/** Resposta da Olena: o texto do modelo ou a mensagem para mostrar. */
sealed interface OlenaReply {
    data class Ok(val answer: String) : OlenaReply
    data class Failed(val message: String) : OlenaReply
}

/**
 * Pedidos de estudo à `/api/helena`. Só vai texto, nunca arquivo ou foto, e quem chama já pediu o consentimento.
 * A cota e os limites são os do servidor; o pedido não é repetido sozinho para não gastar duas vezes.
 */
class OlenaStudyApi(private val config: AccountConfig, private val transport: HttpTransport, private val session: AccountSessionManager, private val uses: android.content.SharedPreferences? = null) {
    private fun uid() = (session.state.value as? olenastudy.app.data.auth.AccountState.SignedIn)?.uid

    /** Quanto falta para a IA voltar para a conta aberta. */
    fun waitMillis(now: Long = System.currentTimeMillis()): Long =
        uid()?.let { id -> olenastudy.app.domain.plan.AiLimit.wait(uses?.getLong(id, 0L)?.takeIf { it > 0 }, now) } ?: 0L

    suspend fun ask(capability: String, prompt: String, sources: List<String>): OlenaReply {
        if (!config.isComplete) return OlenaReply.Failed("A Olena não está disponível nesta versão.")
        val wait = waitMillis()
        if (wait > 0) return OlenaReply.Failed(olenastudy.app.domain.plan.AiLimit.message(wait))
        val body = buildJsonObject {
            put("version", 1); put("capability", capability); put("prompt", prompt)
            putJsonArray("sources") {
                sources.forEachIndexed { index, text ->
                    addJsonObject { put("id", "s$index"); put("kind", "material"); put("title", "Parte ${index + 1}"); put("content", text) }
                }
            }
            putJsonObject("privacy") { put("consent", true); put("retention", "none") }
        }.toString()
        val result = session.withToken { token ->
            val began = System.currentTimeMillis()
            val reply = try {
                transport.execute(HttpRequest("POST", "${config.apiBase.trimEnd('/')}/api/helena",
                    headers = mapOf("Authorization" to "Bearer ${token.idToken}", "Origin" to config.origin, "Content-Type" to "application/json", "Accept" to "application/json"),
                    body = body, timeoutMs = 60_000))
            } catch (failure: NetworkException) {
                android.util.Log.i("Olena", "$capability falha=${failure.failure} ms=${System.currentTimeMillis() - began}")
                return@withToken AccountResult.Err(failure.toAccountFailure())
            }
            android.util.Log.i("Olena", "$capability status=${reply.status} ms=${System.currentTimeMillis() - began}")
            if (reply.status == 401) return@withToken AccountResult.Err(AccountFailure.SessionExpired)
            val value = runCatching { Json.parseToJsonElement(reply.body) as? JsonObject }.getOrNull()
            val answer = (value?.get("answer") as? JsonPrimitive)?.content
            val message = ((value?.get("error") as? JsonObject)?.get("message") as? JsonPrimitive)?.content
            AccountResult.Ok<OlenaReply>(
                if (reply.status in 200..299 && answer != null) {
                    // Só conta o que deu certo: falha não gasta a vez do dia.
                    uses?.edit()?.putLong(token.uid, System.currentTimeMillis())?.apply()
                    OlenaReply.Ok(answer)
                } else OlenaReply.Failed(message ?: "A Olena não respondeu agora. Tente de novo."),
            )
        }
        return when (result) {
            is AccountResult.Ok -> result.value
            is AccountResult.Err -> OlenaReply.Failed(
                if (result.failure == AccountFailure.NotSignedIn || result.failure == AccountFailure.SessionExpired) "Entre na sua conta para usar a Olena."
                else "Sem conexão com a Olena agora. Confira a internet e tente de novo.",
            )
        }
    }
}
