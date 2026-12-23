package olenastudy.app.data.auth

import kotlinx.coroutines.runBlocking
import olenastudy.app.data.account.AccountAccessApi
import olenastudy.app.data.account.DiscordAttempt
import olenastudy.app.data.account.DiscordAttempts
import olenastudy.app.data.network.HttpRequest
import olenastudy.app.data.network.HttpResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountAccessTest {
    private val attempts = object : DiscordAttempts {
        var saved: DiscordAttempt? = null
        override fun save(attempt: DiscordAttempt) { saved = attempt }
        override fun take() = saved.also { saved = null }
    }

    private fun setup(handler: (HttpRequest) -> HttpResponse): Triple<AccountAccessApi, AccountSessionManager, FakeTransport> {
        val transport = FakeTransport(handler)
        val auth = FirebaseAuthApi(testConfig, transport) { 1_000_000L }
        val session = AccountSessionManager(testConfig, auth, MemoryVault(StoredSession("uid1", "ana@example.com", "refresh-1"))) { 1_000_000L }
        return Triple(AccountAccessApi(testConfig, transport, session, auth, attempts) { ByteArray(32) { 1 } }, session, transport)
    }

    @Test fun `excluir apaga o arroba, os estudos e a conta, nessa ordem`() = runBlocking {
        val (access, session, transport) = setup { if ("securetoken" in it.url) ok(refreshBody("uid1")) else ok("{}") }
        session.restore()
        assertTrue(access.deleteAccount() is AccountResult.Ok)
        val calls = transport.requests.drop(1).map { it.method + " " + it.url.substringBefore('?') }
        assertEquals(
            listOf(
                "DELETE https://www.olenastudy.com.br/api/profile-handle",
                "DELETE https://demo-default-rtdb.firebaseio.com/users/uid1.json",
                "POST https://identitytoolkit.googleapis.com/v1/accounts:delete",
                "POST https://www.olenastudy.com.br/api/olena",
            ),
            calls,
        )
    }

    @Test fun `falha ao apagar os estudos mantem a conta`() = runBlocking {
        val (access, session, transport) = setup {
            when {
                "securetoken" in it.url -> ok(refreshBody("uid1"))
                "firebaseio" in it.url -> HttpResponse(500, "{}")
                else -> ok("{}")
            }
        }
        session.restore()
        assertTrue(access.deleteAccount() is AccountResult.Err)
        assertTrue(transport.requests.none { "accounts:delete" in it.url })
    }

    @Test fun `volta do Discord sem pedido em andamento nao toca na rede`() = runBlocking {
        val (access, _, transport) = setup { ok("{}") }
        assertTrue(access.finishDiscord("c".repeat(43)) is AccountResult.Err)
        assertTrue(transport.requests.isEmpty())
    }

    @Test fun `codigo malformado de outro app nao gasta o pedido em andamento`() = runBlocking {
        val (access, _, transport) = setup { ok("{}") }
        attempts.saved = DiscordAttempt("segredo", link = false, expectedUid = null)
        for (code in listOf("x", "c".repeat(42) + "&", "c".repeat(44))) assertTrue(access.finishDiscord(code) is AccountResult.Err)
        assertTrue(attempts.saved != null)
        assertTrue(transport.requests.isEmpty())
    }

    @Test fun `pedido de login do Discord vence em quinze minutos`() {
        val fresh = olenastudy.app.data.account.PreferencesDiscordAttempts
        assertTrue(fresh.isFresh(60_000))
        assertTrue(!fresh.isFresh(16 * 60_000L))
        assertTrue(!fresh.isFresh(-1))
    }

    @Test fun `endereco que nao e o do Discord e recusado`() = runBlocking {
        val (access, _, _) = setup { ok("""{"url":"https://evil.example/oauth2/authorize"}""") }
        assertTrue(access.startDiscord(link = false) is AccountResult.Err)
        assertNull(attempts.saved)
    }
}
