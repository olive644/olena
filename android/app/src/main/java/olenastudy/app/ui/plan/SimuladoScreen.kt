package olenastudy.app.ui.plan

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import olenastudy.app.ui.screens.PaperLine
import olenastudy.app.ui.components.paperPanel
import olenastudy.app.domain.plan.LOW_SCORE
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import olenastudy.app.R
import olenastudy.app.domain.plan.Mock
import olenastudy.app.domain.plan.MockItem
import olenastudy.app.domain.plan.mockScore
import olenastudy.app.sound.CuePlayer
import olenastudy.app.sound.PlanSounds
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.screens.profileAction

internal enum class MockPhase { Building, Cover, Exam, Result }

private val Violet = Color(0xFF7C3AED)
private val VioletDeep = Color(0xFF4B209B)
private val Yellow = Color(0xFFFACC15)
private val YellowDeep = Color(0xFFB45309)
private val Blue = Color(0xFF2563EB)
private val Green = Color(0xFF1FA862)
private val Orange = Color(0xFFD9560B)
private val Pink = Color(0xFFE11D74)
private val Good = Color(0xFF1FA862)
private val Bad = Color(0xFFE5484D)
private val Cream = Color(0xFFFFF9EF)
private val LetterColors = listOf(Color(0xFF7C3AED), Color(0xFFE11D74), Color(0xFF2563EB), Color(0xFF0E7C86), Color(0xFFC2410C))

/** A folha de papel dos cartões: branca no claro, ameixa no escuro. */
@Composable
private fun Modifier.sheet(tint: Color = Violet): Modifier {
    val dark = OlenaTheme.colors.isDark
    val face = if (dark) Color(0xFF26222F) else Color.White
    val line = if (dark) Color(0xFF3B3548) else Color(0xFFE6DDC9)
    return paperPanel(face, line, lerp(face, tint, .16f), lerp(face, tint, .08f), line, RoundedCornerShape(8.dp, 22.dp, 10.dp, 20.dp), 16.dp, 30.dp, 4.dp)
}
/** O papel de uma alternativa: lascas da cor dela nos cantos e um recorte atrás da letra; marcada, vira a cor toda. */
private fun Modifier.optionPaper(letter: Color, on: Boolean, dark: Boolean): Modifier = clip(RoundedCornerShape(8.dp, 24.dp, 10.dp, 22.dp)).drawBehind {
    val page = if (dark) Color(0xFF26222F) else Color.White
    val face = if (on) letter else lerp(page, letter, if (dark) .16f else .09f)
    val lip = 5.dp.toPx()
    val w = size.width
    val h = size.height
    fun shard(color: Color, vararg points: Float) = drawPath(Path().apply {
        moveTo(points[0], points[1])
        for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1])
        close()
    }, color)
    drawRect(face)
    val u = 1.dp.toPx()
    val mid = (h - lip) / 2f
    // O recorte atrás da letra, em duas faces.
    shard(lerp(face, if (on) Color.Black else letter, .2f), 8 * u, mid - 19 * u, 49 * u, mid - 23 * u, 57 * u, mid + 6 * u, 40 * u, mid + 23 * u, 11 * u, mid + 17 * u)
    shard(lerp(face, if (on) Color.White else letter, .3f), 8 * u, mid - 19 * u, 49 * u, mid - 23 * u, 11 * u, mid + 17 * u)
    shard(lerp(face, if (on) Color.White else letter, if (on) .22f else .18f), w * .62f, 0f, w * .8f, 0f, w * .7f, h * .2f)
    shard(lerp(face, letter, if (on) .6f else .16f), w, h * .2f, w, h, w * .74f, h)
    shard(if (on) lerp(letter, Color.Black, .22f) else lerp(face, letter, .3f), w, h * .58f, w, h, w * .87f, h)
    drawRect(lerp(letter, if (on) Color.Black else page, if (on) .35f else .45f), Offset(0f, h - lip), Size(w, lip))
}

private val Steps = listOf("Conferindo o que você já respondeu", "Separando o que você errou", "Montando a sua prova")

private fun clock(seconds: Int) = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"

private fun options(item: MockItem) = item.question.options(1)

@Composable
internal fun SimuladoScreen(
    items: List<MockItem>, title: String, subject: String, subjectId: String, circles: String, player: CuePlayer?, onClose: () -> Unit,
    onAnswer: (question: String, right: Boolean) -> Unit, onFinished: (percent: Int) -> Unit,
    start: MockPhase = MockPhase.Building, page: Int = 0,
) {
    val colors = OlenaTheme.colors
    val still = LocalReduceMotion.current
    var phase by rememberSaveable { mutableStateOf(start.name) }
    var at by rememberSaveable { mutableIntStateOf(page) }
    // Só texto no estado salvo: girar a tela não apaga as respostas.
    var chosen by rememberSaveable { mutableStateOf(List(items.size) { "" }.joinToString("\n")) }
    var removed by rememberSaveable { mutableStateOf("") }
    var began by rememberSaveable { mutableStateOf(0L) }
    var seconds by rememberSaveable { mutableIntStateOf(0) }
    var leaving by remember { mutableStateOf(false) }
    val answers = chosen.split("\n").map { it.ifEmpty { null } }
    val excluded = removed.split(",").mapNotNull { it.toIntOrNull() }.toSet()
    val limit = Mock.minutes(items.size) * 60

    fun deliver() {
        items.indices.filter { it !in excluded }.forEach { i -> answers.getOrNull(i)?.let { onAnswer(items[i].question.text, it == items[i].question.right) } }
        player?.play("plan-celebrate", PlanSounds::celebrate)
        phase = MockPhase.Result.name
    }
    LaunchedEffect(phase) {
        if (phase != MockPhase.Exam.name) return@LaunchedEffect
        if (began == 0L) began = System.currentTimeMillis()
        while (true) {
            seconds = ((System.currentTimeMillis() - began) / 1000).toInt()
            if (seconds >= limit) { seconds = limit; deliver(); break }
            delay(500)
        }
    }

    Column(Modifier.fillMaxSize().background(colors.page).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).profileAction { if (phase == MockPhase.Exam.name && !leaving) leaving = true else onClose() }
                .semantics { contentDescription = if (leaving) "Sair mesmo assim" else "Fechar simulado" }, contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.art_close), null, Modifier.size(30.dp))
            }
            Spacer(Modifier.weight(1f))
            if (phase == MockPhase.Exam.name) Row(
                Modifier.padding(end = 8.dp).faceted(if (limit - seconds <= 60) Bad else Violet).padding(start = 8.dp, end = 14.dp, top = 6.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MockIcon(MockArt.Clock, 26.dp)
                Text("${clock(seconds)} de ${clock(limit)}", color = Cream, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 16.sp)
            }
        }
        if (leaving) Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
            Line("Sair agora apaga as respostas desta prova. Toque no X de novo para sair.", colors.text, 15, FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            PaperButton("Continuar a prova", { leaving = false }, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet)
        }
        when (MockPhase.valueOf(phase)) {
            MockPhase.Building -> Building(still) { phase = MockPhase.Cover.name }
            MockPhase.Cover -> Cover(items, title, subject, subjectId, circles) { player?.play("plan-next", PlanSounds::next); phase = MockPhase.Exam.name }
            MockPhase.Exam -> {
                Numbers(at, items.size, answers, excluded) { at = it }
                AnimatedContent(at, Modifier.weight(1f), label = "question", transitionSpec = {
                    if (still) fadeIn() togetherWith fadeOut()
                    else {
                        val side = if (targetState > initialState) 1 else -1
                        (slideInHorizontally { it * side / 2 } + fadeIn()) togetherWith (slideOutHorizontally { -it * side / 2 } + fadeOut())
                    }
                }) { number ->
                    if (number >= items.size) End(items.size - answers.count { it != null }, excluded.size, items, title, ::deliver)
                    else Asked(subjectId, number, items[number], answers.getOrNull(number), number in excluded, onPick = { option ->
                        player?.play("plan-select", PlanSounds::select)
                        chosen = answers.toMutableList().also { it[number] = option }.joinToString("\n") { it.orEmpty() }
                    }, onExclude = {
                        removed = (if (number in excluded) excluded - number else excluded + number).joinToString(",")
                    })
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PaperButton("Anterior", { at-- }, Modifier.weight(1f), style = PaperButtonStyle.Quiet, enabled = at > 0)
                    PaperButton("Próxima", { at++ }, Modifier.weight(1f), style = PaperButtonStyle.Accent, enabled = at < items.size)
                }
            }
            MockPhase.Result -> Result(items, answers, excluded, seconds) { onFinished(mockScore(items, answers, excluded).percent) }
        }
    }
}

@Composable
private fun Line(text: String, color: Color, size: Int, weight: FontWeight, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start) =
    Text(text, modifier.fillMaxWidth(), color = color, fontFamily = ManropeFamily, fontWeight = weight, fontSize = size.sp,
        lineHeight = (size * 1.35f).sp, textAlign = align)

@Composable
private fun ColumnScope.Building(still: Boolean, onReady: () -> Unit) {
    val colors = OlenaTheme.colors
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(if (still) 300 else 2400, easing = LinearEasing))
        onReady()
    }
    val percent = (progress.value * 100).toInt()
    Column(Modifier.weight(1f).fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        FloatingOlena(R.drawable.art_olena_discoveries, 140.dp)
        Spacer(Modifier.height(14.dp))
        PaperLine("GERANDO SIMULADO", Yellow, YellowDeep, 28.dp, Modifier.fillMaxWidth())
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            PaperLine("$percent", Violet, VioletDeep, 38.dp, Modifier.width(("$percent".length * 24).dp))
            PercentSign(Violet, VioletDeep, 32.dp)
        }
        Spacer(Modifier.height(10.dp))
        val track = if (colors.isDark) Color(0xFF2E2938) else Color(0xFFEFE4CC)
        val edge = if (colors.isDark) Color(0xFF4B4459) else Color(0xFFD7CBB7)
        Canvas(Modifier.fillMaxWidth().height(20.dp)) { paperBar(progress.value, track, edge) }
        Spacer(Modifier.height(20.dp))
        listOf(MockArt.Questions, MockArt.Flag, MockArt.Star).forEachIndexed { index, art ->
            val done = progress.value >= (index + 1f) / Steps.size
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).sheet(if (done) Good else Violet).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                MockIcon(art, 32.dp)
                Spacer(Modifier.width(12.dp))
                Line(Steps[index], if (done) colors.text else colors.muted, 15, FontWeight.ExtraBold, Modifier.weight(1f))
                if (done) MockIcon(MockArt.Check, 24.dp) else Spacer(Modifier.size(24.dp))
            }
        }
    }
}

/** A bolinha de papel, com o visto quando marcada. */
@Composable
private fun Mark(on: Boolean, tint: Color) {
    val line = OlenaTheme.colors.muted
    Canvas(Modifier.size(26.dp)) {
        val r = size.minDimension / 2
        if (!on) drawCircle(line, r - 2.dp.toPx(), style = Stroke(2.5.dp.toPx()))
        else {
            drawCircle(tint, r)
            drawPath(Path().apply { moveTo(size.width * .27f, size.height * .52f); lineTo(size.width * .44f, size.height * .68f); lineTo(size.width * .74f, size.height * .34f) },
                Color.White, style = Stroke(3.dp.toPx()))
        }
    }
}

/** Uma informação da prova em recorte colorido, com o desenho dela. */
@Composable
private fun Fact(art: MockArt, color: Color, head: String, detail: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).faceted(color).semantics(mergeDescendants = true) {}.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        MockIcon(art, 56.dp, on = color)
        Spacer(Modifier.width(14.dp))
        Column {
            Line(head, inkOn(color), 19, FontWeight.Black)
            Line(detail, inkOn(color), 14, FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun ColumnScope.Cover(items: List<MockItem>, title: String, subject: String, subjectId: String, circles: String, onStart: () -> Unit) {
    val colors = OlenaTheme.colors
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SubjectTile(subjectId, 62.dp)
            Spacer(Modifier.width(12.dp))
            PaperHeading(subject, subjectColor(subjectId), lerp(subjectColor(subjectId), Color.Black, .45f), 28.dp, Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))
        Line(title, colors.text, 26, FontWeight.Black, Modifier.semantics { heading() })
        Spacer(Modifier.height(18.dp))
        Fact(MockArt.Questions, Blue, "${items.size} questões", "${items.sumOf { it.points }} pontos no total")
        Fact(MockArt.Clock, Violet, "${Mock.minutes(items.size)} minutos", "Tempo permitido")
        Fact(MockArt.Road, Green, "Sua preparação", circles)
        Spacer(Modifier.height(14.dp))
        OlenaBubble("Sem dica agora. Respire e faça no seu ritmo.", R.drawable.art_olena_widget_welcome)
        Spacer(Modifier.height(10.dp))
    }
    PaperButton("Começar prova", onStart, Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 16.dp), style = PaperButtonStyle.Accent)
}

@Composable
private fun Numbers(at: Int, count: Int, answers: List<String?>, excluded: Set<Int>, onPick: (Int) -> Unit) {
    val colors = OlenaTheme.colors
    val state = rememberLazyListState()
    LaunchedEffect(at) { state.animateScrollToItem((at - 2).coerceAtLeast(0)) }
    LazyRow(Modifier.fillMaxWidth(), state = state, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(count + 1) { number ->
            val current = number == at
            val answered = number < count && answers.getOrNull(number) != null
            val out = number in excluded
            val face = when {
                current -> Yellow
                out -> Color(0xFF8A8494)
                answered -> Violet
                else -> if (colors.isDark) Color(0xFF332E3E) else Color(0xFFEFE4CC)
            }
            Box(
                Modifier.padding(start = if (number == 0) 16.dp else 0.dp, end = if (number == count) 16.dp else 0.dp).size(46.dp, 50.dp)
                    .faceted(face).profileAction { onPick(number) }
                    .semantics {
                        contentDescription = if (number == count) "Fim da prova" else "Questão ${number + 1}"
                        stateDescription = if (out) "Excluída" else if (answered) "Respondida" else "Sem resposta"
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (number == count) MockIcon(MockArt.Flag, 26.dp)
                else Text(if (out) "−" else "${number + 1}", Modifier.padding(bottom = 4.dp),
                    color = if (!current && !answered && !out) colors.text else inkOn(face),
                    fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 18.sp)
            }
        }
    }
}

@Composable
private fun Asked(subjectId: String, number: Int, item: MockItem, picked: String?, excluded: Boolean, onPick: (String) -> Unit, onExclude: () -> Unit) {
    val colors = OlenaTheme.colors
    val tint = subjectColor(subjectId)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PaperHeading("QUESTÃO ${number + 1}", Violet, VioletDeep, 24.dp, Modifier.weight(1f))
            Row(Modifier.faceted(Yellow).padding(start = 8.dp, end = 12.dp, top = 5.dp, bottom = 9.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MockIcon(MockArt.Star, 20.dp)
                Text(if (item.points == 1) "1 ponto" else "${item.points} pontos", color = inkOn(Yellow),
                    fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 14.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().faceted(tint).padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 22.dp)) {
            Line(item.question.text, inkOn(tint), 19, FontWeight.Black)
        }
        Spacer(Modifier.height(12.dp))
        options(item).forEachIndexed { index, option ->
            val on = option == picked
            val letter = LetterColors[index % LetterColors.size]
            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp).optionPaper(letter, on, colors.isDark)
                    .profileAction(enabled = !excluded) { onPick(option) }
                    .semantics { stateDescription = if (on) "Marcada" else "Não marcada" }
                    .padding(start = 10.dp, end = 14.dp, top = 9.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // A letra é desenhada como as outras do app, sobre um recorte do mesmo papel.
                val face = if (on) Cream else if (colors.isDark) lerp(letter, Color.White, .45f) else letter
                PaperLine("${'A' + index}", face, lerp(letter, Color.Black, .45f), 30.dp, Modifier.width(44.dp))
                Spacer(Modifier.width(12.dp))
                Line(option, if (on) inkOn(letter) else if (excluded) colors.muted else colors.text, 16, FontWeight.ExtraBold, Modifier.weight(1f))
                if (on) MockIcon(MockArt.Check, 28.dp, on = letter)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().sheet(Pink).profileAction { onExclude() }.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            MockIcon(MockArt.Trash, 30.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Line(if (excluded) "Voltar a contar esta questão" else "Excluir questão", colors.text, 16, FontWeight.Black)
                Line("Questões excluídas não são pontuadas.", colors.muted, 13, FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun End(blank: Int, excluded: Int, items: List<MockItem>, title: String, onDeliver: () -> Unit) {
    val colors = OlenaTheme.colors
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(8.dp))
        FloatingOlena(R.drawable.art_olena_discovery_balance, 150.dp)
        Spacer(Modifier.height(12.dp))
        PaperLine("FIM DA PROVA", Yellow, YellowDeep, 36.dp, Modifier.fillMaxWidth())
        Line("Revise suas respostas antes de entregar.", colors.muted, 16, FontWeight.Bold, Modifier.padding(top = 8.dp), TextAlign.Center)
        val open = (blank - excluded).coerceAtLeast(0)
        Spacer(Modifier.height(16.dp))
        if (open > 0) Fact(MockArt.Flag, Orange, "Sem resposta: $open", "Toque nos números para voltar")
        else Fact(MockArt.Check, Green, "Tudo respondido", "Pode entregar quando quiser")
        Spacer(Modifier.height(18.dp))
        PaperButton("Entregar prova", onDeliver, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().sheet(Orange).profileAction {
            // Só as perguntas e alternativas, sem o gabarito.
            val text = items.withIndex().joinToString("\n\n", prefix = "Simulado: $title\n\n") { (index, item) ->
                "${index + 1}. ${item.question.text}\n" + options(item).withIndex().joinToString("\n") { (i, option) -> "${'A' + i}) $option" }
            }
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
            runCatching { context.startActivity(Intent.createChooser(send, "Compartilhar simulado")) }
        }.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            MockIcon(MockArt.Share, 28.dp)
            Spacer(Modifier.width(10.dp))
            Text("Compartilhar simulado", color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 16.sp)
        }
    }
}

@Composable
private fun ColumnScope.Result(items: List<MockItem>, answers: List<String?>, excluded: Set<Int>, seconds: Int, onDone: () -> Unit) {
    val colors = OlenaTheme.colors
    val score = mockScore(items, answers, excluded)
    val good = score.percent >= LOW_SCORE
    Box(Modifier.weight(1f).fillMaxWidth()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            FloatingOlena(if (good) R.drawable.art_olena_widget_welcome else R.drawable.art_olena_discovery_balance, 120.dp)
            Spacer(Modifier.height(8.dp))
            PaperLine(if (score.percent == 100) "PERFEITO" else if (good) "MUITO BEM" else "QUASE LÁ", Yellow, YellowDeep, 36.dp, Modifier.fillMaxWidth())
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                PaperLine("${score.percent}", Violet, VioletDeep, 58.dp, Modifier.width(("${score.percent}".length * 36).dp))
                PercentSign(Violet, VioletDeep, 48.dp)
            }
            Spacer(Modifier.height(12.dp))
            Fact(MockArt.Star, Blue, "${score.got} de ${score.total} pontos", "Tempo: ${clock(seconds)}")
            Spacer(Modifier.height(8.dp))
            items.forEachIndexed { index, item ->
                val out = index in excluded
                val picked = answers.getOrNull(index)
                val right = picked == item.question.right
                val tint = if (out) colors.muted else if (right) Good else Bad
                Column(Modifier.fillMaxWidth().padding(vertical = 7.dp).sheet(if (out) Violet else tint).padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MockIcon(if (out) MockArt.Trash else if (right) MockArt.Check else MockArt.Cross, 26.dp)
                        Spacer(Modifier.width(10.dp))
                        Line("Questão ${index + 1}: " + if (out) "excluída" else if (right) "certa" else "errada", tint, 14, FontWeight.Black)
                    }
                    Spacer(Modifier.height(8.dp))
                    Line(item.question.text, colors.text, 16, FontWeight.Black)
                    if (!out && !right) Line("Sua resposta: ${picked ?: "em branco"}", colors.muted, 14, FontWeight.Bold)
                    Line("Certa: ${item.question.right}", colors.text, 14, FontWeight.Black)
                    if (item.question.why.isNotEmpty()) Line(item.question.why, colors.muted, 14, FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        PaperBurst(if (good) 1 else 0, Modifier.fillMaxSize())
    }
    PaperButton("Concluir", onDone, Modifier.fillMaxWidth().padding(20.dp), style = PaperButtonStyle.Accent)
}
