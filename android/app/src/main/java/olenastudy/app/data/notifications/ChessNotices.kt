package olenastudy.app.data.notifications

import android.content.Context
import olenastudy.app.data.account.WaitingKind
import olenastudy.app.data.account.WaitingMatch
import olenastudy.app.olenaApp

/** Avisa que um amigo convidou ou jogou. Consulta de tempos em tempos, como o resto do sino: pode demorar alguns minutos. */
object ChessNotices {
    fun key(w: WaitingMatch) = "chess:${w.id}:${w.at}"

    fun text(fresh: List<WaitingMatch>): Pair<String, String>? {
        val one = fresh.singleOrNull()
        return when {
            fresh.isEmpty() -> null
            one == null -> "Xadrez com amigos" to "${fresh.size} partidas esperam por você."
            one.kind == WaitingKind.Invite -> "Convite para jogar xadrez" to "${one.name} chamou você para uma partida."
            one.kind == WaitingKind.Ready -> "Partida de xadrez" to "${one.name} está esperando você para começar."
            else -> "É a sua vez no xadrez" to "${one.name} jogou e o seu relógio está correndo."
        }
    }

    suspend fun check(context: Context, uid: String, store: NoticeStore) {
        val waiting = context.olenaApp.accountServices.chessMatches.waiting().value ?: return
        val before = store.seen(uid).orEmpty()
        val fresh = waiting.filter { key(it) !in before }
        if (fresh.isEmpty()) return
        store.remember(uid, fresh.map(::key))
        text(fresh)?.let { (title, body) -> NoticeNotifier.show(context, 7006, title, body) }
    }
}
