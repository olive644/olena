package olenastudy.app.ui.navigation

import android.content.Intent
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import olenastudy.app.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TabPersistenceDeviceTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun a_fresh_activity_reopens_the_last_tab() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val tabs = NavigationTabs(context)
        val original = tabs.read()
        fun launch() = ActivityScenario.launch<MainActivity>(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        try {
            launch().use {
                compose.awaitAppReady()
                compose.onNodeWithText("Foco").performClick().assertIsSelected()
                compose.waitForIdle()
            }
            assertEquals(AppDestination.Focus, NavigationTabs(context).read())
            launch().use {
                compose.awaitAppReady()
                compose.onNodeWithText("Foco").assertIsSelected()
            }
        } finally { tabs.save(original) }
    }
}
