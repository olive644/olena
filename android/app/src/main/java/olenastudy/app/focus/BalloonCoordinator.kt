package olenastudy.app.focus

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.data.settings.AppPreferences
import olenastudy.app.data.settings.SettingFlags
import olenastudy.app.data.settings.flag

/** Onde a escolha "balão ligado" é guardada. */
interface BalloonFlagStore {
    suspend fun load(): Boolean
    suspend fun save(enabled: Boolean)
}

/** Resultado de pedir ao sistema para iniciar o serviço do balão. A falha traz o tipo do erro (sem dados do usuário). */
sealed interface StartResult {
    data object Started : StartResult
    data class Failed(val reason: String) : StartResult
}

/**
 * Liga a preferência, a permissão de sobreposição e a sessão do Pomodoro. Vive no escopo do app e
 * NÃO tem relógio nem controlador próprios: só observa o FocusController único e inicia o serviço.
 *
 * O serviço é iniciado aqui porque o app está à frente quando o usuário liga o balão ou inicia o
 * Pomodoro. No Android 15 ou mais novo, iniciar serviço em primeiro plano em segundo plano pela
 * isenção do SYSTEM_ALERT_WINDOW exige uma janela de overlay já visível, então nada aqui tenta isso.
 *
 * O início pode ser recusado se o app ainda não é elegível (ex.: a atividade acabou de iniciar e ainda não está
 * "resumed"), e antes essa falha era engolida e nunca repetida. Agora o início espera o app estar à frente de
 * verdade, tenta de novo de forma LIMITADA (poucas tentativas com espera crescente), confere que o serviço
 * realmente existe e, se não conseguir, desliga o balão com a falha visível (nunca fica em laço).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BalloonCoordinator(
    private val scope: CoroutineScope,
    private val store: BalloonFlagStore,
    private val canDrawOverlays: () -> Boolean,
    private val snapshots: () -> Flow<FocusSnapshot?>,
    private val appVisible: StateFlow<Boolean>,
    private val clock: () -> Long,
    private val startService: () -> StartResult,
    private val appResumed: StateFlow<Boolean> = appVisible,
    private val isServiceAlive: () -> Boolean = { true },
    private val retryDelaysMs: List<Long> = listOf(500L, 1_500L, 3_000L),
    private val aliveCheckDelayMs: Long = 1_500L,
    private val resumeWaitMs: Long = 2_000L,
) {
    private val _state = MutableStateFlow(BalloonState())
    val state: StateFlow<BalloonState> = _state.asStateFlow()
    private val _overlayDismissed = MutableStateFlow(false)

    /** Balão dispensado no X: a janela some, mas serviço e notificação continuam. Volta pelo launcher do Foco. */
    val overlayDismissed: StateFlow<Boolean> = _overlayDismissed.asStateFlow()

    private val _startFailure = MutableStateFlow<String?>(null)

    /** Motivo da última falha ao iniciar o serviço (tipo do erro ou "service-not-running"); nulo quando deu certo. */
    val startFailure: StateFlow<String?> = _startFailure.asStateFlow()
    private var started = false
    private var persisted = false

    fun start() {
        if (started) return
        started = true
        scope.launch {
            val enabled = store.load()
            persisted = enabled
            update(if (enabled) BalloonState(true, BalloonStatus.On).refresh(canDrawOverlays()) else BalloonState())
            // Voltar ao app confere a permissão: revogada some o balão; concedida na tela do sistema também.
            launch { appVisible.collect { if (it) update(_state.value.refresh(canDrawOverlays())) } }
            val loop = this
            launch {
                var requested = false
                var latest: FocusSnapshot? = null
                var startJob: Job? = null
                // Só com o app à frente: é quando o Android permite iniciar o serviço, e um processo acordado só
                // pelo alarme (app fechado) nem chega a criar o controlador, preservando o aviso de fim de fase.
                combine(_state.map { it.enabled }.distinctUntilChanged(), appVisible) { enabled, visible -> enabled && visible }
                    .distinctUntilChanged()
                    .flatMapLatest { active ->
                        if (!active) emptyFlow() else flow {
                            requested = false
                            emitAll(snapshots())
                        }
                    }
                    .collect { snapshot ->
                        latest = snapshot
                        val run = BalloonPolicy.runService(_state.value.enabled, canDrawOverlays(), BalloonPolicy.sessionActive(snapshot, clock()))
                        if (!run) {
                            requested = false
                            startJob?.cancel()
                            startJob = null
                        } else if (!requested) {
                            requested = true
                            startJob?.cancel()
                            startJob = loop.launch {
                                if (!startWithRetry { latest }) requested = false
                            }
                        }
                    }
            }
        }
    }

    /**
     * Inicia o serviço com o app à frente, repetindo de forma limitada. Devolve true se o serviço ficou de pé.
     * Para de tentar se as condições deixam de valer (balão desligado, app em segundo plano, sem permissão ou
     * sessão acabou). Esgotadas as tentativas, desliga o balão com a mensagem de falha (visível, sem laço).
     */
    private suspend fun startWithRetry(latest: () -> FocusSnapshot?): Boolean {
        fun wanted() = BalloonPolicy.runService(
            _state.value.enabled && appVisible.value, canDrawOverlays(), BalloonPolicy.sessionActive(latest(), clock()),
        )
        // O Android só aceita iniciar o serviço com o app realmente à frente: espera um pouco pela atividade "resumed".
        withTimeoutOrNull(resumeWaitMs) { appResumed.first { it } }
        var attempt = 0
        while (true) {
            if (!wanted()) return false
            when (val result = startService()) {
                StartResult.Started -> {
                    delay(aliveCheckDelayMs)
                    if (!wanted() || isServiceAlive()) {
                        _startFailure.value = null
                        return true
                    }
                    _startFailure.value = "service-not-running"
                }
                is StartResult.Failed -> _startFailure.value = result.reason
            }
            if (attempt >= retryDelaysMs.size) {
                onOverlayFailed()
                return false
            }
            delay(retryDelaysMs[attempt++])
        }
    }

    /** Toque no launcher: devolve true quando é preciso abrir a tela de permissão do sistema. */
    fun requestEnable(): Boolean {
        val next = _state.value.requestEnable(canDrawOverlays())
        update(next)
        return next.status == BalloonStatus.AwaitingPermission
    }

    /**
     * Gesto explícito de iniciar ou retomar a contagem do Pomodoro (o único gatilho que liga o balão). Devolve true se
     * é preciso abrir a tela de permissão do sistema, uma vez, por esse gesto. Se o balão estava dispensado no X, o
     * gesto o mostra de novo; negar a permissão não repete o pedido e a contagem segue sem balão.
     */
    fun onPomodoroStartGesture(): Boolean {
        val result = _state.value.onPomodoroStartGesture(canDrawOverlays())
        update(result.state)
        if (result.action == StartGestureAction.ShowAgain) showOverlayAgain()
        return result.action == StartGestureAction.AskPermission
    }

    /** Retorno da tela de permissão do sistema (qualquer resultado: só o estado da permissão vale). */
    fun onPermissionResult() = update(_state.value.permissionResult(canDrawOverlays()))

    fun requestDisable() = update(_state.value.disable())

    /** A tela de permissão não existe neste aparelho. */
    fun onPermissionScreenMissing() = update(_state.value.unsupported())

    /** O serviço não conseguiu criar a janela com a permissão ainda concedida: desliga e avisa (não é revogação). */
    fun onOverlayFailed() = update(_state.value.overlayFailed())

    /** A pessoa soltou o balão sobre o X: só a janela some (o serviço e a notificação seguem, sem nova permissão). */
    fun dismissOverlay() {
        if (_state.value.enabled) _overlayDismissed.value = true
    }

    /** Mostra o balão de novo (launcher do Foco, ou fim da sessão: a próxima sessão volta a mostrar). */
    fun showOverlayAgain() {
        _overlayDismissed.value = false
    }

    /** O serviço notou a permissão revogada (ou o sistema recusou a janela). */
    fun onPermissionLost() = update(_state.value.refresh(false))

    fun dismissMessage() {
        val s = _state.value
        if (!s.enabled && s.status != BalloonStatus.AwaitingPermission) update(BalloonState())
    }

    private fun update(next: BalloonState) {
        _state.value = next
        if (!next.enabled) _overlayDismissed.value = false
        if (persisted != next.enabled) {
            persisted = next.enabled
            scope.launch { store.save(next.enabled) }
        }
    }
}

/** Guarda "balão ligado" nas preferências do aparelho (DataStore). */
class PreferencesBalloonFlagStore(private val preferences: AppPreferences) : BalloonFlagStore {
    override suspend fun load(): Boolean = preferences.snapshot.first().flag(SettingFlags.FocusBalloon)

    override suspend fun save(enabled: Boolean) = preferences.set(SettingFlags.FocusBalloon, enabled)
}
