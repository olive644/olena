package olenastudy.app.ui.focus

import android.app.NotificationManager
import android.os.SystemClock
import android.view.WindowManager
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import olenastudy.app.MainActivity
import olenastudy.app.R
import olenastudy.app.data.ReadState
import olenastudy.app.data.focus.FocusMode
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.domain.focus.canChangeFocusMode
import olenastudy.app.focus.TimerNotificationService
import olenastudy.app.focus.timerTogglePendingIntent
import olenastudy.app.olenaApp
import olenastudy.app.ui.navigation.awaitAppReady
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Usa apenas um contador inicialmente zerado. Não conclui nem registra estudo; restaura o modo ao terminar. */
@RunWith(AndroidJUnit4::class)
class TimerLiveNotificationDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun service_and_notification_controls_survive_background_then_reset_removes_them() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = compose.activity
        compose.awaitAppReady()
        val controller = context.olenaApp.focusController
        val original = runBlocking { withTimeout(10_000) { controller.state.filterIsInstance<ReadState.Ready<FocusSnapshot>>().first().value } }
        assumeTrue("Preservar qualquer sessão do usuário em andamento", canChangeFocusMode(original.pomodoro, original.stopwatch, System.currentTimeMillis()))
        val manager = context.getSystemService(NotificationManager::class.java)
        assumeTrue("Permissão de notificação já concedida pelo usuário", manager.areNotificationsEnabled())
        fun snapshot() = (controller.state.value as ReadState.Ready).value
        fun await(message: String, predicate: () -> Boolean) {
            val deadline = SystemClock.uptimeMillis() + 5_000
            while (!predicate() && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(20)
            val coordinator = context.olenaApp.timerNotifications
            assertTrue("$message: resumed=${context.olenaApp.foregroundTracker.resumed.value}, mode=${snapshot().mode}, running=${snapshot().stopwatch.running}, failed=${coordinator.failed.value}, alive=${TimerNotificationService.alive}, notifications=${manager.activeNotifications.map { it.id }}", predicate())
        }
        fun notification() = manager.activeNotifications.firstOrNull { it.id == TimerNotificationService.NOTIFICATION_ID }
        compose.activity.runOnUiThread { context.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
        try {
            instrumentation.runOnMainSync { controller.setMode(FocusMode.Timer); controller.toggleStopwatch() }
            await("Serviço e notificação precisam iniciar sem balão") { TimerNotificationService.alive && notification() != null }
            assertEquals(R.drawable.ic_stat_olena, notification()!!.notification.smallIcon.resId)
            compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
            assertTrue(snapshot().stopwatch.running)
            timerTogglePendingIntent(context).send()
            await("Pausar pelo aviso em segundo plano") { !snapshot().stopwatch.running }
            assertNotNull(notification())
            timerTogglePendingIntent(context).send()
            await("Retomar pelo mesmo aviso em segundo plano") { snapshot().stopwatch.running }
            assertTrue(TimerNotificationService.alive)
        } finally {
            instrumentation.runOnMainSync { controller.resetStopwatch(); controller.setMode(original.mode) }
            await("Zerar deve retirar serviço e notificação") { !TimerNotificationService.alive && notification() == null }
        }
        assertEquals(original.records, snapshot().records)
        assertEquals(original.stopwatch, snapshot().stopwatch)
        assertEquals(original.mode, snapshot().mode)
    }
}
