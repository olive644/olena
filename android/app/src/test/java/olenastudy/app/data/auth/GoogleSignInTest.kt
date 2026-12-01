package olenastudy.app.data.auth

import java.util.Base64
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.*
import org.junit.Test

class GoogleSignInTest {
    private fun googleToken(aud: String = "client", nonce: String = "nonce", issuer: String = "https://accounts.google.com"): String {
        fun part(value: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray())
        return part("{}") + "." + part("""{"aud":"$aud","nonce":"$nonce","iss":"$issuer"}""") + ".signature"
    }

    @Test fun `resposta Google precisa pertencer ao pedido atual`() {
        assertTrue(matchesGoogleRequest(googleToken(), "client", "nonce"))
        assertFalse(matchesGoogleRequest(googleToken(aud = "other"), "client", "nonce"))
        assertFalse(matchesGoogleRequest(googleToken(nonce = "old"), "client", "nonce"))
        assertFalse(matchesGoogleRequest(googleToken(issuer = "https://example.org"), "client", "nonce"))
        assertFalse(matchesGoogleRequest("broken", "client", "nonce"))
        assertFalse(matchesGoogleRequest("a.!bad!.c", "client", "nonce"))
        assertFalse(GoogleSignInResult.Token("example-private-token").toString().contains("example-private-token"))
    }

    @Test fun `credencial Google vai ao Firebase sem senha e sem vincular outra conta`() = runBlocking {
        val transport = FakeTransport { ok(signInBody("uid1", provider = "google.com")) }
        val result = FirebaseAuthApi(testConfig, transport).signInWithGoogle("example+token/=") as AccountResult.Ok
        assertEquals("uid1", result.value.uid)
        val request = transport.requests.single()
        assertTrue(request.url.contains("accounts:signInWithIdp?key="))
        val payload = Json.parseToJsonElement(request.body!!).jsonObject
        assertEquals("id_token=example%2Btoken%2F%3D&providerId=google.com", payload.getValue("postBody").jsonPrimitive.content)
        assertEquals(testConfig.origin, payload.getValue("requestUri").jsonPrimitive.content)
        assertFalse(payload.containsKey("password"))
        assertFalse(payload.containsKey("idToken"))
    }

    @Test fun `sem configuracao ou sem credencial nenhuma rede e chamada`() = runBlocking {
        val transport = FakeTransport { error("rede inesperada") }
        assertEquals(AccountFailure.NotConfigured, (FirebaseAuthApi(AccountConfig.Missing, transport).signInWithGoogle("token") as AccountResult.Err).failure)
        assertEquals(AccountFailure.InvalidCredentials, (FirebaseAuthApi(testConfig, transport).signInWithGoogle("") as AccountResult.Err).failure)
        assertTrue(transport.requests.isEmpty())
    }

    @Test fun `Google guarda apenas refresh no cofre e restaura a mesma conta`() = runBlocking {
        val vault = MemoryVault()
        val transport = FakeTransport { request ->
            if (request.url.contains("signInWithIdp")) ok(signInBody("google1", provider = "google.com"))
            else ok(refreshBody("google1", refresh = "refresh-2"))
        }
        val manager = AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, transport), vault)
        assertEquals("google1", (manager.signInWithGoogle("example-google-token") as AccountResult.Ok).value.uid)
        assertEquals("refresh-1", vault.saved!!.refreshToken)
        val restored = AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, transport), vault)
        restored.restore()
        assertEquals("google1", (restored.state.value as AccountState.SignedIn).uid)
        assertEquals("refresh-2", vault.saved!!.refreshToken)
    }

    @Test fun `falha Google nao altera a conta anterior`() = runBlocking {
        val saved = StoredSession("previous", "example@example.com", "refresh-old")
        val vault = MemoryVault(saved)
        val transport = FakeTransport { firebaseError("INVALID_IDP_RESPONSE") }
        val manager = AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, transport), vault)
        assertTrue(manager.signInWithGoogle("invalid-example") is AccountResult.Err)
        assertEquals(saved, vault.saved)
    }
}
