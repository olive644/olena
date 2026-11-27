package olenastudy.app.ui.focus

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import olenastudy.app.OlenaApplication
import olenastudy.app.data.account.Loadable
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountState
import olenastudy.app.domain.profile.ProfileAvatars
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Somente leitura da conta já conectada, sem editar identidade ou publicar dados. */
@RunWith(AndroidJUnit4::class)
class AccountIdentityReadDeviceTest {
    @Test fun loads_identity_from_signed_in_owner_without_device_preferences() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as OlenaApplication
        app.account.start()
        val session = withTimeout(30_000) { app.account.session.state.first { it !is AccountState.Restoring } }
        assertTrue("Conta Google deve estar conectada", session is AccountState.SignedIn)
        val state = withTimeout(60_000) { app.account.snapshot.first { it is Loadable.Ready || it is Loadable.Failed } }
        assertTrue("Leitura da conta", state is Loadable.Ready)
        val snapshot = (state as Loadable.Ready).value
        assertEquals((session as AccountState.SignedIn).uid, snapshot.uid)
        assertTrue("Identidade não carregada", snapshot.identity is AccountResult.Ok)
        val identity = (snapshot.identity as AccountResult.Ok).value
        assertTrue(ProfileAvatars.all.any { it.id == identity.look.avatarId })
        assertFalse(identity.baseline.containsKey("xpLedger"))
    }
}
