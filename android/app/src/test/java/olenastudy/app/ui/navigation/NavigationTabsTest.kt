package olenastudy.app.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class NavigationTabsTest {
    @Test fun all_tabs_can_be_restored_but_nested_or_unknown_routes_are_not_persisted() {
        AppDestination.entries.forEach { assertEquals(it, restoredTab(it.route)) }
        assertEquals(AppDestination.start, restoredTab(null))
        assertEquals(AppDestination.start, restoredTab("removed-tab"))
        assertEquals(AppDestination.start, restoredTab(AppDestination.SETTINGS_ROUTE))
    }
}
