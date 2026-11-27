package olenastudy.app.ui.focus

import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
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
import olenastudy.app.ui.screens.AccountSignInDialog
import olenastudy.app.ui.screens.LocalAccountRuntime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Só apresenta a entrada com configuração de exemplo; não abre Google nem lê o cofre real. */
@RunWith(AndroidJUnit4::class)
class GoogleSignInDialogDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<CollectionsTestActivity>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    @After fun cleanup() { scope.cancel() }

    private fun check(dark: Boolean) {
        var requests = 0
        val transport = object : HttpTransport {
            override suspend fun execute(request: HttpRequest): HttpResponse {
                requests++
                error("A apresentação da entrada não pode chamar a rede")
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
                OlenaTheme(darkTheme = dark, reduceMotion = true) {
                    CompositionLocalProvider(LocalAccountRuntime provides runtime) { AccountSignInDialog {} }
                }
            }
        }
        compose.onNodeWithText(compose.activity.getString(R.string.account_google)).assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText(compose.activity.getString(R.string.account_email)).assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.account_password)).assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, requests) }
    }

    @Test fun google_entry_is_visible_in_light_theme() = check(false)
    @Test fun google_entry_is_visible_in_dark_theme() = check(true)
}
