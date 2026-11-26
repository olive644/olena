package olenastudy.app

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import olenastudy.app.focus.FocusController
import olenastudy.app.focus.ForegroundTracker

/**
 * Runtime único do app. O controlador do Foco vive aqui, no escopo do processo, para que a tela, o
 * serviço do balão e o receptor da notificação usem a MESMA sessão: nada de segundo contador,
 * segunda gravação de histórico ou segundo alarme.
 */
class OlenaApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val foregroundTracker = ForegroundTracker()

    val focusController: FocusController by lazy { FocusController(this, appScope) }

    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(
            object : ActivityLifecycleCallbacks {
                override fun onActivityStarted(activity: Activity) = foregroundTracker.onActivityStarted()
                override fun onActivityStopped(activity: Activity) = foregroundTracker.onActivityStopped()
                override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
                override fun onActivityResumed(activity: Activity) = Unit
                override fun onActivityPaused(activity: Activity) = Unit
                override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
                override fun onActivityDestroyed(activity: Activity) = Unit
            },
        )
    }
}

/** O runtime do app a partir de qualquer contexto (atividade, serviço, receptor). */
val Context.olenaApp: OlenaApplication get() = applicationContext as OlenaApplication
