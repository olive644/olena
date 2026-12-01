package olenastudy.app.ui.profile

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import olenastudy.app.CollectionsTestActivity
import olenastudy.app.OlenaApplication
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Usa só GETs da conta conectada e toques de navegação. Não inicializa filas ou gravações. */
@RunWith(AndroidJUnit4::class)
class PublicProfileReadFlowDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<CollectionsTestActivity>()
    @Test fun connected_search_opens_public_profile_and_preserves_query_on_back() = runBlocking {
        val runtime = (compose.activity.application as OlenaApplication).account
        withTimeout(60_000) { runtime.session.restore() }
        val directory = (runtime.readPublicDirectory() as AccountResult.Ok).value
        val page = (runtime.readPublicConnections("following", directory.self.username) as AccountResult.Ok).value
        val target = page.people.first { it.username != directory.self.username }
        val visitLabel = compose.activity.getString(olenastudy.app.R.string.social_visit_person, target.username)
        compose.setContent {
            CompositionLocalProvider(LocalAccountRuntime provides runtime) {
                OlenaTheme(reduceMotion = true) {
                    AccountFriendsDialog({}, {}, initialQuery = target.username)
                }
            }
        }
        compose.onNodeWithText("Buscar").performScrollTo().performTouchInput { click(center) }
        compose.waitUntil(30_000) { compose.onAllNodesWithContentDescription(visitLabel).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription(visitLabel).performScrollTo().performTouchInput { click(center) }
        compose.waitUntil(30_000) { compose.onAllNodesWithContentDescription("Header de ${target.name}").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Voltar").performScrollTo().performTouchInput { click(center) }
        compose.onNode(hasSetTextAction()).assertTextContains(target.username)
        compose.waitUntil(30_000) { compose.onAllNodesWithContentDescription(visitLabel).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription(visitLabel).performScrollTo().assertIsDisplayed()
        Unit
    }
    @Test fun connected_following_row_opens_public_profile_and_returns_to_list() = runBlocking {
        val runtime = (compose.activity.application as OlenaApplication).account
        withTimeout(60_000) { runtime.session.restore() }
        val directory = (runtime.readPublicDirectory() as AccountResult.Ok).value
        val page = (runtime.readPublicConnections("following", directory.self.username) as AccountResult.Ok).value
        val target = page.people.first { it.username != directory.self.username }
        val public = (runtime.readPublicProfile(target.username) as AccountResult.Ok).value
        val visitLabel = compose.activity.getString(olenastudy.app.R.string.social_visit_person, target.username)
        var dismissed = false
        compose.setContent {
            CompositionLocalProvider(LocalAccountRuntime provides runtime) {
                OlenaTheme(reduceMotion = true) {
                    AccountConnectionsDialog(ConnectionKind.Following, { dismissed = true }, {}, {})
                }
            }
        }
        compose.waitUntil(30_000) { compose.onAllNodesWithContentDescription(visitLabel).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription(visitLabel)
            .performScrollTo().performTouchInput { click(center) }
        compose.waitUntil(30_000) { compose.onAllNodesWithContentDescription("Header de ${public.name}").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Header de ${public.name}").assertIsDisplayed()
        compose.onNodeWithContentDescription("Avatar de ${public.name}").assertIsDisplayed()
        compose.onNodeWithText("@${public.username}").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Segurança do perfil").performScrollTo().performTouchInput { click(center) }
        compose.onNodeWithContentDescription("Bloquear usuário").performScrollTo().performTouchInput { click(center) }
        compose.onNodeWithText("Bloquear usuário\n@${public.username}").assertIsDisplayed()
        compose.onNodeWithText("Cancelar").performScrollTo().performTouchInput { click(center) }
        compose.onNodeWithContentDescription("Denunciar usuário").performScrollTo().performTouchInput { click(center) }
        compose.onNodeWithContentDescription("O que aconteceu?").assertIsDisplayed()
        compose.onNodeWithText("Cancelar").performScrollTo().performTouchInput { click(center) }
        compose.onNodeWithText("${public.followers} Seguidores").performScrollTo().performTouchInput { click(center) }
        compose.waitUntil(30_000) { compose.onAllNodesWithText("@${public.username}").fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithContentDescription("Voltar").onFirst().performScrollTo().performTouchInput { click(center) }
        compose.waitUntil(30_000) { compose.onAllNodesWithContentDescription("Header de ${public.name}").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Voltar").performScrollTo().performTouchInput { click(center) }
        compose.waitUntil(30_000) { compose.onAllNodesWithContentDescription(visitLabel).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Fechar amigos").performScrollTo().performTouchInput { click(center) }
        compose.runOnIdle { assertTrue(dismissed) }
        val after = (runtime.readPublicDirectory() as AccountResult.Ok).value.self
        assertEquals(directory.self.username, after.username)
        assertEquals(directory.self.name, after.name)
        assertEquals(directory.self.achievementFavorites, after.achievementFavorites)
        assertEquals(directory.self.cardFavorites, after.cardFavorites)
    }
}
