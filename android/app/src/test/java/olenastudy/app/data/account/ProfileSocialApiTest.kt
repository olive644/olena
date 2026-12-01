package olenastudy.app.data.account

import kotlinx.coroutines.runBlocking
import olenastudy.app.data.auth.AccountConfig
import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountSessionManager
import olenastudy.app.data.auth.AccountState
import olenastudy.app.data.auth.FakeTransport
import olenastudy.app.data.auth.FirebaseAuthApi
import olenastudy.app.data.auth.MemoryVault
import olenastudy.app.data.auth.StoredSession
import olenastudy.app.data.auth.fakeIdToken
import olenastudy.app.data.auth.ok
import olenastudy.app.data.auth.refreshBody
import olenastudy.app.data.auth.testConfig
import olenastudy.app.data.network.HttpResponse
import olenastudy.app.data.network.NetworkFailure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileSocialApiTest {
    private val self = """{"username":"eu","name":"Eu","photoUrl":"/profile-avatars/helena.webp","followers":0,"following":0,"followsYou":false,"followed":false,"shared":true}"""
    private val person = """{"username":"ana","name":"Ana","photoUrl":"/profile-avatars/alice.svg","followers":1,"following":1,"followsYou":true,"followed":false,"shared":true}"""
    private fun feed(more: String = "") = HttpResponse(200, """{"self":$self,"notifications":[]$more}""")

    /** Sessão já restaurada como uid1; a rede responde ao refresh e, para o resto, ao [social]. */
    private fun setup(config: AccountConfig = testConfig, social: (olenastudy.app.data.network.HttpRequest) -> Any): Pair<ProfileSocialApi, FakeTransport> {
        val transport = FakeTransport { request -> if (request.url.contains("securetoken")) ok(refreshBody("uid1")) else social(request) }
        val session = AccountSessionManager(config, FirebaseAuthApi(config, transport), MemoryVault(StoredSession("uid1", null, "refresh-1")))
        runBlocking { session.restore() }
        return ProfileSocialApi(config, transport, session) to transport
    }

    private fun failure(result: AccountResult<*>) = (result as AccountResult.Err).failure

    @Test fun `o feed vai ao servidor do site com Bearer e a origem aceita`() = runBlocking {
        val (api, transport) = setup { feed() }
        val result = api.feed() as AccountResult.Ok
        assertEquals("eu", result.value.self.username)
        val request = transport.requests.last()
        assertEquals("GET", request.method)
        assertEquals("https://www.olenastudy.com.br/api/profile-social?rewards=1", request.url)
        assertEquals("Bearer ${fakeIdToken("uid1")}", request.headers["Authorization"])
        assertEquals("https://www.olenastudy.com.br", request.headers["Origin"])
        assertFalse("GET não envia corpo", request.headers.containsKey("Content-Type"))
    }

    @Test fun `lista de seguidores pede os parametros do contrato`() = runBlocking {
        val (api, transport) = setup { feed(""","connections":{"kind":"followers","owner":"eu","people":[$person],"next":50}""") }
        val page = (api.connections("followers", "eu", 0) as AccountResult.Ok).value
        assertEquals(1, page.people.size)
        assertEquals(50, page.next)
        assertEquals("https://www.olenastudy.com.br/api/profile-social?username=eu&list=followers&offset=0&rewards=1", transport.requests.last().url)
    }

    @Test fun `lista de outro tipo ou de outro dono e descartada`() = runBlocking {
        val (api, _) = setup { feed(""","connections":{"kind":"following","owner":"eu","people":[]}""") }
        assertEquals(AccountFailure.InvalidResponse, failure(api.connections("followers", "eu")))
        assertEquals(AccountFailure.InvalidResponse, failure(api.connections("following", "outro")))
    }

    @Test fun `parametros fora do contrato nem saem do aparelho`() = runBlocking {
        val (api, transport) = setup { feed() }
        val before = transport.requests.size
        assertEquals(AccountFailure.InvalidResponse, failure(api.connections("amigos", "eu")))
        assertEquals(AccountFailure.InvalidResponse, failure(api.connections("followers", "eu", 1001)))
        assertEquals(AccountFailure.InvalidResponse, failure(api.connections("followers", "eu", -1)))
        assertEquals(AccountFailure.InvalidResponse, failure(api.search("a")))
        assertEquals(AccountFailure.InvalidResponse, failure(api.search("nome <script>")))
        assertEquals(before, transport.requests.size)
    }

    @Test fun `busca codifica o texto e devolve so os resultados`() = runBlocking {
        val (api, transport) = setup { feed(""","results":[$person]""") }
        val found = (api.search("  Ana Lima ") as AccountResult.Ok).value
        assertEquals(listOf("ana"), found.map { it.username })
        assertTrue(transport.requests.last().url.endsWith("search=ana+lima&rewards=1"))
    }

    @Test fun `seguir envia JSON e nunca repete numa falha de rede`() = runBlocking {
        var posts = 0
        val (api, transport) = setup {
            posts++
            NetworkFailure.Timeout
        }
        assertEquals(AccountFailure.Timeout, failure(api.act(ConnectionActionName.Follow, "ana")))
        assertEquals("ação não se repete", 1, posts)
        val request = transport.requests.last()
        assertEquals("POST", request.method)
        assertEquals("application/json", request.headers["Content-Type"])
        assertEquals("""{"action":"follow","username":"ana"}""", request.body)
    }

    @Test fun `leitura repete uma vez numa falha de rede`() = runBlocking {
        var gets = 0
        val (api, _) = setup {
            gets++
            if (gets == 1) NetworkFailure.Offline else feed()
        }
        assertTrue(api.feed() is AccountResult.Ok)
        assertEquals(2, gets)
        val (offline, _) = setup { NetworkFailure.Offline }
        assertEquals(AccountFailure.Offline, failure(offline.feed()))
    }

    @Test fun `status do servidor viram falhas do app`() = runBlocking {
        fun status(code: Int) = failure(runBlocking { setup { HttpResponse(code, """{"error":"texto do servidor"}""") }.first.feed() })
        assertEquals(AccountFailure.Forbidden, status(403))
        assertEquals(AccountFailure.NeedsHandle, status(409))
        assertEquals(AccountFailure.RateLimited, status(429))
        assertEquals(AccountFailure.Server, status(503))
        assertEquals(AccountFailure.InvalidResponse, status(404))
    }

    @Test fun `401 do servidor renova o login e tenta de novo uma vez`() = runBlocking {
        var calls = 0
        val (api, transport) = setup {
            calls++
            if (calls == 1) HttpResponse(401, """{"error":"Entre na conta."}""") else feed()
        }
        assertTrue(api.feed() is AccountResult.Ok)
        assertEquals(2, calls)
        assertEquals("restore e a renovação forçada", 2, transport.requests.count { it.url.contains("securetoken") })
    }

    @Test fun `401 repetido encerra a sessao em vez de insistir`() = runBlocking {
        val transport = FakeTransport { request -> if (request.url.contains("securetoken")) ok(refreshBody("uid1")) else HttpResponse(401, "{}") }
        val session = AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, transport), MemoryVault(StoredSession("uid1", null, "r")))
        session.restore()
        val api = ProfileSocialApi(testConfig, transport, session)
        assertEquals(AccountFailure.SessionExpired, failure(api.feed()))
        assertEquals(AccountState.SignedOut, session.state.value)
    }

    @Test fun `sem conta nada vai para a rede`() = runBlocking {
        val transport = FakeTransport { error("sem rede") }
        val session = AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, transport), MemoryVault())
        session.restore()
        assertEquals(AccountFailure.NotSignedIn, failure(ProfileSocialApi(testConfig, transport, session).feed()))
        assertTrue(transport.requests.isEmpty())
    }

    @Test fun `resposta que nao segue o contrato e descartada`() = runBlocking {
        val (api, _) = setup { HttpResponse(200, """{"self":{"username":"EU"}}""") }
        assertEquals(AccountFailure.InvalidResponse, failure(api.feed()))
    }
}
