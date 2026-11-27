package olenastudy.app.data.account

import kotlinx.coroutines.runBlocking
import olenastudy.app.data.auth.*
import olenastudy.app.data.network.*
import org.junit.Assert.*
import org.junit.Test

class ProfileHandleApiTest {
    private suspend fun client(response: Any): Pair<ProfileHandleApi, FakeTransport> {
        val transport = FakeTransport { request -> if (request.url.contains("securetoken")) ok(refreshBody("owner")) else response }
        val session = AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, transport), MemoryVault(StoredSession("owner", null, "example-refresh")))
        session.restore()
        transport.requests.clear()
        return ProfileHandleApi(testConfig, transport, session) to transport
    }

    @Test fun `ler nao reserva nem muda um nome`() = runBlocking {
        val (api, transport) = client(ok("""{"username":"example","creks":false}"""))
        assertEquals(HandleReply.Claimed("example", false), (api.read() as AccountResult.Ok).value)
        val request = transport.requests.single()
        assertEquals("GET", request.method)
        assertNull(request.body)
        assertEquals(testConfig.origin, request.headers["Origin"])
        assertTrue(request.headers.getValue("Authorization").startsWith("Bearer "))
    }

    @Test fun `reserva envia somente o nome normalizado`() = runBlocking {
        val (api, transport) = client(ok("""{"username":"example.1","creks":false}"""))
        assertEquals(HandleReply.Claimed("example.1", false), (api.reserve(" Example.1 ") as AccountResult.Ok).value)
        assertEquals("POST", transport.requests.single().method)
        assertEquals("""{"username":"example.1"}""", transport.requests.single().body)
    }

    @Test fun `nome em uso e resultado explicito sem fingir sucesso`() = runBlocking {
        val (api, transport) = client(HttpResponse(409, "{}"))
        assertEquals(HandleReply.Unavailable, (api.reserve("example") as AccountResult.Ok).value)
        assertEquals(1, transport.requests.size)
    }

    @Test fun `falha de rede em reserva nao repete envio`() = runBlocking {
        val (api, transport) = client(NetworkFailure.Timeout)
        assertEquals(AccountFailure.Timeout, (api.reserve("example") as AccountResult.Err).failure)
        assertEquals(1, transport.requests.size)
    }

    @Test fun `nome invalido nao chega ao servidor`() = runBlocking {
        val (api, transport) = client(ok("{}"))
        assertEquals(AccountFailure.InvalidResponse, (api.reserve("not/allowed") as AccountResult.Err).failure)
        assertTrue(transport.requests.isEmpty())
    }

    @Test fun `resposta invalida ou de outro nome e recusada`() = runBlocking {
        for (body in listOf("{}", "[]", "invalid", """{"username":"other","creks":false}""", """{"username":"example","creks":"false"}""")) {
            val (api, _) = client(ok(body))
            assertEquals(body, AccountFailure.InvalidResponse, (api.reserve("example") as AccountResult.Err).failure)
        }
    }
}
