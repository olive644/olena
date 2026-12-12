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
        assertTrue(api.send("Preciso de ajuda", "12345678-1234-1234-1234-123456789abc") is AccountResult.Ok)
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
        assertEquals(AccountResult.Err(AccountFailure.InvalidResponse), api.send(" ", "bad"))
        assertEquals(AccountResult.Err(AccountFailure.NotSignedIn), api.close())
        assertTrue(transport.requests.isEmpty())
    }

    @Test fun `closedAt ausente e aberto, presente e encerrado, e valor invalido e recusado`() {
        assertFalse(parseSupportFeed(response)!!.conversation!!.closed)
        val closed = parseSupportFeed(response.replace("\"updatedAt\":1,", "\"updatedAt\":1,\"closedAt\":5,"))!!.conversation!!
        assertEquals(5L, closed.closedAt)
        assertEquals("o histórico continua", 1, closed.messages.size)
        for (bad in listOf("-1", "\"5\"", "true", "null")) {
            assertNull(bad, parseSupportFeed(response.replace("\"updatedAt\":1,", "\"updatedAt\":1,\"closedAt\":$bad,")))
        }
    }

    @Test fun `abrir e fechar mandam so a operacao e erros nao viram sucesso`() = runBlocking {
        var status = 200
        val transport = FakeTransport { request ->
            if (request.url.contains("securetoken")) ok(refreshBody("alice")) else ok(response).copy(status = status)
        }
        val session = AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, transport), MemoryVault(StoredSession("alice", null, "refresh")))
        session.restore()
        val api = SupportApi(testConfig, transport, session)
        assertTrue(api.open() is AccountResult.Ok)
        assertEquals("""{"operation":"open"}""", transport.requests.last().body)
        assertTrue(api.close() is AccountResult.Ok)
        assertEquals("""{"operation":"close"}""", transport.requests.last().body)
        assertEquals("POST", transport.requests.last().method)
        status = 409
        assertEquals(AccountResult.Err(AccountFailure.Conflict), api.send("oi", "12345678-1234-1234-1234-123456789abc"))
        status = 503
        assertEquals(AccountResult.Err(AccountFailure.Server), api.close())
    }

    @Test fun `falha de rede ao fechar e devolvida sem inventar estado`() = runBlocking {
        val transport = FakeTransport { request ->
            if (request.url.contains("securetoken")) ok(refreshBody("alice")) else throw NetworkException(NetworkFailure.Offline)
        }
        val session = AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, transport), MemoryVault(StoredSession("alice", null, "refresh")))
        session.restore()
        assertEquals(AccountResult.Err(AccountFailure.Offline), SupportApi(testConfig, transport, session).close())
    }

    @Test fun `resposta que chega depois da conta sair e descartada`() = runBlocking {
        lateinit var session: AccountSessionManager
        val transport = FakeTransport { request ->
            if (request.url.contains("securetoken")) ok(refreshBody("alice")) else {
                runBlocking { session.signOut() }
                ok(response)
            }
        }
        session = AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, transport), MemoryVault(StoredSession("alice", null, "refresh")))
        session.restore()
        assertEquals(AccountResult.Err(AccountFailure.AccountChanged), SupportApi(testConfig, transport, session).read())
    }
}
