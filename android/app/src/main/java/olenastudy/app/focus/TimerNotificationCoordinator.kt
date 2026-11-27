package olenastudy.app.focus

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import olenastudy.app.data.focus.FocusMode
import olenastudy.app.data.focus.FocusSnapshot

internal object TimerNotificationPolicy {
    fun active(snapshot: FocusSnapshot?): Boolean = snapshot?.let {
        it.mode == FocusMode.Timer && (it.stopwatch.running || it.stopwatch.accumulatedMs > 0)
    } ?: false
}

/** Notificação sem sobreposição. Apenas observa a sessão única e inicia enquanto o app está resumed. */
internal class TimerNotificationCoordinator(
    private val scope: CoroutineScope,
    private val snapshots: Flow<FocusSnapshot?>,
    private val resumed: StateFlow<Boolean>,
    private val startService: () -> Boolean,
    private val stopService: () -> Unit,
) {
    private val _failed = MutableStateFlow(false)
    val failed = _failed.asStateFlow()
    private var started = false

    fun start() {
        if (started) return
        started = true
        scope.launch {
            var requested = false
            combine(snapshots, resumed) { snapshot, foreground -> snapshot to foreground }
                .collect { (snapshot, foreground) ->
                    if (!TimerNotificationPolicy.active(snapshot)) {
                        requested = false
                        _failed.value = false
                        stopService()
                    } else if (!foreground) {
                        requested = false
                    } else if (!requested) {
                        requested = startService()
                        _failed.value = !requested
                    }
                }
        }
    }
}
