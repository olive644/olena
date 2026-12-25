package olenastudy.app.data.achievements

import android.content.Context
import olenastudy.app.data.english.EnglishAchievementLocal
import olenastudy.app.domain.achievements.RoadLog
import olenastudy.app.domain.achievements.TrailAchievements
import olenastudy.app.domain.achievements.TrailStats
import olenastudy.app.domain.notifications.Milestones
import olenastudy.app.domain.plan.StudyPlan
import olenastudy.app.domain.profile.DailyStreak

/** O diário do fogo e das estradas neste aparelho, um por conta. */
class TrailLedger(context: Context, owner: String) {
    private val prefs = context.applicationContext.getSharedPreferences("helena.trail.$owner", Context.MODE_PRIVATE)

    fun roads(plans: List<StudyPlan>) {
        val old = prefs.getString("roads", null)
        val new = RoadLog.merge(old, plans)
        if (new != old.orEmpty()) prefs.edit().putString("roads", new).apply()
    }

    /** O maior fogo em dupla que a conta já mostrou. */
    fun duo(count: Int) { if (count > prefs.getInt("duo", 0)) prefs.edit().putInt("duo", count).apply() }

    fun thawed() = prefs.edit().putInt("thaws", prefs.getInt("thaws", 0) + 1).apply()

    fun stats(record: DailyStreak): TrailStats = RoadLog.stats(prefs.getString("roads", null)).copy(
        streak = Milestones.longestRun(record.days, record.frozen), days = record.days.size,
        thaws = prefs.getInt("thaws", 0), duo = prefs.getInt("duo", 0),
    )

    /** O que já foi merecido e quando este aparelho viu. */
    fun earned(record: DailyStreak, now: Long): Map<String, Long> {
        val saved = prefs.getString("earned", null).orEmpty().split(",").mapNotNull { item ->
            item.substringAfter('=', "").toLongOrNull()?.let { item.substringBefore('=') to it }
        }.toMap()
        val all = saved + TrailAchievements.earned(stats(record)).filterNot { it in saved }.associateWith { now }
        if (all.size != saved.size) prefs.edit().putString("earned", all.entries.joinToString(",") { "${it.key}=${it.value}" }).apply()
        return all
    }
}

/** O lado do aparelho das conquistas do fogo e das estradas; [record] é a sequência da conta junto do que ainda não subiu. */
class TrailAchievementDevice(context: Context, private val record: (String) -> DailyStreak?) : EnglishAchievementLocal {
    private val app = context.applicationContext
    @Volatile private var owner: String? = null

    override fun bindOwner(uid: String) { owner = uid }

    override fun earned(): Map<String, Long> {
        val uid = owner ?: return emptyMap()
        return TrailLedger(app, uid).earned(record(uid) ?: return emptyMap(), System.currentTimeMillis())
    }
}
