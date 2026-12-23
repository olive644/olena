package olenastudy.app.ui.plan

import android.content.Context
import java.security.MessageDigest

/**
 * De quem é o progresso de xadrez guardado no aparelho (Elo, XP, partidas, mates e conquistas). A primeira conta fica com o arquivo de
 * sempre e cada outra conta tem o seu. Antes, quem entrava com outra conta via e continuava as partidas da anterior.
 */
internal object ChessAccount {
    const val BASE = "chess_island"

    fun fileFor(owner: String?, active: String?): String =
        if (active == null || owner == null || owner == active) BASE
        else BASE + "_" + MessageDigest.getInstance("SHA-256").digest(active.toByteArray()).take(8).joinToString("") { "%02x".format(it) }

    private fun state(context: Context) = context.applicationContext.getSharedPreferences("chess_account", Context.MODE_PRIVATE)
    private fun base(context: Context) = context.applicationContext.getSharedPreferences(BASE, Context.MODE_PRIVATE)

    /** Sem login continua valendo a última conta que entrou, como o resto do app. */
    fun file(context: Context): String = fileFor(base(context).getString("owner", null), state(context).getString("active", null))

    @Synchronized
    fun activate(context: Context, uid: String) {
        if (base(context).getString("owner", null) == null) base(context).edit().putString("owner", uid).apply()
        if (state(context).getString("active", null) != uid) state(context).edit().putString("active", uid).apply()
    }
}
