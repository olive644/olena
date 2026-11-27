package olenastudy.app.focus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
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
import androidx.core.app.NotificationCompat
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
import olenastudy.app.domain.focus.FocusPhase
import olenastudy.app.olenaApp
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.PomodoroDial
import olenastudy.app.ui.screens.formatClock

private const val CHANNEL_ID = "focus_balloon"
private const val NOTIFICATION_ID = 2002
private const val ACTION_TOGGLE = "olenastudy.app.focus.BALLOON_TOGGLE"
private const val PREFS = "focus_balloon_position"
// O balão é o próprio dial do Foco, solto: a janela mede exatamente o dial (proporção 454:430 do dial do
// Foco, 96 x 91 dp), sem cartão nem folga. É esse tamanho que o arrasto e os limites da tela usam, e a área
// de toque passa dos 48 dp mínimos. 96 dp é a largura do tomate da prévia que o proprietário aprovou (os dígitos
// ficam com ~13 dp); 80 x 76 dp deixava os dígitos em ~11 dp. Pode mudar se o proprietário escolher no aparelho.
private const val BALLOON_WIDTH_DP = 96
private const val BALLOON_HEIGHT_DP = 91
// Alvo X de dispensar: janela 72 dp, ícone art_close de 36 dp (o X original do app, sem placa nem fundo), acima da
// barra de gestos. O acerto vale numa folga de 16 dp em volta (área de acerto bem acima de 48 dp).
private const val DISMISS_SIZE_DP = 72
private const val DISMISS_ICON_DP = 36
private const val DISMISS_BOTTOM_MARGIN_DP = 72
private const val DISMISS_SLACK_DP = 16
private const val DISMISS_FADE_MS = 160L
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
 * ficam sobre a minhoca, na posição original. Arte estática por estágio e tema fixo: o balão não roda o Rive
 * nem acompanha o tema do app, por desempenho (é uma janela de sistema sempre viva).
 */
@Composable
internal fun BalloonContent(snapshot: FocusSnapshot, nowMs: Long) {
    Box(Modifier.size(BALLOON_WIDTH_DP.dp, BALLOON_HEIGHT_DP.dp)) {
        PomodoroDial(snapshot, nowMs, maxDialWidth = BALLOON_WIDTH_DP.dp, animated = false, darkDigits = false)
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
    private var finished = false
    private var overlay: FrameLayout? = null
    private var layout: WindowManager.LayoutParams? = null
    private val overlaySnapshot = mutableStateOf<FocusSnapshot?>(null)
    private val overlayNow = mutableLongStateOf(0L)
    private var lastNotificationKey: Any? = null
    private var dismissTarget: ImageView? = null
    private var dismissLayout: WindowManager.LayoutParams? = null
    private var overDismiss = false
    private var reduceMotionPreference = false

    override fun onCreate() {
        super.onCreate()
        savedStateController.performAttach()
        savedStateController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        positionStore = getSharedPreferences(PREFS, MODE_PRIVATE)
        ensureChannel(this)
        // Reduzir movimento: o X aparece sem fade. Lê a preferência do app (e a escala de animação do sistema, ao usar).
        scope.launch { AppPreferences(applicationContext).snapshot.collect { reduceMotionPreference = it.flag(SettingFlags.ReduceMotion) } }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Tem de chamar startForeground logo (limite de poucos segundos após startForegroundService).
        val snapshot = currentSnapshot()
        val now = System.currentTimeMillis()
        enterForeground(buildNotification(this, snapshot, now))
        lastNotificationKey = notificationKey(snapshot, now)
        if (!observing) {
            observing = true
            lifecycleRegistry.currentState = Lifecycle.State.RESUMED
            scope.launch { observe() }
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
                    showOverlay()
                } else {
                    hideOverlay()
                }
                delay(BalloonPolicy.nextTickDelayMs(overlayShown, snapshot.pomodoro.running, snapshot.pomodoro.remainingAt(now)))
            }
        }
    }

    private fun notificationKey(snapshot: FocusSnapshot?, now: Long): Any? =
        snapshot?.pomodoro?.let { Triple(it.running, it.phase, if (it.running) it.deadlineMs else it.remainingAt(now)) }

    private fun refreshNotification(snapshot: FocusSnapshot, now: Long) {
        val key = notificationKey(snapshot, now)
        if (key == lastNotificationKey) return
        lastNotificationKey = key
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(this, snapshot, now))
    }

    private fun finish() {
        finished = true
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

    private fun applyPosition(params: WindowManager.LayoutParams) {
        val (w, h) = balloonSize()
        val (sw, sh) = screenSize()
        params.x = BalloonPolicy.fromFraction(positionStore.getFloat("x", 1f), w, sw)
        params.y = BalloonPolicy.fromFraction(positionStore.getFloat("y", .25f), h, sh)
    }

    private fun savePosition(params: WindowManager.LayoutParams) {
        val (w, h) = balloonSize()
        val (sw, sh) = screenSize()
        positionStore.edit()
            .putFloat("x", BalloonPolicy.toFraction(params.x, w, sw))
            .putFloat("y", BalloonPolicy.toFraction(params.y, h, sh))
            .apply()
    }

    private fun showOverlay() {
        if (overlay != null) return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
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
                        OlenaTheme(darkTheme = false, reduceMotion = true) { BalloonContent(snapshot, overlayNow.longValue) }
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
        } catch (_: RuntimeException) {
            // Só é revogação se a permissão realmente sumiu; com ela concedida, a janela foi recusada por outro
            // motivo: avisar como falha, sem dizer que a permissão foi retirada.
            if (Settings.canDrawOverlays(this)) olenaApp.balloon.onOverlayFailed() else olenaApp.balloon.onPermissionLost()
        }
    }

    private fun hideOverlay() {
        hideDismissTarget()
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

    /** Remove SEMPRE a janela do X (soltar, cancelar, girar, esconder ou destruir). */
    private fun hideDismissTarget() {
        val view = dismissTarget ?: return
        dismissTarget = null
        dismissLayout = null
        overDismiss = false
        view.animate().cancel()
        try {
            windowManager.removeViewImmediate(view)
        } catch (_: IllegalArgumentException) {
            // Já removida pelo sistema.
        }
    }

    /** O dedo (coordenadas de tela) está sobre o X ou na folga em volta dele. */
    private fun isOverDismiss(rawX: Float, rawY: Float): Boolean {
        val view = dismissTarget ?: return false
        val params = dismissLayout ?: return false
        val where = IntArray(2)
        view.getLocationOnScreen(where)
        val width = if (view.width > 0) view.width else params.width
        val height = if (view.height > 0) view.height else params.height
        val slack = (DISMISS_SLACK_DP * resources.displayMetrics.density).toInt()
        return BalloonDismiss.hit(rawX, rawY, where[0], where[1], where[0] + width, where[1] + height, slack)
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
        hideDismissTarget()
        val view = overlay ?: return
        val params = layout ?: return
        applyPosition(params)
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: IllegalArgumentException) {
        }
    }

    override fun onDestroy() {
        hideOverlay()
        scope.cancel()
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        super.onDestroy()
    }

    /** Recebe os toques do balão por coordenadas de tela: arrasta ou, sem mover, abre o Foco. */
    private inner class DraggableFrame(context: Context, private val params: WindowManager.LayoutParams) : FrameLayout(context) {
        private val drag = BalloonDrag(ViewConfiguration.get(context).scaledTouchSlop)

        init {
            isClickable = true
        }

        override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = true

        /** Gesto interrompido de fora (girar a tela, esconder o balão): sem dispensar e sem deixar o X na tela. */
        fun cancelGesture() {
            drag.cancel()
            hideDismissTarget()
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> drag.down(event.rawX, event.rawY, params.x, params.y)
                MotionEvent.ACTION_MOVE -> {
                    val (sw, sh) = screenSize()
                    val result = drag.move(event.rawX, event.rawY, width, height, sw, sh)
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
                    BalloonDrag.Result.Tap -> performClick()
                    BalloonDrag.Result.DragEnd -> {
                        val dropped = isOverDismiss(event.rawX, event.rawY)
                        hideDismissTarget()
                        if (dropped) {
                            // Fora do despacho do toque: some só a janela (serviço e notificação seguem).
                            post { olenaApp.balloon.dismissOverlay() }
                        } else {
                            savePosition(params)
                        }
                    }
                    else -> Unit
                }
                MotionEvent.ACTION_CANCEL -> {
                    // Cancelado (sistema tomou o gesto): nunca dispensa; só guarda onde o balão ficou.
                    val ended = drag.cancel() == BalloonDrag.Result.DragEnd
                    hideDismissTarget()
                    if (ended) savePosition(params)
                }
            }
            return true
        }

        override fun performClick(): Boolean = super.performClick()
    }

    companion object {
        /** Chamado com o app à frente. Falhas do sistema (ex.: serviço não permitido) voltam como false. */
        fun start(context: Context): Boolean = try {
            androidx.core.content.ContextCompat.startForegroundService(context, Intent(context, BalloonService::class.java))
            true
        } catch (_: RuntimeException) {
            false
        }
    }
}

private fun ensureChannel(context: Context) {
    val channel = NotificationChannel(CHANNEL_ID, context.getString(R.string.focus_balloon_channel_name), NotificationManager.IMPORTANCE_LOW)
    context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
}

private fun buildNotification(context: Context, snapshot: FocusSnapshot?, nowMs: Long): Notification {
    val open = PendingIntent.getActivity(context, 0, openFocusIntent(context), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    val builder = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_focus)
        .setContentIntent(open)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setCategory(NotificationCompat.CATEGORY_STATUS)
        .setPriority(NotificationCompat.PRIORITY_LOW)
    val pomodoro = snapshot?.pomodoro
    if (pomodoro == null) {
        return builder.setContentTitle(context.getString(R.string.focus_mode_pomodoro)).setContentText(context.getString(R.string.focus_balloon_notification_text)).build()
    }
    val phase = when (pomodoro.phase) {
        FocusPhase.Focus -> R.string.focus_phase_focus
        FocusPhase.ShortBreak -> R.string.focus_phase_short_break
        FocusPhase.LongBreak -> R.string.focus_phase_long_break
    }
    builder.setContentTitle(context.getString(phase))
    if (pomodoro.running && pomodoro.deadlineMs != null) {
        // O sistema desenha a contagem regressiva sozinho: a notificação não precisa ser reatualizada a cada segundo.
        builder.setContentText(context.getString(R.string.focus_balloon_notification_text))
            .setUsesChronometer(true).setChronometerCountDown(true).setShowWhen(true).setWhen(pomodoro.deadlineMs)
    } else {
        builder.setContentText(context.getString(R.string.focus_balloon_paused, formatClock(pomodoro.remainingAt(nowMs))))
            .setShowWhen(false)
    }
    val toggle = PendingIntent.getBroadcast(
        context, 1,
        Intent(context, BalloonActionReceiver::class.java).setAction(ACTION_TOGGLE),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    builder.addAction(0, context.getString(if (pomodoro.running) R.string.focus_pause else R.string.focus_resume), toggle)
    return builder.build()
}

/** Botão Pausar/Continuar da notificação: age no MESMO controlador, então a tela e o balão acompanham. */
class BalloonActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TOGGLE) return
        context.olenaApp.focusController.togglePomodoro()
    }
}
