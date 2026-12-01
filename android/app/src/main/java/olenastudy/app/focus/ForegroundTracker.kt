package olenastudy.app.focus

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Diz se o app tem alguma tela visível. Conta as atividades iniciadas: o app está "à frente"
 * enquanto houver pelo menos uma. Nunca fica negativo, mesmo com chamadas fora de ordem.
 *
 * [resumed] é mais estrito: alguma atividade já está em primeiro plano de verdade. O Android só aceita iniciar o
 * serviço do balão a partir desse ponto, não logo no início da atividade.
 */
class ForegroundTracker {
    private var started = 0
    private var resumedCount = 0
    private val _visible = MutableStateFlow(false)
    val visible: StateFlow<Boolean> = _visible.asStateFlow()
    private val _resumed = MutableStateFlow(false)
    val resumed: StateFlow<Boolean> = _resumed.asStateFlow()

    fun onActivityStarted() {
        started++
        _visible.value = true
    }

    fun onActivityStopped() {
        started = (started - 1).coerceAtLeast(0)
        _visible.value = started > 0
    }

    fun onActivityResumed() {
        resumedCount++
        _resumed.value = true
    }

    fun onActivityPaused() {
        resumedCount = (resumedCount - 1).coerceAtLeast(0)
        _resumed.value = resumedCount > 0
    }
}
