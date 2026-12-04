package olenastudy.app.agenda

import olenastudy.app.olenaStyle
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import olenastudy.app.MainActivity
import olenastudy.app.R
import olenastudy.app.data.agenda.AgendaRepository
import olenastudy.app.domain.agenda.Agenda
import olenastudy.app.domain.agenda.StudyEvent
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle

/** Um aviso de lembrete, como `Alert` de src/components/agenda-reminders.tsx. */
data class ReminderAlert(val key: String, val title: String, val due: Long, val snoozed: Boolean)

/**
 * Regras dos lembretes da Agenda portadas de src/components/agenda-reminders.tsx e
 * agenda-event-details.tsx (REMINDER_STEPS). Funções puras, para os testes compararem com o site.
 */
object AgendaReminders {
    /** Passos do controle "Lembrar antes" do site. */
    val STEPS = listOf(0, 5, 15, 30, 60, 1440)
    private const val WINDOW_MS = 60_000L
    const val SNOOZE_MS = 300_000L
    const val CHECK_MS = 30_000L
    const val REMEMBER_LIMIT = 2000

    fun formatStep(minutes: Int): String = when (minutes) {
        0 -> "Na hora"
        1440 -> "1 dia"
        else -> "$minutes min"
    }

    /** O mesmo teste de `validateCalendarEvent` para lembretes: até cinco, inteiros de 0 a 10080. */
    fun validReminders(reminders: List<Int>): Boolean = reminders.size <= 5 && reminders.all { it in 0..10080 }

    private fun validEvent(event: StudyEvent): Boolean =
        event.title.isNotBlank() && Agenda.isValidDate(event.date) && Regex("^\\d{2}:\\d{2}$").matches(event.time) && validReminders(event.reminders)

    /** Início do compromisso no fuso do aparelho (o app ainda não guarda `timeZone` por evento). */
    fun eventInstant(date: String, time: String, zone: ZoneId): Long? = try {
        LocalDate.parse(date).atTime(LocalTime.parse(time)).atZone(zone).toInstant().toEpochMilli()
    } catch (_: Exception) { null }

    fun alertTitle(eventTitle: String, start: Long, now: Long): String {
        val remaining = ((start - now) / 60_000.0).roundToInt()
        val tail = when {
            remaining > 0 -> "Em $remaining min"
            remaining == 0 -> "Está na hora"
            else -> "Começou há ${abs(remaining)} min"
        }
        return "$eventTitle · $tail"
    }

    /** Todos os lembretes de ontem até daqui a oito dias, por chave `id:início:minutos`, como no site. */
    fun active(events: List<StudyEvent>, now: Long, zone: ZoneId): Map<String, ReminderAlert> {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val out = LinkedHashMap<String, ReminderAlert>()
        for (event in events) {
            if (event.reminders.isEmpty() || !validEvent(event)) continue
            for (offset in -1L..8L) {
                val date = today.plusDays(offset).toString()
                if (!Agenda.startsOn(event, date)) continue
                val start = eventInstant(date, event.time, zone) ?: continue
                for (minutes in event.reminders) {
                    val key = "${event.id}:$start:$minutes"
                    out[key] = ReminderAlert(key, alertTitle(event.title, start, now), start - minutes * 60_000L, false)
                }
            }
        }
        return out
    }

    /** Lembretes que acabaram de vencer (até um minuto de atraso) e ainda não tocaram. */
    fun due(active: Map<String, ReminderAlert>, now: Long, remembered: Set<String>): List<ReminderAlert> =
        active.values.filter { it.key !in remembered && now >= it.due && now - it.due <= WINDOW_MS }
}

@Serializable
private data class Snooze(val key: String, val due: Long)

/** Memória por conta, como `agenda-local-reminders:{scope}:fired` e `:queue` no site. */
private class ReminderMemory(context: Context, scope: String) {
    private val prefs = context.getSharedPreferences("agenda_reminders", Context.MODE_PRIVATE)
    private val firedKey = "agenda-local-reminders:$scope:fired"
    private val queueKey = "agenda-local-reminders:$scope:queue"
    private val json = Json { ignoreUnknownKeys = true }
    private val keys = ListSerializer(String.serializer())
    private val snoozes = ListSerializer(Snooze.serializer())

    fun fired(): MutableList<String> = try {
        prefs.getString(firedKey, null)?.let { json.decodeFromString(keys, it).toMutableList() } ?: mutableListOf()
    } catch (_: Exception) { mutableListOf() }

    fun saveFired(list: List<String>) = prefs.edit().putString(firedKey, json.encodeToString(keys, list.takeLast(AgendaReminders.REMEMBER_LIMIT))).apply()

    fun queue(): List<Snooze> = try {
        prefs.getString(queueKey, null)?.let { json.decodeFromString(snoozes, it) } ?: emptyList()
    } catch (_: Exception) { emptyList() }

    fun saveQueue(list: List<Snooze>) = prefs.edit().putString(queueKey, json.encodeToString(snoozes, list)).apply()
}

private const val CHANNEL_ID = "agenda_reminders"

private fun notify(context: Context, alert: ReminderAlert) {
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Lembretes da agenda", NotificationManager.IMPORTANCE_HIGH))
    val open = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_olena)
        .olenaStyle(context)
        .setContentTitle("OlenaStudy, lembrete")
        .setContentText(alert.title)
        .setContentIntent(open)
        .setAutoCancel(true)
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .build()
    try {
        manager.notify(alert.key, 0, notification)
    } catch (_: SecurityException) {
        // Sem permissão de notificação: o aviso dentro do app continua aparecendo.
    }
}

/**
 * Lembretes enquanto o app está aberto, como `AgendaReminders` do site: confere a cada 30 s, mostra até
 * cinco avisos no canto de baixo e uma notificação do sistema "OlenaStudy, lembrete". "Adiar 5 min" devolve
 * o aviso cinco minutos depois. Desligado em Configurações, Agenda e notificações, não confere nada.
 */
@Composable
fun BoxScope.AgendaReminderHost(repository: AgendaRepository, enabled: Boolean, scope: String) {
    val context = LocalContext.current
    val events by repository.events.collectAsState(initial = emptyList())
    val memory = remember(scope) { ReminderMemory(context.applicationContext, scope) }
    val alerts = remember(scope) { mutableStateListOf<ReminderAlert>() }
    val seen = remember(scope) { HashSet<String>() }
    val delayed = remember(scope) { mutableListOf<Snooze>().apply { addAll(memory.queue()) } }

    LaunchedEffect(events, enabled, scope) {
        if (!enabled) return@LaunchedEffect
        while (true) {
            val now = System.currentTimeMillis()
            val zone = ZoneId.systemDefault()
            val active = AgendaReminders.active(events, now, zone)
            val remembered = memory.fired()
            val fresh = AgendaReminders.due(active, now, remembered.toSet() + seen)
            fresh.forEach { seen += it.key; remembered += it.key }
            val snoozed = delayed.filter { it.due <= now && active.containsKey(it.key) }.map { active.getValue(it.key).copy(snoozed = true) }
            delayed.removeAll { !(it.due > now && active.containsKey(it.key)) }
            memory.saveQueue(delayed.toList())
            val pending = fresh + snoozed
            if (pending.isNotEmpty()) {
                memory.saveFired(remembered)
                alerts.addAll(pending)
                while (alerts.size > 5) alerts.removeAt(0)
                pending.forEach { notify(context.applicationContext, it) }
            }
            delay(AgendaReminders.CHECK_MS)
        }
    }

    if (!enabled || alerts.isEmpty()) return
    val colors = OlenaTheme.colors
    val line = if (colors.isDark) Color(0xFF35313E) else Color(0xFFE6DDC9)
    val surface = if (colors.isDark) Color(0xFF201D26) else Color.White
    val shape = RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomEnd = 4.dp, bottomStart = 12.dp)
    Column(
        Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 106.dp, start = 18.dp).widthIn(max = 360.dp).fillMaxWidth()
            .semantics { contentDescription = "Lembretes da agenda"; liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        alerts.toList().forEach { alert ->
            Box(Modifier.fillMaxWidth()) {
                Box(Modifier.matchParentSize().offset(y = 5.dp).clip(shape).background(line))
                Column(Modifier.fillMaxWidth().clip(shape).background(surface).border(1.dp, line, shape).padding(16.dp)) {
                    Text(alert.title, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = colors.text)
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        PaperButton("Adiar 5 min", {
                            delayed += Snooze(alert.key, System.currentTimeMillis() + AgendaReminders.SNOOZE_MS)
                            memory.saveQueue(delayed.toList())
                            alerts.removeAll { it.key == alert.key }
                        }, style = PaperButtonStyle.Quiet)
                        Box(
                            Modifier.size(44.dp).clickable { alerts.removeAll { it.key == alert.key } }
                                .semantics { contentDescription = "Dispensar lembrete ${alert.title}" },
                            contentAlignment = Alignment.Center,
                        ) { Image(painterResource(R.drawable.art_close), null, Modifier.size(24.dp)) }
                    }
                }
            }
        }
    }
}

/**
 * Controle "Lembrar antes" do site (RoomStepSlider com REMINDER_STEPS no cartão `agenda-reminder-slider`):
 * trilho de 8 px roxo até o passo com sombra #51259B, polegar amarelo recortado e as legendas de cada passo.
 */
@Composable
fun ReminderStepSlider(value: Int, onCommit: (Int) -> Unit) {
    val colors = OlenaTheme.colors
    val line = if (colors.isDark) Color(0xFF35313E) else Color(0xFFE6DDC9)
    val surface = if (colors.isDark) Color(0xFF201D26) else Color.White
    val lineStrong = if (colors.isDark) Color(0xFF423D4C) else Color(0xFFD3C7AC)
    val violet = if (colors.isDark) Color(0xFFA685FA) else Color(0xFF7C3AED)
    val steps = AgendaReminders.STEPS
    var index by remember(value) { mutableIntStateOf(steps.indexOf(value).coerceAtLeast(0)) }
    val shape = RoundedCornerShape(topStart = 6.dp, topEnd = 14.dp, bottomEnd = 6.dp, bottomStart = 10.dp)
    val label = AgendaReminders.formatStep(steps[index])
    Column(
        Modifier.fillMaxWidth().clip(shape).background(surface)
            .drawBehind {
                val c = 11.dp.toPx()
                drawPath(Path().apply { moveTo(0f, 0f); lineTo(c, 0f); lineTo(0f, c); close() }, colors.soft)
            }
            .border(1.dp, line, shape).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Lembrar antes", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = colors.muted)
            Text(label, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.4.sp, color = violet)
        }
        fun pick(x: Float, width: Float): Int = ((x / width) * (steps.size - 1)).roundToInt().coerceIn(0, steps.size - 1)
        Box(
            Modifier.fillMaxWidth().height(32.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = "Lembrar antes"
                    stateDescription = label
                    progressBarRangeInfo = ProgressBarRangeInfo(index.toFloat(), 0f..(steps.size - 1).toFloat(), steps.size - 2)
                    setProgress { target ->
                        val next = target.roundToInt().coerceIn(0, steps.size - 1)
                        if (next != index) { index = next; onCommit(steps[next]) }
                        true
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val next = pick(offset.x, size.width.toFloat())
                        index = next
                        onCommit(steps[next])
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = { onCommit(steps[index]) },
                    ) { change, _ ->
                        index = pick(change.position.x, size.width.toFloat())
                    }
                }
                .drawBehind {
                    val thumbW = 26.dp.toPx()
                    val thumbH = 28.dp.toPx()
                    val trackH = 8.dp.toPx()
                    val left = thumbW / 2
                    val right = size.width - thumbW / 2
                    val cy = size.height / 2
                    val x = left + (right - left) * index / (steps.size - 1)
                    val radius = CornerRadius(2.dp.toPx())
                    drawRoundRect(Color(0xFF51259B), Offset(0f, cy - trackH / 2 + 3.dp.toPx()), Size(size.width, trackH), radius)
                    drawRoundRect(lineStrong, Offset(0f, cy - trackH / 2), Size(size.width, trackH), radius)
                    drawRoundRect(Color(0xFF7C3AED), Offset(0f, cy - trackH / 2), Size(x, trackH), radius)
                    val top = cy - thumbH / 2
                    val l = x - thumbW / 2
                    val thumb = Path().apply {
                        moveTo(l + 0.2f * thumbW, top); lineTo(l + 0.8f * thumbW, top); lineTo(l + thumbW, top + 0.25f * thumbH)
                        lineTo(l + 0.88f * thumbW, top + 0.88f * thumbH); lineTo(l + 0.5f * thumbW, top + thumbH)
                        lineTo(l + 0.06f * thumbW, top + 0.85f * thumbH); lineTo(l, top + 0.2f * thumbH); close()
                    }
                    clipPath(thumb) {
                        drawRect(Color(0xFFD9AA08), Offset(l, top), Size(thumbW, thumbH))
                        drawRect(Color(0xFFFFE88D), Offset(l, top), Size(thumbW - 6.dp.toPx(), thumbH - 5.dp.toPx()))
                        drawRect(Color(0xFFFACC15), Offset(l + 5.dp.toPx(), top + 4.dp.toPx()), Size(thumbW - 11.dp.toPx(), thumbH - 9.dp.toPx()))
                    }
                },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            steps.forEach { Text(AgendaReminders.formatStep(it), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = colors.muted) }
        }
    }
}
