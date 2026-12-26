package olenastudy.app.data.account

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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

/** Bind these to the displayed snapshot uid, never retrieve a new uid when an old screen calls back. */
data class AccountFavoriteCallbacks(
    val uid: String,
    val cards: ((List<String>) -> Unit)?,
    val achievements: ((List<String>) -> Unit)?,
)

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
    private val favoriteEdits: AccountProfileEdits? = null,
    private val readFavoriteBaseline: (suspend (String) -> AccountResult<AccountFavoriteBaseline>)? = null,
    val support: SupportApi? = null,
    val access: AccountAccessApi? = null,
    val suggestions: SuggestionApi? = null,
) {
    constructor(services: AccountServices, scope: CoroutineScope) : this(services.session, services.social, services.data, scope, services.favoriteEdits, services::readFavoriteBaseline, services.support, services.access, services.suggestions)


    private val _snapshot = MutableStateFlow<Loadable<AccountSnapshot>>(Loadable.Idle)
    val snapshot: StateFlow<Loadable<AccountSnapshot>> = _snapshot.asStateFlow()

    private val _lists = MutableStateFlow<Map<String, ConnectionsEntry>>(emptyMap())

    /** Por tipo ("followers" ou "following"). Ausente = ainda não pedida. */
    val lists: StateFlow<Map<String, ConnectionsEntry>> = _lists.asStateFlow()

    private val _search = MutableStateFlow<Loadable<List<SocialPerson>>>(Loadable.Idle)
    val search: StateFlow<Loadable<List<SocialPerson>>> = _search.asStateFlow()

    private val _action = MutableStateFlow<ActionState>(ActionState.Idle)
    val action: StateFlow<ActionState> = _action.asStateFlow()

    /** Missing = idle. Ready(Pending) is durable locally, NOT cloud success. Conflict requires an explicit reload/choice. */
    private val _favoriteSaves = MutableStateFlow<Map<FavoriteField, Loadable<FavoriteEditStatus>>>(emptyMap())
    val favoriteSaves: StateFlow<Map<FavoriteField, Loadable<FavoriteEditStatus>>> = _favoriteSaves.asStateFlow()
    private val _favoriteSource = MutableStateFlow<Loadable<AccountFavoriteBaseline>>(Loadable.Idle)
    val favoriteSource: StateFlow<Loadable<AccountFavoriteBaseline>> = _favoriteSource.asStateFlow()
    private val favoriteLock = Mutex()
    private var favoriteSequence = 0L
    private var favoriteGeneration = 0L
    private var favoriteRevision = 0L
    private val favoriteConfirmations = mutableMapOf<FavoriteField, Pair<Long, List<String>>>()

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
                    retryFavoriteEdits(state.uid)
                }
        }
    }

    private fun reset() {
        // Favorite jobs remove themselves on completion, including immediate cancellation.
        jobs.values.toList().forEach { it.cancel() }
        jobs.clear()
        favoriteGeneration++
        favoriteRevision = 0L
        favoriteConfirmations.clear()
        _favoriteSaves.value = emptyMap()
        _favoriteSource.value = Loadable.Idle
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
    /** O ranking global de [board] (`practice` ou `chess`). */
    suspend fun leaderboard(board: String): AccountResult<Leaderboard> = social.leaderboard(board)

    /** A liga semanal desta conta. Antes de ler, informa o XP atual, que é o que coloca a conta na sala da semana. */
    suspend fun league(): AccountResult<OlenaLeague?> {
        currentUid()?.let { publishXp(it, gap = 10_000L) }
        return social.league()
    }

    /** A semana do ranking em que o último XP foi enviado: semana nova pede um envio, mesmo com o XP igual. */
    private var xpSentWeek = -1L

    /** O personagem e o Elo deste aparelho, para o perfil público. Nulo nas telas isoladas e nos testes. */
    var publicLook: PublicLookSource? = null

    /** [face]: nome, personagem padrão e capa, que as outras pessoas veem. */
    private data class Sent(val uid: String, val face: List<String?>, val xp: Long, val chess: Long, val avatar: olenastudy.app.domain.profile.AvatarComposition?, val showcase: ProfileShowcase?)

    /** O último envio e quando, com a conta de que ele é: trocar de conta não segura o envio da outra. */
    private var xpSent: Sent? = null
    private var xpSentAt: Pair<String, Long>? = null
    private var faceTried: List<Any?>? = null

    /** Trocou o personagem: as outras pessoas passam a ver o novo. */
    fun publishLook() {
        val uid = currentUid() ?: return
        launchKeyed("look") { kotlinx.coroutines.delay(1_500); publishXp(uid, gap = 0L) }
    }

    /**
     * Depois de carregar a conta, informa aos rankings o XP total (o livro inteiro: ilhas, estradas e o que mais render XP) e o de xadrez, e
     * ao perfil público o personagem e o resumo do balão (por conta, no máximo de dois em dois minutos e só quando mudou).
     */
    private suspend fun publishXp(uid: String, gap: Long = 120_000L) {
        val snap = (_snapshot.value as? Loadable.Ready)?.value?.takeIf { it.uid == uid } ?: return
        val remote = (snap.profile as? AccountResult.Ok)?.value ?: return
        val self = publicSelf(remote, (snap.identity as? AccountResult.Ok)?.value)
        val entries = (snap.practiceXp as? AccountResult.Ok)?.value ?: return
        val practice = ((snap.xp as? AccountResult.Ok)?.value ?: return).total
        val chess = (entries.firstOrNull { it.subject == olenastudy.app.data.achievements.PracticeSubject.Chess }?.xp ?: 0L).coerceAtMost(practice)
        val now = System.currentTimeMillis()
        val look = publicLook?.look(uid, self.avatar)
        val streaks = (snap.streaks as? AccountResult.Ok)?.value
        val record = streaks?.dailyFor(uid, now)
        val showcase = if (look == null || streaks == null || record == null) null else {
            val today = streaks.today(now)
            val count = record.status(today).count
            ProfileShowcase(count, look.elo, day = if (count == 0) today else (record.days + record.frozen).filter { it <= today }.max())
        }
        if (currentUid() != uid) return
        val face = listOf(self.name, self.avatarId, self.coverId)
        val sent = Sent(uid, face, practice, chess, look?.avatar, showcase)
        val last = xpSentAt?.takeIf { it.first == uid }?.second
        // Sem XP, sem personagem novo e com o perfil já igual não há o que mostrar, então nada é enviado.
        val shown = remote.shared && face == listOf(remote.name, remote.avatarId, remote.coverId)
        // Nome, capa ou personagem trocado agora não espera o intervalo do XP.
        val tried = listOf(uid, face, look?.avatar)
        val wait = if (tried != faceTried) 0L else gap
        if ((shown && practice <= 0L && look?.avatar == null) || (sent == xpSent && leagueWeek(now) == xpSentWeek) || (last != null && now - last < wait)) return
        xpSentAt = uid to now
        faceTried = tried
        val reply = social.publishXp(self, practice, chess, look?.avatar, showcase)
        if (reply is AccountResult.Ok) {
            xpSent = sent
            xpSentWeek = leagueWeek(now)
            // Só vale como combinado quando o servidor devolve o mesmo personagem: um servidor antigo não o guarda.
            look?.avatar?.takeIf { reply.value.self.avatar == it }?.let { publicLook?.avatarSent(uid, it) }
        }
    }

    fun refresh() {
        val uid = currentUid() ?: return
        val revision = favoriteRevision
        val generation = favoriteGeneration
        // Recarregar o que já está na tela (depois de trocar avatar, capa ou nome) não volta ao loading:
        // o perfil continua visível e os valores novos entram quando chegam.
        val shown = (_snapshot.value as? Loadable.Ready)?.value?.takeIf { it.uid == uid && isComplete(it) }
        if (shown == null) _snapshot.value = Loadable.Loading
        if (readFavoriteBaseline != null) _favoriteSource.value = Loadable.Loading
        launchKeyed("snapshot") {
            coroutineScope {
                // A leitura privada dos favoritos não depende do load: as duas rodam juntas e o tempo vira o da mais lenta.
                val sourceRead = async { readFavoriteBaseline?.invoke(uid) }
                // O corte de revisão é o do início: uma gravação confirmada depois dele vence qualquer leitura anterior.
                val sourceRevision = revision

                suspend fun publish(result: AccountResult<AccountSnapshot>) {
                    val source = sourceRead.await()
                    if (currentUid() != uid || generation != favoriteGeneration) return
                    var baseline = (source as? AccountResult.Ok)?.value
                    favoriteConfirmations.filterValues { it.first > sourceRevision }.forEach { (field, confirmed) ->
                        baseline = baseline?.let { withFavoriteBaseline(it, field, confirmed.second) }
                    }
                    if (source != null) _favoriteSource.value = when (source) {
                        is AccountResult.Err -> Loadable.Failed(source.failure)
                        is AccountResult.Ok -> Loadable.Ready(requireNotNull(baseline))
                    }
                    _snapshot.value =
                        when (result) {
                            is AccountResult.Ok -> {
                                // A GET started before a confirmed write must not restore the earlier favorites.
                                var loaded = result.value
                                // Enquanto o histórico relê, ficam as sequências que já estavam na tela.
                                if (loaded.streaksPending && shown != null) {
                                    loaded = loaded.copy(streaks = shown.streaks, practiceXp = shown.practiceXp, streaksPending = false)
                                }
                                baseline?.let {
                                    loaded = withFavorites(loaded, FavoriteField.Cards, it.cardFavorites)
                                    loaded = withFavorites(loaded, FavoriteField.Achievements, it.achievementFavorites)
                                }
                                favoriteConfirmations.filterValues { it.first > sourceRevision }.forEach { (field, confirmed) ->
                                    loaded = withFavorites(loaded, field, confirmed.second)
                                }
                                Loadable.Ready(loaded)
                            }
                            is AccountResult.Err -> Loadable.Failed(result.failure)
                        }
                }

                // Perfil, XP e cartas aparecem assim que chegam; as sequências (histórico grande) completam depois.
                val result = data.load(onCore = { core -> publish(AccountResult.Ok(core)) })
                publish(result)
                publishXp(uid)
            }
        }
    }

    /** Só um perfil inteiro fica na tela durante a releitura: com alguma seção falha, o loading dá o retorno da nova tentativa. */
    private fun isComplete(snapshot: AccountSnapshot) =
        listOf(snapshot.profile, snapshot.xp, snapshot.cards, snapshot.identity, snapshot.streaks).all { it is AccountResult.Ok }

    private fun ownsFavoriteWork(uid: String, generation: Long = favoriteGeneration): Boolean =
        currentUid() == uid && activeUid == uid && generation == favoriteGeneration

    private fun favoriteSnapshot(uid: String): AccountSnapshot? =
        ((_snapshot.value as? Loadable.Ready)?.value)?.takeIf { it.uid == uid && ownsFavoriteWork(uid) }

    /** Null callbacks disable sections with unknown/failed ownership data. [] remains an intentional empty selection. */
    fun favoriteCallbacks(uid: String, rebasePending: Boolean = false): AccountFavoriteCallbacks? {
        if (favoriteEdits == null) return null
        if (readFavoriteBaseline != null && _favoriteSource.value !is Loadable.Ready) return null
        val ready = favoriteSnapshot(uid) ?: return null
        if (ready.profile !is AccountResult.Ok) return null
        val achievements = (ready.achievements as? AccountResult.Ok)?.value
        val generation = favoriteGeneration
        return AccountFavoriteCallbacks(uid,
            cards = if (ready.cards is AccountResult.Ok) ({ ids -> if (ownsFavoriteWork(uid, generation)) saveFavorites(uid, FavoriteField.Cards, ids.toList(), rebasePending) }) else null,
            achievements = if (achievements?.published == true) ({ ids -> if (ownsFavoriteWork(uid, generation)) saveFavorites(uid, FavoriteField.Achievements, ids.toList(), rebasePending) }) else null,
        )
    }

    /** Serialize without cancelling a PUT just because another choice was made. Account reset still cancels ALL jobs. */
    private fun launchFavoriteWork(uid: String, block: suspend (Long) -> Unit) {
        val generation = favoriteGeneration
        val key = "favorite:${favoriteSequence++}"
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try { favoriteLock.withLock { if (ownsFavoriteWork(uid, generation)) block(generation) } }
            finally { jobs.remove(key) }
        }
        jobs[key] = job
        job.start()
    }

    private fun saveFavorites(uid: String, field: FavoriteField, ids: List<String>, rebasePending: Boolean) {
        val editor = favoriteEdits ?: return
        if (!ownsFavoriteWork(uid)) return
        launchFavoriteWork(uid) { generation ->
            if (readFavoriteBaseline != null && _favoriteSource.value !is Loadable.Ready) {
                val failure = (_favoriteSource.value as? Loadable.Failed)?.failure ?: AccountFailure.InvalidResponse
                _favoriteSaves.update { it + (field to Loadable.Failed(failure)) }
                return@launchFavoriteWork
            }
            val ready = favoriteSnapshot(uid)
            if (ready == null) {
                _favoriteSaves.update { it + (field to Loadable.Failed(AccountFailure.InvalidResponse)) }
                return@launchFavoriteWork
            }
            val profileResult = ready.profile
            if (profileResult is AccountResult.Err) {
                _favoriteSaves.update { it + (field to Loadable.Failed(profileResult.failure)) }
                return@launchFavoriteWork
            }
            val profile = (profileResult as AccountResult.Ok).value
            val ownershipFailure = when (field) {
                FavoriteField.Cards -> (ready.cards as? AccountResult.Err)?.failure
                FavoriteField.Achievements -> (ready.achievements as? AccountResult.Err)?.failure
            }
            if (ownershipFailure != null) {
                _favoriteSaves.update { it + (field to Loadable.Failed(ownershipFailure)) }
                return@launchFavoriteWork
            }
            val owned = when (field) {
                FavoriteField.Cards -> (ready.cards as? AccountResult.Ok)?.value?.earned?.keys
                FavoriteField.Achievements -> (ready.achievements as? AccountResult.Ok)?.value?.takeIf { it.published }?.collection?.earnedIds
            }
            if (owned == null) {
                _favoriteSaves.update { it + (field to Loadable.Failed(AccountFailure.InvalidResponse)) }
                return@launchFavoriteWork
            }
            if (ids.size > 3 || ids.distinct().size != ids.size || !owned.containsAll(ids)) {
                _favoriteSaves.update { it + (field to Loadable.Ready(FavoriteEditStatus.Rejected(FavoriteEditIssue.InvalidIds))) }
                return@launchFavoriteWork
            }
            // The raw nullable stored field is the baseline. Never substitute effective/suggested favorites.
            val privateBaseline = (_favoriteSource.value as? Loadable.Ready)?.value
            val baseline = when (field) {
                FavoriteField.Cards -> if (readFavoriteBaseline != null) requireNotNull(privateBaseline).cardFavorites else profile.cardFavorites
                FavoriteField.Achievements -> if (readFavoriteBaseline != null) requireNotNull(privateBaseline).achievementFavorites else profile.achievementFavorites
            }
            _favoriteSaves.update { it + (field to Loadable.Loading) }
            val result = editor.save(uid, field, ids, baseline, rebasePending)
            completeFavorites(uid, generation, field, ids, result)
        }
    }

    /** Explicit reconnect/retry signal; also invoked once after restoring/signing into a uid. No timer or polling. */
    fun retryFavoriteEdits(uid: String) {
        val editor = favoriteEdits ?: return
        if (!ownsFavoriteWork(uid)) return
        launchFavoriteWork(uid) { generation ->
            for (field in FavoriteField.entries) {
                if (!ownsFavoriteWork(uid, generation)) return@launchFavoriteWork
                val pending = editor.pending(uid, field)
                if (!ownsFavoriteWork(uid, generation)) return@launchFavoriteWork
                when (pending) {
                    is AccountResult.Err -> _favoriteSaves.update { it + (field to Loadable.Failed(pending.failure)) }
                    is AccountResult.Ok -> {
                        val edit = pending.value ?: continue
                        _favoriteSaves.update { it + (field to Loadable.Loading) }
                        val result = editor.flush(uid, field)
                        completeFavorites(uid, generation, field, edit.ids, result)
                    }
                }
            }
        }
    }

    private fun completeFavorites(uid: String, generation: Long, field: FavoriteField, ids: List<String>, result: AccountResult<FavoriteEditStatus>) {
        if (!ownsFavoriteWork(uid, generation)) return
        _favoriteSaves.update { it + (field to when (result) {
            is AccountResult.Err -> Loadable.Failed(result.failure)
            is AccountResult.Ok -> Loadable.Ready(result.value)
        }) }
        if (result is AccountResult.Ok && result.value == FavoriteEditStatus.Sent) {
            favoriteConfirmations[field] = ++favoriteRevision to ids.toList()
            _favoriteSource.update { source ->
                if (source is Loadable.Ready) Loadable.Ready(withFavoriteBaseline(source.value, field, ids)) else source
            }
            _snapshot.update { current ->
                if (current is Loadable.Ready && current.value.uid == uid) Loadable.Ready(withFavorites(current.value, field, ids)) else current
            }
        }
    }

    /** Only acknowledged favorites change. XP, dates, progress, public counts and the other collection stay untouched. */
    private fun withFavoriteBaseline(baseline: AccountFavoriteBaseline, field: FavoriteField, ids: List<String>) = when (field) {
        FavoriteField.Cards -> baseline.copy(cardFavorites = ids.toList())
        FavoriteField.Achievements -> baseline.copy(achievementFavorites = ids.toList())
    }

    private fun withFavorites(snapshot: AccountSnapshot, field: FavoriteField, ids: List<String>?): AccountSnapshot {
        val profile = (snapshot.profile as? AccountResult.Ok)?.value
        val cards = (snapshot.cards as? AccountResult.Ok)?.value
        val achievements = (snapshot.achievements as? AccountResult.Ok)?.value
        return snapshot.copy(
            profile = if (profile == null) snapshot.profile else AccountResult.Ok(when (field) {
                FavoriteField.Cards -> profile.copy(cardFavorites = ids?.toList())
                FavoriteField.Achievements -> profile.copy(achievementFavorites = ids?.toList())
            }),
            cards = if (field == FavoriteField.Cards && cards != null) AccountResult.Ok(cards.copy(storedFavorites = ids?.toList())) else snapshot.cards,
            achievements = if (field == FavoriteField.Achievements && achievements != null)
                AccountResult.Ok(achievements.copy(collection = achievements.collection.copy(storedFavorites = ids?.toList()))) else snapshot.achievements,
        )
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

    suspend fun readPublicProfile(username: String) = social.profile(username)

    suspend fun readPublicDirectory() = social.feed()

    suspend fun publishActivities() = social.publishActivities()

    suspend fun setActivitySharing(enabled: Boolean) = social.setActivitySharing(enabled)

    suspend fun markNoticesRead() = social.markRead()

    suspend fun likeActivity(username: String, activityId: String, liked: Boolean) = social.like(username, activityId, liked)

    suspend fun followBack(username: String) = social.act(ConnectionActionName.Follow, username)

    suspend fun systemUpdates() = social.systemUpdates()

    suspend fun friendStreaks(today: java.time.LocalDate) = social.friendStreaks(today).also { reply ->
        val best = (reply as? AccountResult.Ok)?.value?.friendStreaks?.pairs?.filter { it.status == "active" }?.maxOfOrNull { it.count } ?: 0
        if (best > 0) currentUid()?.let { onDuo(it, best) }
    }

    /** Avisa o diário do aparelho do maior fogo em dupla visto na conta. */
    var onDuo: (uid: String, count: Int) -> Unit = { _, _ -> }

    suspend fun syncStreak(record: olenastudy.app.domain.profile.DailyStreak, today: java.time.LocalDate) =
        social.syncStreak(record, today)

    suspend fun streakAct(action: String, username: String, today: java.time.LocalDate) =
        social.streakAct(action, username, today)

    suspend fun readPublicConnections(kind: String, username: String, offset: Int = 0) =
        social.connections(kind, username, offset)

    suspend fun reportPublicProfile(username: String, reason: String, requestId: String) =
        social.report(username, reason, requestId)

    /** Acao explicita do dialogo publico; dados do visitante nunca substituem o dono autenticado. */
    suspend fun publicAction(name: ConnectionActionName, username: String): AccountResult<SocialProfileData> {
        val uid = currentUid() ?: return AccountResult.Err(AccountFailure.NotSignedIn)
        return when (val reply = social.act(name, username)) {
            is AccountResult.Err -> reply
            is AccountResult.Ok -> {
                if (currentUid() != uid) return AccountResult.Err(AccountFailure.AccountChanged)
                _snapshot.update { current ->
                    if (current is Loadable.Ready && current.value.uid == uid)
                        Loadable.Ready(current.value.copy(profile = AccountResult.Ok(reply.value.self))) else current
                }
                _search.value = Loadable.Idle
                social.profile(username)
            }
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

    suspend fun createAccount(email: String, password: String, name: String) = session.createAccount(email, password, name)

    suspend fun sendPasswordReset(email: String) = session.sendPasswordReset(email)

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
