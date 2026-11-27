package olenastudy.app.focus

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.data.settings.AppPreferences
import olenastudy.app.data.settings.SettingFlags
import olenastudy.app.data.settings.flag

/** Onde a escolha "balão ligado" é guardada. */
interface BalloonFlagStore {
    suspend fun load(): Boolean
    suspend fun save(enabled: Boolean)
}

/**
 * Liga a preferência, a permissão de sobreposição e a sessão do Pomodoro. Vive no escopo do app e
 * NÃO tem relógio nem controlador próprios: só observa o FocusController único e inicia o serviço.
 *
 * O serviço é iniciado aqui porque o app está à frente quando o usuário liga o balão ou inicia o
 * Pomodoro. No Android 15 ou mais novo, iniciar serviço em primeiro plano em segundo plano pela
 * isenção do SYSTEM_ALERT_WINDOW exige uma janela de overlay já visível, então nada aqui tenta isso.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BalloonCoordinator(
    private val scope: CoroutineScope,
    private val store: BalloonFlagStore,
    private val canDrawOverlays: () -> Boolean,
    private val snapshots: () -> Flow<FocusSnapshot?>,
    private val appVisible: StateFlow<Boolean>,
    private val clock: () -> Long,
    private val startService: () -> Boolean,
) {
    private val _state = MutableStateFlow(BalloonState())
    val state: StateFlow<BalloonState> = _state.asStateFlow()
    private val _overlayDismissed = MutableStateFlow(false)

    /** Balão dispensado no X: a janela some, mas serviço e notificação continuam. Volta pelo launcher do Foco. */
    val overlayDismissed: StateFlow<Boolean> = _overlayDismissed.asStateFlow()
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
            launch {
                var requested = false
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
                        val run = BalloonPolicy.runService(_state.value.enabled, canDrawOverlays(), BalloonPolicy.sessionActive(snapshot, clock()))
                        if (!run) requested = false
                        else if (!requested) requested = startService()
                    }
            }
        }
    }

    /** Toque no launcher: devolve true quando é preciso abrir a tela de permissão do sistema. */
    fun requestEnable(): Boolean {
        val next = _state.value.requestEnable(canDrawOverlays())
        update(next)
        return next.status == BalloonStatus.AwaitingPermission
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
