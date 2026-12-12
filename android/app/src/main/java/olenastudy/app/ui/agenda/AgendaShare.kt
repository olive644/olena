package olenastudy.app.ui.agenda

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import java.time.format.DateTimeFormatter
import olenastudy.app.R
import olenastudy.app.domain.agenda.Agenda
import olenastudy.app.domain.agenda.StudyEvent
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.screens.ShareImageDialog

/** O PNG do evento, com o mesmo conteúdo do site (src/data/agenda-event-png.ts): só vai para onde a pessoa escolher. */
internal fun eventImage(context: Context, event: StudyEvent, subject: String, date: String): Bitmap {
    val bitmap = Bitmap.createBitmap(800, 560, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(0xFFFFFDF8.toInt())
    val edge = Paint().apply { color = cssArgb(event.color ?: "#7c3aed") }
    canvas.drawRect(0f, 0f, 10f, 560f, edge)
    val font = ResourcesCompat.getFont(context, R.font.manrope_variable)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF292432.toInt()
        typeface = font
        isFakeBoldText = true
    }
    var y = 64f
    fun text(value: String, size: Float, maximumLines: Int) {
        paint.textSize = size
        var line = ""
        var count = 0
        for (character in value.replace(Regex("\\s+"), " ").take(1200)) {
            if (paint.measureText(line + character) > 704f) {
                canvas.drawText(line, 40f, y, paint)
                y += size * 1.5f
                line = ""
                if (++count >= maximumLines) return
            }
            line += character
        }
        if (line.isNotEmpty()) {
            canvas.drawText(line, 40f, y, paint)
            y += size * 1.5f
        }
    }
    text(event.title, 32f, 3)
    y += 18f
    text(subject, 20f, 1)
    text(Agenda.parseDate(date)?.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy", PtBr)).orEmpty(), 20f, 2)
    text(if (event.allDay) "Dia inteiro" else event.time + (event.endTime?.let { " até $it" } ?: ""), 24f, 1)
    if (event.location.isNotEmpty()) text(event.location, 18f, 2)
    if (event.description.isNotEmpty() && y < 450f) text(event.description, 16f, maxOf(1, ((530f - y) / 24f).toInt()))
    paint.textSize = 18f
    canvas.drawText("OlenaStudy · AGENDA", 40f, 536f, paint)
    return bitmap
}

private fun cssArgb(value: String): Int =
    value.removePrefix("#").toLongOrNull(16)?.let { (0xFF000000L or it).toInt() } ?: 0xFF7C3AED.toInt()

@Composable
internal fun ShareEventButton(event: StudyEvent, date: String, subject: String) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    PaperButton(
        "", { open = true }, Modifier.semantics { contentDescription = "Compartilhar ${event.title}" }, PaperButtonStyle.Quiet,
        horizontalPadding = 12.dp,
        leading = { Image(painterResource(R.drawable.art_agenda_export), null, Modifier.size(24.dp)) },
    )
    if (open) {
        ShareImageDialog(
            title = "Compartilhar evento",
            previewDescription = "Imagem do evento ${event.title}",
            preparingText = "Preparando a imagem",
            backLabel = "Fechar compartilhamento",
            fileName = "evento-olenastudy.png",
            onBack = { open = false },
        ) { eventImage(context, event, subject, date) }
    }
}
