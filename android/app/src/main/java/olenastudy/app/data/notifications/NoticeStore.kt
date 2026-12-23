package olenastudy.app.data.notifications

import android.content.Context

/** O que este aparelho já mostrou, por conta, para o mesmo aviso não aparecer duas vezes. */
class NoticeStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("helena.notices.seen", Context.MODE_PRIVATE)

    /** Nulo na primeira consulta da conta: o que já existia é só marcado, sem avisar. */
    fun seen(uid: String): Set<String>? = preferences.getStringSet(uid, null)?.toSet()

    fun remember(uid: String, keys: Collection<String>) {
        val next = (seen(uid).orEmpty() + keys).toList().takeLast(400).toSet()
        preferences.edit().putStringSet(uid, next).apply()
    }
}
