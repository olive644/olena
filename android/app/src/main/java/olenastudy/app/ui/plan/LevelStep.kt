package olenastudy.app.ui.plan

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import olenastudy.app.R
import olenastudy.app.domain.plan.Lesson
import olenastudy.app.domain.plan.Lessons
import olenastudy.app.domain.plan.Level
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.components.paperPanel
import olenastudy.app.ui.screens.PaperLine
import olenastudy.app.ui.screens.profileAction

/** Uma cor para cada nível: broto verde, livro azul, coroa violeta. */
internal val LevelColors = listOf(Color(0xFF15904A), Color(0xFF2563EB), Color(0xFF7C3AED))

/** Broto, livro aberto e coroa, em papel recortado num quadro de 40 por 40. */
@Composable
internal fun LevelIcon(level: Int, size: Dp = 40.dp, on: Color? = null) {
    Canvas(Modifier.size(size)) {
        val u = this.size.width / 40f
        fun DrawScope.cut(color: Color, vararg p: Float) = drawPath(Path().apply {
            moveTo(p[0] * u, p[1] * u)
            for (i in 2 until p.size step 2) lineTo(p[i] * u, p[i + 1] * u)
            close()
        }, color)
        val base = on ?: LevelColors[level]
        // Sobre o bloco colorido o ícone usa tons claros dele; o amarelo continua.
        val main = if (on != null) lerp(base, Color.White, .72f) else base
        val deep = if (on != null) lerp(base, Color.White, .4f) else lerp(base, Color.Black, .35f)
        val light = if (on != null) Color.White else lerp(base, Color.White, .45f)
        val gold = Color(0xFFFFC928)
        when (level) {
            Level.LITTLE -> {
                cut(deep, 9f, 30f, 31f, 30f, 28f, 39f, 12f, 39f)
                cut(main, 9f, 30f, 31f, 30f, 30f, 33f, 10f, 33f)
                cut(deep, 19f, 14f, 22f, 14f, 21.5f, 30f, 18.5f, 30f)
                cut(main, 19f, 20f, 8f, 20f, 3f, 11f, 14f, 10f)
                cut(light, 19f, 20f, 3f, 11f, 14f, 10f)
                cut(main, 21f, 15f, 26f, 4f, 37f, 3f, 33f, 13f)
                cut(light, 21f, 15f, 26f, 4f, 37f, 3f)
            }
            Level.KNOWN -> {
                cut(deep, 2f, 10f, 20f, 15f, 38f, 10f, 38f, 33f, 20f, 38f, 2f, 33f)
                cut(main, 4f, 7f, 19f, 12f, 19f, 33f, 4f, 29f)
                cut(light, 36f, 7f, 21f, 12f, 21f, 33f, 36f, 29f)
                for (row in 0..2) {
                    cut(light, 7f, 14f + row * 5f, 16f, 16.5f + row * 5f, 16f, 18.5f + row * 5f, 7f, 16f + row * 5f)
                    cut(main, 33f, 14f + row * 5f, 24f, 16.5f + row * 5f, 24f, 18.5f + row * 5f, 33f, 16f + row * 5f)
                }
                cut(gold, 27f, 4f, 32f, 3f, 32f, 17f, 29.5f, 14f, 27f, 18f)
            }
            else -> {
                cut(main, 4f, 11f, 12f, 20f, 20f, 5f, 28f, 20f, 36f, 11f, 33f, 31f, 7f, 31f)
                cut(light, 4f, 11f, 12f, 20f, 20f, 5f, 16f, 31f, 7f, 31f)
                cut(deep, 7f, 31f, 33f, 31f, 32f, 37f, 8f, 37f)
                cut(gold, 20f, 20f, 24f, 25f, 20f, 29f, 16f, 25f)
                for ((x, y) in listOf(4f to 11f, 20f to 5f, 36f to 11f)) cut(gold, x, y - 4f, x + 3f, y, x, y + 3f, x - 3f, y)
            }
        }
    }
}

internal fun planLessonsOf(context: android.content.Context, subject: String, exam: String?): Map<String, Lesson> =
    runCatching { Lessons.load(subject, exam) { name -> context.assets.open(name).bufferedReader().use { it.readText() } } }.getOrDefault(emptyMap())

private enum class Phase { Choose, Test, Result }

/** Quanto a pessoa sabe de cada tópico, com um teste rápido opcional para conferir. */
@Composable
internal fun LevelStep(draft: PlanDraft, onSound: (String, () -> ShortArray) -> Unit, onDraft: (PlanDraft) -> Unit, onContinue: (PlanDraft) -> Unit) {
    val context = LocalContext.current
    var lessons by remember(draft.subject, draft.exam) { mutableStateOf<Map<String, Lesson>>(emptyMap()) }
    LaunchedEffect(draft.subject, draft.exam) {
        lessons = withContext(Dispatchers.IO) { planLessonsOf(context, draft.subject, draft.exam) }
    }
    val probes = remember(lessons, draft.topics) { Level.test(draft.topics, lessons) }
    // A sugestão de estradas não passa do conteúdo novo, mais duas de revisão. Dá para aumentar na tela seguinte.
    fun done(from: PlanDraft) {
        val fresh = Lessons.fresh(lessons, from.topics).values.sum()
        onContinue(if (fresh == 0) from else from.copy(count = from.count.coerceAtMost(fresh + 2)))
    }
    var phase by remember { mutableStateOf(Phase.Choose) }
    var answers by remember { mutableStateOf<List<Pair<String, Boolean>>>(emptyList()) }
    when (phase) {
        Phase.Choose -> Choose(draft, probes.size, onSound, onDraft, onTest = { answers = emptyList(); phase = Phase.Test }) { done(draft.copy(levels = draft.topics.associateWith { draft.levels[it] ?: Level.LITTLE })) }
        Phase.Test -> {
            BackHandler { phase = Phase.Choose }
            Quiz(probes, answers.size, onSound) { topic, right ->
                answers = answers + (topic to right)
                if (answers.size >= probes.size) {
                    onDraft(draft.copy(levels = Level.adjust(draft.levels, answers)))
                    phase = Phase.Result
                }
            }
        }
        Phase.Result -> {
            BackHandler { phase = Phase.Choose }
            TestResult(draft, answers.count { it.second }, answers.size, onSound, onDraft) { done(draft) }
        }
    }
}

@Composable
private fun Choose(
    draft: PlanDraft, tests: Int, onSound: (String, () -> ShortArray) -> Unit, onDraft: (PlanDraft) -> Unit, onTest: () -> Unit, onContinue: () -> Unit,
) {
    val colors = OlenaTheme.colors
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 12.dp)) {
            OlenaBubble("O quanto você já sabe de cada um?", R.drawable.art_olena_discoveries)
            Spacer(Modifier.height(12.dp))
            PaperLine("SEU NÍVEL", Color(0xFFFACC15), Color(0xFFB45309), 30.dp, Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            if (draft.topics.size > 1) {
                Text("Marcar todos como", Modifier.fillMaxWidth().padding(bottom = 8.dp), color = colors.muted, textAlign = TextAlign.Center,
                    fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Tiles(null, "todos", onSound) { level -> onDraft(draft.copy(levels = draft.topics.associateWith { level })) }
                Spacer(Modifier.height(10.dp))
            }
            draft.topics.forEachIndexed { index, topic ->
                val level = draft.levels[topic] ?: Level.LITTLE
                val color = LevelColors[level]
                Column(
                    Modifier.fillMaxWidth().enter(index.coerceAtMost(6) + 1, topic).paperPanel(
                        lerp(colors.surface, color, .1f), lerp(color, colors.surface, .5f), lerp(colors.surface, color, .24f), Color.Transparent,
                        lerp(color, colors.surface, .35f), RoundedCornerShape(10.dp, 26.dp, 10.dp, 22.dp), 16.dp, 26.dp, 4.dp,
                    ).padding(12.dp),
                ) {
                    Text(topic, Modifier.padding(start = 4.dp, bottom = 10.dp), color = colors.text, fontFamily = ManropeFamily,
                        fontWeight = FontWeight.Black, fontSize = 17.sp)
                    Tiles(level, topic, onSound) { onDraft(draft.copy(levels = draft.levels + (topic to it))) }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
        if (tests >= 2) {
            PaperButton("Conferir com $tests perguntas", onTest, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet)
            Spacer(Modifier.height(10.dp))
        }
        PaperButton("Continuar", onContinue, Modifier.fillMaxWidth().padding(bottom = 14.dp), style = PaperButtonStyle.Accent)
    }
}

/** Os três níveis lado a lado; o escolhido vira um bloco da cor dele e pula. */
@Composable
private fun Tiles(chosen: Int?, topic: String, onSound: (String, () -> ShortArray) -> Unit, onPick: (Int) -> Unit) {
    val colors = OlenaTheme.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Level.names.forEachIndexed { level, name ->
            val on = chosen == level
            val color = LevelColors[level]
            val scale by animateFloatAsState(if (on) 1.05f else 1f, spring(dampingRatio = .4f, stiffness = 380f), label = "level")
            Column(
                Modifier.weight(1f).graphicsLayer { scaleX = scale; scaleY = scale }
                    .then(if (on) Modifier.faceted(color) else Modifier.faceted(lerp(colors.surface, color, .14f)))
                    .profileAction { onSound("plan-tap", olenastudy.app.sound.PlanSounds::tap); onPick(level) }
                    .semantics(mergeDescendants = true) { selected = on; contentDescription = "$name: $topic" }
                    .heightIn(min = 82.dp).padding(horizontal = 4.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            ) {
                LevelIcon(level, 36.dp, on = if (on) color else null)
                Text(name, color = if (on) Color.White else colors.text, textAlign = TextAlign.Center, fontFamily = ManropeFamily,
                    fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, lineHeight = 14.sp)
            }
        }
    }
}

@Composable
private fun Quiz(probes: List<Level.Probe>, at: Int, onSound: (String, () -> ShortArray) -> Unit, onAnswer: (String, Boolean) -> Unit) {
    val colors = OlenaTheme.colors
    val probe = probes.getOrNull(at) ?: return
    val options = remember(at) { probe.question.options(at) }
    var picked by remember(at) { mutableStateOf<String?>(null) }
    LaunchedEffect(picked) {
        val choice = picked ?: return@LaunchedEffect
        delay(320)
        onAnswer(probe.topic, choice == probe.question.right)
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
        PaperLine("TESTE RÁPIDO", Color(0xFF7C3AED), Color(0xFF4B209B), 30.dp, Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().semantics { contentDescription = "Pergunta ${at + 1} de ${probes.size}" }, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            probes.indices.forEach { index ->
                Box(Modifier.weight(1f).height(8.dp).background(
                    if (index <= at) Color(0xFFFACC15) else colors.muted.copy(alpha = .25f), RoundedCornerShape(2.dp, 6.dp, 2.dp, 6.dp)))
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(probe.topic, color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
        Text(probe.question.text, Modifier.padding(top = 6.dp, bottom = 16.dp).enter(0, at), color = colors.text, fontFamily = ManropeFamily,
            fontWeight = FontWeight.Black, fontSize = 20.sp, lineHeight = 27.sp)
        options.forEachIndexed { number, option ->
            val color = TopicColors[(number + at) % TopicColors.size]
            Box(
                Modifier.fillMaxWidth().enter(number + 1, at).faceted(if (picked == null || picked == option) color else lerp(color, colors.page, .7f))
                    .profileAction(enabled = picked == null) { onSound("plan-select", olenastudy.app.sound.PlanSounds::select); picked = option }
                    .heightIn(min = 58.dp).padding(horizontal = 20.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(option, color = inkOn(color), textAlign = TextAlign.Center, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            }
            Spacer(Modifier.height(10.dp))
        }
        PaperButton("Não sei", { if (picked == null) onAnswer(probe.topic, false) }, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet)
    }
}

@Composable
private fun TestResult(
    draft: PlanDraft, right: Int, total: Int, onSound: (String, () -> ShortArray) -> Unit, onDraft: (PlanDraft) -> Unit, onContinue: () -> Unit,
) {
    LaunchedEffect(Unit) { onSound("plan-reveal", olenastudy.app.sound.PlanSounds::reveal) }
    val colors = OlenaTheme.colors
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 8.dp)) {
            OlenaBubble("Você acertou $right de $total. Ajustei os níveis, mude se quiser.", R.drawable.art_olena_widget_welcome)
            Spacer(Modifier.height(14.dp))
            draft.topics.forEach { topic ->
                val level = draft.levels[topic] ?: Level.LITTLE
                Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    Row(Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        LevelIcon(level, 28.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(topic, color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 16.sp)
                    }
                    Tiles(level, topic, onSound) { onDraft(draft.copy(levels = draft.levels + (topic to it))) }
                }
            }
        }
        PaperButton("Continuar", onContinue, Modifier.fillMaxWidth().padding(bottom = 14.dp), style = PaperButtonStyle.Accent)
    }
}
