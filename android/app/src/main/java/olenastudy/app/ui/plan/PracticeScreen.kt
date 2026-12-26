package olenastudy.app.ui.plan

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.launch
import olenastudy.app.R
import olenastudy.app.data.account.SuggestedQuestion
import olenastudy.app.data.account.SuggestionDraft
import olenastudy.app.data.account.SuggestionReason
import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.domain.plan.Generated
import olenastudy.app.domain.plan.Blank
import olenastudy.app.domain.plan.Lesson
import olenastudy.app.domain.plan.Lessons
import olenastudy.app.domain.plan.Level
import olenastudy.app.domain.plan.Question
import olenastudy.app.domain.plan.Derived
import olenastudy.app.domain.plan.PlanStep
import olenastudy.app.domain.plan.derivedQuestion
import olenastudy.app.domain.plan.planXp
import olenastudy.app.domain.plan.whyOf
import olenastudy.app.domain.plan.trueFalse
import olenastudy.app.domain.plan.blankOf
import olenastudy.app.domain.plan.sameQuestion
import olenastudy.app.sound.CuePlayer
import olenastudy.app.sound.PlanSounds
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.agenda.AgendaTextField
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.screens.PaperLine
import olenastudy.app.ui.screens.messageRes
import olenastudy.app.ui.screens.profileAction

internal sealed interface PracticePage {
    data class Concept(val lesson: Lesson) : PracticePage
    data class Ask(val question: Question, val retry: Int = 0, val old: Boolean = false, val lesson: Lesson? = null, val similar: Boolean = false) : PracticePage
    data class Fill(val blank: Blank, val retry: Int = 0) : PracticePage
    /** Ligar cada termo à sua definição. */
    data class Match(val topic: String, val pairs: List<Pair<String, String>>, val retry: Int = 0) : PracticePage
    /** Colocar os passos na ordem certa. */
    data class Order(val topic: String, val prompt: String, val steps: List<String>, val retry: Int = 0) : PracticePage
    data class Redo(val count: Int) : PracticePage
    /** Demonstração e exercício no tabuleiro do xadrez. */
    data class Board(val drill: olenastudy.app.domain.chess.ChessDrill, val retry: Int = 0) : PracticePage
    data object Done : PracticePage
}

/**
 * Três práticas e uma prova. A primeira explica e pergunta, a segunda fixa, a terceira revisa. A prova não explica
 * nem dá dica: traz o que a pessoa errou antes e perguntas que ainda não apareceram.
 */
internal fun practicePages(lessons: List<Lesson>, step: PlanStep, misses: List<String> = emptyList(), pool: List<Lesson> = lessons, extra: List<Question> = emptyList(), seen: Set<String> = emptySet(),
    level: Int = Level.KNOWN, hidden: Set<String> = emptySet(), levels: Map<String, Int> = emptyMap()): List<PracticePage> {
    fun levelOf(lesson: Lesson) = levels[lesson.topic] ?: level
    val pages = stepPages(lessons, step, misses, pool, extra, seen, ::levelOf).filterNot { it is PracticePage.Ask && it.question.text in hidden }
    if (lessons.any { it.material }) return pages
    // Quem conhece pouco começa pela versão simples; quem domina vê uma explicação só.
    val cards = lessons.distinctBy { it.concept }.flatMap { lesson ->
        val own = Lessons.explanations(lesson, step)
        val simple = lesson.again.takeIf { levelOf(lesson) == Level.LITTLE && step == PlanStep.Practice && it.isNotBlank() }
        when {
            own.isEmpty() -> own
            levelOf(lesson) == Level.MASTERED || lesson.review > 0 -> own.take(1)
            simple != null -> (listOf(lesson.copy(concept = simple, again = "", deeper = "")) + own).distinctBy { it.concept }
            else -> own
        }
    }
    if (cards.isEmpty()) return pages
    // Uma explicação abre o círculo e a outra entra no meio das perguntas.
    val rest = pages.filter { it !is PracticePage.Concept }
    val size = (rest.size + cards.size - 1) / cards.size
    return cards.flatMapIndexed { index, card -> listOf<PracticePage>(PracticePage.Concept(card)) + rest.drop(index * size).take(size) }
}

private fun stepPages(lessons: List<Lesson>, step: PlanStep, misses: List<String> = emptyList(), pool: List<Lesson> = lessons, extra: List<Question> = emptyList(), seen: Set<String> = emptySet(), levelOf: (Lesson) -> Int = { Level.KNOWN }): List<PracticePage> {
    lessons.firstOrNull { it.material }?.let { return materialPages(it, step) }
    val bank = (pool + lessons).distinctBy { it.concept }
    fun made(lesson: Lesson, kind: Derived) = derivedQuestion(lesson, bank, kind)
    fun Lesson.asks(question: Question) = questions.any { it.text == question.text }
    fun fill(lesson: Lesson, seed: Int) = listOfNotNull(blankOf(lesson, bank, seed)?.let { PracticePage.Fill(it) })
    // Cada círculo troca de formato: completar, ligar, ordenar. Sem material para o formato, volta a completar.
    fun link(lesson: Lesson, seed: Int) = lesson.pairs.takeIf { it.size >= 4 }?.let { listOf<PracticePage>(PracticePage.Match(lesson.topic, it.take(4))) } ?: fill(lesson, seed)
    fun sort(lesson: Lesson, seed: Int) = lesson.order.takeIf { it.isNotEmpty() }?.let { list -> list[(seed + lesson.review) % list.size] }
        ?.let { (prompt, steps) -> listOf<PracticePage>(PracticePage.Order(lesson.topic, prompt, steps)) } ?: link(lesson, seed)
    fun ask(vararg questions: Question?) = questions.filterNotNull().distinctBy { it.text + it.right }.map { question -> PracticePage.Ask(question, old = question.text in misses, lesson = bank.firstOrNull { lesson -> (lesson.questions + lesson.harder + lesson.bank + lesson.applied).any { it.text == question.text } }) }
    val own = lessons.distinctBy { it.concept }
    // A terça parte das perguntas do tópico que é deste círculo, das escritas primeiro às do banco.
    fun slice(lesson: Lesson, turn: Int): List<Question> {
        // Em ordem de dificuldade: o primeiro círculo fica com as mais fáceis e o último com as mais difíceis.
        val all = lesson.facts().sortedBy { fact -> if (lesson.harder.any { it.text == fact.text }) 1 else 0 }
        // Revisão é curta: primeiro o que a pessoa errou, depois um sorteio do que já viu.
        if (lesson.review > 0) {
            val mixed = all.shuffled(Random(lesson.review * 31 + turn))
            return (mixed.filter { it.text in misses } + mixed).distinctBy { it.text + it.right }.take(3)
        }
        val facts = Level.window(all, levelOf(lesson))
        val part = facts.subList(turn * facts.size / 3, (turn + 1) * facts.size / 3)
        // O que a pessoa já acertou não volta, a não ser que o círculo fique vazio.
        // A questão no formato da prova fecha o terceiro círculo; quem domina já começa por ela.
        val round = if (turn == (if (levelOf(lesson) == Level.MASTERED) 0 else 2)) part + lesson.applied else part
        return round.filter { seenKey(it) !in seen }.ifEmpty { round }
    }
    // Perguntas do material do aluno: três por prática, em rodízio, e algumas na prova.
    fun mine(turn: Int, count: Int) = if (extra.isEmpty()) emptyList() else List(minOf(count, extra.size)) { extra[(turn * 3 + it) % extra.size] }
    fun yours(turn: Int) = ask(*mine(turn, 3).toTypedArray())
    // Candidatas de sobra: saem as já acertadas e as que repetem uma pergunta da própria aula.
    fun calculated(lesson: Lesson, level: Int, count: Int): List<Question> {
        val earlier = (1 until level).flatMap { calculated(lesson, it, count) }.map(::seenKey).toSet()
        return (0 until count * 8).mapNotNull { Generated.question(lesson.topic, level, seen.size * 17 + level * 40 + it) }
            .filter { made -> seenKey(made) !in seen && seenKey(made) !in earlier && lesson.facts().none { sameQuestion(it, made) } }
            .distinctBy(::seenKey).take(count)
    }
    // Os cálculos sobem um degrau para quem domina e descem um para quem conhece pouco.
    fun counted(lesson: Lesson, step: Int, count: Int) = ask(*calculated(lesson, (step + levelOf(lesson) - Level.KNOWN).coerceIn(1, 3), count).toTypedArray())
    return when (step) {
        PlanStep.Practice -> own.flatMap { listOf(PracticePage.Concept(it)) + ask(*slice(it, 0).toTypedArray()) + counted(it, 1, 2) + fill(it, 0) } + yours(0)
        PlanStep.Reinforce -> own.flatMap {
            val more = if (it.deeper.isEmpty()) emptyList() else listOf(PracticePage.Concept(it.copy(concept = it.deeper)))
            more + ask(*slice(it, 1).toTypedArray()) + counted(it, 2, 2) + link(it, 1)
        } + yours(1)
        PlanStep.Master -> own.flatMap { ask(*slice(it, 2).toTypedArray()) + counted(it, 3, 2) + sort(it, 2) } + yours(2)
        PlanStep.Exam -> {
            val asked = extra + bank.flatMap { it.facts() } + bank.flatMap { lesson -> Derived.entries.mapNotNull { made(lesson, it) } }
            val errors = asked.filter { it.text in misses }.distinctBy { it.text + it.right }.take(4)
            val fresh = own.flatMap { listOfNotNull(it.questions.getOrNull(4), made(it, Derived.TrueConcept), made(it, Derived.TrueExample)) }
                .filter { it.text !in misses }.shuffled(Random(own.size * 7 + 1))
            // Poucos tópicos dão poucas perguntas novas: a prova completa com as que já existem até ter seis.
            val extra = own.flatMap { listOfNotNull(it.questions.getOrNull(2), made(it, Derived.Name), made(it, Derived.Sample)) }.shuffled(Random(11)) +
                own.flatMap { listOfNotNull(made(it, Derived.Example), made(it, Derived.Meaning)) + it.questions.take(2) }
            val chosen = (errors + fresh + extra).distinctBy { it.text + it.right }.take((errors.size + fresh.size).coerceIn(6, 12))
            val calculated = own.mapNotNull { Generated.question(it.topic, 3, seen.size * 17 + 99) }.take(3)
            ask(*(chosen + calculated + mine(3, 4)).distinctBy { it.text + it.right }.shuffled(Random(chosen.size)).toTypedArray())
        }
        PlanStep.Write -> ask(*trueFalse(own).toTypedArray())
    }
}

/** Só o material: explicação e perguntas diferentes em cada etapa, e a prova com todas. */
private fun materialPages(lesson: Lesson, step: PlanStep): List<PracticePage> {
    val all = lesson.questions
    if (all.isEmpty()) return emptyList()
    fun ask(list: List<Question>) = list.distinctBy { it.text }.map { PracticePage.Ask(it, old = false, lesson = lesson) }
    if (step == PlanStep.Write) return ask(trueFalse(listOf(lesson)))
    // Quatro fatias: uma por círculo, na ordem, das primeiras (mais fáceis) às últimas.
    val turn = if (step == PlanStep.Exam) 3 else step.ordinal
    val size = maxOf(minOf(3, all.size), all.size / 4)
    val own = List(size) { all[(turn * size + it) % all.size] }
    if (step == PlanStep.Exam) return ask(own + all.take(2))
    val explained = own.map { it.why }.filter { it.isNotBlank() }.distinct().joinToString("\n")
    val concept = lesson.angles.getOrNull(turn) ?: explained.ifEmpty { lesson.concept }
    val example = own.first().let { it.text + " Resposta: " + it.right }
    val first = PracticePage.Concept(lesson.copy(concept = concept, example = example))
    val worked = own.drop(1).take(2).joinToString("\n") { it.text + " Resposta: " + it.right + ". " + it.why }
    val asks = ask(own)
    if (worked.isBlank()) return listOf<PracticePage>(first) + asks
    val second = PracticePage.Concept(lesson.copy(concept = "Passo a passo:\n" + worked, example = example, again = ""))
    return listOf<PracticePage>(first) + asks.take(asks.size / 2) + second + asks.drop(asks.size / 2)
}

private val Cream = Color(0xFFFFF9EF)
private val Violet = Color(0xFF7C3AED)
private val VioletDeep = Color(0xFF4B209B)
private val Yellow = Color(0xFFFACC15)
private val YellowDeep = Color(0xFFB45309)
private val Right = Color(0xFF1FA862)
private val Wrong = Color(0xFFE5484D)
private val Orange = Color(0xFFEA580C)
private val OrangeDeep = Color(0xFF9A3412)

private class Score {
    var combo by mutableIntStateOf(0)
    var best = 0
    var first = 0
    var hits = 0
    val started = System.currentTimeMillis()
}

@Composable
internal fun PracticeScreen(
    lessons: List<Lesson>, step: PlanStep, player: CuePlayer?, onClose: () -> Unit, onFinished: (xp: Int) -> Unit, start: Int = 0,
    pool: List<Lesson> = lessons, misses: List<String> = emptyList(), onAnswer: (String, Boolean) -> Unit = { _, _ -> }, shown: String? = null,
    onRetry: () -> Unit = {}, earned: Boolean = false, extra: List<Question> = emptyList(), seen: Set<String> = emptySet(), onRight: (String) -> Unit = {},
    level: Int = Level.KNOWN, hidden: Set<String> = emptySet(), levels: Map<String, Int> = emptyMap(), onReport: (String) -> Unit = {},
    onSend: suspend (SuggestionDraft) -> AccountResult<Unit> = { AccountResult.Err(AccountFailure.NotConfigured) },
) {
    val challenge = step == PlanStep.Exam
    val colors = OlenaTheme.colors
    val still = LocalReduceMotion.current
    var pages by remember { mutableStateOf(practicePages(lessons, step, misses, pool, extra, seen, level, hidden, levels) + PracticePage.Done) }
    var index by remember { mutableIntStateOf(start.coerceAtMost(pages.lastIndex)) }
    val wrong = remember { mutableListOf<PracticePage>() }
    var offered by remember { mutableStateOf(false) }
    val score = remember { Score() }
    val progress by animateFloatAsState(index.toFloat() / (pages.size - 1).coerceAtLeast(1), spring(dampingRatio = .6f, stiffness = 120f), label = "progress")
    fun go(at: Int) { player?.play("plan-next", PlanSounds::next); index = at.coerceAtMost(pages.lastIndex) }
    fun next() {
        // Antes do resultado, a Olena oferece refazer o que ficou errado.
        if (!offered && wrong.isNotEmpty() && pages.getOrNull(index + 1) == PracticePage.Done) {
            offered = true
            pages = pages.take(index + 1) + PracticePage.Redo(wrong.size) + wrong.toList() + PracticePage.Done
        }
        go(index + 1)
    }
    // Cada resposta conta no combo; só a primeira tentativa conta no aproveitamento e vai para a memória de erros.
    var reporting by remember { mutableStateOf<Pair<Lesson?, Question>?>(null) }
    /** Outra pergunta do mesmo assunto, que ainda não apareceu nesta rodada. */
    fun similar(page: PracticePage.Ask): PracticePage.Ask? {
        if (challenge || page.similar) return null
        val lesson = page.lesson ?: lessons.firstOrNull() ?: return null
        val used = pages.filterIsInstance<PracticePage.Ask>().map { it.question.text }.toSet() + hidden +
            seen.map { it.substringBeforeLast('|') }
        return Level.similar(lesson, used)?.let { PracticePage.Ask(it, lesson = lesson, similar = true) }
    }
    fun answered(page: PracticePage, key: String?, right: Boolean) {
        score.combo = if (right) score.combo + 1 else 0
        score.best = maxOf(score.best, score.combo)
        val combo = score.combo.coerceAtMost(6)
        if (right) player?.play("practice-right-$combo") { PlanSounds.right(combo) } else player?.play("practice-wrong", PlanSounds::wrong)
        val retry = when (page) { is PracticePage.Ask -> page.retry; is PracticePage.Fill -> page.retry; is PracticePage.Match -> page.retry; is PracticePage.Order -> page.retry; is PracticePage.Board -> page.retry; else -> 0 }
        // A pergunta parecida é treino: não muda a nota nem volta no refazer.
        if (page is PracticePage.Ask && page.similar) {
            if (right) onRight(seenKey(page.question))
            return
        }
        if (retry == 0) {
            score.first++
            if (right) score.hits++
            if (right && page is PracticePage.Ask) onRight(seenKey(page.question))
            key?.let { onAnswer(it, right) }
        }
        if (!right && retry < 2) {
            val again = when (page) { is PracticePage.Ask -> page.copy(retry = retry + 1); is PracticePage.Fill -> page.copy(retry = retry + 1)
                is PracticePage.Match -> page.copy(retry = retry + 1); is PracticePage.Order -> page.copy(retry = retry + 1); is PracticePage.Board -> page.copy(retry = retry + 1); else -> page }
            if (offered) pages = pages.dropLast(1) + again + PracticePage.Done else wrong.add(again)
        }
    }
    BackHandler(onBack = onClose)
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(colors.page).statusBarsPadding().navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(22.dp), contentAlignment = Alignment.BottomCenter) {
            if (score.combo >= 2) PaperLine("COMBO ${score.combo}", Violet, VioletDeep, 18.dp, Modifier.width(160.dp).enter(0, score.combo))
        }
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).profileAction(onClick = onClose).semantics { contentDescription = "Fechar" }, contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.art_close), null, Modifier.size(30.dp))
            }
            Spacer(Modifier.width(10.dp))
            val track = if (colors.isDark) Color(0xFF2E2938) else Color(0xFFEFE4CC)
            val edge = if (colors.isDark) Color(0xFF4B4459) else Color(0xFFD7CBB7)
            Canvas(Modifier.weight(1f).height(20.dp).semantics { contentDescription = "Passo ${index + 1} de ${pages.size}" }) {
                paperBar(progress, track, edge)
            }
        }
        AnimatedContent(
            index, Modifier.weight(1f), label = "page",
            transitionSpec = {
                if (still) fadeIn() togetherWith fadeOut()
                else (slideInHorizontally(spring(dampingRatio = .78f, stiffness = 260f)) { it } + fadeIn()) togetherWith (slideOutHorizontally { -it / 2 } + fadeOut())
            },
        ) { at ->
            Column(Modifier.fillMaxSize()) {
                when (val page = pages[at.coerceAtMost(pages.lastIndex)]) {
                    is PracticePage.Concept -> Concept(page.lesson, player, ::next)
                    is PracticePage.Ask -> {
                        val other = remember(at) { similar(page) }
                        Ask(page, at, challenge, player, shown, { answered(page, page.question.text, it) }, ::next,
                            onSimilar = other?.let { { pages = pages.take(at + 1) + it + pages.drop(at + 1); go(at + 1) } },
                            onReport = { reporting = page.lesson to page.question })
                    }
                    is PracticePage.Fill -> Fill(page, player, shown != null, { answered(page, null, it) }, ::next)
                    is PracticePage.Match -> Match(page, player, shown != null, { answered(page, null, it) }, ::next)
                    is PracticePage.Order -> Order(page, player, shown != null, { answered(page, null, it) }, ::next)
                    is PracticePage.Board -> BoardDrill(page, player, { answered(page, null, it) }, ::next)
                    is PracticePage.Redo -> Redo(page.count, ::next) { go(pages.lastIndex) }
                    PracticePage.Done -> {
                        val accuracy = if (score.first == 0) 100 else score.hits * 100 / score.first
                        val seconds = remember { ((System.currentTimeMillis() - score.started) / 1000).toInt() }
                        ResultView(
                            PlanResult(step, lessons.joinToString(", ") { it.topic }, accuracy, score.best, seconds, planXp(step, accuracy), earned),
                            player, onRetry = onRetry, onFinished = { onFinished(planXp(step, accuracy)) },
                        )
                    }
                }
            }
        }
    }
    ReportSheet(reporting, onDismiss = { reporting = null }, onSend = onSend) { question ->
        onReport(question.text)
    }
    }
}

// --- explicação

private const val Drawable = "abcdefghijklmnopqrstuvwxyzáéíóúâêôãõç0123456789 :,/"

/** Lettering de papel em uma ou mais linhas. Com sinal que o lettering não desenha, cai no texto pesado. */
@Composable
internal fun PaperHeading(text: String, face: Color, depth: Color, height: Dp, modifier: Modifier = Modifier) {
    if (text.any { it.lowercaseChar() !in Drawable }) {
        Text(text, modifier.fillMaxWidth().semantics { heading() }, color = face, fontFamily = ManropeFamily, fontWeight = FontWeight.Black,
            fontSize = (height.value * .82f).sp, lineHeight = height.value.sp)
        return
    }
    val lines = text.split(" ").fold(emptyList<String>()) { lines, word ->
        val last = lines.lastOrNull()
        if (last != null && last.length + word.length < 14) lines.dropLast(1) + "$last $word" else lines + word
    }
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading() }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        lines.forEach { PaperLine(it, face, depth, height, Modifier.fillMaxWidth(), alignment = Alignment.CenterStart) }
    }
}

/** Os trechos do conceito que repetem o nome do tópico saem em amarelo; sem nenhum, a primeira palavra. */
internal fun keyRanges(concept: String, topic: String): List<IntRange> {
    val stems = Regex("\\p{L}{4,}").findAll(topic).map { it.value.lowercase().let { word -> word.take(maxOf(4, word.length - 2)) } }.toList()
    val found = Regex("\\p{L}+").findAll(concept).filter { match -> stems.any { match.value.lowercase().startsWith(it) } }.map { it.range }.toList()
    return found.ifEmpty { listOfNotNull(Regex("\\p{L}{3,}").find(concept)?.range) }
}

@Composable
private fun ColumnScope.Concept(lesson: Lesson, player: CuePlayer?, onNext: () -> Unit) {
    val colors = OlenaTheme.colors
    var again by remember(lesson) { mutableStateOf(false) }
    val seed = lesson.topic.hashCode() and 0x7fffffff
    // Amarelo mais fechado no claro para as palavras-chave continuarem legíveis no papel creme.
    val key = if (colors.isDark) Yellow else Color(0xFFB77900)
    val body = buildAnnotatedString {
        var from = 0
        keyRanges(lesson.concept, lesson.topic).forEach { range ->
            append(lesson.concept.substring(from, range.first))
            withStyle(SpanStyle(color = key, fontWeight = FontWeight.Black)) { append(lesson.concept.substring(range.first, range.last + 1)) }
            from = range.last + 1
        }
        append(lesson.concept.substring(from))
    }
    val scroll = rememberScrollState()
    // Ao explicar de novo, a tela desce até o que apareceu.
    LaunchedEffect(again, scroll.maxValue) { if (again) scroll.animateScrollTo(scroll.maxValue) }
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val room = maxHeight
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 22.dp).heightIn(min = room), verticalArrangement = Arrangement.Center) {
            Spacer(Modifier.height(18.dp))
            Row(Modifier.enter(0, lesson), verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(28.dp)) { bulb() }
                Spacer(Modifier.width(8.dp))
                PaperHeading("EXPLICAÇÃO", Yellow, YellowDeep, 24.dp, Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            PaperHeading(lesson.topic, colors.text, if (colors.isDark) Color(0xFF746A7D) else Color(0xFFBDB3A2), 34.dp, Modifier.enter(1, lesson))
            Spacer(Modifier.height(16.dp))
            Text(body, Modifier.enter(2, lesson), color = colors.text, fontFamily = ManropeFamily, fontSize = 18.sp, lineHeight = 29.sp)
            Spacer(Modifier.height(20.dp))
            PaperHeading("Exemplo", Violet, VioletDeep, 24.dp, Modifier.enter(3, lesson))
            Spacer(Modifier.height(10.dp))
            Plate(lesson.example, TopicColors[seed % TopicColors.size], Modifier.enter(4, lesson))
            if (again) {
                Spacer(Modifier.height(18.dp))
                PaperHeading("De outro jeito", Orange, OrangeDeep, 22.dp, Modifier.enter(0, "again"))
                Spacer(Modifier.height(10.dp))
                Plate(lesson.again, TopicColors[(seed / 7 + 3) % TopicColors.size], Modifier.enter(1, "again"))
            }
            Spacer(Modifier.height(18.dp))
        }
    }
    Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PaperButton("Entendi", onNext, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
        if (!again && lesson.again.isNotBlank()) PaperButton("Explicar de novo", { player?.play("plan-sheet", PlanSounds::sheet); again = true }, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet)
    }
}

/** Fundo colorido de papel para um enunciado. Não é botão. */
@Composable
private fun Plate(text: String, color: Color, modifier: Modifier) {
    Box(modifier.fillMaxWidth().faceted(color).padding(horizontal = 18.dp, vertical = 16.dp)) {
        Text(text, color = inkOn(color), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 26.sp)
    }
}

/** O fundo facetado do rodapé: cor cheia, dobra clara em cima, dobra escura embaixo e a borda. */
internal fun Modifier.faceted(base: Color): Modifier = clip(RoundedCornerShape(8.dp, 22.dp, 10.dp, 20.dp)).drawBehind {
    val edge = lerp(base, Color.Black, .28f)
    val lip = 5.dp.toPx()
    drawRect(base)
    drawRect(edge, Offset(0f, size.height - lip), Size(size.width, lip))
    drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width * .24f, 0f); lineTo(0f, size.height * .64f); close() }, lerp(base, Color.White, .22f))
    drawPath(Path().apply { moveTo(size.width, size.height - lip); lineTo(size.width * .8f, size.height - lip); lineTo(size.width, size.height * .34f); close() }, edge)
}

// --- perguntas

@Composable
private fun RetryMark(seed: Int) {
    Row(Modifier.padding(horizontal = 22.dp).enter(0, seed), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(24.dp)) {
            val u = size.width / 24f
            drawArc(Orange, 30f, 260f, false, Offset(4f * u, 4f * u), Size(16f * u, 16f * u), style = Stroke(3.5f * u))
            drawPath(Path().apply { moveTo(14f * u, 0f); lineTo(22f * u, 5f * u); lineTo(14f * u, 10f * u); close() }, Orange)
        }
        Spacer(Modifier.width(8.dp))
        PaperHeading("ERRO ANTERIOR", Orange, OrangeDeep, 18.dp, Modifier.weight(1f))
    }
}

private val OptionColors = listOf(Color(0xFF7C3AED), Color(0xFFE11D74), Color(0xFF2563EB), Color(0xFF0E7C86), Color(0xFFC2410C), Color(0xFF4F46E5), Color(0xFFA21CAF))

@Composable
private fun ColumnScope.Ask(
    page: PracticePage.Ask, at: Int, challenge: Boolean, player: CuePlayer?, preset: String?, onAnswer: (Boolean) -> Unit, onNext: () -> Unit,
    onSimilar: (() -> Unit)? = null, onReport: () -> Unit = {},
) {
    val question = page.question
    val options = remember(at) { question.options(at) }
    var picked by remember(at) { mutableStateOf(preset) }
    var hint by remember(at) { mutableStateOf(false) }
    val palette = remember(at) { OptionColors.shuffled(Random(at * 131 + question.text.hashCode())) }
    Column(Modifier.weight(1f).fillMaxWidth()) {
        Spacer(Modifier.height(8.dp))
        if (page.retry > 0 || page.old) RetryMark(at)
        if (page.similar) PaperHeading("PARECIDA", Violet, VioletDeep, 18.dp, Modifier.padding(horizontal = 22.dp).enter(0, at))
        // Pergunta de CNH pode trazer uma placa no começo do texto.
        val sign = remember(question.text) { Signs.of(question.text) }
        if (sign != null) Box(Modifier.fillMaxWidth().padding(top = 2.dp), contentAlignment = Alignment.Center) { SignArt(sign, 92.dp, Modifier.enter(0, question.text)) }
        Box(Modifier.padding(horizontal = 20.dp)) { OlenaBubble(Signs.plain(question.text), R.drawable.art_olena_discoveries) }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val room = maxHeight
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).heightIn(min = room),
                verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
            ) {
                options.forEachIndexed { number, option ->
                    val right = option == question.right
                    val state = when {
                        picked == null -> Verdict.Open
                        right -> Verdict.Right
                        picked == option -> Verdict.Wrong
                        else -> Verdict.Faded
                    }
                    Option(option, palette[number % palette.size], state, mine = picked == option, Modifier.enter(number + 1, at)) {
                        if (picked == null) { picked = option; onAnswer(right) }
                    }
                }
                if (hint && picked == null) Text("Dica: ${question.hint}", Modifier.fillMaxWidth().enter(0, "hint"), color = OlenaTheme.colors.muted,
                    textAlign = TextAlign.Center, fontFamily = ManropeFamily, fontSize = 15.sp, lineHeight = 22.sp)
            }
        }
    }
    val choice = picked
    if (choice != null) Feedback(choice == question.right, "A certa é: ${question.right}", whyOf(question, page.lesson), at, player, onNext,
        steps = Level.steps(question, page.lesson), onSimilar = onSimilar, onReport = onReport)
    else if (!challenge && !hint) Box(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp)) {
        PaperButton("Dica", { player?.play("plan-sheet", PlanSounds::sheet); hint = true }, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet)
    } else Spacer(Modifier.height(14.dp))
}

internal enum class Verdict { Open, Right, Wrong, Faded }

/** Uma alternativa: ladrilho colorido que pula e solta faíscas no acerto, ou treme e solta cacos no erro. */
@Composable
internal fun Option(text: String, color: Color, state: Verdict, mine: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val still = LocalReduceMotion.current || LocalInspectionMode.current
    val hit = remember { Animatable(1f) }
    LaunchedEffect(state) { if (!still && (state == Verdict.Right || state == Verdict.Wrong)) { hit.snapTo(0f); hit.animateTo(1f, tween(900)) } }
    val tone = when (state) { Verdict.Right -> Right; Verdict.Wrong -> Wrong; else -> color }
    Box(modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().graphicsLayer {
                val t = hit.value
                if (state == Verdict.Wrong && t < 1f) translationX = sin(t * 9f * PI.toFloat()) * (1f - t) * 16.dp.toPx()
                if (state == Verdict.Right && t < 1f) { scaleX = 1f + sin(minOf(1f, t * 2.4f) * PI.toFloat()) * .08f; scaleY = scaleX }
            }.alpha(if (state == Verdict.Faded) .35f else 1f).faceted(tone)
                .profileAction(enabled = state == Verdict.Open, onClick = onClick)
                .semantics(mergeDescendants = true) { selected = mine }
                .heightIn(min = 68.dp).padding(horizontal = 46.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(text, color = inkOn(tone), textAlign = TextAlign.Center, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 17.sp, lineHeight = 22.sp)
        }
        if (state == Verdict.Right || state == Verdict.Wrong) Canvas(Modifier.matchParentSize()) {
            verdictMark(Offset(26.dp.toPx(), size.height / 2f), 14.dp.toPx(), state == Verdict.Right, Cream, lerp(tone, Color.Black, .4f))
            val t = hit.value
            if (t >= 1f) return@Canvas
            val random = Random(text.hashCode())
            repeat(26) { i ->
                val x = size.width * random.nextFloat()
                val side = (4f + random.nextFloat() * 8f).dp.toPx()
                // Acerto sobe em festa; erro desmancha para baixo.
                val y = if (state == Verdict.Right) size.height / 2f - t * (50f + random.nextFloat() * 90f).dp.toPx()
                else size.height * .7f + t * t * (40f + random.nextFloat() * 70f).dp.toPx()
                val shade = if (state == Verdict.Right) listOf(Right, Yellow, Color(0xFF7BE0A8), Violet)[i % 4] else listOf(Wrong, Color(0xFF9F1D28), Color(0xFFFF9C9F))[i % 3]
                rotate(t * 540f * (if (i % 2 == 0) 1 else -1) + i * 37f, Offset(x, y)) {
                    drawPath(Path().apply {
                        moveTo(x, y - side / 2); lineTo(x + side / 2, y + side / 3)
                        if (i % 3 != 0) lineTo(x, y + side / 2)
                        lineTo(x - side / 2, y + side / 4); close()
                    }, shade.copy(alpha = (1f - t).coerceIn(0f, 1f)))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.Fill(page: PracticePage.Fill, player: CuePlayer?, preset: Boolean, onAnswer: (Boolean) -> Unit, onNext: () -> Unit) {
    val colors = OlenaTheme.colors
    val blank = page.blank
    var picked by remember(page) { mutableStateOf(if (preset) blank.answers.map { it.lowercase() } else emptyList()) }
    var checked by remember(page) { mutableStateOf(false) }
    val right = picked == blank.answers.map { it.lowercase() }
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val room = maxHeight
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).heightIn(min = room),
            verticalArrangement = Arrangement.Center,
        ) {
            Spacer(Modifier.height(10.dp))
            if (page.retry > 0) RetryMark(page.retry)
            PaperHeading("COMPLETE", Violet, VioletDeep, 26.dp, Modifier.enter(0, page))
            Text(blank.topic, Modifier.padding(top = 6.dp, bottom = 18.dp), color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            FlowRow(Modifier.fillMaxWidth().enter(1, page), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                blank.parts.forEachIndexed { number, part ->
                    Regex("\\s*\\S+\\s*").findAll(part).forEach {
                        Text(it.value, Modifier.align(Alignment.CenterVertically), color = colors.text, fontFamily = ManropeFamily, fontSize = 19.sp, lineHeight = 30.sp)
                    }
                    if (number < blank.answers.size) {
                        val word = picked.getOrNull(number)
                        val tone = when {
                            word == null -> if (colors.isDark) Color(0xFF3B3548) else Color(0xFFEFE4CC)
                            !checked -> Yellow
                            word == blank.answers[number].lowercase() -> Right
                            else -> Wrong
                        }
                        Box(
                            Modifier.align(Alignment.CenterVertically).widthIn(min = 96.dp).faceted(tone)
                                .profileAction(enabled = word != null && !checked) { player?.play("plan-back", PlanSounds::back); word?.let { picked = picked - it } }
                                .semantics { contentDescription = word ?: "Lacuna ${number + 1}" }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text(word ?: " ", color = inkOn(tone), fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 17.sp) }
                    }
                }
            }
            Spacer(Modifier.height(34.dp))
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                blank.chips.forEachIndexed { number, chip ->
                    val used = chip in picked
                    val color = OptionColors[(number + blank.topic.length) % OptionColors.size]
                    Box(
                        Modifier.enter(number + 2, page).alpha(if (used) .28f else 1f).faceted(color)
                            .profileAction(enabled = !used && !checked && picked.size < blank.answers.size) { player?.play("plan-tap", PlanSounds::tap); picked = picked + chip }
                            .heightIn(min = 48.dp).padding(horizontal = 18.dp, vertical = 13.dp),
                    ) { Text(chip, color = inkOn(color), fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 17.sp) }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
    if (checked) {
        val whole = blank.parts.indices.joinToString("") { blank.parts[it] + blank.answers.getOrElse(it) { "" } }
        Feedback(right, "Era: ${blank.answers.joinToString(" e ")}", whole, page.hashCode(), player, onNext)
    } else Box(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp)) {
        PaperButton("Verificar", { checked = true; onAnswer(right) }, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent, enabled = picked.size == blank.answers.size)
    }
}

private val PairColors = listOf(Color(0xFF7C3AED), Color(0xFFE11D74), Color(0xFF2563EB), Color(0xFFC2410C), Color(0xFF0E7C86))

/** Ligar: toque num termo e depois na definição dele. Acerto trava o par com uma cor; erro balança e conta. */
@Composable
private fun ColumnScope.Match(page: PracticePage.Match, player: CuePlayer?, preset: Boolean, onAnswer: (Boolean) -> Unit, onNext: () -> Unit) {
    val colors = OlenaTheme.colors
    val terms = remember(page) { page.pairs.map { it.first } }
    val meanings = remember(page) { page.pairs.map { it.second }.shuffled(kotlin.random.Random(page.hashCode())) }
    var done by remember(page) { mutableStateOf(if (preset) terms else emptyList<String>()) }
    var term by remember(page) { mutableStateOf<String?>(null) }
    var flash by remember(page) { mutableStateOf<String?>(null) }
    var mistakes by remember(page) { mutableIntStateOf(0) }
    var checked by remember(page) { mutableStateOf(false) }
    val answer = page.pairs.toMap()
    LaunchedEffect(flash) { if (flash != null) { kotlinx.coroutines.delay(450); flash = null } }
    fun pickMeaning(meaning: String) {
        val chosen = term ?: return
        if (answer[chosen] == meaning) {
            player?.play("plan-tap", PlanSounds::tap)
            done = done + chosen; term = null
            if (done.size == terms.size) { checked = true; onAnswer(mistakes <= 1) }
        } else { mistakes++; flash = meaning; term = null; player?.play("practice-wrong", PlanSounds::wrong) }
    }
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val room = maxHeight
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).heightIn(min = room), verticalArrangement = Arrangement.Center) {
            Spacer(Modifier.height(10.dp))
            if (page.retry > 0) RetryMark(page.retry)
            PaperHeading("LIGUE", Orange, OrangeDeep, 26.dp, Modifier.enter(0, page))
            Text("${page.topic}: toque num termo e depois no que combina", Modifier.padding(top = 6.dp, bottom = 16.dp), color = colors.muted,
                fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    terms.forEachIndexed { number, text ->
                        val locked = text in done
                        val color = PairColors[number % PairColors.size]
                        val tone = when { locked -> color; term == text -> Yellow; else -> if (colors.isDark) Color(0xFF3B3548) else Color(0xFFEFE4CC) }
                        Box(
                            Modifier.fillMaxWidth().enter(number + 1, page).faceted(tone)
                                .profileAction(enabled = !locked && !checked) { player?.play("plan-select", PlanSounds::select); term = text }
                                .semantics { selected = term == text; contentDescription = "Termo: ${Signs.of(text)?.let(Signs::label) ?: text}" }.heightIn(min = 74.dp).padding(10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            val sign = Signs.of(text)
                            if (sign != null) SignArt(sign, 68.dp)
                            else Text(text, color = inkOn(tone), textAlign = TextAlign.Center, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 15.sp, lineHeight = 19.sp)
                        }
                    }
                }
                Column(Modifier.weight(1.25f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    meanings.forEach { text ->
                        val owner = page.pairs.indexOfFirst { it.second == text }
                        val locked = page.pairs[owner].first in done
                        val tone = when { locked -> PairColors[owner % PairColors.size]; flash == text -> Wrong; else -> if (colors.isDark) Color(0xFF2A2634) else Color(0xFFF7EEDC) }
                        Box(
                            Modifier.fillMaxWidth().faceted(tone).profileAction(enabled = !locked && term != null && !checked) { pickMeaning(text) }
                                .semantics { contentDescription = "Definição: $text" }.heightIn(min = 74.dp).padding(10.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text(text, color = if (locked || flash == text) inkOn(tone) else colors.text, textAlign = TextAlign.Center, fontFamily = ManropeFamily,
                            fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp) }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
    if (checked) Feedback(mistakes <= 1, "Os pares certos:", page.pairs.joinToString("\n") { "${it.first}: ${it.second}" }, page.hashCode(), player, onNext)
}

/** Ordenar: toque nos passos na sequência certa; toque num passo colocado para tirá-lo. */
@Composable
private fun ColumnScope.Order(page: PracticePage.Order, player: CuePlayer?, preset: Boolean, onAnswer: (Boolean) -> Unit, onNext: () -> Unit) {
    val colors = OlenaTheme.colors
    val shuffled = remember(page) { page.steps.shuffled(kotlin.random.Random(page.hashCode())).let { if (it == page.steps) it.reversed() else it } }
    var picked by remember(page) { mutableStateOf(if (preset) page.steps else emptyList<String>()) }
    var checked by remember(page) { mutableStateOf(false) }
    val right = picked == page.steps
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val room = maxHeight
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).heightIn(min = room), verticalArrangement = Arrangement.Center) {
            Spacer(Modifier.height(10.dp))
            if (page.retry > 0) RetryMark(page.retry)
            PaperHeading("ORDENE", Color(0xFF0E7C86), Color(0xFF064E55), 26.dp, Modifier.enter(0, page))
            Text(page.prompt, Modifier.padding(top = 8.dp, bottom = 16.dp), color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, lineHeight = 25.sp)
            page.steps.indices.forEach { slot ->
                val word = picked.getOrNull(slot)
                val tone = when {
                    word == null -> if (colors.isDark) Color(0xFF3B3548) else Color(0xFFEFE4CC)
                    !checked -> Yellow
                    word == page.steps[slot] -> Right
                    else -> Wrong
                }
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 8.dp).faceted(tone)
                        .profileAction(enabled = word != null && !checked) { player?.play("plan-back", PlanSounds::back); picked = picked.take(slot) }
                        .heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${slot + 1}", color = inkOn(tone), fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 18.sp)
                    Spacer(Modifier.width(12.dp))
                    Text(word ?: " ", color = inkOn(tone), fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, lineHeight = 20.sp)
                }
            }
            Spacer(Modifier.height(16.dp))
            shuffled.forEachIndexed { number, chip ->
                val used = chip in picked
                val color = OptionColors[(number + page.topic.length) % OptionColors.size]
                Box(
                    Modifier.fillMaxWidth().padding(bottom = 10.dp).alpha(if (used) .28f else 1f).faceted(color)
                        .profileAction(enabled = !used && !checked) { player?.play("plan-tap", PlanSounds::tap); picked = picked + chip }
                        .heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                ) { Text(chip, color = inkOn(color), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp) }
            }
        }
    }
    if (checked) Feedback(right, "A ordem certa:", page.steps.mapIndexed { index, step -> "${index + 1}. $step" }.joinToString("\n"), page.hashCode(), player, onNext)
    else Box(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp)) {
        PaperButton("Verificar", { checked = true; onAnswer(right) }, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent, enabled = picked.size == page.steps.size)
    }
}

/** A folha que sobe depois de responder: verde no acerto, vermelha no erro, com o porquê a um toque. */
@Composable
internal fun Feedback(right: Boolean, answer: String, why: String, seed: Int, player: CuePlayer?, onNext: () -> Unit,
    steps: List<Pair<String, String>> = emptyList(), onSimilar: (() -> Unit)? = null, onReport: (() -> Unit)? = null) {
    val colors = OlenaTheme.colors
    // No erro o passo a passo já vem aberto.
    var explain by remember(seed) { mutableStateOf(!right && steps.isNotEmpty()) }
    val tone = if (right) Right else Wrong
    val surface = lerp(if (colors.isDark) Color(0xFF17151C) else Color(0xFFFFF9EF), tone, if (colors.isDark) .2f else .16f)
    val praise = if (right) listOf("BOA", "ISSO", "MANDOU BEM", "PERFEITO")[(seed and 0x7fffffff) % 4] else "QUASE LÁ"
    Column(
        Modifier.fillMaxWidth().enter(0, "feedback$seed").clip(RoundedCornerShape(28.dp, 34.dp, 0.dp, 0.dp)).drawBehind {
            drawRect(surface)
            drawRect(tone, size = Size(size.width, 5.dp.toPx()))
            drawPath(Path().apply { moveTo(size.width, 0f); lineTo(size.width * .68f, 0f); lineTo(size.width, size.height * .5f); close() }, tone.copy(alpha = .18f))
        }.semantics { liveRegion = LiveRegionMode.Polite }.padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(34.dp)) { verdictMark(center, size.width / 2f, right, tone, lerp(tone, Color.Black, .35f)) }
            Spacer(Modifier.width(12.dp))
            PaperHeading(praise, tone, lerp(tone, Color.Black, .35f), 30.dp, Modifier.weight(1f))
        }
        if (!right) Text(answer, color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        if (explain) Column(Modifier.heightIn(max = if (right) 190.dp else 230.dp).verticalScroll(rememberScrollState()).enter(0, "why$seed"),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (right || steps.isEmpty()) Text(why, color = colors.text, fontFamily = ManropeFamily, fontSize = 15.sp, lineHeight = 23.sp)
            else steps.forEachIndexed { number, (title, body) -> Step(number, title, body) }
        }
        if (!right && onSimilar != null) PaperButton("Tentar um parecido", onSimilar, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!explain) PaperButton("Por quê?", { player?.play("plan-sheet", PlanSounds::sheet); explain = true }, Modifier.weight(1f), style = PaperButtonStyle.Quiet)
            Box(
                Modifier.weight(1.7f).faceted(tone).profileAction(onClick = onNext).heightIn(min = 52.dp).padding(12.dp),
                contentAlignment = Alignment.Center,
            ) { Text(if (right) "Continuar" else "Entendi", color = inkOn(tone), fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 17.sp) }
        }
        if (onReport != null) Row(
            Modifier.align(Alignment.CenterHorizontally).profileAction(onClick = onReport).heightIn(min = 40.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Canvas(Modifier.size(20.dp)) { reportFlag() }
            Spacer(Modifier.width(8.dp))
            Text("Reportar ou dar sugestão", color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
        }
    }
}

/** Um passo da explicação: o número em papel colorido e o texto ao lado. */
@Composable
private fun Step(number: Int, title: String, body: String) {
    val colors = OlenaTheme.colors
    val color = listOf(Color(0xFF2563EB), Orange, Color(0xFF15904A))[number % 3]
    Row(Modifier.semantics(mergeDescendants = true) {}) {
        Box(Modifier.size(30.dp).faceted(color), contentAlignment = Alignment.Center) {
            Text("${number + 1}", color = Color.White, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 14.sp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 14.sp)
            Text(body, color = colors.text, fontFamily = ManropeFamily, fontSize = 15.sp, lineHeight = 22.sp)
        }
    }
}

private fun DrawScope.reportFlag() {
    val u = size.width / 20f
    drawRect(Color(0xFF8A7F70), Offset(3f * u, 1f * u), Size(2.4f * u, 18f * u))
    drawPath(Path().apply { moveTo(5f * u, 2f * u); lineTo(18f * u, 4f * u); lineTo(14f * u, 8f * u); lineTo(17f * u, 12f * u); lineTo(5f * u, 11f * u); close() }, Orange)
}

/** Em que ponto está a folha de relato: escolhendo, escrevendo ou enviado. */
internal data class ReportState(
    val reason: SuggestionReason? = null, val text: String = "", val sending: Boolean = false, val sent: Boolean = false, val failure: AccountFailure? = null,
)

/** Um problema tira a pergunta do plano; uma sugestão não mexe nela. O envio só acontece no botão. */
@Composable
private fun ReportSheet(target: Pair<Lesson?, Question>?, onDismiss: () -> Unit, onSend: suspend (SuggestionDraft) -> AccountResult<Unit>, onReport: (Question) -> Unit) {
    var last by remember { mutableStateOf(target) }
    var state by remember(target?.second?.text) { mutableStateOf(ReportState()) }
    val scope = rememberCoroutineScope()
    if (target != null) last = target
    val (lesson, question) = last ?: return
    BottomSheet(target != null, onDismiss) {
        ReportContent(state,
            onReason = { state = ReportState(it); if (it != SuggestionReason.Idea) onReport(question) },
            onText = { state = state.copy(text = it, failure = null) },
            onSend = send@{
                val reason = state.reason
                if (reason == null || state.sending) return@send
                val asked = SuggestedQuestion(lesson?.topic ?: "Questão da estrada", question.text, question.right).takeIf { reason != SuggestionReason.Idea }
                val draft = SuggestionDraft(reason, state.text, asked)
                if (!draft.ready) return@send
                state = state.copy(sending = true, failure = null)
                scope.launch {
                    val result = onSend(draft)
                    state = state.copy(sending = false, sent = result is AccountResult.Ok, failure = (result as? AccountResult.Err)?.failure)
                }
            },
            onDismiss = onDismiss)
    }
}

@Composable
internal fun ColumnScope.ReportContent(state: ReportState, onReason: (SuggestionReason) -> Unit, onText: (String) -> Unit, onSend: () -> Unit, onDismiss: () -> Unit) {
    val colors = OlenaTheme.colors
    val reason = state.reason
    val idea = reason == SuggestionReason.Idea
    @Composable fun Say(text: String, tone: Color = colors.text) =
        Text(text, color = tone, fontFamily = ManropeFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 22.sp)
    PaperHeading(when { state.sent -> "Enviado"; reason == null -> "Conte pra gente"; idea -> "Sugestão"; else -> "Anotado" }, Orange, OrangeDeep, 26.dp)
    Spacer(Modifier.height(12.dp))
    if (reason == null) {
        SuggestionReason.entries.forEach {
            PlanChoice(it.label, Modifier.fillMaxWidth()) { onReason(it) }
            Spacer(Modifier.height(10.dp))
        }
        return
    }
    if (state.sent) {
        Say(if (idea) "Sua sugestão chegou na equipe. Valeu por ajudar!" else "Seu relato chegou na equipe. Valeu por ajudar!")
        Spacer(Modifier.height(14.dp))
        PaperButton("Fechar", onDismiss, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
        return
    }
    Say(if (idea) "Conte o que deixaria o app melhor." else "Essa pergunta não volta neste plano. Quer mandar para a equipe corrigir?")
    Spacer(Modifier.height(12.dp))
    AgendaTextField(state.text, onText, if (idea) "Sua sugestão" else "Quer explicar? (opcional)", Modifier.fillMaxWidth(),
        placeholder = if (idea) "Podia ter..." else "", lines = 3, limit = SuggestionDraft.MAX_TEXT)
    Spacer(Modifier.height(8.dp))
    Text("Vai para o Discord da equipe com seu nome, seu @ e seu personagem.", color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp)
    state.failure?.let {
        Spacer(Modifier.height(10.dp))
        Box(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) { Say(stringResource(it.messageRes()), if (colors.isDark) Color(0xFFFF9A8F) else Color(0xFFB3261E)) }
    }
    Spacer(Modifier.height(14.dp))
    PaperButton(if (state.sending) "Enviando..." else if (idea) "Enviar sugestão" else "Enviar relato", onSend, Modifier.fillMaxWidth(),
        enabled = !state.sending && (!idea || state.text.trim().length >= 3), style = PaperButtonStyle.Accent)
    Spacer(Modifier.height(10.dp))
    PaperButton("Fechar", onDismiss, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet)
}

// --- refazer

@Composable
private fun ColumnScope.Redo(count: Int, onRedo: () -> Unit, onSkip: () -> Unit) {
    Spacer(Modifier.weight(1f))
    Box(Modifier.padding(horizontal = 20.dp)) {
        OlenaBubble(if (count == 1) "Você errou uma. Quer refazer agora?" else "Você errou $count. Quer refazer agora?", R.drawable.art_olena_discovery_balance)
    }
    Spacer(Modifier.weight(1f))
    Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PaperButton("Refazer", onRedo, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
        PaperButton("Pular", onSkip, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet)
    }
}

// --- desenhos

/** A barra de progresso em papel amarelo: trilho com borda e o preenchido facetado, com ponta em bico. */
internal fun DrawScope.paperBar(progress: Float, track: Color, edge: Color) {
    val h = size.height
    fun bar(width: Float) = Path().apply {
        moveTo(h * .3f, 0f); lineTo(width - h * .15f, 0f); lineTo(width, h * .5f); lineTo(width - h * .4f, h)
        lineTo(h * .15f, h); lineTo(0f, h * .55f); close()
    }
    drawPath(bar(size.width), edge)
    clipRect(bottom = h - 3.dp.toPx()) { drawPath(bar(size.width), track) }
    if (progress <= 0f) return
    val width = (size.width * progress).coerceIn(h, size.width)
    drawPath(bar(width), YellowDeep)
    clipRect(bottom = h - 4.dp.toPx()) { drawPath(bar(width), Yellow) }
    drawPath(Path().apply { moveTo(h * .3f, 0f); lineTo(width * .45f, 0f); lineTo(h * .1f, h * .6f); lineTo(0f, h * .55f); close() }, Color(0xFFFFE680))
}

internal fun DrawScope.verdictMark(at: Offset, r: Float, right: Boolean, color: Color, shade: Color) {
    fun shape(tone: Color, down: Float, vararg points: Float) = drawPath(Path().apply {
        moveTo(at.x + points[0] * r, at.y + points[1] * r + down)
        for (i in 2 until points.size step 2) lineTo(at.x + points[i] * r, at.y + points[i + 1] * r + down)
        close()
    }, tone)
    listOf(shade to 2.5.dp.toPx(), color to 0f).forEach { (tone, down) ->
        if (right) shape(tone, down, -1f, .02f, -.55f, -.42f, -.18f, -.08f, .62f, -.95f, 1.05f, -.52f, -.18f, .82f)
        else shape(tone, down, -.9f, -.5f, -.5f, -.9f, 0f, -.4f, .5f, -.9f, .9f, -.5f, .4f, 0f, .9f, .5f, .5f, .9f, 0f, .4f, -.5f, .9f, -.9f, .5f, -.4f, 0f)
    }
}

private fun DrawScope.bulb() {
    val u = size.width / 24f
    fun shape(color: Color, vararg points: Float) = drawPath(Path().apply {
        moveTo(points[0] * u, points[1] * u)
        for (i in 2 until points.size step 2) lineTo(points[i] * u, points[i + 1] * u)
        close()
    }, color)
    shape(Yellow, 12f, 1f, 19f, 4f, 21f, 10f, 16f, 16f, 8f, 16f, 3f, 10f, 5f, 4f)
    shape(Color(0xFFFFE680), 12f, 1f, 5f, 4f, 3f, 10f, 9f, 9f)
    shape(Violet, 8f, 17.5f, 16f, 17f, 15.5f, 20f, 8.5f, 20.5f)
    drawRect(Color(0xFF292432), Offset(9.5f * u, 21.5f * u), Size(5f * u, 2f * u))
}

/** O que identifica uma pergunta já acertada: perguntas montadas repetem o enunciado, mas não a resposta. */
internal fun seenKey(question: Question) = question.text + "|" + question.right
