package olenastudy.app.data.auth

import kotlinx.coroutines.runBlocking
import olenastudy.app.data.network.NetworkFailure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirebaseAuthApiTest {
    private fun api(transport: FakeTransport, config: AccountConfig = testConfig, now: Long = 1_000_000L) = FirebaseAuthApi(config, transport) { now }

    private fun failure(result: AccountResult<*>) = (result as AccountResult.Err).failure

    @Test fun `entrar com senha devolve a conta e o prazo do token`() = runBlocking {
        val transport = FakeTransport { ok(signInBody("uid1")) }
        val result = api(transport).signInWithPassword("ana@example.com", "segredo") as AccountResult.Ok
        assertEquals("uid1", result.value.uid)
        assertEquals("ana@example.com", result.value.email)
        assertEquals(1_000_000L + 3_600_000L, result.value.expiresAtMs)
        val request = transport.requests.single()
        assertEquals("POST", request.method)
        assertTrue(request.url.startsWith("https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=test-key"))
        assertTrue(request.body!!.contains("\"returnSecureToken\":true"))
    }

    @Test fun `sem as chaves do Firebase nada vai para a rede`() = runBlocking {
        val transport = FakeTransport { error("não deveria chamar a rede") }
        assertEquals(AccountFailure.NotConfigured, failure(api(transport, AccountConfig.Missing).signInWithPassword("a@b.c", "x")))
        assertEquals(AccountFailure.NotConfigured, failure(api(transport, AccountConfig.Missing).refresh("r")))
        assertTrue(transport.requests.isEmpty())
    }

    @Test fun `senha errada e e-mail inexistente dao o mesmo erro`() = runBlocking {
        for (code in listOf("INVALID_LOGIN_CREDENTIALS", "INVALID_PASSWORD", "EMAIL_NOT_FOUND", "INVALID_EMAIL")) {
            val result = api(FakeTransport { firebaseError(code) }).signInWithPassword("a@b.c", "x")
            assertEquals(code, AccountFailure.InvalidCredentials, failure(result))
        }
    }

    @Test fun `erros do Firebase viram falhas do app sem repassar o texto do servidor`() = runBlocking {
        assertEquals(AccountFailure.TooManyAttempts, failure(api(FakeTransport { firebaseError("TOO_MANY_ATTEMPTS_TRY_LATER : Try later.") }).signInWithPassword("a@b.c", "x")))
        assertEquals(AccountFailure.AccountDisabled, failure(api(FakeTransport { firebaseError("USER_DISABLED") }).signInWithPassword("a@b.c", "x")))
        assertEquals(AccountFailure.Server, failure(api(FakeTransport { firebaseError("BACKEND_ERROR", 503) }).signInWithPassword("a@b.c", "x")))
        assertEquals(AccountFailure.InvalidResponse, failure(api(FakeTransport { firebaseError("ALGO_NOVO") }).signInWithPassword("a@b.c", "x")))
    }

    @Test fun `falhas de rede viram offline, tempo esgotado e inseguro`() = runBlocking {
        assertEquals(AccountFailure.Offline, failure(api(FakeTransport { NetworkFailure.Offline }).signInWithPassword("a@b.c", "x")))
        assertEquals(AccountFailure.Timeout, failure(api(FakeTransport { NetworkFailure.Timeout }).signInWithPassword("a@b.c", "x")))
        assertEquals(AccountFailure.Insecure, failure(api(FakeTransport { NetworkFailure.Insecure }).signInWithPassword("a@b.c", "x")))
    }

    @Test fun `conta anonima nao entra`() = runBlocking {
        val result = api(FakeTransport { ok(signInBody("uid1", provider = "anonymous")) }).signInWithPassword("a@b.c", "x")
        assertEquals(AccountFailure.InvalidResponse, failure(result))
        val refreshed = api(FakeTransport { ok(refreshBody("uid1").replace(fakeIdToken("uid1"), fakeIdToken("uid1", "anonymous"))) }).refresh("r")
        assertEquals(AccountFailure.SessionExpired, failure(refreshed))
    }

    @Test fun `uid da resposta diferente do uid do token e recusado`() = runBlocking {
        val body = signInBody("uid1").replace("\"localId\":\"uid1\"", "\"localId\":\"outro\"")
        assertEquals(AccountFailure.InvalidResponse, failure(api(FakeTransport { ok(body) }).signInWithPassword("a@b.c", "x")))
    }

    @Test fun `resposta incompleta ou nao JSON e recusada`() = runBlocking {
        assertEquals(AccountFailure.InvalidResponse, failure(api(FakeTransport { ok("{}") }).signInWithPassword("a@b.c", "x")))
        assertEquals(AccountFailure.InvalidResponse, failure(api(FakeTransport { ok("<html>") }).signInWithPassword("a@b.c", "x")))
        assertEquals(AccountFailure.InvalidResponse, failure(api(FakeTransport { ok(signInBody("uid1", seconds = 0)) }).signInWithPassword("a@b.c", "x")))
    }

    @Test fun `renovar usa o formulario do Secure Token e le os campos em snake case`() = runBlocking {
        val transport = FakeTransport { ok(refreshBody("uid1", refresh = "refresh-2")) }
        val result = api(transport).refresh("refresh-1") as AccountResult.Ok
        assertEquals("refresh-2", result.value.refreshToken)
        assertNull(result.value.email)
        val request = transport.requests.single()
        assertTrue(request.url.startsWith("https://securetoken.googleapis.com/v1/token?key=test-key"))
        assertEquals("grant_type=refresh_token&refresh_token=refresh-1", request.body)
        assertEquals("application/x-www-form-urlencoded", request.headers["Content-Type"])
    }

    @Test fun `refresh revogado ou conta removida encerra a sessao`() = runBlocking {
        for (code in listOf("TOKEN_EXPIRED", "INVALID_REFRESH_TOKEN", "USER_NOT_FOUND")) {
            assertEquals(code, AccountFailure.SessionExpired, failure(api(FakeTransport { firebaseError(code) }).refresh("r")))
        }
        assertEquals(AccountFailure.AccountDisabled, failure(api(FakeTransport { firebaseError("USER_DISABLED") }).refresh("r")))
    }

    @Test fun `token e tokens nao aparecem no toString`() {
        assertFalse(AccountToken("uid1", "segredo").toString().contains("segredo"))
        assertFalse(StoredSession("uid1", null, "segredo").toString().contains("segredo"))
        assertFalse(AuthTokens("uid1", null, "idsegredo", "refsegredo", 0).toString().contains("segredo"))
    }

    @Test fun `claims leem uid, anonimo e validade`() {
        val claims = JwtClaims.parse(fakeIdToken("uid9"))!!
        assertEquals("uid9", claims.uid)
        assertFalse(claims.anonymous)
        assertEquals(4102444800L, claims.expiresAtSeconds)
        assertTrue(JwtClaims.parse(fakeIdToken("uid9", "anonymous"))!!.anonymous)
        assertNull(JwtClaims.parse("nao-e-jwt"))
        assertNull(JwtClaims.parse("a.b.c"))
    }
}
