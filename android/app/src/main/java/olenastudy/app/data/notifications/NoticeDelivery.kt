package olenastudy.app.data.notifications

import android.content.Context
import olenastudy.app.domain.notifications.NotificationRules
import olenastudy.app.domain.notifications.SocialNotice

/** Os avisos novos na barra do celular, com o app aberto ou fechado. */
object NoticeDelivery {
    fun post(context: Context, fresh: List<SocialNotice>) {
        NotificationRules.groupNotices(fresh.filter { it.kind != "activity" }).forEach { group ->
            val like = group.first().kind == "like"
            NoticeNotifier.show(context, if (like) 7002 else 7001, if (like) "Nova curtida" else "Novo seguidor",
                NotificationRules.groupText(group))
        }
        val friends = fresh.filter { it.kind == "activity" }
        if (friends.isNotEmpty()) NoticeNotifier.show(context, 7003, "Seus amigos avançaram",
            if (friends.size == 1) "${friends[0].person.name} tem uma novidade." else "${friends.size} novidades dos seus amigos.")
    }
}
