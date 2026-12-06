package olenastudy.app.ui.english

import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import olenastudy.app.CollectionsTestActivity
import olenastudy.app.data.english.EnglishLocalStore
import olenastudy.app.data.english.EnglishSpeechEngine
import olenastudy.app.domain.english.EnglishSpeaking
import olenastudy.app.data.english.MicStart
import olenastudy.app.data.math.MathLocalStore
import olenastudy.app.domain.english.EnglishCourse
import olenastudy.app.domain.english.EnglishQuestions
import olenastudy.app.domain.english.EnglishRules
import olenastudy.app.ui.OlenaTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Motor de mentira: sem microfone e sem modelo. Diz o que "ouviu" e conta o que foi pedido. */
private class FakeSpeechEngine(
    override val supported: Boolean = true,
    var heard: String = "",
) : EnglishSpeechEngine {
    override var loaded = false
    var loads = 0
    var started = 0
    var cancelled = 0
    var micResult = MicStart.Started
    override suspend fun load(): Boolean { loads++; loaded = true; return true }
    override fun start(): MicStart { if (micResult == MicStart.Started) started++; return micResult }
    override suspend fun partial() = ""
    override fun silenceMs() = -1L
    override suspend fun finish() = heard
    override fun cancel() { cancelled++ }
    override fun release() {}
}

/** Prática de fala de Inglês no aparelho, com o microfone e o modelo trocados por versões de mentira. */
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class EnglishSpeakingDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<CollectionsTestActivity>()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefs = "english_speaking_test"
    private val rules = EnglishRules(context.assets.open("english/rules.json").bufferedReader().use { it.readText() })
    private val store = MathLocalStore(context, prefs)

    @After fun clean() { context.deleteSharedPreferences(prefs) }

    private fun input(engine: EnglishSpeechEngine, expected: String = "What is your name?", dark: Boolean = false, answers: MutableList<Unit> = mutableListOf(), pauses: MutableList<Boolean> = mutableListOf(), alternative: MutableList<Unit> = mutableListOf()) {
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                OlenaTheme(darkTheme = dark, reduceMotion = true) {
                    EnglishSpeakingInput(
                        engine = engine, expected = expected, disabled = false, onPause = { pauses += it },
                        onAnswer = { answers += Unit }, onAlternative = { alternative += Unit }, onListen = null, onStartSound = {}, onRetrySound = {},
                    )
                }
            }
        }
    }

    private fun hasText(text: String) = compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun hasDescription(text: String) = compose.onAllNodesWithContentDescription(text, substring = true).fetchSemanticsNodes().isNotEmpty()

    // A voz vem dentro do app: não há autorização nem download, só o carregamento do modelo.
    private fun prepareVoice() {
        compose.waitUntil(5_000) { hasDescription("Falar agora") }
    }

    @Test fun theVoiceLoadsFromTheAppWithoutAskingForADownload() {
        val engine = FakeSpeechEngine()
        input(engine)
        prepareVoice()
        assertEquals(1, engine.loads)
        assertEquals(0, compose.onAllNodesWithText("Preparar voz no aparelho").fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodesWithContentDescription("Autorizo baixar", substring = true).fetchSemanticsNodes().size)
    }

    @Test fun anAcceptedSentenceAnswersOnceAndRunsTheClockOnlyWhileListening() {
        val engine = FakeSpeechEngine(heard = "What is your name?")
        val answers = mutableListOf<Unit>()
        val pauses = mutableListOf<Boolean>()
        input(engine, answers = answers, pauses = pauses)
        prepareVoice()
        compose.onNodeWithContentDescription("Falar agora").performClick()
        compose.waitUntil(5_000) { hasText("Pode falar") }
        assertEquals(false, pauses.last())
        compose.onNodeWithContentDescription("Terminar fala").performClick()
        compose.waitUntil(5_000) { hasText("Frase reconhecida!") }
        assertEquals(1, answers.size)
        assertEquals(1, engine.started)
    }

    @Test fun aDifferentSentenceAsksForAnotherAttemptWithoutAnsweringOrCostingAHeart() {
        val engine = FakeSpeechEngine(heard = "What is my name")
        val answers = mutableListOf<Unit>()
        val pauses = mutableListOf<Boolean>()
        input(engine, answers = answers, pauses = pauses)
        prepareVoice()
        compose.onNodeWithContentDescription("Falar agora").performClick()
        compose.waitUntil(5_000) { hasDescription("Terminar fala") }
        compose.onNodeWithContentDescription("Terminar fala").performClick()
        compose.waitUntil(5_000) { hasText("precisam de outra tentativa") }
        compose.onNodeWithText("Ouvimos: “What is my name”").assertIsDisplayed()
        assertEquals(0, answers.size)
        // O relógio fica pausado na conferência.
        assertEquals(true, pauses.last())
        compose.onNodeWithContentDescription("Gravar novamente").assertIsDisplayed()
    }

    @Test fun silenceExplainsAndKeepsTheAlternative() {
        val engine = FakeSpeechEngine(heard = "")
        val alternative = mutableListOf<Unit>()
        input(engine, alternative = alternative)
        prepareVoice()
        compose.onNodeWithContentDescription("Falar agora").performClick()
        compose.waitUntil(5_000) { hasDescription("Terminar fala") }
        compose.onNodeWithContentDescription("Terminar fala").performClick()
        compose.waitUntil(5_000) { hasText("Não ouvimos uma frase") }
        compose.onNodeWithText("Agora não posso falar").performClick()
        assertEquals(1, alternative.size)
    }

    @Test fun deniedMicrophoneOffersWordsInstead() {
        val engine = FakeSpeechEngine().also { it.micResult = MicStart.Failed }
        input(engine)
        prepareVoice()
        compose.onNodeWithContentDescription("Falar agora").performClick()
        compose.waitUntil(5_000) { hasText("Não foi possível abrir o microfone") }
        compose.onNodeWithText("Agora não posso falar").assertIsDisplayed()
    }

    @Test fun anUnsupportedDeviceSaysSoAndOffersWords() {
        input(FakeSpeechEngine(supported = false))
        compose.waitUntil(5_000) { hasText("não oferece a prática de fala") }
        compose.onNodeWithText("Agora não posso falar").assertIsDisplayed()
    }

    @Test fun darkModeKeepsTheWordsReadable() {
        input(FakeSpeechEngine(), dark = true)
        prepareVoice()
        compose.onNodeWithContentDescription("What is your name?").assertIsDisplayed()
    }

    // ---------------------------------------------------------------------------------------
    // Dentro da partida

    private fun speakingQuestionId(part: Int = 0): Int {
        val course = EnglishCourse.parse(
            context.assets.open("english/english-v4.json").bufferedReader().use { it.readText() },
            context.assets.open("english/english-a1-v1.json").bufferedReader().use { it.readText() },
            rules,
        )
        for (id in 0 until 400) {
            val q = runCatching { EnglishQuestions.question(course!!, rules, part, id) }.getOrNull() ?: continue
            if (EnglishSpeaking.isSpeakingQuestion(q.kind, q.level, q.answer)) return id
        }
        error("nenhuma questão de ordenação na faixa 1 ou mais")
    }

    private fun openArcade(engine: EnglishSpeechEngine, dark: Boolean = false) {
        val id = speakingQuestionId()
        EnglishLocalStore(store, rules).saveCheckpoint(0, "practice", id)
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                OlenaTheme(darkTheme = dark, reduceMotion = true) {
                    CompositionLocalProvider(LocalEnglishSpeechEngineFactory provides { engine }) {
                        EnglishArcade(rules, store, 0, "avatar_default", onBack = {})
                    }
                }
            }
        }
        compose.waitUntil(8_000) { hasText("Praticar") }
        compose.onNodeWithText("Praticar").performClick()
        compose.waitUntil(10_000) { hasText("em voz alta") || hasText("Fale a frase") }
    }

    @Test fun anOrderingQuestionBecomesSpeakingAndTheWordsAreTheAlternative() {
        openArcade(FakeSpeechEngine())
        assertEquals(0, compose.onAllNodesWithContentDescription("Resposta", substring = true).fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodesWithText("Responder sem as palavras").fetchSemanticsNodes().size)
        compose.onNodeWithText("Agora não posso falar").performClick()
        compose.waitUntil(5_000) { hasText("Responder sem as palavras") }
        assertTrue(compose.onAllNodesWithContentDescription("Resposta", substring = true).fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun theClockWaitsForTheStudentToSpeak() {
        openArcade(FakeSpeechEngine())
        val before = compose.onAllNodesWithContentDescription("segundos", substring = true)[0].fetchSemanticsNode().config.toString()
        Thread.sleep(2_500)
        compose.waitForIdle()
        val after = compose.onAllNodesWithContentDescription("segundos", substring = true)[0].fetchSemanticsNode().config.toString()
        assertEquals(before, after)
    }

    @Test fun speakingTheRightSentenceAnswersTheQuestion() {
        val id = speakingQuestionId()
        val course = EnglishCourse.parse(
            context.assets.open("english/english-v4.json").bufferedReader().use { it.readText() },
            context.assets.open("english/english-a1-v1.json").bufferedReader().use { it.readText() },
            rules,
        )
        val question = EnglishQuestions.question(course!!, rules, 0, id)
        val engine = FakeSpeechEngine(heard = question.answer)
        openArcade(engine)
        prepareVoice()
        compose.onNodeWithContentDescription("Falar agora").performClick()
        compose.waitUntil(5_000) { hasDescription("Terminar fala") }
        compose.onNodeWithContentDescription("Terminar fala").performClick()
        compose.waitUntil(8_000) { hasText("Muito bem!") }
    }
}
