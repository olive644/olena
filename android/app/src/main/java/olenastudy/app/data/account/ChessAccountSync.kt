package olenastudy.app.data.account

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountState
import olenastudy.app.domain.chess.ChessRecord

/** O progresso de xadrez deste aparelho, visto por quem sincroniza. */
interface ChessSyncLocal {
    fun ownsFor(uid: String): Boolean
    fun export(): ChessRecord
    fun adopt(record: ChessRecord)
}

/**
 * Leva o xadrez para a conta e traz o dos outros aparelhos. Lê, junta e grava só se mudou, com gravação condicional: se outro aparelho
 * gravou no meio, lê de novo. Sem conexão, o progresso continua no aparelho e vai na próxima vez.
 */
class ChessAccountSync(
    private val remote: MathRewardsRemote,
    private val account: StateFlow<AccountState>,
    private val local: () -> ChessSyncLocal,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val mutex = Mutex()
    private var scope: CoroutineScope? = null
    private var followUp = false
    private var last: Pair<String, Long>? = null

    @OptIn(FlowPreview::class)
    fun start(scope: CoroutineScope, changes: Flow<Long>, background: Flow<Unit> = emptyFlow()) {
        this.scope = scope
        scope.launch { combine(account, changes) { state, _ -> state }.debounce(4_000).collect { settled() } }
        scope.launch { background.collect { syncNow() } }
    }

    /** Numa sequência de partidas, uma gravação por minuto basta. */
    private suspend fun settled() {
        val uid = (account.value as? AccountState.SignedIn)?.uid ?: return
        val wait = last?.takeIf { it.first == uid }?.let { GAP_MS - (clock() - it.second) }?.takeIf { it in 1..GAP_MS }
        if (wait == null) { syncNow(); return }
        if (followUp) return
        followUp = true
        scope?.launch {
            delay(wait)
            followUp = false
            syncNow()
        }
    }

    /** Verdadeiro quando a conta e o aparelho ficaram iguais. */
    suspend fun syncNow(): Boolean = mutex.withLock {
        val uid = (account.value as? AccountState.SignedIn)?.uid ?: return@withLock false
        last = uid to clock()
        val device = local()
        if (!device.ownsFor(uid)) return@withLock false
        repeat(ATTEMPTS) {
            val read = (remote.read(uid, ChessRecord.KEY) as? AccountResult.Ok)?.value ?: return@withLock false
            // Um registro que este app não entende nunca é regravado.
            val saved = if (read.text == null) ChessRecord() else ChessRecord.parse(read.text) ?: return@withLock false
            if ((account.value as? AccountState.SignedIn)?.uid != uid) return@withLock false
            val merged = ChessRecord.merge(device.export(), saved)
            device.adopt(merged)
            if (merged == saved || merged.total().let { it.games == 0 && it.xp == 0 } && read.text == null) return@withLock true
            when (val sent = remote.write(uid, ChessRecord.KEY, merged.serialize(), read.etag)) {
                is AccountResult.Err -> return@withLock false
                is AccountResult.Ok -> if (sent.value == RemoteWrite.Sent) return@withLock true
            }
        }
        false
    }

    private companion object {
        const val ATTEMPTS = 3
        const val GAP_MS = 60_000L
    }
}
