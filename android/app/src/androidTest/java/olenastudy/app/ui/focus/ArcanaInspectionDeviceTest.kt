package olenastudy.app.ui.focus

import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.geometry.Offset
import androidx.test.ext.junit.runners.AndroidJUnit4
import olenastudy.app.MainActivity
import olenastudy.app.R
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.ArcanaContent
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Inspeção isolada, sem conceder cartas ou alterar favoritas reais. */
@RunWith(AndroidJUnit4::class)
class ArcanaInspectionDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Test fun drag_changes_the_card_and_back_returns_to_collection() {
        compose.activity.runOnUiThread {
            compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            compose.activity.setContent {
                OlenaTheme(darkTheme = false, reduceMotion = true) {
                    ArcanaContent(onDismiss = {}, initialSelected = "major-01")
                }
            }
        }
        val stage = compose.onNodeWithContentDescription(compose.activity.getString(R.string.arcana_stage_label))
        stage.assertIsDisplayed()
        // Capturar a raiz inclui a transformação da camada da carta na tela.
        val screen = compose.onRoot()
        val before = screen.captureToImage().asAndroidBitmap()
        stage.performTouchInput { swipe(center + Offset(75f, 0f), center - Offset(75f, 0f), 500) }
        compose.waitForIdle()
        assertFalse("O giro deve alterar a imagem exibida", before.sameAs(screen.captureToImage().asAndroidBitmap()))
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.arcana_recenter)).performClick()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.arcana_back_collection)).performClick()
        stage.assertDoesNotExist()
        compose.onNodeWithText(compose.activity.getString(R.string.profile_arcana)).assertIsDisplayed()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.arcana_favorite_add)).assertDoesNotExist()
    }
}
