package olenastudy.app.ui.focus

import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import olenastudy.app.MainActivity
import olenastudy.app.data.ReadState
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.focus.BalloonPolicy
import olenastudy.app.olenaApp
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Reproduz o balão solicitado pelo usuário sem criar, concluir ou reiniciar sessões.
 * Exige a permissão já concedida pelo usuário e uma sessão existente ativa.
 * O resultado deste probe é diagnóstico, não aprovação funcional da janela. */
@RunWith(AndroidJUnit4::class)
class BalloonDiagnosticDeviceTest {
    @get:Rule val activity = ActivityScenarioRule(MainActivity::class.java)

    @Test fun reproduce_background_window_for_existing_session() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val app = instrumentation.targetContext.olenaApp
        assumeTrue("A permissão deve ser concedida pelo usuário", Settings.canDrawOverlays(app))
        val ready = runBlocking {
            withTimeout(10_000) {
                app.focusController.state.filterIsInstance<ReadState.Ready<FocusSnapshot>>().first()
            }
        }
        assumeTrue("Não alterar sessão ausente ou encerrada", BalloonPolicy.sessionActive(ready.value, System.currentTimeMillis()))
        activity.scenario.onActivity {
            it.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            app.balloon.requestEnable()
        }
        SystemClock.sleep(800)
        activity.scenario.moveToState(Lifecycle.State.CREATED)
        SystemClock.sleep(3_000)
        val result = app.balloon.state.value
        instrumentation.sendStatus(0, Bundle().apply {
            putString("balloon_probe", "enabled=${result.enabled},status=${result.status},canDraw=${Settings.canDrawOverlays(app)},appVisible=${app.foregroundTracker.visible.value}")
        })
    }
}
