package olenastudy.app.ui.navigation

import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.lifecycle.Lifecycle
import android.os.SystemClock
import android.view.KeyEvent
import android.content.Intent
import olenastudy.app.MainActivity
import org.junit.Assert.assertNotEquals
import android.view.WindowManager
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage

/** A leitura inicial do DataStore pode continuar depois do primeiro frame da Activity. */
fun ComposeTestRule.awaitAppReady() {
    // Não desbloqueia o aparelho nem muda ajustes: mantém acesa só a janela durante a prova autorizada.
    InstrumentationRegistry.getInstrumentation().runOnMainSync {
        ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).forEach {
            it.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    waitUntil(timeoutMillis = 10_000) {
        runCatching {
            onAllNodesWithContentDescription("Navegação principal").fetchSemanticsNodes().isNotEmpty() &&
                onAllNodes(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).fetchSemanticsNodes().isEmpty()
        }.getOrDefault(false)
    }
}

/** Voltar da raiz deixa o app em segundo plano. Ao retornar, a aba não muda. */
fun ComposeTestRule.backgroundAndReturn(scenario: ActivityScenario<MainActivity>) {
    waitForIdle()
    InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
    val deadline = SystemClock.uptimeMillis() + 3_000
    while (scenario.state == Lifecycle.State.RESUMED && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(10)
    assertNotEquals(Lifecycle.State.RESUMED, scenario.state)
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    context.startActivity(Intent(context, MainActivity::class.java).apply {
        action = Intent.ACTION_MAIN
        addCategory(Intent.CATEGORY_LAUNCHER)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    })
    awaitAppReady()
}
