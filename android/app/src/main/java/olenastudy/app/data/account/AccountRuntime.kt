package olenastudy.app.data.account

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountSessionManager
import olenastudy.app.data.auth.AccountState
import olenastudy.app.domain.profile.ConnectionsState
import olenastudy.app.domain.profile.SocialPerson

/** Estado de uma carga. [Idle] = ainda não pedida; nunca é a mesma coisa que "vazio". */
sealed interface Loadable<out T> {
    data object Idle : Loadable<Nothing>

    data object Loading : Loadable<Nothing>

    data class Ready<T>(val value: T) : Loadable<T>

    data class Failed(val failure: AccountFailure) : Loadable<Nothing>
}

/** Uma lista de conexões já lida, com o deslocamento da próxima página (nulo = não há mais). */
data class ConnectionsEntry(val state: ConnectionsState, val next: Int? = null)

sealed interface ActionState {
    data object Idle : ActionState

    data object Busy : ActionState

    data class Failed(val failure: AccountFailure) : ActionState
}

/**
 * Estado da conta para as telas. Fica no processo (um só), escuta a sessão e:
 *  - ao entrar, carrega o perfil (XP, cartas, conquistas publicadas, contagens);
 *  - ao sair ou trocar de conta, APAGA tudo que era da conta anterior antes de mostrar qualquer coisa nova;
 *  - descarta respostas que chegam depois de a conta ter mudado.
 * Nenhuma ação social é disparada por si só: seguir, deixar de seguir e remover só acontecem por [act].
 */
class AccountRuntime(
    val session: AccountSessionManager,
    private val social: ProfileSocialApi,
    private val data: AccountDataRepository,
    private val scope: CoroutineScope,
) {
    constructor(services: AccountServices, scope: CoroutineScope) : this(services.session, services.social, services.data, scope)


    private val _snapshot = MutableStateFlow<Loadable<AccountSnapshot>>(Loadable.Idle)
    val snapshot: StateFlow<Loadable<AccountSnapshot>> = _snapshot.asStateFlow()

    private val _lists = MutableStateFlow<Map<String, ConnectionsEntry>>(emptyMap())

    /** Por tipo ("followers" ou "following"). Ausente = ainda não pedida. */
    val lists: StateFlow<Map<String, ConnectionsEntry>> = _lists.asStateFlow()

    private val _search = MutableStateFlow<Loadable<List<SocialPerson>>>(Loadable.Idle)
    val search: StateFlow<Loadable<List<SocialPerson>>> = _search.asStateFlow()

    private val _action = MutableStateFlow<ActionState>(ActionState.Idle)
    val action: StateFlow<ActionState> = _action.asStateFlow()

    private var started = false
    private var activeUid: String? = null
    private val jobs = HashMap<String, Job>()

    /** Idempotente: lê o cofre e passa a acompanhar a sessão. */
    fun start() {
        if (started) return
        started = true
        scope.launch { session.restore() }
        scope.launch { session.state.collect { onSession(it) } }
    }

    private fun onSession(state: AccountState) {
        when (state) {
            AccountState.Restoring -> Unit
            AccountState.SignedOut -> {
                activeUid = null
                reset()
            }
            is AccountState.SignedIn ->
                if (state.uid != activeUid) {
                    // Conta nova (ou primeira): nada da anterior pode continuar visível.
                    reset()
                    activeUid = state.uid
                    refresh()
                }
        }
    }

    private fun reset() {
        jobs.values.forEach { it.cancel() }
        jobs.clear()
        _snapshot.value = Loadable.Idle
        _lists.value = emptyMap()
        _search.value = Loadable.Idle
        _action.value = ActionState.Idle
    }

    private fun currentUid(): String? = (session.state.value as? AccountState.SignedIn)?.uid

    private fun launchKeyed(key: String, block: suspend () -> Unit) {
        jobs[key]?.cancel()
        jobs[key] = scope.launch { block() }
    }

    /** Recarrega perfil, XP, cartas e conquistas publicadas. */
    fun refresh() {
        val uid = currentUid() ?: return
        _snapshot.value = Loadable.Loading
        launchKeyed("snapshot") {
            val result = data.load()
            if (currentUid() != uid) return@launchKeyed
            _snapshot.value =
                when (result) {
                    is AccountResult.Ok -> Loadable.Ready(result.value)
                    is AccountResult.Err -> Loadable.Failed(result.failure)
                }
        }
    }

    /** Página de seguidores ou seguindo do PRÓPRIO aluno. [more] pede a página seguinte e junta com a atual. */
    fun loadConnections(kind: String, more: Boolean = false) {
        val uid = currentUid() ?: return
        val previous = _lists.value[kind]
        if (more && previous?.next == null) return
        if (!more) _lists.update { it + (kind to ConnectionsEntry(ConnectionsState.Loading)) }
        launchKeyed("list:$kind") {
            val owner = ownUsername()
            if (currentUid() != uid) return@launchKeyed
            if (owner is AccountResult.Err) {
                _lists.update { it + (kind to ConnectionsEntry(connectionsStateFor(owner.failure))) }
                return@launchKeyed
            }
            val username = (owner as AccountResult.Ok).value
            val offset = if (more) previous?.next ?: 0 else 0
            val result = social.connections(kind, username, offset)
            if (currentUid() != uid) return@launchKeyed
            val entry =
                when (result) {
                    is AccountResult.Err -> ConnectionsEntry(connectionsStateFor(result.failure))
                    is AccountResult.Ok -> {
                        val page = result.value
                        val people = page.people.map { it.toPerson() }
                        val merged = if (more) ((previous?.state as? ConnectionsState.Loaded)?.people.orEmpty() + people).distinctBy { it.username } else people
                        ConnectionsEntry(ConnectionsState.Loaded(merged, hasMore = page.next != null), page.next)
                    }
                }
            _lists.update { it + (kind to entry) }
        }
    }

    private suspend fun ownUsername(): AccountResult<String> {
        val ready = _snapshot.value as? Loadable.Ready
        val own = (ready?.value?.profile as? AccountResult.Ok)?.value?.username
        if (own != null) return AccountResult.Ok(own)
        return when (val feed = social.feed()) {
            is AccountResult.Ok -> AccountResult.Ok(feed.value.self.username)
            is AccountResult.Err -> feed
        }
    }

    /** Busca por nome ou @ (2 a 80 caracteres). Só leitura. */
    fun search(query: String) {
        currentUid() ?: return
        val uid = currentUid()
        _search.value = Loadable.Loading
        launchKeyed("search") {
            val result = social.search(query)
            if (currentUid() != uid) return@launchKeyed
            _search.value =
                when (result) {
                    is AccountResult.Ok -> Loadable.Ready(result.value.filter { it.username != ownUsernameOrNull() }.map { it.toPerson() })
                    is AccountResult.Err -> Loadable.Failed(result.failure)
                }
        }
    }

    private fun ownUsernameOrNull(): String? =
        (((_snapshot.value as? Loadable.Ready)?.value?.profile) as? AccountResult.Ok)?.value?.username

    fun clearSearch() {
        jobs["search"]?.cancel()
        _search.value = Loadable.Idle
    }

    /**
     * Seguir, deixar de seguir ou remover seguidor. Só roda quando a pessoa confirma na tela. Em sucesso, atualiza as contagens
     * do perfil e recarrega a lista aberta; em falha, guarda o motivo em [action] e não muda nada.
     */
    fun act(name: ConnectionActionName, person: SocialPerson, openList: String?) {
        val uid = currentUid() ?: return
        if (_action.value == ActionState.Busy) return
        _action.value = ActionState.Busy
        launchKeyed("action") {
            val result = social.act(name, person.username)
            if (currentUid() != uid) return@launchKeyed
            when (result) {
                is AccountResult.Err -> _action.value = ActionState.Failed(result.failure)
                is AccountResult.Ok -> {
                    _action.value = ActionState.Idle
                    val self = result.value.self
                    _snapshot.update { current ->
                        if (current is Loadable.Ready) Loadable.Ready(current.value.copy(profile = AccountResult.Ok(self))) else current
                    }
                    // A pesquisa mostra o estado "seguindo" de cada pessoa: sai, para não mostrar um estado velho.
                    _search.value = Loadable.Idle
                    if (openList != null) loadConnections(openList)
                }
            }
        }
    }

    fun dismissActionError() {
        if (_action.value is ActionState.Failed) _action.value = ActionState.Idle
    }

    suspend fun signIn(email: String, password: String) = session.signIn(email, password)

    suspend fun signInWithGoogle(idToken: String) = session.signInWithGoogle(idToken)

    fun signOut() {
        scope.launch { session.signOut() }
    }
}

/** Mapeia a falha para o estado do diálogo: sem conta é "desconhecido", sem @ pede o @, o resto é falha. */
fun connectionsStateFor(failure: AccountFailure): ConnectionsState =
    when (failure) {
        AccountFailure.NotSignedIn, AccountFailure.SessionExpired -> ConnectionsState.SignedOut
        AccountFailure.NotConfigured -> ConnectionsState.Unavailable
        AccountFailure.NeedsHandle -> ConnectionsState.NeedsHandle
        else -> ConnectionsState.Failed
    }
