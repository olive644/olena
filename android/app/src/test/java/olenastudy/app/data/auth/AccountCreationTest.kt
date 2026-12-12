package olenastudy.app.data.auth

import kotlinx.coroutines.runBlocking
import olenastudy.app.data.network.HttpResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cadastro: conta nova ganha nome e e-mail de confirmação; conta que já existe nunca é alterada. */
class AccountCreationTest {
    private fun manager(vault: MemoryVault, handler: (String) -> HttpResponse): Pair<AccountSessionManager, FakeTransport> {
        val transport = FakeTransport { handler(it.url.substringAfter("accounts:").substringBefore('?')) }
        return AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, transport), vault) to transport
    }

    private fun FakeTransport.calls() = requests.map { it.url.substringAfter("accounts:").substringBefore('?') }

    @Test fun newAccountGetsNameAndVerification() = runBlocking {
        val vault = MemoryVault()
        val (manager, transport) = manager(vault) { if (it == "signUp") ok(signInBody("novo")) else ok("{}") }
        val result = manager.createAccount(" ana@example.com ", "senha-longa", "Ana") as AccountResult.Ok
        assertTrue(result.value.newAccount)
        assertEquals("novo", vault.saved?.uid)
        assertEquals(listOf("signUp", "update", "sendOobCode"), transport.calls())
        assertTrue(transport.requests[1].body!!.contains("\"displayName\":\"Ana\""))
    }

    @Test fun existingAccountWithRightPasswordOnlySignsIn() = runBlocking {
        val vault = MemoryVault()
        val (manager, transport) = manager(vault) { if (it == "signUp") firebaseError("EMAIL_EXISTS") else ok(signInBody("antigo")) }
        val result = manager.createAccount("ana@example.com", "senha-longa", "Outro Nome") as AccountResult.Ok
        assertFalse(result.value.newAccount)
        assertEquals("antigo", result.value.uid)
        // Nem nome, nem e-mail de confirmação: só a tentativa de criar e a entrada.
        assertEquals(listOf("signUp", "signInWithPassword"), transport.calls())
    }

    @Test fun existingAccountWithWrongPasswordIsLeftAlone() = runBlocking {
        val vault = MemoryVault()
        val (manager, transport) = manager(vault) { firebaseError(if (it == "signUp") "EMAIL_EXISTS" else "INVALID_LOGIN_CREDENTIALS") }
        val result = manager.createAccount("ana@example.com", "senha-errada", "Outro Nome") as AccountResult.Err
        assertEquals(AccountFailure.EmailInUse, result.failure)
        assertNull(vault.saved)
        assertEquals(listOf("signUp", "signInWithPassword"), transport.calls())
    }

    @Test fun shortPasswordNeverReachesTheServer() = runBlocking {
        val (manager, transport) = manager(MemoryVault()) { ok("{}") }
        assertEquals(AccountFailure.WeakPassword, (manager.createAccount("ana@example.com", "1234567", "Ana") as AccountResult.Err).failure)
        assertTrue(transport.requests.isEmpty())
    }

    @Test fun passwordPolicyFromServerIsReported() = runBlocking {
        val (manager, _) = manager(MemoryVault()) { firebaseError("PASSWORD_DOES_NOT_MEET_REQUIREMENTS : falta número") }
        assertEquals(AccountFailure.WeakPassword, (manager.createAccount("ana@example.com", "senha-longa", "Ana") as AccountResult.Err).failure)
    }

    @Test fun googleTellsNewFromExisting() = runBlocking {
        val body = signInBody("g", provider = "google.com")
        val (fresh, _) = manager(MemoryVault()) { ok(body.dropLast(1) + ",\"isNewUser\":true}") }
        assertTrue((fresh.signInWithGoogle("token") as AccountResult.Ok).value.newAccount)
        val (old, _) = manager(MemoryVault()) { ok(body) }
        assertFalse((old.signInWithGoogle("token") as AccountResult.Ok).value.newAccount)
    }

    @Test fun resetDoesNotRevealWhoHasAccount() = runBlocking {
        val (manager, _) = manager(MemoryVault()) { firebaseError("EMAIL_NOT_FOUND") }
        assertTrue(manager.sendPasswordReset("ninguem@example.com") is AccountResult.Ok)
    }
}
