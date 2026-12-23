package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import olenastudy.app.data.account.SocialFeedData
import olenastudy.app.data.account.SocialProfileData
import olenastudy.app.domain.notifications.FeedActivity
import olenastudy.app.domain.notifications.SocialActivity
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Fixtures sintéticas para conferir a seta, o título e as curtidas próprias e de amigos. */
@RunWith(Parameterized::class)
class NotificationsLayoutTest(private val width: Int, private val dark: Boolean) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}dp_dark={1}")
        fun viewports(): List<Array<Any>> = listOf(360, 411, 840).flatMap { width ->
            listOf(false, true).map { dark -> arrayOf<Any>(width, dark) }
        }
    }

    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(
        screenWidth = width * 2, screenHeight = 2600, density = Density.XHIGH, softButtons = false,
    ))

    @Test fun titulo_e_curtidas() {
        val self = SocialProfileData("exemplo", "Exemplo", "helena", 0, 0, false, false, true)
        val friend = SocialProfileData("amiga", "Amiga", "alice", 0, 0, true, true, true)
        fun item(id: String, person: SocialProfileData, value: Int) = FeedActivity(
            SocialActivity(id, "focus", value, 1_798_714_800_000L), person, false, emptyList(),
        )
        val feed = SocialFeedData(self, activities = listOf(item("a", self, 30), item("b", friend, 20)))
        val state = BellState(feed, emptyList(), emptySet(), true, false, {}, {}, {})
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark, reduceMotion = true) {
                Column(Modifier.fillMaxSize().background(OlenaTheme.colors.page).padding(16.dp)
                    .verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    NotificationsHeader("beta.731") { }
                    ActivitiesTab(state, MyMilestones(friends = emptyList()), ActivityNames(), {}, {}, { _, _ -> }, null)
                }
            }
        }
    }
}
