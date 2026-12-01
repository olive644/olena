package olenastudy.app.focus

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import olenastudy.app.data.ReadState
import olenastudy.app.domain.focus.StopwatchState
import olenastudy.app.domain.focus.FocusFlower
import olenastudy.app.data.focus.FocusSnapshot
import java.time.ZoneId
import olenastudy.app.olenaApp

/** Mantém somente a notificação. Nunca cria janela, overlay ou outro contador. */
class TimerNotificationService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observing = false
    private var finishing = false
    private var observeJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        alive = true
        ensureTimerChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (finishing) {
            observeJob?.cancel()
            observing = false
            finishing = false
        }
        val controller = olenaApp.focusController
        val snapshot = (controller.state.value as? ReadState.Ready)?.value
        fun artwork(snapshot: FocusSnapshot?) = timerNotificationArt(this, wilted = snapshot?.let {
            val now = System.currentTimeMillis()
            FocusFlower.state(it.records, now, ZoneId.systemDefault(), if (it.stopwatch.running) it.stopwatch.elapsedAt(now) / 60_000.0 else 0.0).wilted
        } ?: true)
        val art = artwork(snapshot)
        val notification = buildTimerNotification(this, snapshot?.stopwatch ?: StopwatchState(), System.currentTimeMillis(), art)
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0)
        if (!observing) {
            observing = true
            observeJob = scope.launch {
                controller.state.collect { read ->
                    if (finishing) return@collect
                    val current = (read as? ReadState.Ready)?.value
                    if (!TimerNotificationPolicy.active(current)) {
                        finishing = true
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    } else {
                        getSystemService(NotificationManager::class.java).notify(
                            NOTIFICATION_ID, buildTimerNotification(this@TimerNotificationService, current!!.stopwatch, System.currentTimeMillis(), artwork(current)),
                        )
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        alive = false
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        internal const val NOTIFICATION_ID = 4302
        @Volatile var alive = false
            private set

        fun start(context: Context): Boolean = try {
            ContextCompat.startForegroundService(context, Intent(context, TimerNotificationService::class.java))
            true
        } catch (failure: RuntimeException) {
            Log.w("OlenaTimer", "Falha ao iniciar notificação: ${failure.javaClass.simpleName}")
            false
        }
    }
}
