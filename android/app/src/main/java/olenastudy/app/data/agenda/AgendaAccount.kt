package olenastudy.app.data.agenda

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import olenastudy.app.data.account.AccountProfileStreaks
import olenastudy.app.data.account.MathRewardsRemote
import olenastudy.app.data.account.RemoteWrite
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountState
import olenastudy.app.data.practice.PracticeStorage
import olenastudy.app.domain.agenda.AgendaJson
import olenastudy.app.domain.agenda.AgendaOp
import olenastudy.app.domain.agenda.AgendaOps
import olenastudy.app.domain.agenda.AgendaSnapshot
import olenastudy.app.domain.agenda.StudyData
import olenastudy.app.domain.agenda.WorkspaceSubject

/** Onde a Agenda fica neste aparelho. É cache da conta e fila de envio, nunca um modo separado. */
interface AgendaCache {
    suspend fun read(): AgendaSnapshot
    suspend fun write(snapshot: AgendaSnapshot)
}

/** O que dizer sobre a conta no topo da Agenda, como `agenda-sync-caption` do site. */
enum class AgendaSyncStatus { SignedOut, Syncing, Synced, Pending }

/**
 * Agenda da conta (`helenastudy.workspace.v1`). Toda mudança é guardada no aparelho e entra numa fila; o envio lê o que
 * a conta tem, aplica só as mudanças da fila e grava com condição. O que não está na fila fica como a conta deixou.
 * Cada mudança leva o dono de quando foi feita: a de uma conta nunca vai para outra, e a feita sem login vai para a
 * primeira que entrar.
 */
class AgendaAccount(
    private val cache: AgendaCache,
    private val storage: PracticeStorage,
    private val remote: MathRewardsRemote,
    private val account: StateFlow<AccountState>,
    private val onChanged: suspend () -> Unit = {},
    /** Criar ou concluir algo na Agenda conta para a sequência do dia. Excluir não conta. */
    private val onProgress: suspend (uid: String) -> Unit = {},
) {
    private class Entry(val owner: String?, val op: AgendaOp)

    private val mutex = Mutex()
    private val edits = MutableStateFlow(0L)
    private val state = MutableStateFlow(AgendaSyncStatus.Syncing)
    val status: StateFlow<AgendaSyncStatus> = state.asStateFlow()
    private val history = MutableStateFlow(storedStudy())
    /** O que a conta registrou de estudo (foco, práticas e estante), para o painel "Meu estudo". */
    val study: StateFlow<StudyData> = history.asStateFlow()

    private val accountZone = MutableStateFlow(storage.raw(ZONE))
    /** O fuso escolhido na conta, quando já foi lido. */
    val zone: StateFlow<String?> = accountZone.asStateFlow()

    private fun saveZone(value: String?) {
        storage.update(ZONE) { value }
        accountZone.value = value
    }

    private fun storedStudy(): StudyData = try {
        (storage.raw(STUDY)?.let { Json.parseToJsonElement(it) } as? JsonObject)?.let(StudyData::parse) ?: StudyData()
    } catch (_: SerializationException) { StudyData() }

    private fun saveStudy(root: JsonObject?) {
        val projection = root?.let(StudyData::projection)
        storage.update(STUDY) { projection?.toString() }
        history.value = projection?.let(StudyData::parse) ?: StudyData()
    }

    @OptIn(FlowPreview::class)
    fun start(scope: CoroutineScope) {
        scope.launch { combine(account, edits) { current, _ -> current }.debounce(QUIET_MS).collect { sync() } }
    }

    /** Aplica uma mudança no aparelho na hora e deixa na fila para a conta. */
    suspend fun change(transform: (AgendaSnapshot) -> AgendaSnapshot) {
        mutex.withLock {
            val before = cache.read().copy(subjects = subjects())
            val after = transform(before)
            val ops = AgendaOps.between(before, after)
            if (ops.isEmpty()) return
            val owner = (account.value as? AccountState.SignedIn)?.uid
            enqueue(ops.map { Entry(owner, it) })
            saveSubjects(after.subjects)
            cache.write(after)
            state.value = if (owner == null) AgendaSyncStatus.SignedOut else AgendaSyncStatus.Pending
        }
        edits.update { it + 1 }
        onChanged()
    }

    fun subjects(): List<WorkspaceSubject> = try {
        (storage.raw(SUBJECTS)?.let { Json.parseToJsonElement(it) } as? JsonArray)?.mapNotNull { row ->
            val item = row as? JsonObject ?: return@mapNotNull null
            val id = (item["id"] as? JsonPrimitive)?.content ?: return@mapNotNull null
            WorkspaceSubject(id, (item["name"] as? JsonPrimitive)?.content.orEmpty())
        }.orEmpty()
    } catch (_: SerializationException) { emptyList() }

    private fun saveSubjects(subjects: List<WorkspaceSubject>) {
        storage.update(SUBJECTS) { _ ->
            JsonArray(subjects.map { JsonObject(mapOf("id" to JsonPrimitive(it.id), "name" to JsonPrimitive(it.name))) }).toString()
        }
    }

    private fun queue(): List<Entry> = try {
        (storage.raw(QUEUE)?.let { Json.parseToJsonElement(it) } as? JsonArray)?.mapNotNull { row ->
            val item = row as? JsonObject ?: return@mapNotNull null
            val op = (item["change"] as? JsonObject)?.let(AgendaOps::decode) ?: return@mapNotNull null
            Entry((item["owner"] as? JsonPrimitive)?.takeIf { it.isString }?.content, op)
        }.orEmpty()
    } catch (_: SerializationException) { emptyList() }

    private fun saveQueue(entries: List<Entry>) {
        storage.update(QUEUE) { _ ->
            if (entries.isEmpty()) null else JsonArray(entries.map {
                JsonObject(mapOf("owner" to (it.owner?.let(::JsonPrimitive) ?: JsonNull), "change" to AgendaOps.encode(it.op)))
            }).toString()
        }
    }

    private fun enqueue(entries: List<Entry>) = saveQueue(queue() + entries)

    private fun mine(uid: String) = queue().filter { it.owner == null || it.owner == uid }

    /** Traz o que a conta tem e envia o que está na fila. Verdadeiro quando o aparelho e a conta ficaram iguais. */
    suspend fun sync(): Boolean {
        val changed = mutex.withLock { synchronise() }
        if (changed) onChanged()
        return state.value == AgendaSyncStatus.Synced
    }

    /** Devolve verdadeiro quando o que está guardado no aparelho mudou. */
    private suspend fun synchronise(): Boolean {
        val current = account.value
        if (current is AccountState.SignedOut) {
            state.value = AgendaSyncStatus.SignedOut
            // Saiu da conta: a Agenda dela não fica à mostra. O que ainda não foi enviado continua na fila.
            if (storage.raw(OWNER) == null) return false
            storage.update(OWNER) { null }
            saveSubjects(emptyList())
            saveStudy(null)
            saveZone(null)
            cache.write(AgendaSnapshot())
            return true
        }
        val uid = (current as? AccountState.SignedIn)?.uid ?: return false
        var wiped = false
        val owner = storage.raw(OWNER)
        if (owner != null && owner != uid) {
            saveSubjects(emptyList())
            saveStudy(null)
            saveZone(null)
            cache.write(AgendaSnapshot())
            storage.update(OWNER) { null }
            wiped = true
        }
        state.value = AgendaSyncStatus.Syncing
        repeat(ATTEMPTS) {
            val read = (remote.read(uid, AccountProfileStreaks.WORKSPACE_KEY) as? AccountResult.Ok)?.value ?: return pending(wiped)
            // Conta sem espaço de estudos ainda: a fila espera, para não valer por cima do que um navegador não enviou.
            val root = read.text?.let(AgendaJson::workspace) ?: return pending(wiped)
            if ((account.value as? AccountState.SignedIn)?.uid != uid) return wiped
            if (storage.raw(OWNER) == null) adopt(root, uid)
            val waiting = mine(uid)
            val next = AgendaOps.apply(root, waiting.map { it.op })
            if (next != root) {
                val written = remote.write(uid, AccountProfileStreaks.WORKSPACE_KEY, next.toString(), read.etag)
                if (written !is AccountResult.Ok) return pending(wiped)
                if (written.value == RemoteWrite.Changed) return@repeat
            }
            if ((account.value as? AccountState.SignedIn)?.uid != uid) return wiped
            saveQueue(queue().filterNot { entry -> waiting.any { it.owner == entry.owner && it.op == entry.op } })
            if (waiting.any { it.op !is AgendaOp.Remove }) onProgress(uid)
            val snapshot = AgendaJson.snapshot(next)
            val before = cache.read()
            saveSubjects(snapshot.subjects)
            saveStudy(next)
            cache.write(snapshot)
            storage.update(OWNER) { uid }
            (remote.read(uid, AccountProfileStreaks.AGENDA_ZONE_KEY) as? AccountResult.Ok)?.value?.text
                ?.takeIf { it.length <= 64 && (account.value as? AccountState.SignedIn)?.uid == uid }?.let(::saveZone)
            state.value = AgendaSyncStatus.Synced
            return wiped || before.events != snapshot.events || before.tasks != snapshot.tasks
        }
        return pending(wiped)
    }

    private fun pending(changed: Boolean): Boolean {
        state.value = AgendaSyncStatus.Pending
        return changed
    }

    /**
     * Primeira vez que o aparelho encontra a conta: o que foi criado antes de a Agenda sincronizar entra na fila, só
     * quando a conta ainda não tem aquele item.
     */
    private suspend fun adopt(root: JsonObject, uid: String) {
        if (storage.raw(ADOPTED) != null) return
        val local = cache.read()
        val remoteAgenda = AgendaJson.snapshot(root)
        val queued = queue().map { it.op.id }.toSet()
        val events = remoteAgenda.events.map { it.id }.toSet()
        val tasks = remoteAgenda.tasks.map { it.id }.toSet()
        enqueue(
            local.tasks.filter { it.id !in tasks && it.id !in queued }.map { Entry(uid, AgendaOp.Put(AgendaOp.TASKS, AgendaJson.json(it))) } +
                local.events.filter { it.id !in events && it.id !in queued }.map { Entry(uid, AgendaOp.Put(AgendaOp.EVENTS, AgendaJson.json(it))) },
        )
        storage.update(ADOPTED) { "1" }
    }

    private companion object {
        const val QUIET_MS = 2_000L
        const val ATTEMPTS = 3
        const val QUEUE = "olena.agenda.pending.v1"
        const val OWNER = "olena.agenda.owner.v1"
        const val SUBJECTS = "olena.agenda.subjects.v1"
        const val ADOPTED = "olena.agenda.adopted.v1"
        const val STUDY = "olena.agenda.study.v1"
        const val ZONE = "olena.agenda.zone.v1"
    }
}
