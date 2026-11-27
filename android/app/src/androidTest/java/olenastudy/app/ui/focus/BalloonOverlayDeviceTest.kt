package olenastudy.app.ui.focus

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.NotificationManager
import android.app.UiAutomation
import android.content.Context
import android.graphics.Rect
import android.os.SystemClock
import android.provider.Settings
import android.view.InputDevice
import android.view.MotionEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import olenastudy.app.MainActivity
import olenastudy.app.OlenaApplication
import olenastudy.app.R
import olenastudy.app.data.ReadState
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.focus.BalloonPolicy
import olenastudy.app.focus.BalloonService
import olenastudy.app.focus.balloonTogglePendingIntent
import olenastudy.app.olenaApp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Balão do Pomodoro sobre outros apps, no aparelho. NÃO cria, reinicia nem conclui sessões e NÃO concede
 * permissão: exige a sobreposição já concedida pela pessoa (senão pula) e uma sessão do Pomodoro JÁ ativa
 * (senão pula). Só lê janelas do PRÓPRIO app (pelo pacote da raiz) e só injeta toques sobre o balão; nada de
 * captura de tela inteira nem de outros apps. A notificação Pausar/Continuar é acionada duas vezes, para a
 * sessão terminar como começou (o relógio fica parado só pelo intervalo do teste).
 */
@RunWith(AndroidJUnit4::class)
class BalloonOverlayDeviceTest {
    @get:Rule val activity = ActivityScenarioRule(MainActivity::class.java)

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val app: OlenaApplication = context.olenaApp
    private val description = context.getString(R.string.focus_balloon_description)
    private var enabledByTest = false

    @After fun restoreBalloonPreference() {
        // Deixa a preferência como estava: se o teste ligou o balão, desliga.
        if (enabledByTest) activity.scenario.onActivity { app.balloon.requestDisable() }
    }

    private fun snapshot(): FocusSnapshot = (app.focusController.state.value as ReadState.Ready).value

    /** Liga o balão (só se já estiver permitido), manda o app para segundo plano e espera a janela do balão. */
    private fun showBalloon(): AccessibilityNodeInfo {
        assumeTrue("A sobreposição deve ter sido concedida pela pessoa antes", Settings.canDrawOverlays(app))
        runBlocking { withTimeout(10_000) { app.focusController.state.filterIsInstance<ReadState.Ready<FocusSnapshot>>().first() } }
        assumeTrue("Sem sessão do Pomodoro ativa: não crio nem altero sessões", BalloonPolicy.sessionActive(snapshot(), System.currentTimeMillis()))
        activity.scenario.onActivity {
            it.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (!app.balloon.state.value.enabled) {
                enabledByTest = true
                assumeTrue("A tela de permissão não deveria ser necessária", !app.balloon.requestEnable())
            }
        }
        // O início pode precisar das tentativas limitadas ainda com o app à frente.
        waitFor("o serviço iniciado com o app à frente", 15_000) { if (BalloonService.alive) true else null }
        activity.scenario.moveToState(Lifecycle.State.CREATED)
        return waitFor("a janela do balão") { findBalloon() }
    }

    private fun <T> waitFor(what: String, timeoutMs: Long = 10_000, block: () -> T?): T {
        val end = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < end) {
            block()?.let { return it }
            SystemClock.sleep(250)
        }
        val current = (app.focusController.state.value as? ReadState.Ready)?.value
        throw AssertionError("Não apareceu: $what em ${timeoutMs}ms; " +
            "balloon=${app.balloon.state.value}; startFailure=${app.balloon.startFailure.value}; " +
            "serviceAlive=${BalloonService.alive}; dismissed=${app.balloon.overlayDismissed.value}; " +
            "appVisible=${app.foregroundTracker.visible.value}; " +
            "active=${BalloonPolicy.sessionActive(current, System.currentTimeMillis())}")
    }

    private fun automation(): UiAutomation = instrumentation.uiAutomation.also {
        it.serviceInfo = it.serviceInfo.apply { flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS }
    }

    /** Acha o balão entre as janelas do PRÓPRIO app; janelas de outros pacotes nem são percorridas. */
    private fun findBalloon(): AccessibilityNodeInfo? {
        for (window in automation().windows) {
            val root = window.root ?: continue
            if (root.packageName != context.packageName) continue
            findByDescription(root)?.let { return it }
        }
        return null
    }

    private fun findByDescription(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.contentDescription?.toString() == description) return node
        for (i in 0 until node.childCount) node.getChild(i)?.let { child -> findByDescription(child)?.let { return it } }
        return null
    }

    private fun bounds(node: AccessibilityNodeInfo): Rect = Rect().also { node.getBoundsInScreen(it) }

    private fun balloonBounds(): Rect = bounds(waitFor("o balão") { findBalloon() })

    private fun touch(action: Int, downTime: Long, x: Float, y: Float) {
        val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, x, y, 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        automation().injectInputEvent(event, true)
        event.recycle()
    }

    private fun swipeFromCenter(from: Rect, dx: Float, dy: Float, steps: Int = 12) {
        val x0 = from.exactCenterX()
        val y0 = from.exactCenterY()
        val downTime = SystemClock.uptimeMillis()
        touch(MotionEvent.ACTION_DOWN, downTime, x0, y0)
        for (i in 1..steps) {
            touch(MotionEvent.ACTION_MOVE, downTime, x0 + dx * i / steps, y0 + dy * i / steps)
            SystemClock.sleep(16)
        }
        touch(MotionEvent.ACTION_UP, downTime, x0 + dx, y0 + dy)
        SystemClock.sleep(400)
    }

    private fun screen(): Rect {
        val manager = context.getSystemService(WindowManager::class.java)
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            val metrics = manager.maximumWindowMetrics
            val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
                android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout(),
            )
            // Os nós de acessibilidade usam coordenadas de tela, inclusive o deslocamento da barra superior.
            return Rect(metrics.bounds).apply { inset(insets.left, insets.top, insets.right, insets.bottom) }
        }
        @Suppress("DEPRECATION")
        val size = android.graphics.Point().also { manager.defaultDisplay.getRealSize(it) }
        return Rect(0, 0, size.x, size.y)
    }

    @Test fun balloon_is_only_tomato_and_counter_at_90x85dp() {
        val node = showBalloon()
        val density = context.resources.displayMetrics.density
        val rect = bounds(node)
        assertEquals("largura em dp", 90f, rect.width() / density, 1.5f)
        assertEquals("altura em dp", 85f, rect.height() / density, 1.5f)
        assertTrue("área de toque >= 48dp", rect.width() >= 48 * density && rect.height() >= 48 * density)
        // Sem controles dentro do balão: nenhum descendente clicável (só o próprio balão abre o Foco).
        fun clickableDescendants(n: AccessibilityNodeInfo): Int =
            (0 until n.childCount).sumOf { i -> n.getChild(i)?.let { (if (it.isClickable) 1 else 0) + clickableDescendants(it) } ?: 0 }
        assertEquals("controles no balão", 0, clickableDescendants(node))
    }

    private fun assertOnEdge(rect: Rect, area: Rect) {
        val distance = minOf(kotlin.math.abs(rect.left - area.left), kotlin.math.abs(rect.right - area.right),
            kotlin.math.abs(rect.top - area.top), kotlin.math.abs(rect.bottom - area.bottom))
        assertTrue("balão encaixado numa borda: $rect em $area", distance <= 3)
    }

    @Test fun dragging_snaps_to_an_edge_and_never_leaves_the_screen() {
        showBalloon()
        val screen = screen()
        val start = balloonBounds()
        // Depois de soltar, o balão deve encaixar em vez de permanecer no meio.
        val dx = if (start.left - 200 >= 0) -200f else 200f
        val dy = if (start.top + 200 + start.height() <= screen.bottom) 200f else -200f
        swipeFromCenter(start, dx, dy)
        val moved = balloonBounds()
        assertOnEdge(moved, screen)
        // Arrasto exagerado nos quatro cantos: sempre inteiro dentro da tela.
        for ((fx, fy) in listOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to 1f)) {
            swipeFromCenter(balloonBounds(), fx * screen.width(), fy * screen.height())
            val b = balloonBounds()
            assertTrue("dentro da tela: $b em $screen", b.left >= screen.left && b.top >= screen.top && b.right <= screen.right && b.bottom <= screen.bottom)
            assertOnEdge(b, screen)
        }
    }

    @Test fun tap_opens_focus_and_a_drag_does_not() {
        showBalloon()
        val start = balloonBounds()
        swipeFromCenter(start, if (start.left > 150) -120f else 120f, 0f)
        SystemClock.sleep(600)
        assertFalse("arrastar não abre o app", app.foregroundTracker.visible.value)
        val rect = balloonBounds()
        val downTime = SystemClock.uptimeMillis()
        touch(MotionEvent.ACTION_DOWN, downTime, rect.exactCenterX(), rect.exactCenterY())
        touch(MotionEvent.ACTION_UP, downTime, rect.exactCenterX(), rect.exactCenterY())
        waitFor("o app à frente após o toque") { if (app.foregroundTracker.visible.value) true else null }
    }

    @Test fun notification_action_pauses_and_resumes_the_same_session_without_new_history() {
        showBalloon()
        val manager = context.getSystemService(NotificationManager::class.java)
        // O canal "focus_balloon" é o da notificação persistente do serviço do balão.
        val posted = waitFor("a notificação do balão") { manager.activeNotifications.firstOrNull { it.notification.channelId == "focus_balloon" } }
        val before = snapshot()

        fun press(expectRunning: Boolean) {
            // O botão Pausar/Continuar da notificação (no conteúdo, ao lado da imagem) usa este mesmo PendingIntent:
            // enviá-lo exercita o caminho real do botão até o controlador compartilhado.
            waitFor("a notificação do balão") { manager.activeNotifications.firstOrNull { it.notification.channelId == "focus_balloon" } }
            balloonTogglePendingIntent(context).send()
            waitFor("o estado ${if (expectRunning) "correndo" else "pausado"}") { if (snapshot().pomodoro.running == expectRunning) true else null }
        }
        assertNotNull(posted)
        press(expectRunning = !before.pomodoro.running)
        press(expectRunning = before.pomodoro.running)

        val after = snapshot()
        // Mesma sessão: nada de novo no histórico, mesma fase e duração; terminou como começou.
        assertEquals("registros do histórico", before.records.size, after.records.size)
        assertEquals(before.pomodoro.phase, after.pomodoro.phase)
        assertEquals(before.pomodoro.durationMinutes, after.pomodoro.durationMinutes)
        assertEquals(before.pomodoro.completed, after.pomodoro.completed)
        assertEquals(before.pomodoro.running, after.pomodoro.running)
    }

    /** Usa a janela real do X, sem duplicar as contas de gravity/insets do serviço. */
    private fun dragToDismissTarget(from: Rect) {
        val downTime = SystemClock.uptimeMillis()
        var x = from.exactCenterX()
        var y = from.exactCenterY()
        touch(MotionEvent.ACTION_DOWN, downTime, x, y)
        try {
            x += 36f
            y += 36f
            touch(MotionEvent.ACTION_MOVE, downTime, x, y)
            assumeTrue("Inspeção de janelas do próprio processo exige Android 10", android.os.Build.VERSION.SDK_INT >= 29)
            val target = waitFor("a janela real do X") {
                var rect: Rect? = null
                instrumentation.runOnMainSync {
                    // O X é NOT_TOUCHABLE e pode faltar na árvore de acessibilidade. WindowInspector
                    // consulta só as views deste processo, sem ler janelas de outros aplicativos.
                    android.view.inspector.WindowInspector.getGlobalWindowViews().firstOrNull {
                        it.contentDescription?.toString() == context.getString(R.string.focus_balloon_dismiss) &&
                            it.context.packageName == context.packageName && it.isAttachedToWindow && it.width > 0
                    }?.let { view ->
                        val position = IntArray(2)
                        view.getLocationOnScreen(position)
                        rect = Rect(position[0], position[1], position[0] + view.width, position[1] + view.height)
                    }
                }
                rect
            }
            val startX = x
            val startY = y
            for (i in 1..15) {
                x = startX + (target.exactCenterX() - startX) * i / 15
                y = startY + (target.exactCenterY() - startY) * i / 15
                touch(MotionEvent.ACTION_MOVE, downTime, x, y)
                SystemClock.sleep(20)
            }
        } finally {
            touch(MotionEvent.ACTION_UP, downTime, x, y)
        }
        SystemClock.sleep(500)
    }

    private fun dragTo(from: Rect, x: Float, y: Float, release: Boolean = true) {
        val x0 = from.exactCenterX()
        val y0 = from.exactCenterY()
        val downTime = SystemClock.uptimeMillis()
        touch(MotionEvent.ACTION_DOWN, downTime, x0, y0)
        for (i in 1..15) {
            touch(MotionEvent.ACTION_MOVE, downTime, x0 + (x - x0) * i / 15, y0 + (y - y0) * i / 15)
            SystemClock.sleep(20)
        }
        if (release) touch(MotionEvent.ACTION_UP, downTime, x, y)
        SystemClock.sleep(500)
    }

    @Test fun dropping_on_the_x_removes_only_the_balloon_and_the_notification_keeps_working() {
        showBalloon()
        val manager = context.getSystemService(NotificationManager::class.java)
        waitFor("a notificação do balão") { manager.activeNotifications.firstOrNull { it.notification.channelId == "focus_balloon" } }
        val before = snapshot()
        dragToDismissTarget(balloonBounds())
        waitFor("o balão dispensado") { if (findBalloon() == null) true else null }
        // Dispensado: só a janela some. Preferência ligada, sessão intacta e notificação continua.
        assertTrue("balão continua ligado", app.balloon.state.value.enabled)
        assertTrue("marcado como dispensado", app.balloon.overlayDismissed.value)
        assertEquals("mesma sessão", before.pomodoro.running, snapshot().pomodoro.running)
        assertEquals("histórico", before.records.size, snapshot().records.size)
        assertNotNull(manager.activeNotifications.firstOrNull { it.notification.channelId == "focus_balloon" })
        // O launcher do app reexibe sem pedir a permissão (já concedida).
        app.balloon.showOverlayAgain()
        waitFor("o balão de volta") { findBalloon() }
    }

    @Test fun releasing_away_from_the_x_keeps_the_balloon() {
        showBalloon()
        val screen = screen()
        dragTo(balloonBounds(), screen.exactCenterX(), screen.exactCenterY())
        assertNotNull("balão continua na tela", findBalloon())
        assertFalse("não dispensado", app.balloon.overlayDismissed.value)
        assertOnEdge(balloonBounds(), screen)
    }
}
