package olenastudy.app.ui.collections

import android.graphics.Bitmap
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.DpRect
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import olenastudy.app.CollectionsTestActivity
import olenastudy.app.R
import olenastudy.app.data.achievements.AchievementCollection
import olenastudy.app.data.achievements.AchievementTotals
import olenastudy.app.data.arcana.ArcanaCatalog
import olenastudy.app.data.arcana.ArcanaCollection
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.AchievementsContent
import olenastudy.app.ui.screens.ArcanaContent
import olenastudy.app.ui.screens.STAGE_TAG
import olenastudy.app.ui.screens.ShareImages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Testes de aparelho do Arcano e das Conquistas com FIXTURES em memória (nada é concedido, gravado nem lido do
 * perfil real): o giro da carta, arrastar para os destaques e os PNGs de compartilhar. Não usam ADB nem dados reais;
 * quem roda é o Gradle (`connectedDebugAndroidTest --tests 'olenastudy.app.ui.collections.*'`).
 */
@RunWith(AndroidJUnit4::class)
class CollectionsDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<CollectionsTestActivity>()

    @Before fun keepScreenOn() {
        compose.activity.runOnUiThread {
            compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val arcana = ArcanaCollection(earned = mapOf("major-01" to 1_760_000_000_000L, "major-17" to null), storedFavorites = emptyList())
    private val achievements = AchievementCollection(earned = mapOf("rounds-1" to 1_760_000_000_000L), storedFavorites = emptyList())

    private fun center(rect: DpRect): Pair<Float, Float> {
        val d = compose.density.density
        return ((rect.left.value + rect.right.value) / 2f * d) to ((rect.top.value + rect.bottom.value) / 2f * d)
    }

    // ---- Giro da carta: prova pelo estado (stateDescription), não só pela imagem ----

    @Test
    fun swipe_changes_the_stage_state_and_recenter_restores_it() {
        compose.activity.runOnUiThread {
            compose.activity.setContent { OlenaTheme(darkTheme = false, reduceMotion = true) { ArcanaContent(onDismiss = {}, initialSelected = "major-01") } }
        }
        val stage = compose.onNodeWithContentDescription(context.getString(R.string.arcana_stage_label))
        stage.assertIsDisplayed()
        fun state() = stage.fetchSemanticsNode().config[SemanticsProperties.StateDescription]
        val before = state()
        assertEquals(context.getString(R.string.arcana_stage_state, 0, 0), before)
        // Arrasto curto de 150 px (cerca de 135 graus): nunca é uma volta completa, então o estado tem de mudar.
        stage.performTouchInput { swipe(center + Offset(75f, 0f), center - Offset(75f, 0f), 500) }
        compose.waitForIdle()
        val after = state()
        assertNotEquals("o gesto de giro nao chegou ao palco da carta", before, after)
        compose.onNodeWithContentDescription(context.getString(R.string.arcana_recenter)).performClick()
        compose.waitForIdle()
        assertEquals(before, state())
    }

    // ---- Arrastar uma carta obtida para o primeiro espaco dos destaques ----

    @Test
    fun dragging_an_owned_card_star_onto_slot_one_saves_it_as_favorite() {
        var saved: List<String>? = null
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                OlenaTheme(darkTheme = false, reduceMotion = true) {
                    ArcanaContent(onDismiss = {}, collection = arcana, onFavoritesChange = { saved = it })
                }
            }
        }
        val star = compose.onAllNodesWithContentDescription(context.getString(R.string.arcana_favorite_add))[0]
        star.assertIsDisplayed()
        val slot = compose.onNodeWithTag("arcana-slot-0", useUnmergedTree = true)
        val (sx, sy) = center(star.getUnclippedBoundsInRoot())
        val (tx, ty) = center(slot.getUnclippedBoundsInRoot())
        val steps = 8
        star.performTouchInput {
            down(center)
            // Passos curtos passam do limite de toque e acompanham o dedo até o espaço.
            repeat(steps) { moveBy(Offset((tx - sx) / steps, (ty - sy) / steps)) }
        }
        compose.waitForIdle()
        // Com o dedo ainda na tela o espaço 1 já tem de se reconhecer como destino (prova a medição das áreas).
        compose.onNodeWithTag("arcana-slot-0", useUnmergedTree = true).assert(
            androidx.compose.ui.test.SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, context.getString(R.string.arcana_slot_target)),
        )
        star.performTouchInput { up() }
        compose.waitForIdle()
        val result = saved
        assertTrue("nada foi salvo ao soltar sobre o espaco", result != null)
        assertEquals(1, result!!.size)
        assertTrue("so cartas obtidas entram", result.first() in arcana.earned.keys)
    }

    // ---- Arrastar uma conquista obtida (segurando a placa) para o primeiro espaco ----

    @Test
    fun long_pressing_an_earned_achievement_plate_and_dropping_on_slot_one_saves_it() {
        var saved: List<String>? = null
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                OlenaTheme(darkTheme = false, reduceMotion = true) {
                    AchievementsContent(onDismiss = {}, collection = achievements, onFavoritesChange = { saved = it })
                }
            }
        }
        val catalog = AchievementTotals.load(context)!!.achievements
        val entry = catalog.first { it.id == "rounds-1" }
        val tile = compose.onNode(hasContentDescription(entry.name + " " + entry.target + ". " + context.getString(R.string.achievements_status_earned), substring = true))
        tile.assertIsDisplayed()
        val slot = compose.onNodeWithContentDescription(context.getString(R.string.achievements_empty_slot, 1))
        val (sx, sy) = center(tile.getUnclippedBoundsInRoot())
        val (tx, ty) = center(slot.getUnclippedBoundsInRoot())
        val d = compose.density.density
        tile.performTouchInput {
            // A placa fica no alto da ficha; segura um instante e só então arrasta.
            down(Offset(width / 2f, 40f * d))
            advanceEventTime(800)
            val steps = 8
            val dx = tx - sx
            val dy = ty - (sy - height / 2f + 40f * d)
            repeat(steps) { moveBy(Offset(dx / steps, dy / steps)) }
            up()
        }
        compose.waitForIdle()
        assertEquals(listOf("rounds-1"), saved)
    }

    // ---- PNGs de compartilhar: tamanho e cores conhecidas do site ----

    @Test
    fun arcana_share_png_has_the_site_size_and_background_colors() {
        val card = ArcanaCatalog.load(context).first { it.id == "major-17" }
        val bitmap = ShareImages.arcana(context, card, art = null, owner = "Teste", earnedAtMs = 1_760_000_000_000L)
        assertEquals(ShareImages.WIDTH, bitmap.width)
        assertEquals(ShareImages.HEIGHT, bitmap.height)
        // Triângulo menor (0,0)-(155,0)-(0,150) em #8B5CF6; o maior (0,0)-(310,0)-(0,300) em #51259B; o resto #17151C.
        assertEquals(0xFF8B5CF6.toInt(), bitmap.getPixel(10, 10))
        assertEquals(0xFF51259B.toInt(), bitmap.getPixel(200, 60))
        assertEquals(0xFF17151C.toInt(), bitmap.getPixel(700, 40))
    }

    @Test
    fun achievement_share_png_uses_the_theme_background() {
        val entry = AchievementTotals.load(context)!!.achievements.first { it.theme == "routine" }
        val bitmap: Bitmap = ShareImages.achievement(context, entry, art = null, owner = "", earnedAtMs = null)
        assertEquals(ShareImages.WIDTH, bitmap.width)
        assertEquals(ShareImages.HEIGHT, bitmap.height)
        // Faixa superior do tema rotina (#B67415) e papel creme (#FFF9EF) no meio.
        assertEquals(0xFFB67415.toInt(), bitmap.getPixel(500, 40))
        assertEquals(0xFFFFF9EF.toInt(), bitmap.getPixel(40, 700))
    }
}
