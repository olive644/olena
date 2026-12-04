package olenastudy.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/**
 * Cor de destaque de todas as notificações do app: o amarelo da marca (#FACC15, `yellow` do tema).
 * O Android pinta com ela o círculo atrás do ícone pequeno, no lugar do cinza padrão.
 */
val NOTIFICATION_ACCENT: Int = 0xFFFACC15.toInt()
private const val NOTIFICATION_INK: Int = 0xFF292432.toInt()

@Volatile private var badge: Bitmap? = null

/**
 * Selo grande da notificação: círculo no amarelo exato da marca com o gato em tinta escura.
 * Alguns sistemas (One UI no painel escuro) escurecem a cor de destaque para dar contraste ao ícone
 * branco; o selo grande mantém o amarelo original em qualquer tema.
 */
fun notificationBadge(context: Context): Bitmap? {
    badge?.let { return it }
    val size = (64 * context.resources.displayMetrics.density).toInt()
    val glyph = ContextCompat.getDrawable(context, R.drawable.ic_stat_olena)?.mutate() ?: return null
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawCircle(size / 2f, size / 2f, size / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = NOTIFICATION_ACCENT })
    val inset = (size * 0.24f).toInt()
    glyph.setBounds(inset, inset, size - inset, size - inset)
    glyph.colorFilter = PorterDuffColorFilter(NOTIFICATION_INK, PorterDuff.Mode.SRC_IN)
    glyph.draw(canvas)
    badge = bitmap
    return bitmap
}

/** Aplica a identidade amarela do app a uma notificação: cor de destaque e selo grande. */
fun NotificationCompat.Builder.olenaStyle(context: Context): NotificationCompat.Builder =
    setColor(NOTIFICATION_ACCENT).setLargeIcon(notificationBadge(context))
