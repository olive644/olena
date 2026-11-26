package olenastudy.app.focus

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Diz se o app tem alguma tela visível. Conta as atividades iniciadas: o app está "à frente"
 * enquanto houver pelo menos uma. Nunca fica negativo, mesmo com chamadas fora de ordem.
 */
class ForegroundTracker {
    private var started = 0
    private val _visible = MutableStateFlow(false)
    val visible: StateFlow<Boolean> = _visible.asStateFlow()

    fun onActivityStarted() {
        started++
        _visible.value = true
    }

    fun onActivityStopped() {
        started = (started - 1).coerceAtLeast(0)
        _visible.value = started > 0
    }
}
