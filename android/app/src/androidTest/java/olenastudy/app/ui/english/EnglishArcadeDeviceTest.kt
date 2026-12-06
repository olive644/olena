package olenastudy.app.ui.english

import androidx.activity.compose.setContent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import olenastudy.app.CollectionsTestActivity
import olenastudy.app.data.english.EnglishLocalStore
import olenastudy.app.data.math.MathLocalStore
import olenastudy.app.domain.english.EnglishLedger
import olenastudy.app.domain.english.EnglishRules
import olenastudy.app.ui.OlenaTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Partida de Inglês no aparelho. Usa um arquivo de preferências de teste: o progresso e o XP reais não são tocados. */
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class EnglishArcadeDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<CollectionsTestActivity>()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefs = "english_arcade_test"
    private val rules = EnglishRules(context.assets.open("english/rules.json").bufferedReader().use { it.readText() })
    private val store = MathLocalStore(context, prefs)
    private var back = 0

    @After fun clean() { context.deleteSharedPreferences(prefs) }

    private fun open(dark: Boolean = false, part: Int = 0) {
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                OlenaTheme(darkTheme = dark, reduceMotion = true) { EnglishArcade(rules, store, part, "avatar_default", onBack = { back++ }) }
            }
        }
    }

    @Test fun guideThenPracticeShowsAQuestionAndRecordsTheAnswer() {
        open()
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("Aprender antes de praticar, fechado", substring = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Praticar").assertIsDisplayed()
        compose.onNodeWithText("Praticar").performClick()
        // Contagem de 3 s e a primeira questão com as alternativas.
        compose.waitUntil(8_000) { compose.onAllNodesWithContentDescription("Resposta", substring = true).fetchSemanticsNodes().isNotEmpty() }
        val before = store.raw(EnglishLedger.KEY)
        compose.onAllNodesWithContentDescription("Resposta", substring = true)[0].performClick()
        compose.waitUntil(3_000) { store.raw(EnglishLedger.KEY) != before }
        val parsed = EnglishLedger.parse(store.raw(EnglishLedger.KEY), rules.partCount)
        assertNotNull(parsed)
        assertEquals(8, parsed!!.size)
    }

    @Test fun lockedPartExplainsAndOffersNoPractice() {
        open(part = 1)
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("Aprender antes de praticar, fechado", substring = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Confirme a parte anterior para liberar esta prática.").assertIsDisplayed()
        assertEquals(0, compose.onAllNodesWithContentDescription("Praticar").fetchSemanticsNodes().size)
    }

    @Test fun confirmationOnlyAppearsAfterTheTargetAndCoverage() {
        val english = EnglishLocalStore(store, rules)
        english.record(0, "practice", "english:arcade:seed", (0 until 5).toList(), (0 until 5).toList())
        open()
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("Aprender antes de praticar, fechado", substring = true).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(0, compose.onAllNodesWithText("Confirmar esta parte").fetchSemanticsNodes().size)
    }

    @Test fun storeRecordsPracticeFinalAndReview() {
        val english = EnglishLocalStore(store, rules)
        var state = english.record(0, "practice", "r1", listOf(130, 131), listOf(130))
        assertEquals(setOf(130), state.solved)
        // Confirmação reprovada: revisão de 4; quatro certas na prática a zeram.
        state = english.record(0, "final", "f1", listOf(1, 2, 3, 4, 5), listOf(1, 2), finalFailure = false)
        assertEquals(4, state.review)
        assertFalse(state.confirmed)
        repeat(4) { state = english.record(0, "practice", "r2", listOf(140 + it), listOf(140 + it)) }
        assertEquals(0, state.review)
        // Confirmação aprovada.
        state = english.record(0, "final", "f2", listOf(1, 2, 3, 4, 5), listOf(1, 2, 3, 4))
        assertTrue(state.confirmed)
        // O livro só cresce e a retomada guarda a confirmação em andamento.
        assertTrue(english.progress().parts[0].confirmed)
        english.saveCheckpoint(0, "practice", 150)
        assertEquals(150, english.checkpoint(0, "practice")?.question)
        english.saveCheckpoint(0, "practice", null)
        assertEquals(null, english.checkpoint(0, "practice"))
    }
}
