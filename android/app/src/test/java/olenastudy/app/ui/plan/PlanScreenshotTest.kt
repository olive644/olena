package olenastudy.app.ui.plan

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import java.time.LocalDate
import olenastudy.app.domain.plan.PlanRules
import olenastudy.app.domain.plan.PlanStep
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class PlanScreenshotTest(private val width: Int, private val dark: Boolean) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{0}dp_dark={1}")
        fun cases(): List<Array<Any>> = listOf(360, 411).flatMap { width -> listOf(false, true).map { dark -> arrayOf<Any>(width, dark) } }
    }

    @get:Rule val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = width * 2, screenHeight = 1500, density = Density.XHIGH, softButtons = false),
    )

    private val draft = PlanDraft("mathematics", "ENEM", LocalDate.now().plusDays(3).toString(), listOf("Porcentagem", "Regra de três", "Funções"), count = 3)

    private fun flow(step: Int) = shot {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.padding(horizontal = 16.dp)) {
                PlanTopBar(if (step == StepIntro || step == StepBuilding) null else (step + 1f) / 7, if (step == StepBuilding) null else ({}), {})
            }
            PlanFlowPage(step, draft, null)
        }
    }

    private fun shot(content: @Composable () -> Unit) {
        val registry = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) = Unit
            }
        }
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) {
                CompositionLocalProvider(LocalActivityResultRegistryOwner provides registry) {
                    Box(Modifier.fillMaxSize().background(OlenaTheme.colors.page)) { content() }
                }
            }
        }
    }

    @Test fun materia() = flow(StepSubject)
    @Test fun prova() = flow(StepExam)
    @Test fun data() = flow(StepDate)
    @Test fun leque() = flow(StepIntro)
    @Test fun topicos() = flow(StepTopics)
    @Test fun mais_topicos() = shot {
        Box(Modifier.fillMaxSize()) {
            BottomSheet(true, {}, scroll = false) { MoreTopics(draft.copy(subject = "health", topics = listOf("Imunização")), null, {}, {}) }
        }
    }
    @Test fun sessoes() = flow(StepSessions)
    private fun building(at: Float) = shot {
        CompositionLocalProvider(olenastudy.app.ui.LocalReduceMotion provides false) {
            PlanBuilding(draft.copy(date = LocalDate.now().plusDays(31).toString(), count = 5), {}, start = at)
        }
    }
    @Test fun montagem_estrela() = building(1.7f)
    @Test fun montagem_carga() = building(3.2f)
    @Test fun montagem_disparo() = building(3.62f)
    @Test fun material() = shot {
        Box(Modifier.fillMaxSize()) { BottomSheet(true, {}, scroll = false) { MaterialSources(MaterialPickers({}, {})) {} } }
    }

    private fun practice(at: Int, shown: String? = null) = shot {
        val lesson = olenastudy.app.domain.plan.Lessons.parse(java.io.File("src/main/assets/lessons/mathematics.txt").readText()).getValue("Porcentagem")
        val pool = olenastudy.app.domain.plan.Lessons.parse(java.io.File("src/main/assets/lessons/mathematics.txt").readText()).values.toList()
        PracticeScreen(listOf(lesson), olenastudy.app.domain.plan.PlanStep.Practice, null, {}, {}, start = at, pool = pool, shown = shown)
    }

    @Test fun pratica_conceito() = practice(0)
    @Test fun pratica_pergunta() = practice(1)
    @Test fun pratica_acerto() = practice(1, "50")
    @Test fun pratica_erro() = practice(1, "25")
    @Test fun pratica_completar() = practice(3)
    @Test fun pratica_resultado() = practice(99)
    @Test fun resultado_baixo() = shot {
        androidx.compose.foundation.layout.Column {
            ResultView(PlanResult(olenastudy.app.domain.plan.PlanStep.Exam, "Porcentagem", 40, 2, 127, 16), null, {}, {})
        }
    }
    @Test fun resultado_cartao() = shot {
        ResultShareCard(PlanResult(olenastudy.app.domain.plan.PlanStep.Practice, "Razão e proporção", 90, 4, 127, 9), "olena", java.time.LocalDate.of(2026, 12, 19), androidx.compose.ui.Modifier)
    }
    @Test fun escrever_escolha() = write(WritePage.Choose)
    @Test fun escrever_digitar() = write(WritePage.Type)
    private fun write(page: WritePage) = shot {
        val lesson = olenastudy.app.domain.plan.Lessons.parse(java.io.File("src/main/assets/lessons/mathematics.txt").readText()).getValue("Porcentagem")
        WriteScreen(listOf(lesson), null, {}, {}, {}, start = page)
    }

    @Test fun trilha() {
        val plan = PlanRules.build("x", draft.subject, draft.exam, LocalDate.now().plusDays(3), draft.topics, emptyList(), 3, LocalDate.now())
            .complete(0, PlanStep.Practice)
        val none = PlanActions({ _, _ -> }, {}, {}, {}, {}, {}, {}, {})
        shot { olenastudy.app.ui.screens.HomeScreen("Oliver", hour = 15) { PlanScreenContent(plan, null, none, modifier = it) } }
    }

    @Test fun estrada_nascendo() {
        val plan = PlanRules.build("x", draft.subject, draft.exam, LocalDate.now().plusDays(30), draft.topics, emptyList(), 6, LocalDate.now())
        val none = PlanActions({ _, _ -> }, {}, {}, {}, {}, {}, {}, {})
        shot {
            CompositionLocalProvider(olenastudy.app.ui.LocalReduceMotion provides false) {
                PlanScreenContent(plan, null, none, birth = true, birthAt = .72f)
            }
        }
    }

    private val anexos = listOf(olenastudy.app.domain.plan.PlanMaterial("content://a", "apostila.pdf"), olenastudy.app.domain.plan.PlanMaterial("content://b", "foto-do-caderno.jpg"))
    private val lidos = listOf(
        olenastudy.app.domain.plan.MaterialText("Porcentagem é uma razão com denominador cem. ".repeat(20)),
        olenastudy.app.domain.plan.MaterialText("P0rc3nt@gem e uma r4z@o", "A leitura ficou ruim (letra, luz ou foco). Confira o texto antes de usar, ou envie uma foto mais nítida."),
    )

    @Test fun material_lido() = shot { MaterialScreen(anexos, null, {}, {}, preview = lidos) }

    private fun hole(progress: Float) = shot {
        val image = android.graphics.Bitmap.createBitmap(360, 780, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(image)
        canvas.drawColor(0xFFFFF9EF.toInt())
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        val tones = intArrayOf(0xFF7C3AED.toInt(), 0xFFFFC928.toInt(), 0xFF22A06B.toInt(), 0xFFEC4899.toInt())
        for (card in 0..5) { paint.color = tones[card % 4]; canvas.drawRoundRect(20f, 30f + card * 125f, 340f, 130f + card * 125f, 24f, 24f, paint) }
        paint.color = 0xFF17151F.toInt(); paint.textSize = 30f
        for (line in 0..5) canvas.drawText("Estudar Inglês 0/2", 45f, 90f + line * 125f, paint)
        SwallowScene(image, { progress }, androidx.compose.ui.Modifier.fillMaxSize())
    }
    @Test fun buraco_comeco() = hole(.22f)
    @Test fun buraco_meio() = hole(.5f)
    @Test fun buraco_fim() = hole(.72f)
}

