package olenastudy.app.data.account

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountSessionManager
import olenastudy.app.data.auth.FakeTransport
import olenastudy.app.data.auth.FirebaseAuthApi
import olenastudy.app.data.auth.MemoryVault
import olenastudy.app.data.auth.StoredSession
import olenastudy.app.data.auth.ok
import olenastudy.app.data.auth.refreshBody
import olenastudy.app.data.auth.testConfig
import olenastudy.app.data.network.HttpRequest
import olenastudy.app.data.network.HttpResponse
import olenastudy.app.data.network.HttpTransport
import olenastudy.app.data.network.NetworkException
import olenastudy.app.data.network.NetworkFailure
import olenastudy.app.data.network.WorkspaceStreakTransport
import olenastudy.app.data.network.WorkspaceTestConnection
import org.junit.Assert.*
import org.junit.Test

class AccountWorkspaceStreakApiTest {
    private suspend fun session(uid: String = "uid1"): AccountSessionManager =
        AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, FakeTransport { ok(refreshBody(uid)) }), MemoryVault(StoredSession(uid, null, "synthetic-refresh"))).also { it.restore() }

    @Test fun `dedicated API keeps uid path authentication and projected string contract`() = runBlocking {
        var path: String? = null
        var query: String? = null
        var expectedToken: String? = null
        val activeSession = session()
        activeSession.withToken {
            expectedToken = java.net.URLEncoder.encode(it.idToken, "UTF-8")
            AccountResult.Ok(Unit)
        }
        val connection = WorkspaceTestConnection(JsonPrimitive("""{"notes":"discard","focusSessions":[]}""").toString().toByteArray())
        val transport = WorkspaceStreakTransport({ path = it.path; query = it.query; connection }, System::nanoTime)
        val result = AccountWorkspaceStreakApi(testConfig, activeSession, transport).read()
        assertEquals(AccountResult.Ok("""{"focusSessions":[]}"""), result)
        assertEquals("/users/uid1/stateV2/items/${AccountStateKeys.wire(AccountProfileStreaks.WORKSPACE_KEY)}.json", path)
        assertNotNull(expectedToken)
        assertEquals("auth=$expectedToken", query)
    }

    @Test fun `null and malformed REST remain different API outcomes`() = runBlocking {
        val session = session()
        for ((body, expected) in listOf(
            "null" to AccountResult.Ok(null),
            "{}" to AccountResult.Err(AccountFailure.InvalidResponse),
            "\"broken inner JSON\"" to AccountResult.Err(AccountFailure.InvalidResponse),
        )) {
            val transport = WorkspaceStreakTransport({ WorkspaceTestConnection(body.toByteArray()) }, System::nanoTime)
            assertEquals(expected, AccountWorkspaceStreakApi(testConfig, session, transport).read())
        }
    }

    @Test fun `oversize refusal is invalid response never an absent or empty history`() = runBlocking {
        val transport = object : HttpTransport {
            override suspend fun execute(request: HttpRequest): HttpResponse = throw NetworkException(NetworkFailure.TooLarge)
        }
        assertEquals(AccountResult.Err(AccountFailure.InvalidResponse), AccountWorkspaceStreakApi(testConfig, session(), transport).read())
    }

    @Test fun `permission denial is preserved instead of renewing or returning null`() = runBlocking {
        var calls = 0
        val transport = WorkspaceStreakTransport({ calls++; WorkspaceTestConnection("Permission denied".toByteArray(), 401) }, System::nanoTime)
        assertEquals(AccountResult.Err(AccountFailure.Forbidden), AccountWorkspaceStreakApi(testConfig, session(), transport).read())
        assertEquals(1, calls)
    }

    @Test fun `account change during read discards response and signed out never requests it`() = runBlocking {
        val session = session()
        var calls = 0
        val transport = object : HttpTransport {
            override suspend fun execute(request: HttpRequest): HttpResponse {
                calls++
                session.signOut()
                return HttpResponse(200, "null")
            }
        }
        val api = AccountWorkspaceStreakApi(testConfig, session, transport)
        assertEquals(AccountResult.Err(AccountFailure.AccountChanged), api.read())
        assertEquals(AccountResult.Err(AccountFailure.NotSignedIn), api.read())
        assertEquals(1, calls)
    }
}
