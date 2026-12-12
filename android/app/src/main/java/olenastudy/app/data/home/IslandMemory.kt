package olenastudy.app.data.home

import android.content.Context
import olenastudy.app.domain.home.EnteredIsland

/**
 * A última ilha em que a pessoa entrou, para o Espaço do aluno continuar de onde ela parou. Fica só neste aparelho,
 * por conta, como `helena.lastIsland.v1` no site.
 */
class IslandMemory(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("olena_last_island", Context.MODE_PRIVATE)

    fun remember(owner: String?, english: Boolean, part: Int? = null) {
        prefs.edit()
            .putString("owner", owner)
            .putBoolean("english", english)
            .putInt("part", part ?: -1)
            .putLong("at", System.currentTimeMillis())
            .apply()
    }

    fun read(owner: String?): EnteredIsland? {
        if (!prefs.contains("at") || prefs.getString("owner", null) != owner) return null
        return EnteredIsland(prefs.getBoolean("english", false), prefs.getInt("part", -1).takeIf { it >= 0 }, prefs.getLong("at", 0))
    }
}
