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
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Leitura da conta já conectada pela pessoa. Não concede itens, edita perfil ou envia ações sociais. */
@RunWith(AndroidJUnit4::class)
class AccountReadDeviceTest {
    @Test fun encrypted_session_restores_and_profile_sections_load_for_its_owner() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as OlenaApplication
        val account = app.account
        account.start()
        val session = withTimeout(30_000) { account.session.state.first { it !is AccountState.Restoring } }
        assertTrue("Entre com Google no aplicativo antes desta verificação", session is AccountState.SignedIn)
        val state = withTimeout(60_000) { account.snapshot.first { it is Loadable.Ready || it is Loadable.Failed } }
        assertTrue("Não foi possível carregar as seções da conta", state is Loadable.Ready)
        val snapshot = (state as Loadable.Ready).value
        assertTrue("Resposta de outra conta foi recusada", snapshot.uid == (session as AccountState.SignedIn).uid)
        assertTrue("Falha ao ler perfil social: ${(snapshot.profile as? AccountResult.Err)?.failure}", snapshot.profile is AccountResult.Ok)
        assertTrue("Falha ao ler XP: ${(snapshot.xp as? AccountResult.Err)?.failure}", snapshot.xp is AccountResult.Ok)
        assertTrue("Falha ao ler inventário: ${(snapshot.cards as? AccountResult.Err)?.failure}", snapshot.cards is AccountResult.Ok)
        assertTrue("Falha ao ler conquistas publicadas: ${(snapshot.achievements as? AccountResult.Err)?.failure}", snapshot.achievements is AccountResult.Ok)
        if (snapshot.streaks is AccountResult.Err) {
            val transport = object : olenastudy.app.data.network.HttpTransport {
                override suspend fun execute(request: olenastudy.app.data.network.HttpRequest): olenastudy.app.data.network.HttpResponse =
                    try { olenastudy.app.data.network.UrlConnectionTransport().execute(request) }
                    catch (failure: olenastudy.app.data.network.NetworkException) {
                        throw AssertionError("Fonte de streak, transporte: ${failure.failure}")
                    }
            }
            val api = olenastudy.app.data.account.AccountStateApi(
                olenastudy.app.data.account.AccountConfigProvider.fromBuildConfig(), transport, account.session,
            )
            for (key in olenastudy.app.data.account.AccountProfileStreaks.keys) {
                val result = api.readItem(key)
                assertTrue("Leitura de fonte de streak: ${key.substringBefore('.')}: ${(result as? AccountResult.Err)?.failure}", result is AccountResult.Ok)
                val raw = (result as AccountResult.Ok).value ?: continue
                val value = kotlinx.serialization.json.Json.parseToJsonElement(raw)
                if (key == olenastudy.app.data.account.AccountProfileStreaks.WORKSPACE_KEY) {
                    assertTrue("Workspace não é objeto", value is kotlinx.serialization.json.JsonObject)
                    val obj = value as kotlinx.serialization.json.JsonObject
                    assertTrue("Workspace sem focusSessions em lista", obj["focusSessions"] is kotlinx.serialization.json.JsonArray)
                    assertTrue("Workspace com practiceActivities fora de lista", "practiceActivities" !in obj || obj["practiceActivities"] is kotlinx.serialization.json.JsonArray)
                }
                if (key == olenastudy.app.data.account.AccountProfileStreaks.POMODORO_DAYS_KEY) assertTrue("Dias legados não são lista", value is kotlinx.serialization.json.JsonArray)
            }
        }
        assertTrue("Falha ao ler streaks: ${(snapshot.streaks as? AccountResult.Err)?.failure}", snapshot.streaks is AccountResult.Ok)
        assertTrue("Streaks de outra conta", (snapshot.streaks as AccountResult.Ok).value.valuesFor(snapshot.uid, System.currentTimeMillis()) != null)
    }
}
