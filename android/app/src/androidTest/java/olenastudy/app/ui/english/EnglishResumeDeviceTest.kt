package olenastudy.app.ui.english

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import olenastudy.app.CollectionsTestActivity
import olenastudy.app.data.english.EnglishLocalStore
import olenastudy.app.data.english.EnglishSpeechEngine
import olenastudy.app.data.english.MicStart
import olenastudy.app.data.math.MathLocalStore
import olenastudy.app.domain.english.EnglishCourse
import olenastudy.app.domain.english.EnglishQuestions
import olenastudy.app.domain.english.EnglishRules
import olenastudy.app.ui.OlenaTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Sem microfone: as questões de ordenação continuam com palavras, como em aparelhos de 32 bits. */
private class NoMicEngine : EnglishSpeechEngine {
    override val supported = false
    override val loaded = false
    override suspend fun load() = false
    override fun start() = MicStart.Failed
    override suspend fun partial() = ""
    override fun silenceMs() = -1L
    override suspend fun finish() = ""
    override fun cancel() {}
    override fun release() {}
}

/**
 * Sair da partida de Inglês e voltar: a prática retoma a mesma questão e o app nunca perde o avanço.
 * "Sair" aqui é tirar a tela da composição (como o botão Voltar) e abrir a partida de novo com o mesmo armazenamento.
 */
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class EnglishResumeDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<CollectionsTestActivity>()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefs = "english_resume_test"
    private val rules = EnglishRules(context.assets.open("english/rules.json").bufferedReader().use { it.readText() })
    private val store = MathLocalStore(context, prefs)
    private val english = EnglishLocalStore(store, rules)
    private val course = EnglishCourse.parse(
        context.assets.open("english/english-v4.json").bufferedReader().use { it.readText() },
        context.assets.open("english/english-a1-v1.json").bufferedReader().use { it.readText() },
        rules,
    )!!

    @After fun clean() { context.deleteSharedPreferences(prefs) }

    private fun open() {
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                OlenaTheme(darkTheme = false, reduceMotion = true) {
                    CompositionLocalProvider(LocalEnglishSpeechEngineFactory provides { NoMicEngine() }) {
                        EnglishArcade(rules, store, 0, "avatar_default", onBack = {})
                    }
                }
            }
        }
    }

    private fun leave() {
        compose.activity.runOnUiThread { compose.activity.setContent { Box {} } }
        compose.waitForIdle()
    }

    private fun answers() = compose.onAllNodesWithContentDescription("Resposta", substring = true)
    private fun waitAnswers() = compose.waitUntil(15_000) { answers().fetchSemanticsNodes().isNotEmpty() }
    private fun shown(): List<String> = answers().fetchSemanticsNodes().map { it.config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull().orEmpty() }.sorted()
    private fun start() {
        compose.waitUntil(8_000) { compose.onAllNodesWithText("Praticar").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Praticar").performClick()
        waitAnswers()
    }
    private fun currentId(): Int = english.checkpoint(0, "practice")?.question ?: error("sem ponto de retomada")

    /** Clica a alternativa errada (não vale para ordenação, onde o primeiro clique já monta uma frase). */
    private fun answerWrong(id: Int) {
        val q = EnglishQuestions.question(course, rules, 0, id)
        // Na ordem da tela (shown() vem ordenada e serve só para comparar).
        val nodes = answers().fetchSemanticsNodes().map { it.config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull().orEmpty() }
        val wrong = nodes.indexOfFirst { it != "Resposta " + q.answer }
        answers()[wrong].performClick()
    }

    @Test fun leavingBeforeAnsweringReturnsToTheSameQuestion() {
        open()
        start()
        val id = currentId()
        val before = shown()
        leave()
        open()
        start()
        assertEquals(id, currentId())
        assertEquals(before, shown())
    }

    @Test fun leavingRightAfterAWrongAnswerReturnsToThatQuestionToTryAgain() {
        open()
        start()
        val id = currentId()
        if (EnglishQuestions.question(course, rules, 0, id).kind == "order") return
        val before = shown()
        val ledger = store.raw(olenastudy.app.domain.english.EnglishLedger.KEY)
        answerWrong(id)
        // O ponto de retomada guarda a questão errada até a próxima aparecer.
        compose.waitUntil(5_000) { store.raw(olenastudy.app.domain.english.EnglishLedger.KEY) != ledger }
        assertEquals(id, currentId())
        leave()
        open()
        start()
        assertEquals(id, currentId())
        assertEquals(before, shown())
    }

    @Test fun theNextQuestionIsTheOneSavedAfterAnAnswer() {
        open()
        start()
        val first = currentId()
        if (EnglishQuestions.question(course, rules, 0, first).kind == "order") return
        answerWrong(first)
        // Passada a explicação da resposta, a partida mostra a questão seguinte e a grava.
        compose.waitUntil(15_000) { runCatching { currentId() }.getOrNull().let { it != null && it != first } && answers().fetchSemanticsNodes().isNotEmpty() }
        val next = currentId()
        val before = shown()
        leave()
        open()
        start()
        assertEquals(next, currentId())
        assertEquals(before, shown())
        assertNotNull(english.progress())
    }


    private fun descriptions() = answers().fetchSemanticsNodes().map { it.config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull().orEmpty() }

    /** Responde certo: a alternativa certa, ou as palavras na ordem da frase. */
    private fun answerRight(id: Int) {
        val q = EnglishQuestions.question(course, rules, 0, id)
        if (q.kind == "order") {
            for (word in q.answer.split(" ")) {
                val at = descriptions().indexOfFirst { it == "Resposta " + word }
                check(at >= 0) { "palavra $word não encontrada em ${descriptions()}" }
                answers()[at].performClick()
                compose.waitForIdle()
            }
        } else {
            answers()[descriptions().indexOf("Resposta " + q.answer)].performClick()
        }
    }

    private fun firstQuestionOfKind(kind: String): Int =
        (0 until 400).first { id -> runCatching { EnglishQuestions.question(course, rules, 0, id).kind == kind }.getOrDefault(false) }

    @Test fun anOrderingQuestionResumesAndTheNextOneIsSavedAfterARightAnswer() {
        val id = firstQuestionOfKind("order")
        english.saveCheckpoint(0, "practice", id)
        open()
        start()
        assertEquals(id, currentId())
        val before = shown()
        leave()
        open()
        start()
        assertEquals(id, currentId())
        assertEquals(before, shown())
        // Montar a frase certa avança: ao sair depois de a próxima aparecer, ela é a retomada.
        answerRight(id)
        compose.waitUntil(15_000) { runCatching { currentId() }.getOrNull().let { it != null && it != id } && answers().fetchSemanticsNodes().isNotEmpty() }
        val next = currentId()
        val nextShown = shown()
        leave()
        open()
        start()
        assertEquals(next, currentId())
        assertEquals(nextShown, shown())
    }

    @Test fun confirmationResumesInTheSamePositionWithTheSameQuestions() {
        val ids = (0 until 400).filter { runCatching { EnglishQuestions.question(course, rules, 0, it) }.isSuccess }
        english.record(0, "practice", "seed", ids, ids)
        open()
        compose.waitUntil(8_000) { compose.onAllNodesWithText("Confirmar esta parte").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Confirmar esta parte").performClick()
        waitAnswers()
        val first = english.checkpoint(0, "final") ?: error("sem ponto de retomada da confirmação")
        assertEquals(0, first.finalAt)
        // Uma resposta certa leva à segunda questão da confirmação, gravada no ponto de retomada.
        val firstShown = shown()
        answerRight(first.finalIds[0])
        // O ponto é gravado ao responder; a tela só muda para a segunda questão depois da explicação.
        compose.waitUntil(15_000) { english.checkpoint(0, "final")?.finalAt == 1 && answers().fetchSemanticsNodes().isNotEmpty() && shown() != firstShown }
        val saved = english.checkpoint(0, "final")!!
        val before = shown()
        leave()
        open()
        compose.waitUntil(8_000) { compose.onAllNodesWithText("Confirmar esta parte").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Confirmar esta parte").performClick()
        waitAnswers()
        val back = english.checkpoint(0, "final")!!
        assertEquals(saved.finalIds, back.finalIds)
        assertEquals(1, back.finalAt)
        assertEquals(saved.finalCorrect, back.finalCorrect)
        assertEquals(before, shown())
    }
}
