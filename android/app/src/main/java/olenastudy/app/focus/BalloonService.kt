package olenastudy.app.focus

import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.util.Log
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.core.app.ServiceCompat
import androidx.core.view.ViewCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import olenastudy.app.R
import olenastudy.app.data.settings.AppPreferences
import olenastudy.app.data.settings.SettingFlags
import olenastudy.app.data.settings.flag
import olenastudy.app.data.ReadState
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.olenaApp
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.PomodoroDial

private const val NOTIFICATION_ID = 2002
private const val PREFS = "focus_balloon_position"
// O balão é o próprio dial do Foco, solto: a janela mede exatamente o dial (proporção 454:430 do dial do
// Foco, 90 x 85 dp), sem cartão nem folga. É esse tamanho que o arrasto e os limites da tela usam, e a área
// de toque passa dos 48 dp mínimos. 90 dp é uma redução de ~6% sobre os 96 x 91 dp anteriores, a pedido do proprietário
// ("diminuir só um pouco"); os dígitos ficam com ~12,6 dp (a 80 x 76 dp ficavam em ~11 dp). O proprietário escolheu o
// desenho (tomate + minhoca, números sem placa), não um tamanho exato: pode mudar.
private const val BALLOON_WIDTH_DP = 90
private const val BALLOON_HEIGHT_DP = 85
// Alvo X de dispensar: janela 72 dp, ícone art_close de 36 dp (o X original do app, sem placa nem fundo), acima da
// barra de gestos. O acerto vale numa folga de 16 dp em volta (área de acerto bem acima de 48 dp).
private const val DISMISS_SIZE_DP = 72
private const val DISMISS_ICON_DP = 36
private const val DISMISS_BOTTOM_MARGIN_DP = 72
private const val DISMISS_SLACK_DP = 16
private const val DISMISS_FADE_MS = 160L
private const val DISMISS_POP_MS = 220L
private const val SNAP_MS = 180L
private const val FOCUS_URL = "https://olenastudy.com.br/foco"

/** O que o laço do serviço observa: sessão, app à frente, balão ligado e balão dispensado no X. */
private data class LoopInput(val snapshot: FocusSnapshot?, val appVisible: Boolean, val enabled: Boolean, val dismissed: Boolean)

/** O mesmo link que abre o Foco pelo navegador: MainActivity já o trata, sem rota nova. */
internal fun openFocusIntent(context: Context): Intent =
    Intent(Intent.ACTION_VIEW, Uri.parse(FOCUS_URL)).setPackage(context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)

/**
 * Só o tomate, a minhoca e o contador: o conjunto ORIGINAL do dial do Foco, solto e transparente, sem cartão,
 * padding, cor de fundo, borda nem etiqueta, e sem nenhum controle. Os dígitos #292432 (darkDigits = false)
 * ficam sobre a minhoca, na posição original. Tema fixo (o balão não acompanha o tema do app). [animated]: tomate e
 * minhoca animados com o Rive original do Foco (mordida e minhoca); falso mostra a arte estática, que é o caso com
 * "Reduzir movimento" ou escala de animação zero. O Rive desenha pedaços para fora do tomate, que a janela do balão corta.
 */
@Composable
internal fun BalloonContent(snapshot: FocusSnapshot, nowMs: Long, animated: Boolean = false) {
    Box(Modifier.size(BALLOON_WIDTH_DP.dp, BALLOON_HEIGHT_DP.dp)) {
        PomodoroDial(snapshot, nowMs, maxDialWidth = BALLOON_WIDTH_DP.dp, animated = animated, darkDigits = false)
    }
}

/**
 * Balão do Pomodoro sobre outros apps, em serviço de primeiro plano (tipo specialUse: nenhum tipo
 * padrão serve a um cronômetro mostrado em balão). NÃO tem contador, sessão, histórico, alarme nem sons
 * próprios: lê o FocusController único do app e se desfaz quando a sessão deixa de existir.
 */
class BalloonService : Service(), LifecycleOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var positionStore: SharedPreferences
    private var observing = false
    // Job do laço: guardado para ser cancelado em finish() e antes de relançar, para nunca haver dois laços.
    private var observeJob: Job? = null
    private var finished = false
    private var overlay: FrameLayout? = null
    private var layout: WindowManager.LayoutParams? = null
    private val overlaySnapshot = mutableStateOf<FocusSnapshot?>(null)
    private val overlayNow = mutableLongStateOf(0L)
    private val overlayAnimated = mutableStateOf(false)
    private var lastNotificationKey: Any? = null
    private var artStage = -1
    private var artBitmap: Bitmap? = null
    private var dismissTarget: ImageView? = null
    private var dismissLayout: WindowManager.LayoutParams? = null
    private val fadingTargets = mutableSetOf<ImageView>()
    private var overDismiss = false
    private var reduceMotionPreference = false
    // Mudo até as preferências carregarem (nunca toca por engano), como o gate da tela do Foco.
    private var soundEffectsOn = false
    private val biteDetector = BiteDetector()
    private var sounds: FocusSounds? = null

    override fun onCreate() {
        super.onCreate()
        savedStateController.performAttach()
        savedStateController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        alive = true
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        positionStore = getSharedPreferences(PREFS, MODE_PRIVATE)
        ensureBalloonChannel(this)
        // Reduzir movimento: o X aparece sem fade. Lê a preferência do app (e a escala de animação do sistema, ao usar).
        // Efeitos sonoros: a mordida do balão respeita a mesma preferência da tela do Foco.
        scope.launch {
            AppPreferences(applicationContext).snapshot.collect {
                reduceMotionPreference = it.flag(SettingFlags.ReduceMotion)
                soundEffectsOn = it.flag(SettingFlags.SoundEffects)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Instância que já tinha sido mandada parar (finish) e foi reaproveitada por um novo início antes de ser
        // destruída: volta a observar em vez de ficar viva sem balão (serviço "zumbi": notificação sem janela).
        if (finished) {
            observeJob?.cancel()
            observeJob = null
            finished = false
            observing = false
        }
        // Tem de chamar startForeground logo (limite de poucos segundos após startForegroundService).
        val snapshot = currentSnapshot()
        val now = System.currentTimeMillis()
        enterForeground(buildBalloonNotification(this, snapshot, now, notificationArt(snapshot, now), reduceMotion = animationsOff()))
        lastNotificationKey = notificationKey(snapshot, now)
        if (!observing) {
            observing = true
            lifecycleRegistry.currentState = Lifecycle.State.RESUMED
            observeJob = scope.launch { observe() }
        }
        return START_NOT_STICKY
    }

    private fun currentSnapshot(): FocusSnapshot? = (olenaApp.focusController.state.value as? ReadState.Ready)?.value

    private fun enterForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= 34) {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun observe() {
        val app = olenaApp
        val visible = app.foregroundTracker.visible
            // Ao girar a tela a atividade para e volta em instantes: não piscar o balão.
            .transformLatest { shown -> if (!shown) delay(300); emit(shown) }
        combine(
            app.focusController.state.map { (it as? ReadState.Ready)?.value },
            visible,
            app.balloon.state,
            app.balloon.overlayDismissed,
        ) { snapshot, shown, balloon, dismissed -> LoopInput(snapshot, shown, balloon.enabled, dismissed) }
            .collectLatest { (snapshot, appVisible, enabled, dismissed) ->
            var permissionCheckedAt = 0L
            var canDraw = true
            var overlayShown = false
            while (scope.isActive && !finished) {
                val now = System.currentTimeMillis()
                // A revogação some do sistema sem aviso, e voltar ao app já confere de novo: não precisa ser a cada volta.
                if (now - permissionCheckedAt >= BalloonPolicy.permissionCheckEveryMs(overlayShown)) {
                    canDraw = Settings.canDrawOverlays(this)
                    permissionCheckedAt = now
                    if (enabled && !canDraw) app.balloon.onPermissionLost()
                }
                val active = BalloonPolicy.sessionActive(snapshot, now)
                val run = BalloonPolicy.runService(enabled, canDraw, active)
                if (!run || snapshot == null) {
                    finish()
                    return@collectLatest
                }
                refreshNotification(snapshot, now)
                overlayShown = BalloonPolicy.showOverlay(run, appVisible, dismissed)
                if (overlayShown) {
                    overlaySnapshot.value = snapshot
                    overlayNow.longValue = now
                    // Tomate e minhoca animados (Rive original) quando o movimento está permitido; senão, arte estática.
                    overlayAnimated.value = !animationsOff()
                    showOverlay()
                } else {
                    hideOverlay()
                }
                // Mordida: o detector olha SEMPRE (para não guardar uma mordida velha), mas o serviço só toca com o
                // balão na tela. Com o app à frente quem toca é a tela do Foco: nunca as duas, nada de mordida dupla.
                val stageNow = BalloonPolicy.tomatoStage(snapshot, now)
                val key = biteKey(snapshot)
                app.biteLedger.observe(key, stageNow)
                val bite = biteDetector.onStage(stageNow, snapshot.pomodoro.running)
                if (overlayShown) {
                    val player = sounds ?: FocusSounds(applicationContext) { soundEffectsOn }.also { sounds = it }
                    // O livro do app garante uma só mordida por estágio mesmo na troca balão para tela (e o contrário).
                    if (bite && app.biteLedger.tryPlay(key, stageNow)) player.play(FocusSound.Bite)
                }
                // Acorda na virada do segundo mostrado ou, se vier antes, na próxima mordida.
                val untilBite = if (overlayShown) nextBiteInMs(snapshot, now) else null
                val wait = BalloonPolicy.nextTickDelayMs(overlayShown, snapshot.pomodoro.running, snapshot.pomodoro.remainingAt(now))
                delay(if (untilBite != null) minOf(wait, untilBite + 20).coerceAtLeast(20L) else wait)
            }
        }
    }

    // Mudou algo que a notificação mostra: correndo/pausado, fase, prazo (ou tempo parado) e o estágio do tomate.
    private fun notificationKey(snapshot: FocusSnapshot?, now: Long): Any? =
        snapshot?.pomodoro?.let {
            listOf(it.running, it.phase, if (it.running) it.deadlineMs else it.remainingAt(now), BalloonPolicy.tomatoStage(snapshot, now), animationsOff())
        }

    // A imagem tomate+minhoca só é redesenhada quando o estágio muda.
    private fun notificationArt(snapshot: FocusSnapshot?, now: Long): Bitmap? {
        val stage = snapshot?.let { BalloonPolicy.tomatoStage(it, now) } ?: return null
        if (stage != artStage) {
            artStage = stage
            artBitmap = BalloonArt.bitmap(this, stage, 168)
        }
        return artBitmap
    }

    private fun refreshNotification(snapshot: FocusSnapshot, now: Long) {
        val key = notificationKey(snapshot, now)
        if (key == lastNotificationKey) return
        lastNotificationKey = key
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildBalloonNotification(this, snapshot, now, notificationArt(snapshot, now), reduceMotion = animationsOff()))
    }

    private fun finish() {
        finished = true
        observeJob?.cancel()
        // A próxima sessão volta a mostrar o balão, mesmo que esta tenha sido dispensada no X.
        olenaApp.balloon.showOverlayAgain()
        hideOverlay()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    // ---- Janela do balão ----

    private fun screenSize(): Pair<Int, Int> = resources.displayMetrics.let { it.widthPixels to it.heightPixels }

    private fun balloonSize(): Pair<Int, Int> {
        val density = resources.displayMetrics.density
        return (BALLOON_WIDTH_DP * density).toInt() to (BALLOON_HEIGHT_DP * density).toInt()
    }

    /** Barras do sistema e recorte da tela, em pixels (esquerda, topo, direita, base): o balão nunca encosta nelas. */
    private fun systemInsets(): IntArray {
        if (Build.VERSION.SDK_INT >= 30) {
            val insets = windowManager.currentWindowMetrics.windowInsets
                .getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            return intArrayOf(insets.left, insets.top, insets.right, insets.bottom)
        }
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return intArrayOf(0, if (id > 0) resources.getDimensionPixelSize(id) else 0, 0, 0)
    }

    /**
     * Onde fica a origem (0, 0) da janela em relação à tela: com TYPE_APPLICATION_OVERLAY ela costuma começar ABAIXO
     * da barra de status. Medida na janela já anexada; antes disso, supõe 0.
     */
    private fun windowOrigin(): Pair<Int, Int> {
        val host = overlay
        val params = layout
        if (host == null || params == null || !host.isAttachedToWindow || host.width <= 0 || host.scaleX != 1f) return 0 to 0
        val where = IntArray(2)
        host.getLocationOnScreen(where)
        return (where[0] - params.x) to (where[1] - params.y)
    }

    /** Área onde a janela do balão pode ficar, em coordenadas da própria janela (barras e origem já descontadas). */
    private fun allowedBounds(): WindowBounds {
        val (sw, sh) = screenSize()
        val inset = systemInsets()
        val (originX, originY) = windowOrigin()
        return WindowBounds(inset[0] - originX, inset[1] - originY, sw - inset[2] - originX, sh - inset[3] - originY)
    }

    /**
     * Restaura a posição guardada (fração do espaço livre) e ENCAIXA na borda mais próxima: uma posição antiga no meio,
     * guardada antes do encaixe existir, também vira borda ao restaurar (e ao girar a tela).
     */
    private fun applyPosition(params: WindowManager.LayoutParams) {
        val (w, h) = balloonSize()
        val bounds = allowedBounds()
        val x = BalloonPolicy.fromFraction(positionStore.getFloat("x", 1f), w, bounds.left, bounds.right)
        val y = BalloonPolicy.fromFraction(positionStore.getFloat("y", .25f), h, bounds.top, bounds.bottom)
        val (snappedX, snappedY) = BalloonPolicy.snapTarget(x, y, w, h, bounds)
        params.x = snappedX
        params.y = snappedY
    }

    private fun savePosition(params: WindowManager.LayoutParams) {
        val (w, h) = balloonSize()
        val bounds = allowedBounds()
        positionStore.edit()
            .putFloat("x", BalloonPolicy.toFraction(params.x, w, bounds.left, bounds.right))
            .putFloat("y", BalloonPolicy.toFraction(params.y, h, bounds.top, bounds.bottom))
            .apply()
    }

    /** Depois de anexar (ou girar), a origem real da janela é conhecida: recalcula a posição com a área exata. */
    private fun repositionAfterLayout() {
        val view = overlay ?: return
        val params = layout ?: return
        if ((view as? DraggableFrame)?.isBusy() == true) return
        applyPosition(params)
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: IllegalArgumentException) {
        }
    }

    private fun showOverlay() {
        if (overlay != null) return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            // HARDWARE_ACCELERATED: o Rive desenha num TextureView, que só funciona em janela acelerada por hardware.
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            applyPosition(this)
        }
        val host = DraggableFrame(this, params).apply {
            // O Compose resolve o recomposer pela view RAIZ da janela (esta), não pelo ComposeView filho: sem os
            // donos aqui, o anexo falha no traversal com "ViewTreeLifecycleOwner not found" e derruba o app.
            setViewTreeLifecycleOwner(this@BalloonService)
            setViewTreeSavedStateRegistryOwner(this@BalloonService)
            val compose = ComposeView(context).apply {
                setViewTreeLifecycleOwner(this@BalloonService)
                setViewTreeSavedStateRegistryOwner(this@BalloonService)
                setContent {
                    val snapshot = overlaySnapshot.value
                    if (snapshot != null) {
                        OlenaTheme(darkTheme = false, reduceMotion = true) { BalloonContent(snapshot, overlayNow.longValue, overlayAnimated.value) }
                    }
                }
            }
            addView(compose)
            contentDescription = getString(R.string.focus_balloon_description)
            setOnClickListener { openFocus() }
            // Alternativa acessível sem arrastar até o X: ação "Dispensar balão" para leitores de tela.
            ViewCompat.addAccessibilityAction(this, getString(R.string.focus_balloon_dismiss_action)) { _, _ ->
                olenaApp.balloon.dismissOverlay()
                true
            }
        }
        try {
            windowManager.addView(host, params)
            overlay = host
            layout = params
            // Com a janela anexada a origem real é conhecida: reposiciona com a área permitida exata.
            host.post { repositionAfterLayout() }
        } catch (_: RuntimeException) {
            // Só é revogação se a permissão realmente sumiu; com ela concedida, a janela foi recusada por outro
            // motivo: avisar como falha, sem dizer que a permissão foi retirada.
            if (Settings.canDrawOverlays(this)) olenaApp.balloon.onOverlayFailed() else olenaApp.balloon.onPermissionLost()
        }
    }

    private fun hideOverlay() {
        // Cancela o arrasto e a animacao de dispensa em curso, sem chamar o "feito" da dispensa.
        (overlay as? DraggableFrame)?.cancelGesture()
        removeDismissTargetsNow()
        val view = overlay ?: return
        overlay = null
        layout = null
        try {
            windowManager.removeViewImmediate(view)
        } catch (_: IllegalArgumentException) {
            // Já removida pelo sistema.
        }
    }

    // ---- Alvo X para dispensar o balão (só existe durante o arrasto) ----

    private fun animationsOff(): Boolean =
        reduceMotionPreference || Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

    /** Mostra o X embaixo, com fade suave (sem fade com "Reduzir movimento"). A janela não recebe toques. */
    private fun showDismissTarget() {
        if (dismissTarget != null) return
        val density = resources.displayMetrics.density
        val size = (DISMISS_SIZE_DP * density).toInt()
        val padding = ((DISMISS_SIZE_DP - DISMISS_ICON_DP) / 2 * density).toInt()
        val image = ImageView(this).apply {
            setImageResource(R.drawable.art_close)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(padding, padding, padding, padding)
            contentDescription = getString(R.string.focus_balloon_dismiss)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            alpha = if (animationsOff()) 1f else 0f
        }
        val params = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            // NOT_TOUCHABLE: o X nunca rouba o gesto do tomate; o acerto é por coordenadas de tela.
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = (DISMISS_BOTTOM_MARGIN_DP * density).toInt()
        }
        try {
            windowManager.addView(image, params)
            dismissTarget = image
            dismissLayout = params
            overDismiss = false
            if (!animationsOff()) image.animate().alpha(1f).setDuration(DISMISS_FADE_MS).start()
        } catch (_: RuntimeException) {
            // Sem o X o arrasto continua normal (só não dá para dispensar neste gesto).
        }
    }

    /**
     * Tira o X ao soltar ou cancelar o gesto: some com fade-out suave e só depois remove a janela (sem fade com
     * "Reduzir movimento"). Dá para começar outro arrasto enquanto o X anterior ainda some.
     */
    private fun hideDismissTarget() {
        val view = dismissTarget ?: return
        dismissTarget = null
        dismissLayout = null
        overDismiss = false
        view.animate().cancel()
        if (animationsOff() || !view.isAttachedToWindow) {
            removeDismissView(view)
            return
        }
        fadingTargets += view
        // Se o fade for cancelado (girar, esconder, destruir), a remoção imediata abaixo já cuida da janela.
        view.animate().alpha(0f).setDuration(DISMISS_FADE_MS).withEndAction {
            fadingTargets -= view
            removeDismissView(view)
        }.start()
    }

    /** Remove SEMPRE e na hora a janela do X, inclusive as que ainda estão sumindo (girar, esconder ou destruir). */
    private fun removeDismissTargetsNow() {
        dismissTarget?.let { view ->
            view.animate().cancel()
            removeDismissView(view)
        }
        dismissTarget = null
        dismissLayout = null
        overDismiss = false
        fadingTargets.toList().forEach { view ->
            view.animate().cancel()
            removeDismissView(view)
        }
        fadingTargets.clear()
    }

    private fun removeDismissView(view: ImageView) {
        try {
            windowManager.removeViewImmediate(view)
        } catch (_: IllegalArgumentException) {
            // Já removida pelo sistema.
        }
    }

    /** Retângulo do X em pixels de tela, ou nulo se não há X. Geometria como base; a posição real só com a view anexada e medida. */
    private fun dismissRect(): BalloonDismiss.PxRect? {
        val view = dismissTarget ?: return null
        val params = dismissLayout ?: return null
        val (sw, sh) = screenSize()
        var rect = BalloonDismiss.targetRect(sw, sh, params.width, (DISMISS_BOTTOM_MARGIN_DP * resources.displayMetrics.density).toInt())
        if (view.isAttachedToWindow && view.width > 0 && view.height > 0) {
            val where = IntArray(2)
            view.getLocationOnScreen(where)
            rect = BalloonDismiss.PxRect(where[0], where[1], where[0] + view.width, where[1] + view.height)
        }
        return rect
    }

    /** O dedo (coordenadas de tela) está sobre o X ou na folga em volta dele. */
    private fun isOverDismiss(rawX: Float, rawY: Float): Boolean {
        val rect = dismissRect() ?: return false
        val slack = (DISMISS_SLACK_DP * resources.displayMetrics.density).toInt()
        return BalloonDismiss.hit(rawX, rawY, rect.left, rect.top, rect.right, rect.bottom, slack)
    }

    /** Realce leve do X quando o dedo está sobre ele (sem animação com "Reduzir movimento"). */
    private fun highlightDismiss(over: Boolean) {
        if (over == overDismiss) return
        overDismiss = over
        val view = dismissTarget ?: return
        val scale = if (over) 1.25f else 1f
        if (animationsOff()) {
            view.scaleX = scale
            view.scaleY = scale
        } else {
            view.animate().scaleX(scale).scaleY(scale).setDuration(DISMISS_FADE_MS).start()
        }
    }

    private fun openFocus() {
        try {
            startActivity(openFocusIntent(this))
        } catch (_: RuntimeException) {
            // O sistema recusou abrir a tela: o balão continua e a notificação também leva ao app.
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Girar no meio do arrasto cancela o gesto: o X sai da tela e nada é dispensado.
        (overlay as? DraggableFrame)?.cancelGesture()
        removeDismissTargetsNow()
        val view = overlay ?: return
        val params = layout ?: return
        applyPosition(params)
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: IllegalArgumentException) {
        }
        // A origem e as barras mudam com a rotação: confere de novo depois que a janela for medida na nova orientação.
        view.post { repositionAfterLayout() }
    }

    override fun onDestroy() {
        alive = false
        hideOverlay()
        sounds?.release()
        sounds = null
        scope.cancel()
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        super.onDestroy()
    }

    /** Recebe os toques do balão por coordenadas de tela: arrasta ou, sem mover, abre o Foco. */
    private inner class DraggableFrame(context: Context, private val params: WindowManager.LayoutParams) : FrameLayout(context) {
        private val drag = BalloonDrag(ViewConfiguration.get(context).scaledTouchSlop)
        private var dismissAnimator: ValueAnimator? = null
        private var dismissing = false
        private var snapAnimator: ValueAnimator? = null
        private var snapEnd: Pair<Int, Int>? = null
        private var gestureBounds: WindowBounds? = null

        init {
            isClickable = true
        }

        override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = true

        /** Está arrastando, encaixando ou caindo no X: quem reposiciona de fora (ex.: depois do anexo) espera. */
        fun isBusy(): Boolean = dismissing || snapAnimator != null || gestureBounds != null

        /**
         * Gesto interrompido de fora (girar a tela, esconder o balão): sem dispensar e sem deixar o X na tela. Se estava
         * arrastando ou encaixando, termina NA BORDA (o destino do encaixe, ou a borda mais próxima) e guarda essa
         * posição final, nunca no meio.
         */
        fun cancelGesture() {
            val pendingSnap = snapEnd
            snapAnimator?.cancel()
            snapAnimator = null
            snapEnd = null
            gestureBounds = null
            val wasDragging = drag.cancel() == BalloonDrag.Result.DragEnd
            val wasDismissing = dismissing
            dismissAnimator?.cancel()
            // Cancelar no meio da animação de dispensa (girar, esconder) não pode deixar o balão minúsculo ou translúcido.
            dismissing = false
            scaleX = 1f
            scaleY = 1f
            alpha = 1f
            removeDismissTargetsNow()
            if (!wasDismissing && (pendingSnap != null || wasDragging)) {
                val (x, y) = pendingSnap ?: BalloonPolicy.snapTarget(params.x, params.y, width, height, allowedBounds())
                moveTo(x, y)
                savePosition(params)
            }
        }

        private fun moveTo(x: Int, y: Int) {
            params.x = x
            params.y = y
            try {
                windowManager.updateViewLayout(this, params)
            } catch (_: IllegalArgumentException) {
            }
        }

        /**
         * Ao soltar fora do X: leva o balão para a BORDA MAIS PRÓXIMA entre as quatro (esquerda, direita, topo, base),
         * mantendo a posição no outro eixo (empate: direita, esquerda, topo, base). Encaixe suave; com "Reduzir
         * movimento" é imediato. Um novo toque interrompe o encaixe no ponto em que está, sem saltar.
         */
        private fun snapToEdge() {
            val bounds = gestureBounds ?: allowedBounds()
            gestureBounds = null
            val (targetX, targetY) = BalloonPolicy.snapTarget(params.x, params.y, width, height, bounds)
            if (animationsOff() || (targetX == params.x && targetY == params.y)) {
                moveTo(targetX, targetY)
                savePosition(params)
                return
            }
            val startX = params.x
            val startY = params.y
            snapEnd = targetX to targetY
            val animator = ValueAnimator.ofFloat(0f, 1f)
            animator.duration = SNAP_MS
            animator.interpolator = DecelerateInterpolator()
            animator.addUpdateListener { a ->
                val t = a.animatedValue as Float
                moveTo((startX + (targetX - startX) * t).toInt(), (startY + (targetY - startY) * t).toInt())
            }
            animator.addListener(
                object : AnimatorListenerAdapter() {
                    private var cancelled = false

                    override fun onAnimationCancel(animation: Animator) {
                        cancelled = true
                    }

                    override fun onAnimationEnd(animation: Animator) {
                        if (cancelled) return
                        snapAnimator = null
                        snapEnd = null
                        moveTo(targetX, targetY)
                        savePosition(params)
                    }
                },
            )
            snapAnimator = animator
            animator.start()
        }

        /** Termina o arrasto já NA BORDA e sem animação (gesto cancelado pelo sistema). */
        private fun snapNow() {
            val bounds = gestureBounds ?: allowedBounds()
            gestureBounds = null
            val (x, y) = BalloonPolicy.snapTarget(params.x, params.y, width, height, bounds)
            moveTo(x, y)
            savePosition(params)
        }

        /**
         * O tomate "cai" no X: desliza até ele encolhendo e sumindo, e só depois [onDone] dispensa a janela. Cancelar
         * (girar, esconder, destruir) não chama [onDone]. Com "Reduzir movimento" dispensa na hora, sem animação.
         */
        private fun animateIntoDismissTarget(centerX: Float, centerY: Float, onDone: () -> Unit) {
            if (animationsOff()) {
                onDone()
                return
            }
            dismissing = true
            val startX = params.x
            val startY = params.y
            val endX = (centerX - width / 2f).toInt()
            val endY = (centerY - height / 2f).toInt()
            pivotX = width / 2f
            pivotY = height / 2f
            val animator = ValueAnimator.ofFloat(0f, 1f)
            animator.duration = DISMISS_POP_MS
            animator.interpolator = AccelerateInterpolator()
            animator.addUpdateListener { a ->
                val t = a.animatedValue as Float
                params.x = (startX + (endX - startX) * t).toInt()
                params.y = (startY + (endY - startY) * t).toInt()
                scaleX = 1f - .85f * t
                scaleY = 1f - .85f * t
                alpha = 1f - t
                try {
                    windowManager.updateViewLayout(this, params)
                } catch (_: IllegalArgumentException) {
                }
            }
            animator.addListener(
                object : AnimatorListenerAdapter() {
                    private var cancelled = false

                    override fun onAnimationCancel(animation: Animator) {
                        cancelled = true
                    }

                    override fun onAnimationEnd(animation: Animator) {
                        dismissing = false
                        if (!cancelled) onDone()
                    }
                },
            )
            dismissAnimator = animator
            animator.start()
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            // Enquanto o tomate cai no X ele não responde a toques.
            if (dismissing) return true
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    // Novo toque durante o encaixe: interrompe no ponto em que está (sem saltar) e segue de lá.
                    snapAnimator?.cancel()
                    snapAnimator = null
                    snapEnd = null
                    // Área permitida fixa durante o gesto (barras e origem da janela já descontadas).
                    gestureBounds = allowedBounds()
                    drag.down(event.rawX, event.rawY, params.x, params.y)
                }
                MotionEvent.ACTION_MOVE -> {
                    val result = drag.move(event.rawX, event.rawY, width, height, gestureBounds ?: allowedBounds())
                    if (result is BalloonDrag.Result.Moved) {
                        params.x = result.x
                        params.y = result.y
                        try {
                            windowManager.updateViewLayout(this, params)
                        } catch (_: IllegalArgumentException) {
                        }
                        // O X só aparece depois de passar a folga do toque (um toque simples não o mostra).
                        if (result.started) showDismissTarget()
                        highlightDismiss(isOverDismiss(event.rawX, event.rawY))
                    }
                }
                MotionEvent.ACTION_UP -> when (drag.up()) {
                    BalloonDrag.Result.Tap -> {
                        gestureBounds = null
                        performClick()
                    }
                    BalloonDrag.Result.DragEnd -> {
                        val dropped = isOverDismiss(event.rawX, event.rawY)
                        val target = dismissRect()
                        hideDismissTarget()
                        if (dropped && target != null) {
                            gestureBounds = null
                            // O tomate cai no X e só então some a janela (serviço e notificação seguem).
                            animateIntoDismissTarget((target.left + target.right) / 2f, (target.top + target.bottom) / 2f) {
                                post { olenaApp.balloon.dismissOverlay() }
                            }
                        } else {
                            // Soltou fora do X: encaixa na borda mais próxima (a dispensa no X tem prioridade e não encaixa).
                            snapToEdge()
                        }
                    }
                    else -> Unit
                }
                MotionEvent.ACTION_CANCEL -> {
                    // Cancelado (sistema tomou o gesto): nunca dispensa; termina na borda, sem animação.
                    val ended = drag.cancel() == BalloonDrag.Result.DragEnd
                    hideDismissTarget()
                    if (ended) snapNow() else gestureBounds = null
                }
            }
            return true
        }

        override fun performClick(): Boolean = super.performClick()
    }

    companion object {
        /** O serviço existe agora (onCreate ate onDestroy): o coordenador confere isso depois de pedir o inicio. */
        @Volatile
        var alive: Boolean = false
            private set

        /**
         * Chamado com o app à frente. A falha do sistema (ex.: serviço não permitido, app ainda não elegível) volta com o
         * TIPO do erro, para o coordenador repetir de forma limitada e mostrar a falha; nada de dados do usuário.
         */
        fun start(context: Context): StartResult = try {
            androidx.core.content.ContextCompat.startForegroundService(context, Intent(context, BalloonService::class.java))
            StartResult.Started
        } catch (e: RuntimeException) {
            Log.w("OlenaBalloon", "startForegroundService falhou: ${e.javaClass.name}: ${e.message}")
            StartResult.Failed(e.javaClass.name)
        }
    }
}
