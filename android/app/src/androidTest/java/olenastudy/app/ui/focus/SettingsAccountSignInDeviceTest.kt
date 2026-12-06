package olenastudy.app.ui.focus

import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import olenastudy.app.CollectionsTestActivity
import olenastudy.app.R
import olenastudy.app.data.account.*
import olenastudy.app.data.auth.*
import olenastudy.app.data.network.HttpRequest
import olenastudy.app.data.network.HttpResponse
import olenastudy.app.data.network.HttpTransport
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.AccountSettingsContent
import olenastudy.app.ui.screens.LocalAccountRuntime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Configurações > Conta sem sessão: "Entrar com Google" abre a entrada de verdade (Google, e-mail e senha), e não o
 * aviso "Em breve no app" de antes. Configuração de exemplo, sem rede, sem abrir o Google nem ler o cofre real.
 */
@RunWith(AndroidJUnit4::class)
class SettingsAccountSignInDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<CollectionsTestActivity>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    @After fun cleanup() { scope.cancel() }

    @Test fun entrar_com_google_abre_a_entrada_da_conta() {
        var requests = 0
        val transport = object : HttpTransport {
            override suspend fun execute(request: HttpRequest): HttpResponse {
                requests++
                error("Abrir a entrada não pode chamar a rede")
            }
        }
        val config = AccountConfig("example-key", "example-project", "https://example.firebaseio.com")
        val vault = object : SessionVault {
            override suspend fun load(): StoredSession? = null
            override suspend fun save(session: StoredSession) { error("Não salvar conta de exemplo") }
            override suspend fun clear() = Unit
        }
        val session = AccountSessionManager(config, FirebaseAuthApi(config, transport), vault)
        val social = ProfileSocialApi(config, transport, session)
        val runtime = AccountRuntime(session, social, AccountDataRepository(session, social, AccountStateApi(config, transport, session)), scope)
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                OlenaTheme(darkTheme = true, reduceMotion = true) {
                    CompositionLocalProvider(LocalAccountRuntime provides runtime) { AccountSettingsContent() }
                }
            }
        }
        compose.onNodeWithText("Entrar com Google").assertIsDisplayed().performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.account_google)).assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.account_password)).assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, requests) }
    }
}
