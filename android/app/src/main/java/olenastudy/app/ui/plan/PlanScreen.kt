package olenastudy.app.ui.plan

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import olenastudy.app.domain.plan.Lesson
import olenastudy.app.domain.plan.Lessons
import olenastudy.app.domain.plan.planLessons
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.LocalDate
import kotlin.math.sin
import olenastudy.app.R
import olenastudy.app.domain.plan.Mock
import olenastudy.app.domain.plan.planXp
import olenastudy.app.domain.plan.PlanRules
import olenastudy.app.domain.plan.PlanSession
import olenastudy.app.domain.plan.PlanStep
import olenastudy.app.domain.plan.StudyPlan
import olenastudy.app.sound.CuePlayer
import olenastudy.app.sound.PlanSounds
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.components.paperPanel
import olenastudy.app.ui.screens.profileAction

/** No xadrez o quarto círculo é uma partida contra a Poliana, no lugar da escrita. */
internal fun stepName(step: PlanStep, subject: String = "") = when (step) {
    PlanStep.Practice -> "Praticar"
    PlanStep.Reinforce -> "Fixar"
    PlanStep.Master -> "Dominar"
    PlanStep.Write -> if (subject == "chess") "Partida" else "Escrever"
    PlanStep.Exam -> "Simulado"
}

private fun stepHelp(step: PlanStep, subject: String = "") = when (step) {
    PlanStep.Practice -> "Entenda o assunto e responda às primeiras perguntas."
    PlanStep.Reinforce -> "Perguntas novas para fixar o que você aprendeu."
    PlanStep.Master -> "Revisão misturada, para dominar o assunto."
    PlanStep.Write -> if (subject == "chess") "Jogue uma partida contra a Poliana, a adversária do xadrez." else "Explique com suas palavras, digitando ou com uma foto do caderno."
    PlanStep.Exam -> "A prova do plano inteiro, com tempo e nota. O que você errou tem preferência."
}

/** O que a tela do plano pede para fora. */
internal class PlanActions(
    val complete: (session: Int, step: PlanStep) -> Unit,
    val newPlan: () -> Unit,
    val edit: () -> Unit,
    val attach: (Uri) -> Unit,
    val removeMaterial: (String) -> Unit,
    val delete: () -> Unit,
    val practice: (() -> Unit)?,
    val focus: () -> Unit,
    val answered: (question: String, right: Boolean) -> Unit = { _, _ -> },
    val earned: (receipt: String) -> Boolean = { false },
    val reward: (receipt: String, xp: Int, step: PlanStep) -> Unit = { _, _, _ -> },
    val ask: OlenaAsk? = null,
    val aiWait: () -> Long = { 0L },
    val materialText: (String) -> Unit = {},
    val material: (List<olenastudy.app.domain.plan.MaterialQuestion>) -> Unit = {},
    val right: (String) -> Unit = {},
    val report: (String) -> Unit = {},
)

private enum class Sheet { None, Menu, Materials, Add, Step, Delete, Plans }

@Composable
internal fun PlanScreenContent(
    plan: StudyPlan, player: CuePlayer?, actions: PlanActions, birth: Boolean = false, birthAt: Float = 0f, onBorn: () -> Unit = {},
    name: String = "", plans: List<StudyPlan> = listOf(plan), onSelect: (String) -> Unit = {}, modifier: Modifier = Modifier,
) {
    val colors = OlenaTheme.colors
    val context = LocalContext.current
    val suggestions = olenastudy.app.ui.screens.LocalAccountRuntime.current?.suggestions
    // Cada sessão é uma estrada; a tela rola para baixo por todas, a atual é a primeira sem terminar.
    val index = plan.currentIndex.coerceIn(0, plan.sessions.lastIndex)
    var chosenRoad by rememberSaveable(plan.id) { mutableIntStateOf(index) }
    val scroll = androidx.compose.runtime.key(plan.id) { androidx.compose.foundation.rememberScrollState() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val perRoad = with(androidx.compose.ui.platform.LocalDensity.current) { RoadHeight.toPx() }
    val session = plan.sessions[index]
    val color = sessionColor(index)
    var sheet by rememberSaveable { mutableStateOf(Sheet.None.name) }
    var chosenStep by rememberSaveable { mutableStateOf(PlanStep.Practice.name) }
    var burst by remember { mutableIntStateOf(0) }
    val pickers = rememberMaterialPickers(actions.attach)
    fun open(value: Sheet) { player?.play("plan-sheet", PlanSounds::sheet); sheet = value.name }
    fun shut() { player?.play("plan-back", PlanSounds::back); sheet = Sheet.None.name }
    var lessons by remember(plan.subjectId, plan.exam) { mutableStateOf<Map<String, Lesson>>(emptyMap()) }
    LaunchedEffect(plan.subjectId, plan.exam) {
        lessons = withContext(Dispatchers.IO) {
            Lessons.load(plan.subjectId, plan.exam) { name -> context.assets.open(name).bufferedReader().use { it.readText() } }
        }
    }
    var practicing by remember(plan.id) { mutableStateOf(false) }
    val still = olenastudy.app.ui.LocalReduceMotion.current
    val blackHole = LocalBlackHole.current
    fun remove() {
        sheet = Sheet.None.name
        if (still || blackHole == null) { actions.delete(); return }
        player?.play("plan-hole", PlanSounds::hole)
        blackHole.start(actions.delete)
    }
    var readingMaterial by remember(plan.id) { mutableStateOf(false) }
    fun lessonsFor(road: Int, value: PlanStep): List<Lesson> = planLessons(plan, lessons, road, value)
    fun step(road: Int, value: PlanStep) {
        chosenRoad = road; chosenStep = value.name
        val chosen = plan.sessions[road]
        if ((chosen.isDone(value) || (road == plan.currentIndex && value == chosen.next)) && lessonsFor(road, value).isNotEmpty()) {
            player?.play("plan-sheet", PlanSounds::sheet); practicing = true
        } else open(Sheet.Step)
    }
    fun finish(value: PlanStep) {
        sheet = Sheet.None.name
        burst++
        if (value == PlanStep.Exam) player?.play("plan-celebrate", PlanSounds::celebrate) else player?.play("plan-select", PlanSounds::select)
        actions.complete(chosenRoad.coerceIn(0, plan.sessions.lastIndex), value)
    }

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).profileAction { open(Sheet.Plans) }.semantics { contentDescription = "Meus planos" }, contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(28.dp)) { hamburger() }
                }
                Text("Estudar ${plan.subject.name}", Modifier.weight(1f).semantics { heading() }, color = colors.text, textAlign = TextAlign.Center,
                    fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val done = plan.sessions.count { it.finished }
                Text("$done/${plan.sessions.size}", Modifier.semantics { contentDescription = "$done de ${plan.sessions.size} sessões concluídas" },
                    color = Color(0xFF22A559), fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 18.sp)
                Box(Modifier.size(44.dp).profileAction { open(Sheet.Menu) }.semantics { contentDescription = "Configurações do plano" }, contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(24.dp)) {
                        repeat(3) { i ->
                            val y = size.height * (.14f + i * .36f)
                            drawPath(Path().apply {
                                moveTo(size.width * .5f, y - 4.dp.toPx()); lineTo(size.width * .66f, y)
                                lineTo(size.width * .5f, y + 4.dp.toPx()); lineTo(size.width * .34f, y); close()
                            }, colors.text)
                        }
                    }
                }
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val viewport = with(androidx.compose.ui.platform.LocalDensity.current) { maxHeight.toPx() }
                Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                    PlanRoads(plan, player, scroll, viewport, birth, birthAt, onBorn, onStep = ::step, paused = practicing) { road, modifier ->
                        SessionCard(plan, road, sessionColor(road), modifier, onBook = { open(Sheet.Materials) })
                    }
                    Spacer(Modifier.height(72.dp))
                }
                Box(Modifier.align(Alignment.BottomEnd).padding(bottom = 10.dp).size(54.dp).enter(6, plan.id)
                    .paperPanel(if (colors.isDark) Color(0xFF26222F) else Color.White, if (colors.isDark) Color(0xFF3B3548) else Color(0xFFE6DDC9),
                        colors.soft, Color.Transparent, colors.line, RoundedCornerShape(6.dp, 18.dp, 6.dp, 16.dp), 10.dp, 16.dp, 4.dp)
                    .profileAction(onClick = actions.edit).semantics { contentDescription = "Editar plano" }, contentAlignment = Alignment.Center) {
                    Image(painterResource(R.drawable.art_icon_pen), null, Modifier.size(28.dp))
                }
            }
            val next = session.next
            PaperButton(
                when {
                    next != null && session.progress == 0 -> "Começar o plano"
                    next != null -> "Continuar: ${stepName(next, plan.subjectId)}"
                    index < plan.sessions.lastIndex -> "Próxima sessão"
                    else -> "Criar novo plano"
                },
                {
                    when {
                        next != null -> step(index, next)
                        index < plan.sessions.lastIndex -> { player?.play("plan-next", PlanSounds::next); scope.launch { scroll.animateScrollTo(((index + 1) * perRoad).toInt()) } }
                        else -> actions.newPlan()
                    }
                },
                Modifier.fillMaxWidth().padding(top = 6.dp).enter(2, plan.id), style = PaperButtonStyle.Accent,
            )
        }
        PaperBurst(burst, Modifier.fillMaxSize())
        if (readingMaterial) Dialog(onDismissRequest = { readingMaterial = false }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            MaterialScreen(plan.materials, actions.ask, onClose = { readingMaterial = false }, onQuestions = actions.material, onText = actions.materialText, wait = actions.aiWait,
                onTopics = { readingMaterial = false; actions.edit() })
        }
        if (practicing) Dialog(onDismissRequest = { practicing = false }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            val current = PlanStep.valueOf(chosenStep)
            val road = chosenRoad.coerceIn(0, plan.sessions.lastIndex)
            val receipt = "plan:${plan.id}:${plan.sessions[road].eventId}:${current.name}"
            val earned = remember(receipt) { actions.earned(receipt) }
            var attempt by remember(receipt) { mutableIntStateOf(0) }
            val grader = actions.ask?.let { send -> olenaGrader(send) }
            val done: (Int) -> Unit = { xp ->
                practicing = false
                actions.reward(receipt, xp, current)
                if (!plan.sessions[road].isDone(current)) finish(current)
            }
            // Com a IA já usada hoje, a escrita vira verdadeiro ou falso: sem caderno nem foto.
            val noAi = remember(receipt) { actions.aiWait() > 0 }
            androidx.compose.runtime.key(attempt) {
                if (current == PlanStep.Exam) {
                    val items = remember(receipt, lessons) { Mock.items(plans.firstOrNull { it.id == plan.id } ?: plan, lessons) }
                    val topics = plan.topics.ifEmpty { plan.materials.map { it.name.substringBeforeLast('.') } }
                    val circles = plan.sessions.sumOf { road -> road.steps.count { road.isDone(it) } }
                    SimuladoScreen(items, topics.joinToString(", "), plan.subject.name, plan.subject.id, "$circles de ${plan.sessions.sumOf { it.steps.size } - 1} círculos concluídos",
                        player, onClose = { practicing = false }, onAnswer = actions.answered, onFinished = { percent -> done(planXp(current, percent)) })
                } else if (current == PlanStep.Write && plan.subjectId == "chess") ChessScreen(
                    lessonsFor(road, current).joinToString(" e ") { it.topic }.ifBlank { plan.subject.name }, player, onClose = { practicing = false }, onFinished = done,
                    onRetry = { attempt++ }, earned = earned,
                ) else if (noAi && current == PlanStep.Write) PracticeScreen(
                    lessonsFor(road, current).takeLast(2), PlanStep.Write, player, onClose = { practicing = false }, onFinished = done,
                    onRetry = { attempt++ }, earned = earned,
                ) else if (current == PlanStep.Write) WriteScreen(lessonsFor(road, current), player, onClose = { practicing = false }, onFinished = done, onRetry = { attempt++ }, earned = earned, grader = grader)
                else PracticeScreen(
                    lessonsFor(road, current), current, player, onClose = { practicing = false },
                    pool = lessons.values.toList(), misses = plans.filter { it.subjectId == plan.subjectId }.flatMap { it.misses },
                    onAnswer = actions.answered, onFinished = done, onRetry = { attempt++ }, earned = earned,
                    seen = plans.filter { it.subjectId == plan.subjectId }.flatMap { it.seen }.toSet(), onRight = actions.right,
                    levels = plan.levels, hidden = plan.reported.toSet(), onReport = actions.report,
                    onSend = { draft -> suggestions?.send(draft) ?: olenastudy.app.data.auth.AccountResult.Err(olenastudy.app.data.auth.AccountFailure.NotConfigured) },
                )
            }
        }

        val shown = Sheet.valueOf(sheet)
        SheetHost(shown, ::shut) { current ->
            when (current) {
                Sheet.Plans -> {
                    SheetTitle(if (name.isBlank()) "Seus planos" else "Planos de ${name.trim().substringBefore(' ')}")
                    plans.forEach { other ->
                        val day = other.examDate?.let { PlanRules.dayLabel(LocalDate.now(), LocalDate.parse(it)) } ?: "Sem data de prova"
                        PlanChoice(
                            "${if (other.exam != null) "Prova de" else "Estudar"} ${other.subject.name} · $day",
                            Modifier.fillMaxWidth(), selected = other.id == plan.id, leading = { SubjectTile(other.subjectId, 36.dp) },
                        ) { sheet = Sheet.None.name; player?.play("plan-select", PlanSounds::select); onSelect(other.id) }
                        Spacer(Modifier.height(10.dp))
                    }
                    PaperButton("+ Criar novo plano", { sheet = Sheet.None.name; actions.newPlan() }, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
                }
                Sheet.Menu -> MenuSheet(colors.isDark, listOf(
                    MenuItem("Criar novo plano", MenuGlyph.Add) { sheet = Sheet.None.name; actions.newPlan() },
                    MenuItem("Editar plano", MenuGlyph.Edit) { sheet = Sheet.None.name; actions.edit() },
                    MenuItem("Adicionar material", MenuGlyph.Material) { open(Sheet.Add) },
                    MenuItem("Compartilhar plano", MenuGlyph.Share) { sheet = Sheet.None.name; share(context, "Meu plano de estudos", planText(plan)) },
                    MenuItem("Dar feedback", MenuGlyph.Feedback) { sheet = Sheet.None.name; share(context, "Feedback sobre o plano de estudos", "Sobre o plano de estudos do OlenaStudy: ") },
                    MenuItem("Excluir plano", MenuGlyph.Delete) { open(Sheet.Delete) },
                ))
                Sheet.Materials -> {
                    SheetTitle("Seu material")
                    if (plan.materials.isEmpty()) SheetText("Nada por aqui ainda. Guarde fotos, PDFs ou anotações deste plano.")
                    plan.materials.forEach { material ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PlanChoice(material.name, Modifier.weight(1f), leading = { Image(painterResource(R.drawable.art_onb_writing), null, Modifier.size(30.dp)) }) {
                                view(context, material.uri)
                            }
                            Box(Modifier.size(48.dp).profileAction { actions.removeMaterial(material.uri) }
                                .semantics { contentDescription = "Remover ${material.name}" }, contentAlignment = Alignment.Center) {
                                Image(painterResource(R.drawable.art_close), null, Modifier.size(26.dp))
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    if (plan.materials.isNotEmpty()) {
                        if (plan.questions.isNotEmpty()) SheetText("${plan.questions.size} perguntas do seu material já estão nas práticas.")
                        PaperButton("Criar perguntas do material", { sheet = Sheet.None.name; readingMaterial = true }, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet)
                        Spacer(Modifier.height(10.dp))
                    }
                    if (plan.materials.size < PlanRules.MAX_MATERIALS) PaperButton("Adicionar material", { open(Sheet.Add) },
                        Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
                }
                Sheet.Add -> MaterialSources(pickers) { sheet = Sheet.None.name }
                Sheet.Step -> {
                    val current = PlanStep.valueOf(chosenStep)
                    val chosen = plan.sessions[chosenRoad.coerceIn(0, plan.sessions.lastIndex)]
                    val done = chosen.isDone(current)
                    val ahead = chosenRoad > plan.currentIndex
                    val locked = !done && (ahead || current != chosen.next)
                    SheetTitle(stepName(current, plan.subjectId))
                    SheetText(stepHelp(current, plan.subjectId))
                    Spacer(Modifier.height(14.dp))
                    if (locked) SheetText(if (ahead) "Termine a estrada ${plan.currentIndex + 1} para liberar esta." else "Termine a etapa anterior para liberar esta.")
                    else {
                        val practice = actions.practice
                        if (current == PlanStep.Practice && practice != null) PaperButton("Praticar na ilha de ${plan.subject.name}", practice, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet)
                        Spacer(Modifier.height(10.dp))
                        if (done) SheetText("Etapa concluída.")
                        else PaperButton("Marcar como feito", { finish(current) }, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
                    }
                }
                Sheet.Delete -> {
                    SheetTitle("Excluir plano?")
                    SheetText("As sessões saem da sua agenda. Seus arquivos continuam no aparelho.")
                    Spacer(Modifier.height(14.dp))
                    PaperButton("Excluir", { remove() }, Modifier.fillMaxWidth(), style = PaperButtonStyle.Primary)
                    Spacer(Modifier.height(10.dp))
                    PaperButton("Cancelar", ::shut, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet)
                }
                Sheet.None -> Unit
            }
        }
    }
}

private fun planText(plan: StudyPlan): String = buildString {
    append("Meu plano de ${plan.subject.name} no OlenaStudy\n")
    val today = LocalDate.now()
    plan.sessions.forEachIndexed { index, session ->
        append("\nEstrada ${index + 1}: ${session.title}")
    }
}

private fun share(context: Context, subject: String, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, subject).putExtra(Intent.EXTRA_TEXT, text)
    runCatching { context.startActivity(Intent.createChooser(send, subject)) }
}

private fun view(context: Context, uri: String) {
    val open = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    runCatching { context.startActivity(open) }
}

@Composable
internal fun SessionCard(plan: StudyPlan, index: Int, color: Color, modifier: Modifier, onBook: () -> Unit) {
    val session = plan.sessions[index]
    val colors = OlenaTheme.colors
    val ink = colors.text
    Column(
        modifier.fillMaxWidth().padding(bottom = 5.dp)
            .paperPanel(lerp(color, colors.page, if (colors.isDark) .7f else .82f), lerp(color, Color.Black, .35f), lerp(color, colors.page, .5f),
                Color.Transparent, lerp(color, colors.page, .5f), RoundedCornerShape(12.dp, 26.dp, 12.dp, 22.dp), 14.dp, 26.dp, 5.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Estrada ${index + 1}", color = colors.muted,
                    fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(session.title, color = ink, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 19.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.size(44.dp).profileAction(onClick = onBook).semantics { contentDescription = "Material do plano" }, contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.art_onb_book), null, Modifier.size(32.dp))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            session.steps.forEach { step ->
                val fill by animateFloatAsState(if (session.isDone(step)) 1f else 0f, tween(600), label = "segment")
                Canvas(Modifier.weight(1f).height(8.dp)) {
                    drawRect(lerp(color, colors.page, .45f))
                    drawRect(lerp(color, Color.White, .2f), size = Size(size.width * fill, size.height))
                }
            }
        }
    }
}

/** As folhas abrem por cima do app inteiro (com o menu de baixo), numa janela própria que dura a saída. */
@Composable
private fun SheetHost(shown: Sheet, onDismiss: () -> Unit, content: @Composable ColumnScope.(Sheet) -> Unit) {
    var last by remember { mutableStateOf(Sheet.None) }
    var mounted by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(shown) {
        if (shown != Sheet.None) { last = shown; mounted = true; visible = true }
        else if (mounted) { visible = false; kotlinx.coroutines.delay(240); mounted = false }
    }
    if (!mounted) return
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        BottomSheet(visible, onDismiss) { content(if (shown == Sheet.None) last else shown) }
    }
}

private fun DrawScope.hamburger() {
    val u = size.width / 28f
    listOf(Triple(5f, Color(0xFF7C3AED), 26f), Triple(12.5f, Color(0xFFE11D74), 22f), Triple(20f, Color(0xFFF5AC0B), 26f)).forEach { (y, color, end) ->
        drawPath(Path().apply {
            moveTo(2f * u, y * u); lineTo(end * u, (y - 1f) * u); lineTo((end - .8f) * u, (y + 3.4f) * u); lineTo(3f * u, (y + 4f) * u); close()
        }, color)
    }
}

@Composable
private fun SheetTitle(text: String) {
    Text(text, Modifier.fillMaxWidth().padding(bottom = 12.dp).semantics { heading() }, color = OlenaTheme.colors.text, textAlign = TextAlign.Center,
        fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 20.sp)
}

@Composable
private fun SheetText(text: String) {
    Text(text, Modifier.fillMaxWidth().padding(bottom = 10.dp), color = OlenaTheme.colors.muted, textAlign = TextAlign.Center,
        fontFamily = ManropeFamily, fontSize = 15.sp, lineHeight = 22.sp)
}

private enum class MenuGlyph(val color: Color) {
    Add(Color(0xFF22A559)), Edit(Color(0xFF7C3AED)), Material(Color(0xFF2563EB)),
    Share(Color(0xFFEA580C)), Feedback(Color(0xFFE11D74)), Delete(Color(0xFFDC2626)),
}

private class MenuItem(val label: String, val glyph: MenuGlyph, val action: () -> Unit)

@Composable
private fun MenuSheet(dark: Boolean, items: List<MenuItem>) {
    SheetTitle("Configurações")
    items.forEachIndexed { index, item ->
        Row(Modifier.fillMaxWidth().enter(index).profileAction(onClick = item.action).padding(vertical = 13.dp, horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(30.dp)) { menuGlyph(item.glyph, if (dark) lerp(item.glyph.color, Color.White, .18f) else item.glyph.color) }
            Spacer(Modifier.width(18.dp))
            Text(item.label, color = OlenaTheme.colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
        }
    }
}

/** Recortes próprios do menu, em duas faces de papel. */
private fun DrawScope.menuGlyph(glyph: MenuGlyph, color: Color) {
    val u = size.width / 30f
    fun shape(tint: Color, vararg p: Float) = drawPath(Path().apply {
        moveTo(p[0] * u, p[1] * u)
        for (i in 2 until p.size step 2) lineTo(p[i] * u, p[i + 1] * u)
        close()
    }, tint)
    val light = lerp(color, Color.White, .45f)
    val deep = lerp(color, Color.Black, .3f)
    when (glyph) {
        MenuGlyph.Add -> {
            shape(color, 11f, 3f, 19f, 2f, 19f, 11f, 28f, 11f, 27f, 19f, 19f, 19f, 19f, 28f, 11f, 27f, 11f, 19f, 2f, 19f, 3f, 11f, 11f, 11f)
            shape(light, 11f, 3f, 19f, 2f, 15f, 15f, 11f, 11f)
        }
        MenuGlyph.Edit -> {
            shape(color, 20f, 3f, 27f, 10f, 12f, 25f, 5f, 18f)
            shape(light, 20f, 3f, 23.5f, 6.5f, 8.5f, 21.5f, 5f, 18f)
            shape(deep, 5f, 18f, 12f, 25f, 2f, 28f)
        }
        MenuGlyph.Material -> {
            shape(color, 5f, 2f, 18f, 2f, 24f, 8f, 24f, 18f, 17f, 18f, 17f, 28f, 5f, 28f)
            shape(light, 18f, 2f, 24f, 8f, 18f, 8f)
            shape(light, 9f, 11f, 19f, 11f, 19f, 14f, 9f, 14f)
            shape(deep, 21f, 19f, 25f, 19f, 25f, 22f, 28f, 22f, 28f, 26f, 25f, 26f, 25f, 29f, 21f, 29f, 21f, 26f, 18f, 26f, 18f, 22f, 21f, 22f)
        }
        MenuGlyph.Share -> {
            shape(color, 4f, 13f, 10f, 13f, 10f, 23f, 20f, 23f, 20f, 13f, 26f, 13f, 25f, 28f, 5f, 28f)
            shape(deep, 13f, 8f, 17f, 8f, 17f, 19f, 13f, 19f)
            shape(light, 15f, 1f, 23f, 10f, 7f, 10f)
        }
        MenuGlyph.Feedback -> {
            shape(color, 3f, 5f, 26f, 3f, 28f, 20f, 14f, 21f, 7f, 28f, 8f, 21f, 4f, 20f)
            shape(light, 3f, 5f, 26f, 3f, 4f, 13f)
            shape(Color.White, 8f, 10f, 22f, 9f, 22f, 12f, 8f, 13f); shape(Color.White, 8f, 15f, 18f, 14.5f, 18f, 17f, 8f, 18f)
        }
        MenuGlyph.Delete -> {
            shape(color, 6f, 10f, 24f, 10f, 22f, 28f, 8f, 28f)
            shape(light, 3f, 6f, 27f, 5f, 27f, 9f, 3f, 10f)
            shape(deep, 11f, 2f, 19f, 2f, 20f, 6f, 10f, 6f)
            shape(Color.White, 11f, 14f, 13.5f, 14f, 14f, 24f, 11.5f, 24f); shape(Color.White, 17f, 14f, 19.5f, 14f, 18.5f, 24f, 16f, 24f)
        }
    }
}
