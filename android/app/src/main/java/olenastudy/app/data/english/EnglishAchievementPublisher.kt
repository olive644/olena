package olenastudy.app.data.english

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import olenastudy.app.data.account.SocialFeedData
import olenastudy.app.data.account.SocialProfileData
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountState

/** O lado do aparelho: o que a conta ativa já mereceu e a posse dos contadores. */
interface EnglishAchievementLocal {
    /** Conquistas de Inglês obtidas e quando (instante em ms). Já inclui o que o livro sincronizado trouxe. */
    fun earned(): Map<String, Long>

    /** Liga os contadores à conta [uid]. Contadores de outra conta são descartados, nunca enviados a esta. */
    fun bindOwner(uid: String)
}

/** O lado da conta: ler o perfil e publicar. */
interface EnglishAchievementRemote {
    suspend fun feed(): AccountResult<SocialFeedData>
    suspend fun publish(self: SocialProfileData, ids: Set<String>, dates: Map<String, Long>): AccountResult<SocialFeedData>
}

enum class EnglishPublishStatus { Idle, SignedOut, Nothing, Published, UpToDate, Pending, Failed }

/**
 * Publica no perfil as conquistas de Inglês que o app calculou, porque o app não grava atividades no workspace e o site
 * não tem como contá-las. Só acrescenta: envia a lista publicada da conta mais as novas, nunca tira nenhuma. Só envia
 * quando há algo novo e no máximo uma vez por [minGapMs]. Contadores de outra conta nunca vão para esta. Sem login ou
 * sem conexão não finge que publicou.
 */
class EnglishAchievementPublisher(
    private val local: EnglishAchievementLocal,
    private val remote: EnglishAchievementRemote,
    private val account: StateFlow<AccountState>,
    private val clock: () -> Long = System::currentTimeMillis,
    private val minGapMs: Long = 60_000,
) {
    private companion object {
        /** Inglês, xadrez, fogo e estradas gravam a mesma lista da conta: um lê e publica de cada vez, sem apagar o do outro. */
        val mutex = Mutex()
        const val RECHECK_MS = 30 * 60_000L
    }
    private var lastAttempt = Long.MIN_VALUE
    /** O que esta conta já confirmou e quando. Sem novidade, só confere de novo depois de [RECHECK_MS], caso outro aparelho tenha mudado a lista. */
    private class Confirmed(val uid: String, val ids: Set<String>, val at: Long)
    private var confirmed: Confirmed? = null

    @OptIn(FlowPreview::class)
    fun start(scope: CoroutineScope, changes: Flow<Long>) {
        scope.launch { combine(account, changes) { state, _ -> state }.debounce(5_000).collect { syncNow() } }
    }

    suspend fun syncNow(): EnglishPublishStatus = mutex.withLock {
        val state = account.value as? AccountState.SignedIn ?: return EnglishPublishStatus.SignedOut
        local.bindOwner(state.uid)
        val earned = local.earned()
        if (earned.isEmpty()) return EnglishPublishStatus.Nothing
        val now = clock()
        if (confirmed?.let { it.uid == state.uid && now - it.at < RECHECK_MS && it.ids.containsAll(earned.keys) } == true) return EnglishPublishStatus.UpToDate
        if (lastAttempt != Long.MIN_VALUE && now - lastAttempt < minGapMs) return EnglishPublishStatus.Pending
        lastAttempt = now
        val feed = when (val read = remote.feed()) {
            is AccountResult.Ok -> read.value
            is AccountResult.Err -> return EnglishPublishStatus.Pending
        }
        val self = feed.self
        val published = self.achievements.orEmpty().toSet()
        if (earned.keys.all { it in published }) {
            confirmed = Confirmed(state.uid, published, now)
            return EnglishPublishStatus.UpToDate
        }
        val ids = published + earned.keys
        val dates = self.achievementDates + earned.filterKeys { it !in published }
        return when (remote.publish(self, ids, dates)) {
            is AccountResult.Ok -> {
                confirmed = Confirmed(state.uid, ids, now)
                EnglishPublishStatus.Published
            }
            is AccountResult.Err -> EnglishPublishStatus.Failed
        }
    }
}
