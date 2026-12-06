package olenastudy.app.ui.english

import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import olenastudy.app.CollectionsTestActivity
import olenastudy.app.data.math.MathLocalStore
import olenastudy.app.domain.english.EnglishRules
import olenastudy.app.ui.OlenaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Mapa das oito partes do Cais dos Encontros: título da primeira parte, seta para a próxima e voltar. Usa preferências de teste, sem tocar o progresso real. */
@RunWith(AndroidJUnit4::class)
class EnglishMapDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<CollectionsTestActivity>()
    private var back = 0

    private fun open(dark: Boolean) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val rules = EnglishRules(context.assets.open("english/rules.json").bufferedReader().use { it.readText() })
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                OlenaTheme(darkTheme = dark, reduceMotion = true) {
                    EnglishIslandJourney(rules, MathLocalStore(context, "english_map_test"), "avatar_default", onSelect = { }, onBack = { back++ })
                }
            }
        }
    }

    @Test fun mapShowsFirstPartAndMovesToNext() {
        open(dark = false)
        compose.onNodeWithText("Cais das Boas-vindas").assertIsDisplayed()
        compose.onNodeWithText("Inglês · Parte 1 de 8").assertIsDisplayed()
        compose.onNodeWithContentDescription("Três espaços de Poeira cósmica").assertIsDisplayed()
        compose.onNodeWithContentDescription("0 pontos neste lugar").assertIsDisplayed()
        compose.onNodeWithContentDescription("Próxima parte de Inglês").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Praça dos Hábitos").assertIsDisplayed()
        compose.onNodeWithContentDescription("Parte anterior de Inglês").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Cais das Boas-vindas").assertIsDisplayed()
    }

    @Test fun backLeavesTheMapInDarkMode() {
        open(dark = true)
        compose.onNodeWithText("Cais das Boas-vindas").assertIsDisplayed()
        compose.onNodeWithText("Voltar").performClick()
        compose.waitForIdle()
        assertEquals(1, back)
    }

    private fun percentShown(value: Float) = androidx.compose.ui.test.SemanticsMatcher("conclusão $value") {
        androidx.compose.ui.semantics.SemanticsProperties.ProgressBarRangeInfo.let { p -> it.config.contains(p) && it.config[p].current == value }
    }

    /** O progresso que a conta traz depois de o mapa abrir (por exemplo da web) aparece sem reabrir o mapa. */
    @Test fun progressArrivingAfterTheMapOpensIsShown() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = MathLocalStore(context, "english_map_late_test")
        store.updateItem(olenastudy.app.domain.english.EnglishLedger.KEY) { null }
        val rules = EnglishRules(context.assets.open("english/rules.json").bufferedReader().use { it.readText() })
        compose.activity.runOnUiThread {
            compose.activity.setContent { OlenaTheme(darkTheme = false, reduceMotion = true) { EnglishIslandJourney(rules, store, "avatar_default", onSelect = { }, onBack = { }) } }
        }
        compose.onNode(percentShown(0f)).assertExists()
        val ledger = List(8) { olenastudy.app.domain.english.EnglishPartRecord(if (it == 0) (0 until 40).toSet() else emptySet(), false) }
        store.updateItem(olenastudy.app.domain.english.EnglishLedger.KEY) { olenastudy.app.domain.english.EnglishLedger.serialize(ledger) }
        compose.waitUntil(5_000) { compose.onAllNodes(percentShown(40f)).fetchSemanticsNodes().isNotEmpty() }
        store.updateItem(olenastudy.app.domain.english.EnglishLedger.KEY) { null }
    }
}
