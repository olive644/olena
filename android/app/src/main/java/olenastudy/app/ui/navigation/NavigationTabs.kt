package olenastudy.app.ui.navigation

import android.content.Context

/** Apenas preferência de interface deste aparelho, sem dados de estudo ou da conta. */
internal class NavigationTabs(context: Context) {
    private val preferences = context.getSharedPreferences("navigation_tabs", Context.MODE_PRIVATE)

    fun read(): AppDestination = restoredTab(preferences.getString("last_tab", null))

    fun save(destination: AppDestination) {
        preferences.edit().putString("last_tab", destination.route).apply()
    }
}

internal fun restoredTab(route: String?): AppDestination =
    AppDestination.entries.firstOrNull { it.route == route } ?: AppDestination.start
