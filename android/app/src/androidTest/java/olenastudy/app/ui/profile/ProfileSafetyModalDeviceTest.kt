package olenastudy.app.ui.profile

import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import olenastudy.app.CollectionsTestActivity
import olenastudy.app.data.account.SocialProfileData
import olenastudy.app.data.arcana.ArcanaCatalog
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Janelas e geometria reais, com callbacks em memória. Nenhum bloqueio ou denúncia enviado. */
@RunWith(AndroidJUnit4::class)
class ProfileSafetyModalDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<CollectionsTestActivity>()
    private var event = ""
    private fun render(mode: ProfileSafetyMode, dark: Boolean = false) {
        compose.setContent {
            OlenaTheme(darkTheme = dark, reduceMotion = true) {
                var open by remember { mutableStateOf(true) }
                var reason by remember { mutableStateOf("") }
                if (open) ProfileSafetyDialog(mode, "pessoa.exemplo", { event = "cancel"; open = false },
                    { event = "confirm"; open = false }, reason, { reason = it })
            }
        }
        compose.onAllNodes(isDialog()).assertCountEquals(1)
    }
    @Test fun block_cancel_closes_modal() {
        render(ProfileSafetyMode.Block)
        compose.onNodeWithText("Cancelar").performScrollTo().performTouchInput { click(center) }
        compose.onAllNodes(isDialog()).assertCountEquals(0)
        compose.runOnIdle { assertEquals("cancel", event) }
    }
    @Test fun block_x_closes_modal() {
        render(ProfileSafetyMode.Block, true)
        compose.onNodeWithContentDescription("Fechar").performTouchInput { click(center) }
        compose.onAllNodes(isDialog()).assertCountEquals(0)
    }
    @Test fun block_confirm_calls_only_fixture_callback() {
        render(ProfileSafetyMode.Block)
        compose.onNodeWithText("Confirmar").performScrollTo().performTouchInput { click(center) }
        compose.runOnIdle { assertEquals("confirm", event) }
    }
    @Test fun report_requires_reason_then_confirms_fixture_only() {
        render(ProfileSafetyMode.Report)
        compose.onNodeWithText("Confirmar").assertIsNotEnabled()
        compose.onNodeWithContentDescription("O que aconteceu?").performTextInput("Motivo sintético de teste")
        compose.onNodeWithText("Confirmar").performScrollTo().assertIsEnabled().performTouchInput { click(center) }
        compose.runOnIdle { assertEquals("confirm", event) }
    }
    @Test fun report_cancel_does_not_submit() {
        render(ProfileSafetyMode.Report, true)
        compose.onNodeWithText("Cancelar").performScrollTo().performTouchInput { click(center) }
        compose.runOnIdle { assertEquals("cancel", event) }
    }
    @Test fun report_x_closes_modal() {
        render(ProfileSafetyMode.Report)
        compose.onNodeWithContentDescription("Fechar").performTouchInput { click(center) }
        compose.onAllNodes(isDialog()).assertCountEquals(0)
    }
    @Test fun unblock_confirm_calls_fixture_only() {
        render(ProfileSafetyMode.Unblock, true)
        compose.onNodeWithText("Confirmar").performScrollTo().performTouchInput { click(center) }
        compose.runOnIdle { assertEquals("confirm", event) }
    }
    @Test fun three_public_cards_share_row_size_and_web_aspect_ratio() {
        val ids = listOf("major-05", "major-06", "major-12")
        val cards = ArcanaCatalog.load(compose.activity).filter { it.id in ids }
        assertEquals(3, cards.size)
        compose.setContent {
            OlenaTheme(reduceMotion = true) {
                PublicVisitSurface({}, {}) {
                    PublicProfileVisitContent(SocialProfileData("pessoa.exemplo", "Pessoa Exemplo", "helena", 0, 0,
                        false, false, true, achievements = emptyList(), cardFavorites = ids), {}, {}, {}, {})
                }
            }
        }
        compose.onNodeWithContentDescription("Miniatura de ${cards.first().name}", useUnmergedTree = true).performScrollTo()
        val bounds: List<Rect> = cards.map {
            compose.onNodeWithContentDescription("Miniatura de ${it.name}", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        }
        val first = bounds.first()
        bounds.forEach {
            assertEquals("Todas na mesma linha", first.top, it.top, 1f)
            assertEquals("Mesma largura", first.width, it.width, 1f)
            assertEquals("Proporção da web", 348f / 598f, it.width / it.height, .01f)
            assertTrue("Limite web de 100dp", it.width <= 100 * compose.activity.resources.displayMetrics.density + 1)
        }
        assertTrue(bounds.map { it.left }.distinct().size == 3)
    }
}
