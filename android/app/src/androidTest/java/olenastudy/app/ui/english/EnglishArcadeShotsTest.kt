package olenastudy.app.ui.english

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import olenastudy.app.CollectionsTestActivity
import olenastudy.app.data.english.EnglishLocalStore
import olenastudy.app.data.math.MathLocalStore
import olenastudy.app.domain.english.EnglishCourse
import olenastudy.app.domain.english.EnglishQuestions
import olenastudy.app.domain.english.EnglishRules
import olenastudy.app.ui.OlenaTheme
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Capturas da partida de Inglês (pronto, os quatro formatos, revisão e resultado) em claro e escuro, em files/english-shots. */
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class EnglishArcadeShotsTest {
    @get:Rule val compose = createAndroidComposeRule<CollectionsTestActivity>()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefs = "english_shots_test"
    private val rules = EnglishRules(context.assets.open("english/rules.json").bufferedReader().use { it.readText() })
    private val course = EnglishCourse.parse(
        context.assets.open("english/english-v4.json").bufferedReader().use { it.readText() },
        context.assets.open("english/english-a1-v1.json").bufferedReader().use { it.readText() },
        rules,
    )!!
    private val store = MathLocalStore(context, prefs)
    private val english = EnglishLocalStore(store, rules)
    private val out = File(context.getExternalFilesDir(null), "english-shots").apply { mkdirs() }

    @After fun clean() { context.deleteSharedPreferences(prefs) }

    private fun shot(name: String) {
        compose.waitForIdle()
        File(out, "$name.png").outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private var epoch by androidx.compose.runtime.mutableIntStateOf(0)

    private fun open(dark: Boolean) {
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                OlenaTheme(darkTheme = dark, reduceMotion = true) {
                    androidx.compose.runtime.key(epoch) { EnglishArcade(rules, store, 1, "avatar_default", onBack = { }) }
                }
            }
        }
    }

    private fun unlockPartOne() {
        // A parte 0 confirmada libera a 1: uma confirmação aprovada no livro de teste.
        english.record(0, "final", "seed", listOf(1, 2, 3, 4, 5), listOf(1, 2, 3, 4, 5))
    }

    private fun waitFor(text: String) = try { compose.waitUntil(10_000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() } } catch (e: Throwable) { shot("fail-" + text.take(8).replace(" ", "_")); throw e }
    private fun await(name: String, cond: () -> Boolean) = try { compose.waitUntil(10_000) { cond() } } catch (e: Throwable) { shot("fail-" + name); throw e }
    private fun waitAnswers() = await("answers") { compose.onAllNodesWithContentDescription("Resposta", substring = true).fetchSemanticsNodes().isNotEmpty() }

    private fun run(dark: Boolean) {
        val tag = if (dark) "dark" else "light"
        unlockPartOne()
        open(dark)
        waitFor("Praticar")
        shot("$tag-0-ready")
        // Um formato por vez: o ponto de retomada escolhe a questão (id % 4: significado, lacuna, resposta, ordem).
        for (id in 0..3) {
            english.saveCheckpoint(1, "practice", id)
            compose.activity.runOnUiThread { epoch++ }
            waitFor("Praticar")
            compose.onNodeWithText("Praticar").performClick()
            waitAnswers()
            compose.mainClock.advanceTimeBy(400L)
            shot("$tag-${id + 1}-${EnglishQuestions.question(course, rules, 1, id).kind}")
        }
        // Três erros: acaba a rodada, revisão com a Olena e resultado.
        var wrongs = 0
        while (wrongs < 6 && compose.onAllNodesWithText("Próxima explicação").fetchSemanticsNodes().isEmpty() && compose.onAllNodesWithText("Ver resultado").fetchSemanticsNodes().isEmpty()) {
            if (compose.onAllNodesWithContentDescription("Resposta", substring = true).fetchSemanticsNodes().isEmpty()) { compose.mainClock.advanceTimeBy(300L); continue }
            val id = english.checkpoint(1, "practice")?.question ?: 0
            val q = EnglishQuestions.question(course, rules, 1, id)
            val count = compose.onAllNodesWithContentDescription("Resposta", substring = true).fetchSemanticsNodes().size
            if (q.kind == "order") {
                for (i in 0 until count) compose.onAllNodesWithContentDescription("Resposta", substring = true)[i].performClick()
            } else {
                var wrong = 0
                for (i in 0 until count) {
                    val d = (compose.onAllNodesWithContentDescription("Resposta", substring = true).fetchSemanticsNodes()[i].config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) { emptyList() }).firstOrNull()
                    if (d != "Resposta " + q.answer) { wrong = i; break }
                }
                compose.onAllNodesWithContentDescription("Resposta", substring = true)[wrong].performClick()
            }
            wrongs++; compose.mainClock.advanceTimeBy(200L); shot("$tag-w$wrongs-$id-${q.kind}")
            if (wrongs == 1) { compose.mainClock.advanceTimeBy(300L); shot("$tag-5-feedback"); compose.mainClock.advanceTimeBy(1400L) } else compose.mainClock.advanceTimeBy(1700L)
        }
        await("review") { compose.onAllNodesWithText("Próxima explicação").fetchSemanticsNodes().isNotEmpty() || compose.onAllNodesWithText("Ver resultado").fetchSemanticsNodes().isNotEmpty() }
        compose.mainClock.advanceTimeBy(300L)
        shot("$tag-6-review")
        var guard = 0
        while (compose.onAllNodesWithText("Ver resultado").fetchSemanticsNodes().isEmpty() && guard++ < 5) {
            compose.onNodeWithText("Próxima explicação").performScrollTo().performClick()
            compose.waitForIdle()
        }
        compose.onNodeWithText("Ver resultado").performScrollTo().performClick()
        waitFor("Tentar de novo")
        compose.mainClock.advanceTimeBy(1500L)
        shot("$tag-7-results")
        assertTrue(File(out, "$tag-7-results.png").length() > 0)
    }

    @Test fun light() = run(false)
    @Test fun dark() = run(true)
}
