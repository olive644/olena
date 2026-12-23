package olenastudy.app.ui.plan

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.heading
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import olenastudy.app.R
import olenastudy.app.domain.plan.PlanMaterial
import olenastudy.app.domain.plan.PlanRules
import olenastudy.app.domain.plan.PlanSubjects
import olenastudy.app.domain.plan.PlanTopics
import olenastudy.app.domain.plan.StudyPlan
import olenastudy.app.sound.CuePlayer
import olenastudy.app.sound.PlanSounds
import olenastudy.app.sound.rememberCuePlayer
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.components.paperPanel
import olenastudy.app.ui.screens.PaperLine
import olenastudy.app.ui.screens.profileAction

private val PtBr = Locale("pt", "BR")
private val ShortDate = DateTimeFormatter.ofPattern("EEE, d 'de' MMM", PtBr)
internal val Exams = listOf("ENEM", "Vestibular", "Prova da escola", "Concurso")
private const val Steps = 8
internal const val StepSubject = 0
internal const val StepExam = 1
internal const val StepDate = 2
internal const val StepIntro = 3
internal const val StepTopics = 4
internal const val StepLevels = 5
internal const val StepSessions = 6
internal const val StepBuilding = 7
/** Com anexo, a leitura e as perguntas vêm antes da montagem. */
internal const val StepMaterial = 8

/** As respostas do assistente, guardadas enquanto ele está aberto. */
internal data class PlanDraft(
    val subject: String = "",
    val exam: String? = null,
    val date: String? = null,
    val topics: List<String> = emptyList(),
    val materials: List<PlanMaterial> = emptyList(),
    val count: Int = 3,
    val levels: Map<String, Int> = emptyMap(),
) {
    fun saved(): ArrayList<String> = ArrayList<String>().apply {
        add(subject); add(exam.orEmpty()); add(date.orEmpty()); add(count.toString()); add(topics.size.toString())
        addAll(topics); topics.forEach { add(levels[it]?.toString().orEmpty()) }; materials.forEach { add(it.uri); add(it.name) }
    }

    /** Trocar de prova troca a lista de tópicos: os escolhidos antes saem. */
    fun withExam(value: String?) = copy(exam = value, topics = if (value == exam) topics else emptyList())
    fun toggled(topic: String) = copy(topics = if (topic in topics) topics - topic else (topics + topic).take(PlanRules.MAX_TOPICS))

    companion object {
        fun restore(values: List<String>): PlanDraft {
            val topics = values[4].toInt()
            return PlanDraft(values[0], values[1].ifEmpty { null }, values[2].ifEmpty { null }, values.subList(5, 5 + topics),
                values.drop(5 + topics * 2).chunked(2).map { PlanMaterial(it[0], it[1]) }, values[3].toInt(),
                (0 until topics).mapNotNull { at -> values[5 + topics + at].toIntOrNull()?.let { values[5 + at] to it } }.toMap())
        }

        fun of(plan: StudyPlan) = PlanDraft(plan.subjectId, plan.exam, plan.examDate, plan.topics, plan.materials, plan.sessions.size, plan.levels)
    }
}

/** Guarda o direito de reabrir o arquivo depois; o app nunca lê o conteúdo. */
internal fun keepMaterial(context: Context, uri: Uri): PlanMaterial {
    runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    val name = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    }.getOrNull()
    return PlanMaterial(uri.toString(), name?.take(80) ?: "Arquivo")
}

internal val MaterialTypes = arrayOf("image/*", "application/pdf", "text/plain")

/**
 * O assistente do plano de estudos, em tela cheia: matéria, prova, data, tópicos, sessões e a montagem.
 * [onFinish] recebe as respostas depois da animação de montagem.
 */
@Composable
internal fun PlanFlow(
    initial: StudyPlan?, onClose: () -> Unit, ask: OlenaAsk? = null, aiWait: () -> Long = { 0L },
    onFinish: (PlanDraft, List<olenastudy.app.domain.plan.MaterialQuestion>, String) -> Unit,
) {
    var readText by remember { mutableStateOf("") }
    var made by remember { mutableStateOf(listOf<olenastudy.app.domain.plan.MaterialQuestion>()) }
    var saved by rememberSaveable { mutableStateOf((initial?.let(PlanDraft::of) ?: PlanDraft()).saved()) }
    var step by rememberSaveable { mutableIntStateOf(StepSubject) }
    val draft = PlanDraft.restore(saved)
    val player = rememberCuePlayer()
    val reduce = LocalReduceMotion.current
    val reveal = remember { Animatable(if (reduce) 1f else 0f) }
    val context = LocalContext.current
    val pickers = rememberMaterialPickers { uri ->
        val current = PlanDraft.restore(saved)
        saved = current.copy(materials = (current.materials + keepMaterial(context, uri)).distinctBy { it.uri }.take(PlanRules.MAX_MATERIALS)).saved()
        player.play("plan-select", PlanSounds::select)
    }
    LaunchedEffect(Unit) { if (!reduce) reveal.animateTo(1f, tween(620, easing = FastOutSlowInEasing)) }
    fun go(to: Int, change: PlanDraft = draft) {
        saved = change.saved()
        if (to > step) player.play("plan-next", PlanSounds::next) else player.play("plan-back", PlanSounds::back)
        step = to
    }
    fun back() { if (step == StepSubject) onClose() else go(when {
        step == StepBuilding || step == StepMaterial -> StepSessions
        step == StepSessions && draft.topics.isEmpty() -> StepTopics
        step == StepDate && !PlanSubjects.of(draft.subject).exam -> StepSubject
        else -> step - 1
    }) }

    Dialog(onDismissRequest = ::back, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        BackHandler { back() }
        val page = OlenaTheme.colors.page
        // Abre em um círculo que cresce de baixo, de onde a Olena saltou.
        Box(Modifier.fillMaxSize().drawWithContent {
            val t = reveal.value
            if (t >= 1f) drawContent() else {
                val origin = Offset(size.width * .68f, size.height * .78f)
                val radius = hypot(size.width, size.height) * t
                drawCircle(Color(0xFF7C3AED), radius * 1.12f, origin)
                clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(origin, radius * .94f)) }) { this@drawWithContent.drawContent() }
            }
        }.background(page)) {
            // 0 sem modal, 1 mais tópicos, 2 adicionar material. [last] segura o conteúdo enquanto o modal desce.
            var modal by rememberSaveable { mutableIntStateOf(0) }
            var last by rememberSaveable { mutableIntStateOf(1) }
            val soften by animateDpAsState(if (modal != 0) 12.dp else 0.dp, tween(if (reduce) 0 else 260), label = "blur")
            Column(Modifier.fillMaxSize().blur(soften).statusBarsPadding().navigationBarsPadding().imePadding()) {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    PlanTopBar(
                        if (step == StepIntro || step == StepBuilding || step == StepMaterial) null else (step + 1f) / Steps,
                        if (step == StepBuilding) null else ::back,
                        onClose,
                    )
                }
                if (step == StepMaterial) MaterialScreen(
                    draft.materials, ask, onClose = ::back, onQuestions = { made = it }, onText = { readText = it }, wait = aiWait, onTopics = { go(StepTopics) },
                    modifier = Modifier.weight(1f), onContinue = { go(StepBuilding) },
                )
                else PlanFlowPage(
                    step, draft, player, Modifier.weight(1f),
                    onAttach = { player.play("plan-sheet", PlanSounds::sheet); last = 2; modal = 2 },
                    onMore = { player.play("plan-sheet", PlanSounds::sheet); last = 1; modal = 1 },
                    onSound = { key, render -> player.play(key, render) },
                    onDraft = { saved = it.saved() },
                    onStep = { to, change -> go(to, change) },
                    onBuilt = { player.play("plan-reveal", PlanSounds::reveal); onFinish(draft, made, readText) },
                )
            }
            val shut = { player.play("plan-back", PlanSounds::back); modal = 0 }
            BottomSheet(modal != 0 && step == StepTopics, shut, scroll = false) {
                if (last == 2) MaterialSources(pickers) { modal = 0 }
                else MoreTopics(draft, player, { saved = it.saved() }, shut)
            }
        }
    }
}

/** O miolo de cada passo, separado do diálogo para as prévias. */
@Composable
internal fun PlanFlowPage(
    step: Int,
    draft: PlanDraft,
    player: CuePlayer?,
    modifier: Modifier = Modifier,
    onAttach: () -> Unit = {},
    onMore: () -> Unit = {},
    onDraft: (PlanDraft) -> Unit = {},
    onStep: (Int, PlanDraft) -> Unit = { _, _ -> },
    onBuilt: () -> Unit = {},
    onSound: (String, () -> ShortArray) -> Unit = { _, _ -> },
) {
    val reduce = LocalReduceMotion.current
    AnimatedContent(
        step, modifier.fillMaxWidth(),
        transitionSpec = {
            val side = if (targetState > initialState) 1 else -1
            if (reduce) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            else slideInHorizontally(tween(360, easing = FastOutSlowInEasing)) { side * it } + fadeIn(tween(360)) togetherWith
                slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { -side * it / 3 } + fadeOut(tween(200))
        },
        label = "plan-step",
    ) { current ->
        val subject = PlanSubjects.of(draft.subject)
        // A apresentação ocupa a largura toda: a Olena entra pelas bordas da tela.
        if (current == StepBuilding) PlanBuilding(draft, onBuilt, onSound = onSound)
        else if (current == StepIntro) IntroStep(olenastudy.app.domain.plan.PlanTopics.suggested(draft.subject, draft.exam).flatten()) { onStep(StepTopics, draft) }
        else Box(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            when (current) {
                StepSubject -> SubjectStep(draft, player) { id ->
                    val next = if (id == draft.subject) draft else draft.copy(subject = id, topics = emptyList())
                    // Matéria sem prova pula a pergunta da prova.
                    if (PlanSubjects.of(id).exam) onStep(StepExam, next) else onStep(StepDate, next.withExam(null))
                }
                StepExam -> Page(footer = {
                    PaperButton("Pular", { onStep(StepDate, draft.withExam(null)) }, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet)
                }) {
                    OlenaBubble("Qual é a sua prova?", R.drawable.art_olena_discovery_balance)
                    Spacer(Modifier.height(14.dp))
                    Exams.forEachIndexed { index, exam ->
                        PlanChoice(exam, Modifier.enter(index + 1).padding(bottom = 4.dp), selected = draft.exam == exam, leading = { ExamIcon(exam) }) {
                            onStep(StepDate, draft.withExam(exam))
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
                StepDate -> DateStep(subject.name, draft, player) { date ->
                    onStep(StepIntro, draft.copy(date = date?.toString(), count = PlanRules.suggestedCount(LocalDate.now(), date, draft.topics.size)))
                }
                StepTopics -> TopicsStep(draft, player, onAttach, onMore, onDraft) { onStep(if (draft.topics.isEmpty()) StepSessions else StepLevels, draft.copy(topics = PlanTopics.ordered(draft.subject, draft.exam, draft.topics)).let { it.copy(count = PlanRules.suggestedCount(LocalDate.now(), it.date?.let(LocalDate::parse), it.topics.size)) }) }
                StepLevels -> LevelStep(draft, onSound, onDraft) { onStep(StepSessions, it) }
                StepSessions -> SessionsStep(draft, player, onDraft) { onStep(if (draft.materials.isEmpty()) StepBuilding else StepMaterial, draft) }
                else -> Unit
            }
        }
        if (current == StepIntro) LaunchedEffect(Unit) { player?.play("plan-sheet", PlanSounds::sheet) }
    }
}

/** Conteúdo que rola, com um rodapé fixo. */
@Composable
private fun Page(footer: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 12.dp), content = content)
        if (footer != null) Box(Modifier.fillMaxWidth().padding(bottom = 14.dp, top = 6.dp)) { footer() }
    }
}

@Composable
private fun SubjectStep(draft: PlanDraft, player: CuePlayer?, onPick: (String) -> Unit) {
    var picked by remember { mutableStateOf(draft.subject) }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    fun pick(id: String) {
        if (busy) return
        busy = true; picked = id
        player?.play("plan-select", PlanSounds::select)
        scope.launch { delay(230); onPick(id); busy = false }
    }
    Page {
        OlenaBubble("Para o que você está estudando?", R.drawable.art_olena_widget_welcome)
        if (draft.subject.isNotEmpty()) {
            PlanTitle("Sua matéria")
            PlanChoice(PlanSubjects.of(draft.subject).name, selected = true, leading = { SubjectTile(draft.subject) }) { pick(draft.subject) }
        }
        PlanTitle("Matérias")
        PlanSubjects.all.filterNot { it.id == draft.subject }.forEachIndexed { index, subject ->
            PlanChoice(subject.name, Modifier.enter(index + 1), selected = picked == subject.id, leading = { SubjectTile(subject.id) }) { pick(subject.id) }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun DateStep(subject: String, draft: PlanDraft, player: CuePlayer?, onPick: (LocalDate?) -> Unit) {
    val today = remember { LocalDate.now() }
    var calendar by rememberSaveable { mutableStateOf(false) }
    Page(footer = {
        PaperButton("Sem data, só quero aprender", { onPick(null) }, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet)
    }) {
        OlenaBubble(if (PlanSubjects.of(draft.subject).exam) "Quando é a sua prova de $subject?" else "Quando você quer terminar de estudar $subject?", R.drawable.art_olena_discovery_balance)
        Spacer(Modifier.height(16.dp))
        if (!calendar) {
            listOf("Hoje", "Amanhã", "Em 2 dias", "Em 3 dias").forEachIndexed { days, label ->
                val date = today.plusDays(days.toLong())
                PlanChoice(label, Modifier.enter(days + 1), detail = date.format(ShortDate), selected = draft.date == date.toString()) { onPick(date) }
                Spacer(Modifier.height(10.dp))
            }
            PlanChoice("Escolher data", Modifier.enter(5), detail = draft.date?.let { LocalDate.parse(it).format(ShortDate) },
                leading = { Image(painterResource(R.drawable.art_onb_calendar), null, Modifier.size(32.dp)) }) {
                player?.play("plan-sheet", PlanSounds::sheet); calendar = true
            }
        } else PaperCalendar(today, draft.date?.let(LocalDate::parse), Modifier.enter(0)) { onPick(it) }
    }
}

/** Um mês em papel; só dias de hoje em diante. */
@Composable
private fun PaperCalendar(today: LocalDate, chosen: LocalDate?, modifier: Modifier, onPick: (LocalDate) -> Unit) {
    val colors = OlenaTheme.colors
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val month = YearMonth.from(today).plusMonths(offset.toLong())
    val line = if (colors.isDark) Color(0xFF35313E) else Color(0xFFE6DDC9)
    Column(
        modifier.fillMaxWidth().paperPanel(if (colors.isDark) Color(0xFF201D26) else Color.White, line, colors.soft, Color.Transparent, line,
            RoundedCornerShape(10.dp, 24.dp, 10.dp, 20.dp), 16.dp, 24.dp, 4.dp).padding(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).profileAction(enabled = offset > 0) { offset-- }.semantics { contentDescription = "Mês anterior" }, contentAlignment = Alignment.Center) {
                if (offset > 0) Image(painterResource(R.drawable.ic_paper_arrow), null, Modifier.size(22.dp).graphicsLayer { scaleX = -1f })
            }
            Text(month.format(DateTimeFormatter.ofPattern("MMMM 'de' yyyy", PtBr)).replaceFirstChar { it.uppercase() }, Modifier.weight(1f),
                textAlign = TextAlign.Center, color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 16.sp)
            Box(Modifier.size(44.dp).profileAction(enabled = offset < 24) { offset++ }.semantics { contentDescription = "Próximo mês" }, contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.ic_paper_arrow), null, Modifier.size(22.dp))
            }
        }
        val lead = month.atDay(1).dayOfWeek.value % 7
        Row { listOf("D", "S", "T", "Q", "Q", "S", "S").forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, color = colors.muted, fontWeight = FontWeight.Bold, fontSize = 12.sp) } }
        (0 until (lead + month.lengthOfMonth() + 6) / 7).forEach { week ->
            Row {
                repeat(7) { weekday ->
                    val day = week * 7 + weekday - lead + 1
                    val date = if (day in 1..month.lengthOfMonth()) month.atDay(day) else null
                    val open = date != null && !date.isBefore(today)
                    Box(
                        Modifier.weight(1f).height(42.dp).then(
                            if (open) Modifier.profileAction { onPick(date!!) }.semantics { contentDescription = date!!.format(ShortDate) } else Modifier,
                        ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (date != null) Box(
                            Modifier.size(34.dp).then(if (date == chosen) Modifier.background(Color(0xFF7C3AED), RoundedCornerShape(6.dp, 14.dp, 6.dp, 12.dp)) else Modifier),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(day.toString(), color = if (date == chosen) Color.White else if (open) colors.text else colors.muted.copy(alpha = .4f),
                                fontFamily = ManropeFamily, fontWeight = if (date == today) FontWeight.Black else FontWeight.SemiBold, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}

/**
 * A apresentação: as folhas sobem de dentro do botão "Continuar", os tópicos flutuam e a Olena espia ora pela
 * borda esquerda, ora pela direita.
 */
@Composable
private fun IntroStep(topics: List<String>, onContinue: () -> Unit) {
    val colors = OlenaTheme.colors
    val still = LocalReduceMotion.current || LocalInspectionMode.current
    val open = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { if (!still) { delay(260); open.animateTo(1f, spring(dampingRatio = .58f, stiffness = 70f)) } }
    // A Olena sobe de trás das folhas, olha para os lados e de vez em quando se esconde de novo.
    val cycle = if (still) .4f else {
        val value by rememberInfiniteTransition(label = "peek").animateFloat(0f, 1f, infiniteRepeatable(tween(4600, easing = LinearEasing)), label = "hide")
        value
    }
    val clock = if (still) 0f else {
        val value by rememberInfiniteTransition(label = "bob").animateFloat(0f, 6.2832f, infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "float")
        value
    }
    Column(Modifier.fillMaxSize()) {
        Spacer(Modifier.weight(.5f))
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 10.dp)) {
            PaperLine("Vamos personalizar", colors.text, if (colors.isDark) Color(0xFF746A7D) else Color(0xFFBDB3A2), 32.dp, Modifier.fillMaxWidth().enter(1))
            Spacer(Modifier.height(4.dp))
            PaperLine("seu plano", Color(0xFFFACC15), Color(0xFFB45309), 40.dp, Modifier.fillMaxWidth().enter(2))
            Spacer(Modifier.height(10.dp))
            Text("Escolha o que quer aprender e guarde suas anotações junto do plano.", Modifier.fillMaxWidth().enter(3),
                color = colors.muted, textAlign = TextAlign.Center, fontFamily = ManropeFamily, fontSize = 15.sp, lineHeight = 22.sp)
        }
        // O que passa da borda de baixo é cortado na linha do botão: as folhas saem de dentro dele.
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds(), contentAlignment = Alignment.BottomCenter) {
            val t = open.value
            val rise = (1f - t) * 220f
            // Desenhada antes das folhas: o que fica atrás delas some.
            val duck = if (cycle > .84f) sin((cycle - .84f) / .16f * 3.1416f) else 0f
            Image(painterResource(R.drawable.art_olena_discovery_peeking), null,
                Modifier.offset(y = (-102).dp).size(164.dp).graphicsLayer {
                    translationY = (1f - t) * 240.dp.toPx() + duck * 74.dp.toPx() + sin(clock * 2f) * 4.dp.toPx()
                    rotationZ = sin(clock) * 7f
                    scaleX = 1f + duck * .06f; scaleY = 1f - duck * .08f
                })
            Sheet("Foto", Color(0xFF2563EB), Modifier.offset((-88 * t).dp, (34 + rise * 1.15f).dp).graphicsLayer { rotationZ = -13f * t })
            Sheet("Anotações", Color(0xFFE11D74), Modifier.offset((88 * t).dp, (34 + rise * 1.3f).dp).graphicsLayer { rotationZ = 13f * t }, labelAtEnd = true)
            Sheet("PDF", Color(0xFFEA580C), Modifier.offset(y = (14 + rise).dp))
            // Espalhados por cima: dois ao lado das orelhas, dois sobre as folhas de fora.
            val spots = listOf(
                Spot(Alignment.BottomStart, 8, 236, -8f), Spot(Alignment.BottomEnd, 10, 214, 7f),
                Spot(Alignment.BottomStart, 14, 40, 6f), Spot(Alignment.BottomEnd, 12, 16, -7f),
            )
            topics.take(4).forEachIndexed { index, topic ->
                val spot = spots[index]
                Box(Modifier.align(spot.place).padding(start = spot.side.dp, end = spot.side.dp, bottom = spot.bottom.dp).enter(index + 6).graphicsLayer {
                    translationY = sin(clock + index * 1.7f) * 6.dp.toPx()
                    rotationZ = spot.tilt + sin(clock + index) * 1.5f
                }.paperPanel(Color(0xFFFFF9EF), Color(0xFFC8BAA4), Color(0xFFEBD7A8), Color.Transparent, Color(0xFFE6DDC9),
                    RoundedCornerShape(5.dp, 14.dp, 5.dp, 12.dp), 8.dp, 10.dp, 3.dp).padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(topic, color = Color(0xFF292432), fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, maxLines = 1)
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
            PaperButton("Continuar", onContinue, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
        }
    }
}

private class Spot(val place: Alignment, val side: Int, val bottom: Int, val tilt: Float)

@Composable
private fun Sheet(label: String, color: Color, modifier: Modifier, labelAtEnd: Boolean = false) {
    Column(
        modifier.size(132.dp, 168.dp).paperPanel(lerp(color, Color(0xFF17151C), .72f), lerp(color, Color.Black, .7f), lerp(color, Color.White, .1f),
            Color.Transparent, lerp(color, Color.Black, .35f), RoundedCornerShape(8.dp, 24.dp, 8.dp, 20.dp), 14.dp, 26.dp, 4.dp).padding(12.dp),
    ) {
        Box(Modifier.align(if (labelAtEnd) Alignment.End else Alignment.Start).background(color, RoundedCornerShape(4.dp, 10.dp, 4.dp, 8.dp)).padding(horizontal = 8.dp, vertical = 3.dp)) {
            Text(label, color = Color.White, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 11.sp)
        }
        listOf(1f, .8f, .92f, .6f).forEach { width ->
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth(width).height(6.dp).background(Color.White.copy(alpha = .2f), RoundedCornerShape(2.dp)))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopicsStep(draft: PlanDraft, player: CuePlayer?, onAttach: () -> Unit, onMore: () -> Unit, onDraft: (PlanDraft) -> Unit, onContinue: () -> Unit) {
    val colors = OlenaTheme.colors
    val subject = PlanSubjects.of(draft.subject)
    fun toggle(topic: String) {
        player?.play("plan-tap", PlanSounds::tap)
        onDraft(draft.toggled(topic))
    }
    Page(footer = {
        PaperButton("Continuar", onContinue, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent,
            enabled = draft.topics.isNotEmpty() || draft.materials.isNotEmpty())
    }) {
        OlenaBubble("Quais tópicos de ${subject.name} você quer aprender?", R.drawable.art_olena_discoveries)
        PlanTitle("Adicione seu material de estudo")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            draft.materials.forEach { material ->
                Box(Modifier.size(104.dp).enter(0, material.uri).paperPanel(Color(0xFFFFF4DA), Color(0xFFC8BAA4), Color(0xFFEBD7A8), Color.Transparent,
                    Color(0xFFE6DDC9), RoundedCornerShape(8.dp, 20.dp, 8.dp, 16.dp), 12.dp, 22.dp, 4.dp)) {
                    Column(Modifier.fillMaxSize().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Image(painterResource(R.drawable.art_onb_writing), null, Modifier.size(34.dp))
                        Text(material.name, color = Color(0xFF292432), fontFamily = ManropeFamily, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 2,
                            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    }
                    Box(Modifier.align(Alignment.TopEnd).size(36.dp).profileAction { onDraft(draft.copy(materials = draft.materials - material)) }
                        .semantics { contentDescription = "Remover ${material.name}" }, contentAlignment = Alignment.Center) {
                        Image(painterResource(R.drawable.art_close), null, Modifier.size(20.dp))
                    }
                }
            }
            repeat((3 - draft.materials.size).coerceAtLeast(if (draft.materials.size < PlanRules.MAX_MATERIALS) 1 else 0)) { slot ->
                val edge = if (colors.isDark) Color(0xFF5A526B) else Color(0xFFCDBE9F)
                Box(Modifier.size(104.dp).enter(slot + 1).profileAction(onClick = onAttach).semantics { contentDescription = "Adicionar material" }, contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val dash = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(16f, 12f))
                        drawRoundRect(edge, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx(), pathEffect = dash),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(20.dp.toPx()))
                        val arm = 13.dp.toPx(); val thick = 5.dp.toPx()
                        drawRect(Color(0xFF7C3AED), Offset(center.x - arm, center.y - thick / 2), androidx.compose.ui.geometry.Size(arm * 2, thick))
                        drawRect(Color(0xFF7C3AED), Offset(center.x - thick / 2, center.y - arm), androidx.compose.ui.geometry.Size(thick, arm * 2))
                    }
                }
            }
        }
        PlanTitle("Ou selecione seus tópicos")
        PlanTopics.note(draft.subject, draft.exam)?.let {
            Text(it, Modifier.padding(bottom = 8.dp), color = colors.muted, fontFamily = ManropeFamily, fontSize = 13.sp, lineHeight = 18.sp)
        }
        val shown = PlanTopics.suggested(draft.subject, draft.exam)
        val levels = PlanTopics.of(draft.subject, draft.exam)
        // Os escolhidos no modal entram no nível deles.
        shown.forEachIndexed { level, first ->
            LevelTitle(level)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                (first + levels[level].filter { it in draft.topics && it !in first }).forEachIndexed { index, topic ->
                    TopicChip(topic, topic in draft.topics, Modifier.enter(index + 1)) { toggle(topic) }
                }
            }
        }
        val others = draft.topics.filterNot { topic -> levels.any { topic in it } }
        FlowRow(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TopicChip("+ Ver mais tópicos", false, Modifier.enter(1), onMore)
            others.forEach { topic -> TopicChip(topic, true, Modifier) { toggle(topic) } }
        }
    }
}

/** O modal "Adicionar o seu": mais tópicos da matéria, com busca. Tocar põe ou tira do plano. */
@Composable
internal fun ColumnScope.MoreTopics(draft: PlanDraft, player: CuePlayer?, onDraft: (PlanDraft) -> Unit, onDone: () -> Unit) {
    val colors = OlenaTheme.colors
    val subject = PlanSubjects.of(draft.subject)
    var query by rememberSaveable { mutableStateOf("") }
    val extra = PlanTopics.more(subject.id, draft.exam)
    val found = extra.map { PlanSubjects.search(it, query) }
    val line = if (colors.isDark) Color(0xFF4B4459) else Color(0xFFD8CDB9)
    Text("Mais tópicos", Modifier.fillMaxWidth().padding(bottom = 12.dp).semantics { heading() }, color = colors.text,
        textAlign = TextAlign.Center, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 20.sp)
    BasicTextField(
        query, { query = it.take(PlanRules.MAX_TOPIC_LENGTH) }, Modifier.fillMaxWidth().semantics { contentDescription = "Pesquisar tópicos" },
        singleLine = true, textStyle = TextStyle(color = colors.text, fontFamily = ManropeFamily, fontSize = 16.sp),
        cursorBrush = SolidColor(colors.violet), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        decorationBox = { field ->
            Row(Modifier.paperPanel(colors.surface, line, colors.soft, Color.Transparent, line, RoundedCornerShape(8.dp, 18.dp, 8.dp, 16.dp), 12.dp, 16.dp, 3.dp)
                .padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(20.dp)) {
                    val stroke = 3.dp.toPx()
                    drawCircle(Color(0xFF7C3AED), size.width * .32f, Offset(size.width * .42f, size.height * .42f), style = Stroke(stroke))
                    drawLine(Color(0xFF7C3AED), Offset(size.width * .66f, size.height * .66f), Offset(size.width * .94f, size.height * .94f), stroke)
                }
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Pesquisar tópicos", color = colors.muted, fontFamily = ManropeFamily, fontSize = 16.sp)
                    field()
                }
            }
        },
    )
    val full = draft.topics.size >= PlanRules.MAX_TOPICS
    Column(Modifier.fillMaxWidth().height(360.dp).verticalScroll(rememberScrollState()).padding(top = 10.dp)) {
        if (found.all { it.isEmpty() }) Text("Nenhum tópico com esse nome.", Modifier.fillMaxWidth().padding(24.dp), color = colors.muted,
            textAlign = TextAlign.Center, fontFamily = ManropeFamily, fontSize = 15.sp)
        found.forEachIndexed { level, list ->
        if (list.isNotEmpty()) LevelTitle(level)
        list.forEachIndexed { index, topic ->
            val on = topic in draft.topics
            val turn by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = .5f, stiffness = 300f), label = "check")
            Row(
                Modifier.fillMaxWidth().enter(index.coerceAtMost(7))
                    .profileAction(enabled = on || !full) { player?.play("plan-tap", PlanSounds::tap); onDraft(draft.toggled(topic)) }
                    .semantics(mergeDescendants = true) { selectedState(on) }.padding(horizontal = 6.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(topic, Modifier.weight(1f), color = if (on) Color(0xFF7C3AED) else colors.text, fontFamily = ManropeFamily,
                    fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                Spacer(Modifier.width(12.dp))
                PlusCheck(on, turn, if (full && !on) colors.muted.copy(alpha = .35f) else Color(0xFF7C3AED))
            }
        }
        }
    }
    if (full) Text("Você chegou ao máximo de ${PlanRules.MAX_TOPICS} tópicos.", Modifier.fillMaxWidth().padding(bottom = 6.dp), color = colors.muted,
        textAlign = TextAlign.Center, fontFamily = ManropeFamily, fontSize = 13.sp)
    val added = draft.topics.count { topic -> extra.any { topic in it } }
    PaperButton(if (added == 0) "Concluído" else "Concluído ($added)", onDone, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
}

@Composable
private fun LevelTitle(level: Int) {
    val color = listOf(Color(0xFF22A559), Color(0xFFEA580C), Color(0xFF7C3AED))[level]
    Row(Modifier.padding(top = 12.dp, bottom = 8.dp).semantics(mergeDescendants = true) { heading() }, verticalAlignment = Alignment.CenterVertically) {
        // Uma, duas ou três barras cheias: o nível também se lê sem a cor.
        Canvas(Modifier.size(18.dp)) {
            repeat(3) { bar ->
                val tall = size.height * (.42f + bar * .29f)
                drawRect(color.copy(alpha = if (bar <= level) 1f else .25f), Offset(bar * size.width * .37f, size.height - tall),
                    androidx.compose.ui.geometry.Size(size.width * .26f, tall))
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(PlanTopics.levels[level], color = color, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 14.sp)
    }
}

/** O mais dentro do disco de papel, que gira e vira um visto quando o tópico entra. */
@Composable
private fun PlusCheck(on: Boolean, turn: Float, color: Color) {
    Canvas(Modifier.size(30.dp).graphicsLayer { rotationZ = turn * 360f; scaleX = 1f + .12f * turn * (1f - turn) * 4f; scaleY = scaleX }) {
        val w = size.width
        val disc = Path().apply {
            moveTo(w * .5f, 0f); lineTo(w * .86f, w * .14f); lineTo(w, w * .5f); lineTo(w * .86f, w * .86f)
            lineTo(w * .5f, w); lineTo(w * .14f, w * .86f); lineTo(0f, w * .5f); lineTo(w * .14f, w * .14f); close()
        }
        if (on) {
            drawPath(disc, color)
            drawPath(Path().apply {
                moveTo(w * .24f, w * .5f); lineTo(w * .34f, w * .4f); lineTo(w * .45f, w * .51f); lineTo(w * .67f, w * .3f)
                lineTo(w * .77f, w * .4f); lineTo(w * .45f, w * .72f); close()
            }, Color(0xFFFFF9EF))
        } else {
            drawPath(disc, color.copy(alpha = color.alpha * .16f))
            drawRect(color, Offset(w * .26f, w * .45f), androidx.compose.ui.geometry.Size(w * .48f, w * .1f))
            drawRect(color, Offset(w * .45f, w * .26f), androidx.compose.ui.geometry.Size(w * .1f, w * .48f))
        }
    }
}

@Composable
private fun TopicChip(text: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = OlenaTheme.colors
    val line = if (on) Color(0xFF4B209B) else if (colors.isDark) Color(0xFF3B3548) else Color(0xFFDCD0B8)
    Box(
        modifier.paperPanel(if (on) Color(0xFF7C3AED) else if (colors.isDark) Color(0xFF26222F) else Color.White, line,
            if (on) Color(0xFFA67BF1) else colors.soft, Color.Transparent, line, RoundedCornerShape(6.dp, 18.dp, 6.dp, 16.dp), 10.dp, 14.dp, 3.dp)
            .profileAction(onClick = onClick).semantics { this.selectedState(on) }.padding(horizontal = 14.dp, vertical = 11.dp),
    ) {
        Text(text, color = if (on) Color.White else colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
    }
}

private fun androidx.compose.ui.semantics.SemanticsPropertyReceiver.selectedState(on: Boolean) {
    this[androidx.compose.ui.semantics.SemanticsProperties.Selected] = on
}

@Composable
private fun SessionsStep(draft: PlanDraft, player: CuePlayer?, onDraft: (PlanDraft) -> Unit, onContinue: () -> Unit) {
    val colors = OlenaTheme.colors
    val today = remember { LocalDate.now() }
    val topics = draft.topics
    val exam = draft.date?.let(LocalDate::parse)
    val max = PlanRules.maxSessions(today, exam)
    val count = draft.count.coerceIn(PlanRules.MIN_SESSIONS, max)
    val dates = PlanRules.dates(today, exam, count)
    val context = androidx.compose.ui.platform.LocalContext.current
    val fresh = remember(draft.subject, draft.exam, topics) {
        olenastudy.app.domain.plan.Lessons.fresh(planLessonsOf(context, draft.subject, draft.exam), topics)
    }
    val titles = PlanRules.titles(topics, count, fresh)
    fun change(by: Int) {
        player?.play("plan-tap", PlanSounds::tap)
        onDraft(draft.copy(count = (count + by).coerceIn(PlanRules.MIN_SESSIONS, max)))
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 8.dp)) {
            val word = if (count == 1) "1 sessão" else "$count sessões"
            OlenaBubble("Preparei $word para você. Cada uma te deixa mais perto do seu objetivo.", R.drawable.art_olena_widget_welcome)
            Spacer(Modifier.height(14.dp))
            val news = fresh.values.sum()
            if (news in 1 until count) Text(
                "Há conteúdo novo para ${if (news == 1) "1 estrada" else "$news estradas"}. As outras são revisões curtas. Para ver mais coisa nova, escolha mais tópicos.",
                Modifier.fillMaxWidth().padding(bottom = 12.dp), color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp,
            )
            repeat(count) { index ->
                val color = sessionColor(index)
                val ink = inkOn(color)
                Row(
                    Modifier.fillMaxWidth().enter(index + 1, index).paperPanel(color, lerp(color, Color.Black, .45f), lerp(color, Color.White, .25f),
                        lerp(color, Color.Black, .12f), lerp(color, Color.Black, .25f), RoundedCornerShape(10.dp, 26.dp, 10.dp, 22.dp), 16.dp, 30.dp, 5.dp)
                        .semantics(mergeDescendants = true) {}.padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Canvas(Modifier.size(34.dp)) {
                        repeat(3) { bar ->
                            val tall = size.height * (.42f + bar * .29f)
                            drawRect(ink.copy(alpha = if (bar <= index % 3) 1f else .35f), Offset(bar * size.width * .36f, size.height - tall),
                                androidx.compose.ui.geometry.Size(size.width * .24f, tall))
                        }
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Estrada ${index + 1}", color = ink.copy(alpha = .9f), fontFamily = ManropeFamily,
                            fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                        Text(titles[index], color = ink, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 21.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    PlanRules.sessionTopics(topics, count, index).mapNotNull { draft.levels[it] }.minOrNull()?.let { level ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            LevelIcon(level, 30.dp, on = color)
                            Text(olenastudy.app.domain.plan.Level.names[level], color = ink, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            PaperStepper(plus = false, enabled = count > PlanRules.MIN_SESSIONS) { change(-1) }
            Column(Modifier.width(120.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                PaperLine(count.toString(), colors.text, if (colors.isDark) Color(0xFF746A7D) else Color(0xFFBDB3A2), 40.dp, Modifier.fillMaxWidth())
                Text(if (count == 1) "Sessão" else "Sessões", color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            PaperStepper(plus = true, enabled = count < max) { change(1) }
        }
        val days = exam?.let { java.time.temporal.ChronoUnit.DAYS.between(today, it).toInt() }
        Text(
            when {
                days == null -> "Sem data de prova: até $max sessões."
                days <= 1 -> "A prova está muito perto: até $max sessões."
                else -> "$days dias até a prova: sugiro ${PlanRules.suggestedCount(today, exam, topics.size)}, até $max."
            },
            Modifier.fillMaxWidth().padding(bottom = 8.dp), color = colors.muted, textAlign = TextAlign.Center, fontFamily = ManropeFamily, fontSize = 13.sp,
        )
        PaperButton("Vamos lá!", onContinue, Modifier.fillMaxWidth().padding(bottom = 14.dp), style = PaperButtonStyle.Accent,
            trailing = { Image(painterResource(R.drawable.ic_paper_arrow), null, Modifier.size(24.dp)) })
    }
}
