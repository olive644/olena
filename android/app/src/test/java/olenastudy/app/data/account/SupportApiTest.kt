package olenastudy.app.data.account

import kotlinx.coroutines.runBlocking
import olenastudy.app.data.auth.*
import olenastudy.app.data.network.*
import org.junit.Assert.*
import org.junit.Test

class SupportApiTest {
    private val ticket = "a".repeat(64)
    private val response = """{"staff":false,"discordAvailable":true,"deliveryPending":true,"ticket":{"id":"$ticket","updatedAt":1,"messages":[{"id":"12345678-1234-1234-1234-123456789abc","from":"team","text":"Resolvido!","at":1}]}}"""

    @Test fun `le resposta da equipe e aviso de entrega pendente`() {
        val feed = parseSupportFeed(response)!!
        assertTrue(feed.discordAvailable)
        assertTrue(feed.deliveryPending)
        assertTrue(feed.conversation!!.messages.single().fromTeam)
        assertEquals("Resolvido!", feed.conversation.messages.single().text)
        assertNull(parseSupportFeed(response.replace("\"team\"", "\"admin\"")))
        assertNull(parseSupportFeed(response.replace("\"deliveryPending\":true", "\"deliveryPending\":\"yes\"")))
        assertNull(parseSupportFeed(response.replace("Resolvido!", "x".repeat(2001))))
    }

    @Test fun `envia consentimento e idempotencia com token apenas no cabecalho`() = runBlocking {
        val transport = FakeTransport { request -> if (request.url.contains("securetoken")) ok(refreshBody("alice")) else ok(response) }
        val session = AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, transport), MemoryVault(StoredSession("alice", null, "refresh")))
        session.restore()
        val api = SupportApi(testConfig, transport, session)
        assertTrue(api.send("Preciso de ajuda", "12345678-1234-1234-1234-123456789abc", true) is AccountResult.Ok)
        val sent = transport.requests.last()
        assertEquals("https://www.olenastudy.com.br/api/olena?action=support", sent.url)
        assertEquals("Bearer ${fakeIdToken("alice")}", sent.headers["Authorization"])
        assertTrue(sent.body!!.contains("\"discordConsent\":true"))
        assertTrue(sent.body.contains("\"requestId\""))
        assertFalse(sent.body.contains(fakeIdToken("alice")))
        assertFalse(sent.url.contains(fakeIdToken("alice")))
    }

    @Test fun `sem conta nao consulta conversa e mensagem invalida nao sai para rede`() = runBlocking {
        val transport = FakeTransport { error("Não deve chamar a rede") }
        val session = AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, transport), MemoryVault())
        session.restore()
        val api = SupportApi(testConfig, transport, session)
        assertEquals(AccountResult.Err(AccountFailure.NotSignedIn), api.read())
        assertEquals(AccountResult.Err(AccountFailure.InvalidResponse), api.send(" ", "bad", true))
        assertTrue(transport.requests.isEmpty())
    }
}
