package olenastudy.app.data.math

import olenastudy.app.data.onboarding.OnboardingMerge
import olenastudy.app.data.onboarding.OnboardingRecord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import olenastudy.app.data.account.AccountStateKeys
import olenastudy.app.data.account.MathRewardsRemote
import olenastudy.app.data.account.RemoteWrite
import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountState
import olenastudy.app.domain.english.EnglishDeviceRecord
import olenastudy.app.domain.english.EnglishLedger

/** O lado do aparelho que o sincronizador usa (o [MathLocalStore] em produção, uma cópia em memória nos testes). */
interface MathRewardsLocal {
    fun itemRaw(key: String): String?
    fun replaceItemIf(key: String, expected: String?, next: String?): Boolean
    fun syncOwner(): String?
    fun syncMeta(key: String): String?
    fun writeSyncMeta(owner: Map<String, String?>): Boolean
}

/** Um registro da conta que o app mantém igual ao do aparelho: a chave, o nome nos metadados e a regra de mesclagem. */
internal class SyncedItem(
    val key: String,
    /** Chave do registro na conta; difere de [key] quando o aparelho guarda só uma parte dele (o XP mora dentro do perfil). */
    val remoteKey: String,
    val name: String,
    val merge: (base: String?, local: String, remote: String) -> MathRewardsMergeResult,
    val same: (merged: String, remote: String?) -> Boolean,
    /** Mínimo entre duas gravações na conta (0 = sem espera). Poupa o banco em registros que mudam a cada resposta. */
    val minWriteGapMs: Long = 0,
) {
    fun base(uid: String) = "sync.$name.base.$uid"
    fun stash(uid: String) = "sync.$name.stash.$uid"
    fun conflict(uid: String) = "sync.$name.conflict.$uid"

    companion object {
        /** Pontos, Poeira cósmica e cartas (helena.mathPlaceRewards.v1). */
        val REWARDS = SyncedItem(MathLocalStore.MATH_PLACE_REWARDS_KEY, MathLocalStore.MATH_PLACE_REWARDS_KEY, "mathRewards", MathRewardsMerge::merge, MathAccountSync::sameRewards)

        /** Progresso das fases e porcentagem de cada lugar (helena.mathGame.v5). */
        val MASTERY = SyncedItem("helena.mathGame.v5", "helena.mathGame.v5", "mathMastery", MathMasteryMerge::merge, MathMasteryMerge::same)
        
        /** Livro de XP (helena.room-xp.v1), guardado na conta dentro do perfil (helena.profile.v1). */
        val XP = SyncedItem(MathLocalStore.XP_LEDGER_KEY, AccountStateKeys.PROFILE, "xp", XpAccountMerge::merge, XpAccountMerge::same)

        /** Pontos e Poeira de Inglês (helena.englishRewards.v1), com a mesma mescla da Matemática, como na web. */
        val ENGLISH_REWARDS = SyncedItem(MathLocalStore.ENGLISH_REWARDS_KEY, MathLocalStore.ENGLISH_REWARDS_KEY, "englishRewards", MathRewardsMerge::merge, MathAccountSync::sameRewards)

        /** Livro do progresso de Inglês (helena.englishProgress.v1): união das questões resolvidas e partes confirmadas. */
        val ENGLISH_PROGRESS = SyncedItem(EnglishLedger.KEY, EnglishLedger.KEY, "englishProgress", EnglishLedgerMerge::merge, EnglishLedgerMerge::same)

        /** Revisão, histórico e contadores de conquistas de Inglês (só o app usa; o site ignora). */
        val ENGLISH_DEVICE = SyncedItem(EnglishDeviceRecord.KEY, EnglishDeviceRecord.KEY, "englishDevice", EnglishDeviceMerge::merge, EnglishDeviceMerge::same, minWriteGapMs = 30_000)

        /** Onboarding concluído (helena.onboarding.v1), o mesmo registro do site: a conta que já passou por ele não repete as perguntas. */
        val ONBOARDING = SyncedItem(OnboardingRecord.KEY, OnboardingRecord.KEY, "onboarding", OnboardingMerge::merge, OnboardingMerge::same)
        val ALL = listOf(REWARDS, MASTERY, XP, ENGLISH_REWARDS, ENGLISH_PROGRESS, ENGLISH_DEVICE, ONBOARDING)
    }
}

/** Situação do envio à conta, para a tela dizer a verdade (nunca "salvo na nuvem" sem ter salvo). */
enum class MathSyncStatus {
    /** Ainda lendo a conta deste aparelho. */
    Idle,

    /** Sem login: a Poeira e as cartas ficam só neste aparelho até entrar. */
    SignedOut,
    Syncing,

    /** A conta tem o mesmo registro que o aparelho. */
    Synced,

    /** Sem conexão (ou o servidor falhou): o envio à conta está pendente e tenta de novo. */
    Pending,

    /** Os dois lados tinham cartas diferentes para a mesma Poeira: uma cópia dos dois ficou guardada. */
    Conflict,

    /** A conta recusou o envio (login vencido ou regra): é preciso entrar de novo. */
    Failed,
}

/**
 * Sincroniza `helena.mathPlaceRewards.v1` (pontos, Poeira cósmica e cartas reveladas) com a conta, como o
 * `use-cloud-sync` da web faz com a mesma chave: lê o item da conta, mescla em três vias com o último combinado
 * ([MathRewardsMerge]), grava o resultado no aparelho e, se mudou, na conta com gravação condicional.
 *
 * Isolamento entre contas: o registro do aparelho tem dono. Ao entrar em outra conta, o que ainda não tinha ido
 * para a conta anterior fica reservado para ela e o aparelho passa a mostrar o da conta nova; ao sair, o mesmo
 * acontece e o aparelho fica vazio. O que foi jogado sem login vai para a primeira conta que entrar.
 */
class MathAccountSync(
    private val local: MathRewardsLocal,
    private val remote: MathRewardsRemote,
    private val account: StateFlow<AccountState>,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val mutex = Mutex()
    private var scope: CoroutineScope? = null
    private var followUp = false

    /** Quando cada registro com espera foi sincronizado pela última vez. */
    private val touched = mutableMapOf<String, Long>()
    private val _status = MutableStateFlow(MathSyncStatus.Idle)
    val status: StateFlow<MathSyncStatus> = _status.asStateFlow()

    /** Sincroniza ao entrar, ao sair e um pouco depois de cada mudança do registro. */
    @OptIn(FlowPreview::class)
    fun start(scope: CoroutineScope, changes: Flow<Long>) {
        this.scope = scope
        scope.launch {
            combine(account, changes) { state, _ -> state }.debounce(1_500).collect { syncNow() }
        }
    }

    suspend fun syncNow(): MathSyncStatus = mutex.withLock {
        val result = when (val state = account.value) {
            AccountState.Restoring -> MathSyncStatus.Idle
            AccountState.SignedOut -> {
                SyncedItem.ALL.forEach(::leave)
                local.writeSyncMeta(mapOf(MathLocalStore.SYNC_OWNER_KEY to null))
                MathSyncStatus.SignedOut
            }
            is AccountState.SignedIn -> {
                _status.value = MathSyncStatus.Syncing
                val owner = local.syncOwner()
                if (owner != state.uid) {
                    // Troca de dono: o que não foi enviado fica reservado, e só então o dono muda.
                    val moved = SyncedItem.ALL.map { adopt(it, owner, state.uid) }
                    if (moved.all { it }) local.writeSyncMeta(SyncedItem.ALL.associate { it.stash(state.uid) to null } + (MathLocalStore.SYNC_OWNER_KEY to state.uid))
                }
                if (local.syncOwner() != state.uid) MathSyncStatus.Pending
                else SyncedItem.ALL.map { syncItem(it, state.uid) }.reduce(::worse)
            }
        }
        _status.value = result
        result
    }

    /** O pior resultado entre os registros: falha, conflito, pendência e só então sincronizado. */
    private fun worse(a: MathSyncStatus, b: MathSyncStatus): MathSyncStatus = listOf(MathSyncStatus.Failed, MathSyncStatus.Conflict, MathSyncStatus.Pending, MathSyncStatus.SignedOut).firstOrNull { it == a || it == b } ?: MathSyncStatus.Synced

    /** Sem login: reserva o que a conta anterior ainda não recebeu e esvazia o aparelho. */
    private fun leave(item: SyncedItem) {
        val owner = local.syncOwner() ?: return
        val current = local.itemRaw(item.key)
        val unsent = current != null && current != local.syncMeta(item.base(owner))
        if (!local.writeSyncMeta(mapOf(item.stash(owner) to if (unsent) current else local.syncMeta(item.stash(owner))))) return
        local.replaceItemIf(item.key, current, null)
    }

    /** Passa o registro do aparelho para a conta [uid], sem levar junto o de outra conta. Falso se o jogo gravou no meio. */
    private fun adopt(item: SyncedItem, owner: String?, uid: String): Boolean {
        val current = local.itemRaw(item.key)
        val stash = local.syncMeta(item.stash(uid))
        val next = if (owner != null) {
            // O que a conta anterior ainda não recebeu fica reservado para ela, nunca vai para esta.
            if (current != null && current != local.syncMeta(item.base(owner)) &&
                !local.writeSyncMeta(mapOf(item.stash(owner) to current))) return false
            stash ?: local.syncMeta(item.base(uid))
        } else if (stash != null && current != null) {
            item.merge(local.syncMeta(item.base(uid)), stash, current).value
        } else stash ?: current
        return local.replaceItemIf(item.key, current, next)
    }

    /** Registros com espera mínima (item.minWriteGapMs): dentro da espera nada é lido nem gravado e uma nova rodada é marcada. */
    private fun waiting(item: SyncedItem): Boolean {
        if (item.minWriteGapMs <= 0) return false
        val now = clock()
        val last = touched[item.key]
        if (last != null && now - last in 0 until item.minWriteGapMs) {
            later(item.minWriteGapMs - (now - last))
            return true
        }
        touched[item.key] = now
        return false
    }

    private fun later(ms: Long) {
        val scope = scope ?: return
        if (followUp) return
        followUp = true
        scope.launch {
            kotlinx.coroutines.delay(ms + 100)
            followUp = false
            syncNow()
        }
    }

    private suspend fun syncItem(item: SyncedItem, uid: String): MathSyncStatus {
        if (waiting(item)) return MathSyncStatus.Syncing
        repeat(ATTEMPTS) {
            val before = local.itemRaw(item.key)
            val base = local.syncMeta(item.base(uid))
            val read = when (val r = remote.read(uid, item.remoteKey)) {
                is AccountResult.Ok -> r.value
                is AccountResult.Err -> return statusFor(r.failure)
            }
            val merged = item.merge(base, before ?: "{}", read.text ?: "{}")
            if (merged.conflict) {
                // Como a web: guarda os três lados antes de seguir.
                local.writeSyncMeta(mapOf(item.conflict(uid) to conflictCopy(base, before, read.text)))
            }
            // Registro da conta ilegível para o app: nunca é regravado (apagaria o que o app não entende).
            if (merged.unreadable) return MathSyncStatus.Conflict
            if (!(before == null && item.same(merged.value, null)) && !local.replaceItemIf(item.key, before, merged.value)) return@repeat
            if (merged.remote != null && !item.same(merged.remote, read.text)) {
                when (val w = remote.write(uid, item.remoteKey, merged.remote, read.etag)) {
                    is AccountResult.Err -> return statusFor(w.failure)
                    is AccountResult.Ok -> if (w.value == RemoteWrite.Changed) return@repeat
                }
            }
            local.writeSyncMeta(mapOf(item.base(uid) to merged.value))
            return if (merged.conflict) MathSyncStatus.Conflict else MathSyncStatus.Synced
        }
        return MathSyncStatus.Pending
    }

    private fun statusFor(failure: AccountFailure): MathSyncStatus = when (failure) {
        AccountFailure.Offline, AccountFailure.Timeout, AccountFailure.Server, AccountFailure.RateLimited, AccountFailure.AccountChanged -> MathSyncStatus.Pending
        AccountFailure.NotSignedIn -> MathSyncStatus.SignedOut
        else -> MathSyncStatus.Failed
    }

    internal companion object {
        const val ATTEMPTS = 3

        /** Mesmo conteúdo, mesmo que a ordem dos campos seja outra (a web e o app escrevem em ordens diferentes). */
        fun sameRewards(a: String, b: String?): Boolean {
            if (b == null) return MathRewardsCodec.parse(a).isEmpty()
            return runCatching {
                kotlinx.serialization.json.Json.parseToJsonElement(a) == kotlinx.serialization.json.Json.parseToJsonElement(b)
            }.getOrDefault(false)
        }

        fun conflictCopy(base: String?, local: String?, remote: String?): String =
            kotlinx.serialization.json.JsonObject(
                mapOf(
                    "createdAt" to kotlinx.serialization.json.JsonPrimitive(System.currentTimeMillis()),
                    "base" to kotlinx.serialization.json.JsonPrimitive(base),
                    "local" to kotlinx.serialization.json.JsonPrimitive(local),
                    "remote" to kotlinx.serialization.json.JsonPrimitive(remote),
                ),
            ).toString()
    }
}
