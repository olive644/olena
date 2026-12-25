package olenastudy.app.ui.onboarding

import olenastudy.app.domain.profile.ProfileRules
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import olenastudy.app.data.auth.AccountState
import olenastudy.app.data.onboarding.AccountEntry
import olenastudy.app.data.onboarding.LastAccountStore
import olenastudy.app.data.onboarding.OnboardingApplier
import olenastudy.app.data.onboarding.OnboardingStore
import olenastudy.app.domain.onboarding.Institution
import olenastudy.app.domain.onboarding.InstitutionSearch
import olenastudy.app.domain.profile.AvatarComposition
import olenastudy.app.ui.screens.LocalAccountRuntime
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.HelenaLoading

private enum class Gate { Loading, Show, Done }

/** Lê a lista da escola ou da universidade em fluxo, sem montar as 181 mil linhas na memória. */
suspend fun searchInstitutions(context: Context, university: Boolean, name: String, city: String): List<Institution> =
    withContext(Dispatchers.IO) {
        context.assets.open("onboarding/${if (university) "universities" else "schools"}.tsv").bufferedReader().use { InstitutionSearch.search(it.lineSequence(), name, city) }
    }

/**
 * Porteiro da entrada. Sem conta: tela de entrada, e o onboarding só para quem toca em criar conta. Com conta: quem
 * já tinha conta vai direto ao app e nada nela é regravado; só a conta recém-criada recebe as respostas, o nome e
 * o avatar escolhidos ([AccountEntry]).
 *
 * [accountName] é o nome mostrado da conta; [profileName] é o nome gravado no perfil dela, nulo enquanto não foi lido.
 */
@Composable
fun OnboardingHost(
    store: OnboardingStore,
    applier: OnboardingApplier,
    syncAccount: suspend () -> Unit,
    accountName: String,
    profileName: String?,
    saveName: suspend (String) -> Boolean,
    saveAvatar: (AvatarComposition) -> Unit,
    /** O @ gravado no perfil da conta, nulo enquanto não foi lido. */
    profileUsername: String? = null,
    handleDesk: olenastudy.app.data.account.HandleDesk? = null,
    saveUsername: (String) -> Unit = {},
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val accounts = remember { LastAccountStore(context) }
    val runtime = LocalAccountRuntime.current
    val session by (runtime?.session?.state ?: remember { kotlinx.coroutines.flow.MutableStateFlow<AccountState>(AccountState.SignedOut) }).collectAsStateWithLifecycle()
    val signedIn = session as? AccountState.SignedIn
    val uid = signedIn?.uid
    var gate by remember { mutableStateOf(Gate.Loading) }
    val scope = rememberCoroutineScope()
    var answers by remember { mutableStateOf<OnboardingResult?>(null) }
    var nameForNewAccount by remember { mutableStateOf<Pair<String, String>?>(null) }
    // Quem acabou de responder o nome segue para o app enquanto ele é gravado.
    var namedNow by remember { mutableStateOf<String?>(null) }
    // Só uma entrada feita agora (e não uma sessão restaurada) traz a configuração da conta para este aparelho.
    var wasSignedOut by remember { mutableStateOf(false) }
    // O @ já respondido (ou adiado por falta de conexão) nesta abertura do app.
    var handledNow by remember { mutableStateOf<String?>(null) }
    var typedName by remember { mutableStateOf("") }
    // A conta recém-criada espera um instante o perfil chegar, para o app não piscar antes da tela do @.
    var awaitingProfile by remember { mutableStateOf(false) }
    val avatarSaver by rememberUpdatedState(saveAvatar)
    val nameSaver by rememberUpdatedState(saveName)

    suspend fun complete(result: OnboardingResult, owner: String?) {
        withContext(Dispatchers.IO) { store.complete(result.answers, result.configuration, result.details, owner) }
        applier.applyPending()
        result.avatar?.let { avatarSaver(it) }
        if (owner != null) {
            accounts.onboardingDue = null
            result.details["name"]?.let { nameForNewAccount = owner to it; typedName = it }
            awaitingProfile = true
            runCatching { syncAccount() }
        }
        answers = null
    }

    LaunchedEffect(session) {
        if (session is AccountState.Restoring) return@LaunchedEffect
        val account = signedIn
        if (runtime != null && account == null) {
            wasSignedOut = true
            gate = Gate.Show
            return@LaunchedEffect
        }
        // Quem entra traz da conta o registro e o progresso antes de a decisão ser tomada: até lá nada aparece.
        if (account != null && gate != Gate.Done) gate = Gate.Loading
        if (account != null) runCatching { syncAccount() }
        val completed = withContext(Dispatchers.IO) { store.completed(account?.uid) || store.hasProgress() }
        if (account == null) {
            gate = if (completed) Gate.Done else Gate.Show
            return@LaunchedEffect
        }
        val draft = answers
        when (AccountEntry.decide(account.newAccount, draft != null, accounts.onboardingDue == account.uid, completed)) {
            AccountEntry.UseAnswers -> {
                complete(draft!!, account.uid)
                gate = Gate.Done
            }
            AccountEntry.AskQuestions -> {
                accounts.onboardingDue = account.uid
                gate = Gate.Show
            }
            AccountEntry.OpenApp -> {
                answers = null
                val configuration = withContext(Dispatchers.IO) {
                    if (!store.completed(account.uid)) store.markReturning(account.uid)
                    store.read()?.configuration
                }
                // O que a conta respondeu (aqui ou no site) ajusta este aparelho uma vez, sem regravar nada nela.
                val key = "${account.uid}:${configuration?.id}"
                if (wasSignedOut && configuration != null && !accounts.wasApplied(key)) {
                    applier.apply(configuration)
                    accounts.markApplied(key)
                }
                gate = Gate.Done
            }
        }
    }
    LaunchedEffect(gate) { if (gate == Gate.Done) applier.applyPending() }
    LaunchedEffect(uid, accountName) {
        val email = signedIn?.email ?: return@LaunchedEffect
        accounts.remember(accountName, email, signedIn.google)
    }
    // O nome do onboarding só preenche o perfil de uma conta nova que ainda não tem nome.
    LaunchedEffect(uid, profileName, nameForNewAccount) {
        val (owner, name) = nameForNewAccount ?: return@LaunchedEffect
        if (owner != uid || profileName == null) return@LaunchedEffect
        if (ProfileRules.needsName(profileName)) { namedNow = uid; nameSaver(name) }
        nameForNewAccount = null
    }

    LaunchedEffect(awaitingProfile) { if (awaitingProfile) { kotlinx.coroutines.delay(6_000); awaitingProfile = false } }

    when (gate) {
        // Quem acabou de entrar espera a conta chegar na mesma folha clara, sem um clarão do tema do app.
        Gate.Loading -> if (wasSignedOut) OpeningAccount()
        // [profileName] nulo é o perfil ainda não lido: aí o app abre e a pergunta só vem se o nome faltar mesmo.
        Gate.Done -> if (uid != null && nameForNewAccount == null && namedNow != uid && profileName != null && ProfileRules.needsName(profileName))
            NameRequest { typed -> namedNow = uid; typedName = typed; scope.launch { nameSaver(typed) } }
        else if (uid != null && handleDesk != null && profileUsername?.isBlank() == true && handledNow != uid)
            HandleRequest(
                suggest = { handleDesk.suggest(typedName.ifBlank { profileName.orEmpty() }) }, isFree = handleDesk::isFree, claim = handleDesk::claim,
                onDone = { handle -> handledNow = uid; saveUsername(handle) }, onLater = { handledNow = uid },
            )
        else if (uid != null && awaitingProfile && profileUsername == null) OpeningAccount()
        else content()
        Gate.Show ->
            OnboardingFlow(
                signedIn = uid != null,
                saveName = saveName,
                saveAvatar = saveAvatar,
                search = { university, name, city -> searchInstitutions(context, university, name, city) },
                onFinish = { result ->
                    scope.launch {
                        complete(result, uid)
                        gate = Gate.Done
                    }
                },
                remembered = remember(session) { accounts.read() },
                onAnswersReady = { answers = it },
                onNotify = { choice -> scope.launch { applier.applyNotify(choice) } },
            )
    }
}

@Composable
private fun OpeningAccount() = OlenaTheme(darkTheme = false, reduceMotion = LocalReduceMotion.current) {
    PaperSystemBars(dark = false)
    EntryFacets(Modifier.fillMaxSize())
    HelenaLoading("Abrindo sua conta…", Modifier.fillMaxSize())
}
