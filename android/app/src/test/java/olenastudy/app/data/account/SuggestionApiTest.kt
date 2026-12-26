package olenastudy.app.data.account

import kotlinx.coroutines.runBlocking
import olenastudy.app.data.auth.*
import olenastudy.app.data.network.*
import org.junit.Assert.*
import org.junit.Test

class SuggestionApiTest {
    private val question = SuggestedQuestion("Porcentagem", "Quanto é 10% de 50?", "5")
    private fun api(vault: MemoryVault = MemoryVault(StoredSession("alice", null, "refresh")), answer: () -> HttpResponse): Pair<SuggestionApi, FakeTransport> {
        val transport = FakeTransport { request -> if (request.url.contains("securetoken")) ok(refreshBody("alice")) else answer() }
        val session = AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, transport), vault)
        runBlocking { session.restore() }
        return SuggestionApi(testConfig, transport, session) to transport
    }

    @Test fun `envia sugestao e relato no formato do servidor`() = runBlocking {
        val (api, transport) = api { ok("") }
        assertEquals(AccountResult.Ok(Unit), api.send(SuggestionDraft(SuggestionReason.Idea, "  Mais estradas ")))
        val sent = transport.requests.last()
        assertEquals("https://www.olenastudy.com.br/api/olena?action=suggestion", sent.url)
        assertEquals("""{"reason":"idea","text":"Mais estradas"}""", sent.body)
        assertEquals(AccountResult.Ok(Unit), api.send(SuggestionDraft(SuggestionReason.Answer, question = question)))
        assertEquals("""{"reason":"answer","text":"","question":{"subject":"Porcentagem","text":"Quanto é 10% de 50?","answer":"5"}}""", transport.requests.last().body)
    }

    @Test fun `incompleto ou sem conta nao sai para a rede`() = runBlocking {
        val (api, transport) = api { error("Não deve chamar a rede") }
        val before = transport.requests.size
        for (draft in listOf(SuggestionDraft(SuggestionReason.Idea, " a "), SuggestionDraft(SuggestionReason.Answer, "sem questão"), SuggestionDraft(SuggestionReason.Idea, "a".repeat(601))))
            assertEquals(AccountResult.Err(AccountFailure.InvalidResponse), api.send(draft))
        assertEquals(before, transport.requests.size)
        val (signedOut, _) = api(MemoryVault()) { error("Não deve chamar a rede") }
        assertEquals(AccountResult.Err(AccountFailure.NotSignedIn), signedOut.send(SuggestionDraft(SuggestionReason.Idea, "Mais estradas")))
    }

    @Test fun `falha do servidor nunca vira sucesso`() = runBlocking {
        for ((status, failure) in mapOf(429 to AccountFailure.RateLimited, 503 to AccountFailure.Server, 400 to AccountFailure.InvalidResponse)) {
            val (api, _) = api { ok("").copy(status = status) }
            assertEquals(AccountResult.Err(failure), api.send(SuggestionDraft(SuggestionReason.Idea, "Mais estradas")))
        }
    }

    @Test fun `os motivos sao os mesmos do servidor`() {
        val source = java.io.File("../../src/backend/suggestion-handler.ts").readText().substringAfter("SUGGESTION_REASONS = {").substringBefore("}")
        assertEquals(Regex("(\\w+): \"").findAll(source).map { it.groupValues[1] }.toList(), SuggestionReason.entries.map { it.id })
    }
}
