package olenastudy.app.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import olenastudy.app.R
import olenastudy.app.ui.OlenaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Confere a identidade do alvo no mesmo renderizador, não somente a descrição herdada. */
@RunWith(Parameterized::class)
class ArcanaStageTargetTest(private val width: Int) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{0}dp")
        fun widths() = listOf(arrayOf(360), arrayOf(411), arrayOf(840))
    }
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(
        screenWidth = width * 3, screenHeight = 2400, xdpi = 480, ydpi = 480,
        density = Density.XXHIGH, softButtons = false,
    ))

    @Test fun label_and_tag_target_the_same_stage() {
        var ids: Pair<Int, Int>? = null
        paparazzi.snapshot {
            val view = LocalView.current
            val label = stringResource(R.string.arcana_stage_label)
            OlenaTheme(darkTheme = false, reduceMotion = true) {
                Box(Modifier.fillMaxSize().onGloballyPositioned {
                    val owner = (view as RootForTest).semanticsOwner
                    val merged = owner.getAllSemanticsNodes(mergingEnabled = true)
                    val raw = owner.getAllSemanticsNodes(mergingEnabled = false)
                    val stage = raw.single { it.config.getOrNull(SemanticsProperties.TestTag) == STAGE_TAG }
                    val byLabel = merged.single { it.config.getOrNull(SemanticsProperties.ContentDescription)?.contains(label) == true }
                    println("ArcanaTarget width=$width merged=${byLabel.id}:${byLabel.boundsInRoot} stage=${stage.id}:${stage.boundsInRoot} centerInside=${stage.boundsInRoot.contains(byLabel.boundsInRoot.center)}")
                    ids = stage.id to byLabel.id
                }) { ArcanaContent(onDismiss = {}, initialSelected = "major-01") }
            }
        }
        assertNotNull("A árvore deve ser medida antes de conferir o alvo", ids)
        assertEquals("O rótulo não pode selecionar o ancestral clicável", ids!!.first, ids!!.second)
    }
}
