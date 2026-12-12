package olenastudy.app.data.practice

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import olenastudy.app.data.account.AccountProfileStreaks
import olenastudy.app.data.account.MathRewardsRemote
import olenastudy.app.data.account.RemoteWrite
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountState
import olenastudy.app.data.math.MathLocalStore
import olenastudy.app.domain.english.EnglishDeviceRecord
import olenastudy.app.domain.practice.PracticeActivities

/**
 * Envia a fila de práticas ao espaço de estudos da conta (`helenastudy.workspace.v1`), o mesmo registro do site.
 * Só acrescenta em `practiceActivities`, com gravação condicional. Conta que ainda não tem espaço de estudos (nunca
 * abriu o site) fica com a fila no aparelho: criar um espaço daqui poderia valer por cima do que um navegador ainda
 * não enviou.
 */
class PracticeUploader(
    private val queue: PracticeQueue,
    private val storage: PracticeStorage,
    private val remote: MathRewardsRemote,
    private val account: StateFlow<AccountState>,
    private val onSent: () -> Unit = {},
) {
    private val mutex = Mutex()

    /** Envia quando as respostas param por alguns segundos: o registro da conta é grande para baixar a cada questão. */
    @OptIn(FlowPreview::class)
    fun start(scope: CoroutineScope, changes: Flow<Long>) {
        scope.launch { combine(account, changes) { state, _ -> state }.debounce(QUIET_MS).collect { syncNow() } }
    }

    /** Verdadeiro quando não sobrou nada desta conta para enviar. */
    suspend fun syncNow(): Boolean = mutex.withLock {
        val uid = (account.value as? AccountState.SignedIn)?.uid ?: return@withLock false
        recover(uid)
        repeat(ATTEMPTS) {
            val pending = queue.pending(uid)
            if (pending.isEmpty()) return@withLock true
            val read = (remote.read(uid, AccountProfileStreaks.WORKSPACE_KEY) as? AccountResult.Ok)?.value ?: return@withLock false
            val appended = PracticeActivities.append(read.text ?: return@withLock false, pending) ?: return@withLock false
            if (appended.added > 0) {
                val written = remote.write(uid, AccountProfileStreaks.WORKSPACE_KEY, appended.text, read.etag)
                if (written !is AccountResult.Ok) return@withLock false
                // Outro aparelho gravou no meio: lê de novo e junta outra vez.
                if (written.value == RemoteWrite.Changed) return@repeat
            }
            queue.sent(uid, pending)
            if (appended.added > 0) onSent()
            return@withLock true
        }
        false
    }

    /** Uma vez por conta: coloca na fila as respostas de Inglês jogadas antes desta versão. */
    private fun recover(uid: String) {
        if (storage.owner() != uid || storage.raw(RECOVERED + uid) != null) return
        val record = EnglishDeviceRecord.parse(storage.raw(EnglishDeviceRecord.KEY)) ?: return
        val history = record.play["history"] as? JsonObject ?: return
        val recovered = PracticeActivities.recoverEnglish(history, receipts(), record.playAt)
        if (queue.addAll(recovered, uid)) storage.update(RECOVERED + uid) { "1" }
    }

    private fun receipts(): Set<String> = try {
        val ledger = storage.raw(MathLocalStore.XP_LEDGER_KEY)?.let { Json.parseToJsonElement(it) as? JsonObject }
        (ledger?.get("receipts") as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content }?.toSet().orEmpty()
    } catch (_: SerializationException) { emptySet() }

    private companion object {
        const val QUIET_MS = 8_000L
        const val ATTEMPTS = 3
        const val RECOVERED = "olena.practice.recovered."
    }
}
