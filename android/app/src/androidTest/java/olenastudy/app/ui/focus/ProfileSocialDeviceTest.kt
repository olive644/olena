package olenastudy.app.ui.focus

import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import olenastudy.app.MainActivity
import olenastudy.app.R
import olenastudy.app.domain.profile.ConnectionsState
import olenastudy.app.domain.profile.SocialPerson
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.ConnectionKind
import olenastudy.app.ui.screens.ConnectionsContent
import olenastudy.app.ui.screens.SocialDialogSurface
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Composição de teste, sem conta, rede ou alteração de relações reais. */
@RunWith(AndroidJUnit4::class)
class ProfileSocialDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun unknown_is_not_empty_and_tabs_keep_the_truth() {
        val kind = mutableStateOf(ConnectionKind.Followers)
        val state = mutableStateOf<ConnectionsState>(ConnectionsState.SignedOut)
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                OlenaTheme(darkTheme = false, reduceMotion = true) {
                    SocialDialogSurface("Conexões", "Fechar", {}) {
                        ConnectionsContent(kind.value, { kind.value = it }, {}, state.value)
                    }
                }
            }
        }
        compose.onNodeWithText(compose.activity.getString(R.string.social_lists_need_account)).assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.social_no_followers)).assertDoesNotExist()
        compose.onNodeWithText("Seguindo").performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.social_lists_need_account)).assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.social_no_following)).assertDoesNotExist()
        compose.runOnIdle { state.value = ConnectionsState.Loaded(emptyList()) }
        compose.onNodeWithText(compose.activity.getString(R.string.social_no_following)).assertIsDisplayed()
    }

    @Test fun populated_list_routes_actions_without_sending_anything() {
        // Dados de exemplo, somente nesta composição de teste.
        val person = SocialPerson("ana.exemplo", "Ana Exemplo", followsYou = true)
        var removals = 0
        var visits = 0
        var more = 0
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                OlenaTheme(darkTheme = true, reduceMotion = true) {
                    SocialDialogSurface("Conexões", "Fechar", {}) {
                        ConnectionsContent(
                            ConnectionKind.Followers, {}, {}, ConnectionsState.Loaded(listOf(person), hasMore = true),
                            onMore = { more++ }, onVisit = { visits++ }, onRemoveFollower = { removals++ },
                        )
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("Visitar perfil de @ana.exemplo").performClick()
        compose.onNodeWithContentDescription("Remover @ana.exemplo").performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.social_more)).performClick()
        compose.runOnIdle { assertEquals(1, visits); assertEquals(1, removals); assertEquals(1, more) }
    }
}
