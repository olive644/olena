package olenastudy.app.data.notifications

import android.content.Context
import java.time.LocalDate
import java.time.LocalDateTime
import olenastudy.app.data.math.MathLocalStore
import olenastudy.app.data.practice.StudyDays
import olenastudy.app.data.practice.practiceStorage
import olenastudy.app.domain.profile.DailyStreak
import olenastudy.app.ui.screens.StreakCache

/**
 * O lembrete de estudo com o app fechado: no máximo um por dia, a partir das 18h, e só se hoje ainda não conta na sequência. Quem chama é o
 * [NoticeJobService], que o Android acorda de tempos em tempos: o aviso pode chegar alguns minutos depois das 18h.
 */
object StudyReminder {
    private const val FROM = 18
    private const val UNTIL = 22
    private const val ID = 7007

    fun due(now: LocalDateTime, record: DailyStreak, shown: LocalDate?): Boolean =
        now.hour in FROM until UNTIL && shown != now.toLocalDate() && now.toLocalDate() !in record.days

    /** Título e texto para quem está com [count] dias na sequência. */
    fun text(count: Int): Pair<String, String> =
        if (count <= 0) "A Olena está esperando você" to "Uma atividade hoje já acende o seu fogo."
        else "Seu fogo está quase apagando!" to "Estude hoje e chegue a ${count + 1} dias seguidos."

    fun check(context: Context, uid: String) {
        val saved = context.getSharedPreferences("olena.study.reminder", Context.MODE_PRIVATE)
        val now = LocalDateTime.now()
        val shown = saved.getString(uid, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val record = (StreakCache.load(context, uid) ?: DailyStreak()) + StudyDays(MathLocalStore(context.applicationContext).practiceStorage()).pending(uid)
        if (!due(now, record, shown) || !NoticeNotifier.allowed(context)) return
        val (title, body) = text(record.status(now.toLocalDate()).count)
        NoticeNotifier.show(context, ID, title, body)
        saved.edit().putString(uid, now.toLocalDate().toString()).apply()
    }
}
