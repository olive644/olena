package olenastudy.app.ui.focus

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import olenastudy.app.OlenaApplication
import olenastudy.app.data.account.*
import olenastudy.app.data.auth.*
import olenastudy.app.data.network.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Diagnostico apenas de leitura, sem iniciar filas de edicao da conta real. */
@RunWith(AndroidJUnit4::class)
class AccountMissingDataReadDeviceTest {
    @Test fun account_values_survive_core_final_and_runtime_publication() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val app = instrumentation.targetContext.applicationContext as OlenaApplication
        val session = app.account.session
        session.restore()
        val owner = session.state.value as? AccountState.SignedIn ?: error("Conta nao conectada")
        val config = AccountConfigProvider.fromBuildConfig()
        val transport = object : HttpTransport {
            override suspend fun execute(request: HttpRequest): HttpResponse {
                check(request.method == "GET") { "Diagnostico recusa gravacoes" }
                return UrlConnectionTransport().execute(request)
            }
        }
        val state = AccountStateApi(config, transport, session)
        val social = ProfileSocialApi(config, transport, session)
        val repository = AccountDataRepository(session, social, state, AccountWorkspaceStreakApi(config, session)::read)
        fun verify(label: String, snapshot: AccountSnapshot) {
            assertEquals(owner.uid, snapshot.uid)
            val profile = (snapshot.profile as? AccountResult.Ok)?.value
            val identity = (snapshot.identity as? AccountResult.Ok)?.value
            val achievements = (snapshot.achievements as? AccountResult.Ok)?.value
            val line = "$label: profile=${snapshot.profile::class.simpleName}, identity=${snapshot.identity::class.simpleName}, " +
                "privateNamePresent=${!identity?.info?.name.isNullOrBlank()}, publicNamePresent=${!profile?.name.isNullOrBlank()}, " +
                "handlePresent=${!profile?.username.isNullOrBlank()}, published=${achievements?.published}, earned=${achievements?.collection?.earnedIds?.size}, " +
                "xp=${(snapshot.xp as? AccountResult.Ok)?.value?.total}, streaksPending=${snapshot.streaksPending}"
            instrumentation.sendStatus(0, android.os.Bundle().apply { putString("stream", "$line\n") })
            assertNotNull("$label perfil", profile)
            assertTrue("$label nome", !identity?.info?.name.isNullOrBlank() || !profile?.name.isNullOrBlank())
            assertTrue("$label conquistas publicadas", achievements?.published == true)
            assertTrue("$label conquistas obtidas", (achievements?.collection?.earnedIds?.size ?: 0) > 0)
        }
        val final = withTimeout(60_000) { repository.load { verify("core", it) } }
        verify("final", (final as AccountResult.Ok).value)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        try {
            val runtime = AccountRuntime(session, social, repository, scope, readFavoriteBaseline = { uid -> readAccountFavoriteBaseline(uid, session, state) })
            runtime.start()
            val loaded = withTimeout(60_000) { runtime.snapshot.first { it is Loadable.Ready && !it.value.streaksPending } }
            verify("runtime", (loaded as Loadable.Ready).value)
        } finally { scope.cancel() }
    }
}
