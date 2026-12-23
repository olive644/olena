package olenastudy.app.domain.notifications

import java.time.Instant
import java.time.ZoneOffset
import olenastudy.app.data.account.SocialProfileData

/** O que a atividade de alguém diz (src/domain/profile-social.ts). */
data class SocialActivity(
    val id: String,
    val kind: String,
    val value: Int,
    val at: Long,
    val course: String? = null,
    val level: Int? = null,
    val ref: String? = null,
)

/** [kind] nulo é "começou a seguir você"; senão "activity" ou "like". */
data class SocialNotice(
    val person: SocialProfileData,
    val at: Long,
    val read: Boolean,
    val kind: String? = null,
    val activity: SocialActivity? = null,
) {
    val key: String get() = "${kind ?: "follow"}:${person.username}:${activity?.id.orEmpty()}:$at"
}

data class FeedActivity(val activity: SocialActivity, val person: SocialProfileData, val liked: Boolean, val likes: List<String>)

data class SystemUpdate(val id: Int, val version: String, val title: String, val date: Long)

/** As mesmas regras de src/domain/activity-feed.ts e src/data/system-updates.ts. */
object NotificationRules {
    private const val RECENT = 48L * 60 * 60 * 1000

    fun meaningful(item: SocialActivity): Boolean = when (item.kind) {
        "card", "achievement", "module", "streak" -> true
        "practice" -> item.course != null && item.value >= 10
        "quiz" -> item.value >= 5
        else -> item.value >= 10
    }

    /** Uma linha por pessoa, tipo e dia, com o maior valor. */
    fun groupActivities(items: List<FeedActivity>): List<FeedActivity> = items
        .filter { meaningful(it.activity) }
        .groupBy { item ->
            val a = item.activity
            val detail = when (a.kind) {
                "card", "achievement" -> a.id
                "module" -> a.level.toString()
                else -> Instant.ofEpochMilli(a.at).atZone(ZoneOffset.UTC).toLocalDate().toString()
            }
            "${item.person.username}:${a.kind}:${a.course.orEmpty()}:$detail"
        }
        .values.map { same ->
            val latest = same.maxBy { it.activity.at }
            latest.copy(activity = latest.activity.copy(value = same.maxOf { it.activity.value }))
        }
        .sortedByDescending { it.activity.at }

    /** Mais de três seguidores viram um grupo; curtidas se juntam por conquista. */
    fun groupNotices(items: List<SocialNotice>): List<List<SocialNotice>> {
        val follows = items.filter { it.kind == null }
        val base = if (follows.size > 3) listOf(follows) else follows.map { listOf(it) }
        val likes = items.filter { it.kind == "like" }.groupBy { it.activity?.id ?: it.person.username }.values
        return (base + likes).sortedByDescending { group -> group.maxOf { it.at } }
    }

    fun visible(items: List<SocialNotice>): List<SocialNotice> =
        items.filter { it.kind == null || it.activity?.let(::meaningful) != false }

    fun unread(items: List<SocialNotice>): Int {
        val visible = visible(items)
        return groupNotices(visible).count { group -> group.any { !it.read } } +
            visible.count { it.kind == "activity" && !it.read }
    }

    /** Respeita as chaves "Novos seguidores" e "Atividades e curtidas" das configurações. */
    fun allowed(items: List<SocialNotice>, followers: Boolean, activity: Boolean): List<SocialNotice> =
        visible(items).filter { if (it.kind == null) followers else activity }

    /** Avisos não lidos que este aparelho ainda não mostrou. */
    fun fresh(items: List<SocialNotice>, seen: Set<String>): List<SocialNotice> =
        items.filter { !it.read && it.key !in seen }.sortedByDescending { it.at }

    /** "Bia, Leo e mais 2 pessoas começaram a seguir você.", como no Instagram. */
    fun groupText(group: List<SocialNotice>): String {
        val names = group.sortedByDescending { it.at }.map { it.person.name }.distinct()
        val who = when (names.size) {
            1 -> names[0]
            2 -> "${names[0]} e ${names[1]}"
            3 -> "${names[0]}, ${names[1]} e ${names[2]}"
            else -> "${names[0]}, ${names[1]} e mais ${names.size - 2} pessoas"
        }
        val one = names.size == 1
        return if (group.first().kind == "like") "$who ${if (one) "curtiu" else "curtiram"} sua conquista."
        else "$who ${if (one) "começou" else "começaram"} a seguir você."
    }

    fun recent(updates: List<SystemUpdate>, now: Long): List<SystemUpdate> = updates.filter { now - it.date in 0 until RECENT }
}
