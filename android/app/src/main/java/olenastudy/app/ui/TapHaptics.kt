package olenastudy.app.ui

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.os.Build
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration

/**
 * Vibrações do app, como `settings-haptics.ts` do site: um toque curto em todo clique de controle habilitado, ligado e
 * desligado pela opção "Vibrações". No site o pulso sai do `click` confiável em botão, link, seletor ou campo; aqui é um
 * toque que termina sem arrasto e que um controle consumiu (clicável, caixa, aba), então toque em área vazia, rolagem e
 * arrasto não vibram. Usa o toque de tecla do sistema, que respeita o ajuste de vibração do aparelho (o texto da opção
 * já diz "quando o aparelho permitir").
 */
fun Modifier.tapHaptics(enabled: Boolean): Modifier = composed {
    val context = LocalView.current.context
    val slop = LocalViewConfiguration.current.touchSlop
    val on by rememberUpdatedState(enabled)
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
            var moved = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Final)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if ((change.position - down.position).getDistance() > slop) moved = true
                if (change.changedToUp()) {
                    if (on && !moved && change.isConsumed) pulse(context)
                    break
                }
            }
        }
    }
}

/** `navigator.vibrate(8)` do site: um pulso de 8 ms, independente do "toque de tecla" do sistema (que pode estar desligado). */
private fun pulse(context: Context) {
    try {
        val vibrator = if (Build.VERSION.SDK_INT >= 31) (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator else @Suppress("DEPRECATION") (context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)
        if (vibrator.hasVibrator()) vibrator.vibrate(VibrationEffect.createOneShot(8, VibrationEffect.DEFAULT_AMPLITUDE))
    } catch (_: Exception) {
        // Aparelho sem suporte ou bloqueio do sistema não pode interromper a ação.
    }
}
