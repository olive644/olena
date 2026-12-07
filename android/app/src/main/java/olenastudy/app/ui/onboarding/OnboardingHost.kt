package olenastudy.app.ui.onboarding

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import olenastudy.app.data.auth.AccountState
import olenastudy.app.data.onboarding.OnboardingApplier
import olenastudy.app.data.onboarding.OnboardingStore
import olenastudy.app.domain.onboarding.Institution
import olenastudy.app.domain.onboarding.InstitutionSearch
import olenastudy.app.ui.screens.LocalAccountRuntime

private enum class Gate { Loading, Show, Done }

/** Lê a lista da escola ou da universidade em fluxo, sem montar as 181 mil linhas na memória. */
suspend fun searchInstitutions(context: Context, university: Boolean, name: String, city: String): List<Institution> =
    withContext(Dispatchers.IO) {
        context.assets.open("onboarding/${if (university) "universities" else "schools"}.tsv").bufferedReader().use { InstitutionSearch.search(it.lineSequence(), name, city) }
    }

/**
 * Porteiro do onboarding: mostra as perguntas só a quem ainda não passou por elas. Quem já concluiu (neste aparelho ou
 * na conta) ou já tem progresso de Matemática ou Inglês vai direto ao app, como `returningAccount` da web.
 */
@Composable
fun OnboardingHost(
    store: OnboardingStore,
    applier: OnboardingApplier,
    syncAccount: suspend () -> Unit,
    saveName: suspend (String) -> Boolean,
    saveAvatar: (olenastudy.app.domain.profile.AvatarComposition) -> Unit,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val runtime = LocalAccountRuntime.current
    val session by (runtime?.session?.state ?: remember { kotlinx.coroutines.flow.MutableStateFlow<AccountState>(AccountState.SignedOut) }).collectAsStateWithLifecycle()
    val uid = (session as? AccountState.SignedIn)?.uid
    var gate by remember { mutableStateOf(Gate.Loading) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(session) {
        if (session is AccountState.Restoring) return@LaunchedEffect
        // Sem modo convidado: quem não está numa conta (inclusive depois de sair) volta à capa e ao cartão de entrada.
        if (uid == null && runtime != null) { gate = Gate.Show; return@LaunchedEffect }
        // Quem entra traz da conta o registro e o progresso antes de a decisão ser tomada: até lá nada aparece (antes o
        // onboarding surgia durante a sincronização e, ao ela terminar, pulava para o app).
        if (uid != null && gate != Gate.Done) gate = Gate.Loading
        if (uid != null) runCatching { syncAccount() }
        val returning = withContext(Dispatchers.IO) { store.completed(uid) || store.hasProgress() }
        if (returning) {
            withContext(Dispatchers.IO) { if (!store.completed(uid)) store.markReturning(uid) }
            gate = Gate.Done
        } else gate = Gate.Show
    }
    LaunchedEffect(gate) { if (gate == Gate.Done) withContext(Dispatchers.IO) { applier.applyPending() } }

    when (gate) {
        Gate.Loading -> Unit
        Gate.Done -> content()
        Gate.Show ->
            OnboardingFlow(
                signedIn = uid != null,
                saveName = saveName,
                saveAvatar = saveAvatar,
                search = { university, name, city -> searchInstitutions(context, university, name, city) },
                onFinish = { result ->
                    scope.launch {
                        withContext(Dispatchers.IO) { store.complete(result.answers, result.configuration, result.details, uid) }
                        applier.applyPending()
                        if (uid != null) runCatching { syncAccount() }
                        gate = Gate.Done
                    }
                },
            )
    }
}
