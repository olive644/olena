package olenastudy.app.ui.focus

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import olenastudy.app.MainActivity
import olenastudy.app.OlenaApplication
import olenastudy.app.data.account.Loadable
import olenastudy.app.data.auth.AccountResult
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Abre somente o Perfil, sem editar ou acionar favoritos. */
@RunWith(AndroidJUnit4::class)
class AccountProfileVisibleReadDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun actual_profile_displays_loaded_name_and_achievement_count() = runBlocking {
        compose.waitForIdle()
        val app = compose.activity.application as OlenaApplication
        compose.waitUntil(20_000) { compose.onAllNodesWithText("Perfil").fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithText("Perfil").onLast().performTouchInput { click() }
        val loaded = withTimeout(60_000) { app.account.snapshot.first { it is Loadable.Ready || it is Loadable.Failed } }
        val snapshot = (loaded as Loadable.Ready).value
        val profile = (snapshot.profile as AccountResult.Ok).value
        val identity = (snapshot.identity as AccountResult.Ok).value
        val name = identity.info.name.ifBlank { profile.name }
        val earned = (snapshot.achievements as AccountResult.Ok).value.collection.earnedIds.size
        assertTrue("Nome carregado", name.isNotBlank())
        compose.waitForIdle()
        compose.onNodeWithText(name, useUnmergedTree = true).assertIsDisplayed()
        java.io.File(compose.activity.cacheDir, "account-name-read-proof.png").outputStream().use { stream ->
            compose.onRoot().captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream)
        }
        compose.onNodeWithContentDescription("Adquiridas: $earned.", substring = true, useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed()
        java.io.File(compose.activity.cacheDir, "account-count-read-proof.png").outputStream().use { stream ->
            compose.onRoot().captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream)
        }
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().sendStatus(0,
            android.os.Bundle().apply { putString("stream", "Actual Profile: name displayed=true, earned=$earned, count displayed=true\n") })
        compose.onNodeWithContentDescription(compose.activity.getString(olenastudy.app.R.string.profile_settings))
            .performTouchInput { click(center) }
        compose.onNodeWithText(compose.activity.getString(olenastudy.app.R.string.settings_title)).assertIsDisplayed()
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().sendStatus(0,
            android.os.Bundle().apply { putString("stream", "Actual Profile: settings center touch navigated=true\n") })
    }
}
