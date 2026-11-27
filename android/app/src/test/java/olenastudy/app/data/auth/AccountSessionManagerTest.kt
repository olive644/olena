package olenastudy.app.data.auth

import kotlinx.coroutines.runBlocking
import olenastudy.app.data.network.NetworkFailure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountSessionManagerTest {
    private var now = 1_000_000L

    private fun manager(vault: MemoryVault, transport: FakeTransport, config: AccountConfig = testConfig) =
        AccountSessionManager(config, FirebaseAuthApi(config, transport) { now }, vault) { now }

    private fun failure(result: AccountResult<*>) = (result as AccountResult.Err).failure

    private fun signedIn(uid: String = "uid1") = StoredSession(uid, "ana@example.com", "refresh-1")

    @Test fun `antes de restaurar o estado e Restoring e nao SignedOut`() {
        val manager = manager(MemoryVault(), FakeTransport { error("sem rede") })
        assertEquals(AccountState.Restoring, manager.state.value)
    }

    @Test fun `sem as chaves do Firebase restaura como sem conta e nao toca na rede`() = runBlocking {
        val transport = FakeTransport { error("sem rede") }
        val manager = manager(MemoryVault(signedIn()), transport, AccountConfig.Missing)
        manager.restore()
        assertEquals(AccountState.SignedOut, manager.state.value)
        assertEquals(AccountFailure.NotConfigured, failure(manager.signIn("a@b.c", "x")))
        assertTrue(transport.requests.isEmpty())
    }

    @Test fun `cofre vazio restaura como sem conta`() = runBlocking {
        val manager = manager(MemoryVault(), FakeTransport { error("sem rede") })
        manager.restore()
        assertEquals(AccountState.SignedOut, manager.state.value)
    }

    @Test fun `restaurar renova o token e guarda o refresh novo`() = runBlocking {
        val vault = MemoryVault(signedIn())
        val manager = manager(vault, FakeTransport { ok(refreshBody("uid1", refresh = "refresh-2")) })
        manager.restore()
        assertEquals(AccountState.SignedIn("uid1", "ana@example.com"), manager.state.value)
        assertEquals("refresh-2", vault.saved!!.refreshToken)
    }

    @Test fun `sem rede ao restaurar a conta continua entrada e so os dados falham`() = runBlocking {
        val vault = MemoryVault(signedIn())
        val manager = manager(vault, FakeTransport { NetworkFailure.Offline })
        manager.restore()
        assertEquals(AccountState.SignedIn("uid1", "ana@example.com"), manager.state.value)
        assertEquals(0, vault.clears)
        val result = manager.withToken { AccountResult.Ok("nao chega aqui") }
        assertEquals(AccountFailure.Offline, failure(result))
    }

    @Test fun `refresh revogado ao restaurar apaga a sessao`() = runBlocking {
        val vault = MemoryVault(signedIn())
        val manager = manager(vault, FakeTransport { firebaseError("TOKEN_EXPIRED") })
        manager.restore()
        assertEquals(AccountState.SignedOut, manager.state.value)
        assertNull(vault.saved)
    }

    @Test fun `conta desativada apaga a sessao`() = runBlocking {
        val vault = MemoryVault(signedIn())
        val manager = manager(vault, FakeTransport { firebaseError("USER_DISABLED") })
        manager.restore()
        assertEquals(AccountState.SignedOut, manager.state.value)
        assertNull(vault.saved)
    }

    @Test fun `refresh de outra conta e recusado e nao mistura contas`() = runBlocking {
        val vault = MemoryVault(signedIn("uid1"))
        val manager = manager(vault, FakeTransport { ok(refreshBody("uid2")) })
        manager.restore()
        assertEquals(AccountState.SignedOut, manager.state.value)
        assertNull(vault.saved)
    }

    @Test fun `entrar guarda so o refresh token e muda o estado`() = runBlocking {
        val vault = MemoryVault()
        val manager = manager(vault, FakeTransport { ok(signInBody("uid1")) })
        manager.restore()
        val result = manager.signIn("  ana@example.com ", "segredo") as AccountResult.Ok
        assertEquals(AccountState.SignedIn("uid1", "ana@example.com"), result.value)
        assertEquals("refresh-1", vault.saved!!.refreshToken)
        assertEquals("uid1", vault.saved!!.uid)
    }

    @Test fun `entrar com campos vazios nao chama a rede`() = runBlocking {
        val transport = FakeTransport { error("sem rede") }
        val manager = manager(MemoryVault(), transport)
        manager.restore()
        assertEquals(AccountFailure.InvalidCredentials, failure(manager.signIn("", "x")))
        assertEquals(AccountFailure.InvalidCredentials, failure(manager.signIn("a@b.c", "")))
        assertTrue(transport.requests.isEmpty())
    }

    @Test fun `senha errada nao muda a conta ativa nem o cofre`() = runBlocking {
        val vault = MemoryVault(signedIn("uid1"))
        val transport = FakeTransport { request ->
            if (request.url.contains("signInWithPassword")) firebaseError("INVALID_LOGIN_CREDENTIALS") else ok(refreshBody("uid1"))
        }
        val manager = manager(vault, transport)
        manager.restore()
        assertEquals(AccountFailure.InvalidCredentials, failure(manager.signIn("a@b.c", "errada")))
        assertEquals(AccountState.SignedIn("uid1", "ana@example.com"), manager.state.value)
        assertEquals("uid1", vault.saved!!.uid)
    }

    @Test fun `sair apaga o cofre e o estado`() = runBlocking {
        val vault = MemoryVault(signedIn())
        val manager = manager(vault, FakeTransport { ok(refreshBody("uid1")) })
        manager.restore()
        manager.signOut()
        assertEquals(AccountState.SignedOut, manager.state.value)
        assertNull(vault.saved)
        assertEquals(AccountFailure.NotSignedIn, failure(manager.withToken { AccountResult.Ok(1) }))
    }

    @Test fun `token valido e reaproveitado e vencendo em menos de um minuto e renovado`() = runBlocking {
        val transport = FakeTransport { ok(refreshBody("uid1", seconds = 3600)) }
        val manager = manager(MemoryVault(signedIn()), transport)
        manager.restore()
        assertEquals(1, transport.requests.size)
        manager.withToken { AccountResult.Ok(1) }
        manager.withToken { AccountResult.Ok(2) }
        assertEquals("o token ainda vale: sem nova renovação", 1, transport.requests.size)
        now += 3_600_000L - 30_000L
        manager.withToken { AccountResult.Ok(3) }
        assertEquals("faltam 30 s: renova antes de usar", 2, transport.requests.size)
    }

    @Test fun `401 do servidor renova uma vez e tenta de novo`() = runBlocking {
        val transport = FakeTransport { ok(refreshBody("uid1")) }
        val manager = manager(MemoryVault(signedIn()), transport)
        manager.restore()
        var calls = 0
        val result = manager.withToken {
            calls++
            if (calls == 1) AccountResult.Err(AccountFailure.SessionExpired) else AccountResult.Ok("depois")
        }
        assertEquals(AccountResult.Ok("depois"), result)
        assertEquals(2, calls)
        assertEquals("restore + renovação forçada", 2, transport.requests.size)
    }

    @Test fun `401 depois de renovar encerra a sessao`() = runBlocking {
        val vault = MemoryVault(signedIn())
        val manager = manager(vault, FakeTransport { ok(refreshBody("uid1")) })
        manager.restore()
        val result = manager.withToken<String> { AccountResult.Err(AccountFailure.SessionExpired) }
        assertEquals(AccountFailure.SessionExpired, failure(result))
        assertEquals(AccountState.SignedOut, manager.state.value)
        assertNull(vault.saved)
    }

    @Test fun `se a conta muda durante a chamada o resultado nao e entregue`() = runBlocking {
        val manager = manager(MemoryVault(signedIn()), FakeTransport { ok(refreshBody("uid1")) })
        manager.restore()
        val result = manager.withToken {
            manager.signOut()
            AccountResult.Ok("dados da conta antiga")
        }
        assertEquals(AccountFailure.AccountChanged, failure(result))
    }

    @Test fun `o token entregue pertence a conta ativa`() = runBlocking {
        val manager = manager(MemoryVault(signedIn("uid1")), FakeTransport { ok(refreshBody("uid1")) })
        manager.restore()
        var seen: String? = null
        manager.withToken {
            seen = it.uid
            AccountResult.Ok(Unit)
        }
        assertEquals("uid1", seen)
    }
}
