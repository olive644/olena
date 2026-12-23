package olenastudy.app.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** `navigator.vibrate(8)` do site: um pulso de 8 ms, independente do "toque de tecla" do sistema (que pode estar desligado). */
fun pulseHaptic(context: Context) {
    try {
        val vibrator = if (Build.VERSION.SDK_INT >= 31) (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator else @Suppress("DEPRECATION") (context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)
        if (vibrator.hasVibrator()) vibrator.vibrate(VibrationEffect.createOneShot(8, VibrationEffect.DEFAULT_AMPLITUDE))
    } catch (_: Exception) {
        // Aparelho sem suporte ou bloqueio do sistema não pode interromper a ação.
    }
}

/** A opção Vibrações, para quem vibra fora do toque na tela. */
object Haptics {
    @Volatile var on = true
}

/** A batida de quando o destaque pousa num círculo do plano. */
fun landingHaptic(context: Context) {
    if (!Haptics.on) return
    try {
        val vibrator = if (Build.VERSION.SDK_INT >= 31) (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator else @Suppress("DEPRECATION") (context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)
        if (vibrator.hasVibrator()) vibrator.vibrate(VibrationEffect.createOneShot(35, VibrationEffect.DEFAULT_AMPLITUDE))
    } catch (_: Exception) {
        // Sem suporte, o pulo continua sem vibrar.
    }
}
