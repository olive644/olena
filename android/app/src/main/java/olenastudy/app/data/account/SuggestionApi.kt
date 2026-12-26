package olenastudy.app.data.account

import kotlinx.serialization.json.*
import olenastudy.app.data.auth.*
import olenastudy.app.data.network.*

/** Os motivos que o servidor aceita. Só [Idea] vai sem questão, e só ela exige texto. */
enum class SuggestionReason(val id: String, val label: String) {
    Answer("answer", "A resposta está errada"),
    Text("text", "O texto está confuso"),
    Repeated("repeated", "Já vi esta pergunta"),
    Other("other", "Outro problema"),
    Idea("idea", "Tenho uma sugestão"),
}
data class SuggestedQuestion(val subject: String, val text: String, val answer: String)
data class SuggestionDraft(val reason: SuggestionReason, val text: String = "", val question: SuggestedQuestion? = null) {
    val ready: Boolean get() = if (reason == SuggestionReason.Idea) text.trim().length >= 3 else question != null

    companion object { const val MAX_TEXT = 600 }
}

/** Envia o relato de uma questão ou uma sugestão para a equipe no Discord, com o nome e o @ da conta. */
class SuggestionApi(private val config: AccountConfig, private val transport: HttpTransport, private val session: AccountSessionManager) {
    suspend fun send(draft: SuggestionDraft): AccountResult<Unit> {
        if (!draft.ready || draft.text.length > SuggestionDraft.MAX_TEXT) return AccountResult.Err(AccountFailure.InvalidResponse)
        if (!config.isComplete) return AccountResult.Err(AccountFailure.NotConfigured)
        val expectedUid = (session.state.value as? AccountState.SignedIn)?.uid ?: return AccountResult.Err(AccountFailure.NotSignedIn)
        val body = buildJsonObject {
            put("reason", draft.reason.id)
            put("text", draft.text.trim())
            draft.question?.let { question ->
                putJsonObject("question") {
                    put("subject", question.subject.take(120))
                    put("text", question.text.take(1000))
                    put("answer", question.answer.take(400))
                }
            }
        }.toString()
        return session.withToken { token ->
            if (token.uid != expectedUid) return@withToken AccountResult.Err(AccountFailure.AccountChanged)
            val response = try {
                transport.execute(HttpRequest(
                    method = "POST", url = "${config.apiBase.trimEnd('/')}/api/olena?action=suggestion",
                    headers = mapOf("Authorization" to "Bearer ${token.idToken}", "Origin" to config.origin, "Content-Type" to "application/json"), body = body,
                ))
            } catch (failure: NetworkException) { return@withToken AccountResult.Err(failure.toAccountFailure()) }
            when (response.status) {
                in 200..299 -> AccountResult.Ok(Unit)
                401 -> AccountResult.Err(AccountFailure.SessionExpired)
                403 -> AccountResult.Err(AccountFailure.Forbidden)
                429 -> AccountResult.Err(AccountFailure.RateLimited)
                in 500..599 -> AccountResult.Err(AccountFailure.Server)
                else -> AccountResult.Err(AccountFailure.InvalidResponse)
            }
        }
    }
}
