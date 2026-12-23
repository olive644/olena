package olenastudy.app.ui.math

import olenastudy.app.data.practice.PracticeQueue
import olenastudy.app.data.practice.practiceStorage
import olenastudy.app.domain.practice.PracticeActivities
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.clickable
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import olenastudy.app.data.math.MathChest
import olenastudy.app.data.math.MathLocalStore
import olenastudy.app.domain.math.ArcadeClock
import olenastudy.app.domain.math.MasteryProgress
import olenastudy.app.domain.math.MathAssessment
import olenastudy.app.domain.math.MathBank
import olenastudy.app.domain.math.MathEngine
import olenastudy.app.domain.math.MathMilestone
import olenastudy.app.domain.math.MathNotation
import olenastudy.app.domain.math.MathPhase
import olenastudy.app.domain.math.MathQuestion
import olenastudy.app.domain.math.masteryCompletion
import olenastudy.app.domain.math.unlockedMasteryCourse
import olenastudy.app.sound.Cue
import olenastudy.app.sound.rememberCuePlayer
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.HelenaLoading

private enum class ArcadeStatus { Ready, Countdown, Playing, Leaving }

private data class Round(
    val question: MathQuestion?,
    val progress: MasteryProgress,
    val points: Int,
    val streak: Int,
    val lives: Int,
    val bank: Double,
    val elapsed: Double,
)

private data class Feedback(val result: MathAssessment, val choice: Double?)

internal data class MissedMathQuestion(val id: String, val question: MathQuestion, val choice: Double?)

private val SYMBOLS = listOf("+", "−", "×", "÷", "=", "%", "π", "√", "∑", "∞", "±", "∫")

/** Tons dos quatro botões de resposta (`data-tone`): face e dobra. */
internal val AnswerTones = listOf(
    Color(0xFF83D9CD) to Color(0xFF287F83),
    Color(0xFFFFC099) to Color(0xFFB36049),
    Color(0xFFF9D66F) to Color(0xFFB38B29),
    Color(0xFF9CC7EE) to Color(0xFF4076AC),
)

/**
 * MathArcade (src/components/math-arcade.tsx): pronto, contagem 3-2-1, partida com relógio por questão e
 * reserva da rodada, três chances, desafio final, revisão com o Oliver e resultado com pontos, XP e Poeira.
 */
@Composable
internal fun MathArcade(
    bank: MathBank,
    store: MathLocalStore,
    courseId: String,
    avatarId: String,
    onBack: () -> Unit,
    onNextCourse: (String) -> Unit,
    onChestReturn: (String, Offset) -> Unit,
) {
    val reduce = LocalReduceMotion.current
    val engine = remember(bank) { MathEngine(bank) }
    val course = remember(courseId) { bank.course(courseId) }
    val tone = remember(courseId) { CourseTone(hexColor(course.color), hexColor(course.shade), hexColor(course.light)) }
    val nextCourse = bank.courses.getOrNull(bank.courses.indexOfFirst { it.id == courseId } + 1)
    val sound = rememberCuePlayer()
    val scope = rememberCoroutineScope()

    var round by remember {
        mutableStateOf(Round(null, store.progress(courseId), 0, 0, ArcadeClock.LIVES, ArcadeClock.RESERVE, 0.0))
    }
    var status by remember { mutableStateOf(ArcadeStatus.Ready) }
    var countdown by remember { mutableIntStateOf(ArcadeClock.COUNTDOWN) }
    var feedback by remember { mutableStateOf<Feedback?>(null) }
    var error by remember { mutableStateOf("") }
    var milestone by remember { mutableStateOf<MathMilestone?>(null) }
    var completedCourse by remember { mutableStateOf(false) }
    val missed = remember { mutableStateListOf<MissedMathQuestion>() }
    var reviewDone by remember { mutableStateOf(false) }
    var storageWarning by remember { mutableStateOf(false) }
    var earnedChest by remember { mutableStateOf<MathChest?>(null) }
    var rewardXp by remember { mutableIntStateOf(0) }
    var roundId by remember { mutableStateOf("") }
    var answerSequence by remember { mutableIntStateOf(0) }
    var answerLock by remember { mutableStateOf(false) }
    // activeClock da web: início monotônico da questão, com o tempo e a reserva de partida.
    var clockStart by remember { mutableStateOf<Triple<Long, Double, Double>?>(null) }

    val finished = status == ArcadeStatus.Playing && feedback == null && (round.lives == 0 || completedCourse)
    val reviewing = finished && round.lives == 0 && missed.isNotEmpty() && !reviewDone
    val question = round.question
    val questionClock = question?.let { maxOf(0.0, it.budget - round.elapsed * it.drain) } ?: 0.0
    val clock = minOf(questionClock, round.bank)

    fun elapsedNow(): Double = clockStart?.let { (at, elapsed, _) -> elapsed + (SystemClock.elapsedRealtime() - at) / 1000.0 } ?: round.elapsed

    // Contagem 3, 2, 1 com um bipe por número.
    LaunchedEffect(status, countdown) {
        if (status != ArcadeStatus.Countdown) return@LaunchedEffect
        sound.play(
            when (countdown) {
                3 -> Cue.Count3
                2 -> Cue.Count2
                else -> Cue.Count1
            },
        )
        delay(1000)
        if (countdown == 1) status = ArcadeStatus.Playing else countdown -= 1
    }

    // Relógio: a cada 100 ms, o tempo da questão e a reserva que escoa junto.
    LaunchedEffect(status, feedback, milestone, error, finished, question) {
        if (status != ArcadeStatus.Playing || feedback != null || milestone != null || error.isNotEmpty() || finished || question == null) {
            clockStart = null
            return@LaunchedEffect
        }
        val start = Triple(SystemClock.elapsedRealtime(), round.elapsed, round.bank)
        clockStart = start
        while (true) {
            delay(100)
            val elapsed = start.second + (SystemClock.elapsedRealtime() - start.first) / 1000.0
            val bankLeft = maxOf(0.0, start.third - (elapsed - start.second) * question.drain)
            round = round.copy(elapsed = elapsed, bank = bankLeft)
        }
    }

    // Fim da rodada: som, pontos do lugar (uma vez por rodada) e XP.
    LaunchedEffect(finished) {
        if (!finished) return@LaunchedEffect
        sound.play(Cue.MathFinish)
        try {
            val saved = store.finishMathPlace(courseId, roundId, round.points)
            earnedChest = saved.chests.firstOrNull { it.id == roundId }
        } catch (_: Exception) {
            storageWarning = true
        }
        if (round.points > 0) {
            val xp = ArcadeClock.xp(round.points)
            runCatching { store.recordXp(roundId, xp, System.currentTimeMillis()) }
            rewardXp = xp
        }
    }

    LaunchedEffect(status) {
        if (status != ArcadeStatus.Leaving) return@LaunchedEffect
        if (!reduce) delay(650)
        onBack()
    }

    fun start() {
        if (!unlockedMasteryCourse(courseId, store.readMathGame())) {
            error = "Complete o lugar anterior para liberar esta partida."
            return
        }
        earnedChest = null
        if (answerLock) return
        sound.play(Cue.MathStart)
        error = ""
        milestone = null
        completedCourse = false
        missed.clear()
        reviewDone = false
        try {
            val progress = store.progress(courseId)
            val q = engine.nextMasteryQuestion(courseId, progress)
            round = Round(q, progress, 0, 0, ArcadeClock.LIVES, ArcadeClock.RESERVE, 0.0)
            feedback = null
            rewardXp = 0
            roundId = "math:$courseId:${UUID.randomUUID()}"
            answerSequence = 0
            countdown = ArcadeClock.COUNTDOWN
            status = ArcadeStatus.Countdown
        } catch (cause: Exception) {
            error = cause.message ?: "Não foi possível preparar a conta."
        }
    }

    val practice = remember(store) { PracticeQueue(store.practiceStorage()) }

    fun answer(choice: Double, forcedTimeout: Boolean = false) {
        val q = round.question ?: return
        if (status != ArcadeStatus.Playing || finished || answerLock || feedback != null || milestone != null) return
        val started = clockStart
        val elapsed = elapsedNow()
        val bankLeft = started?.let { maxOf(0.0, it.third - (elapsed - it.second) * q.drain) } ?: round.bank
        val timeLimit = minOf(
            q.budget.toDouble() / q.drain,
            started?.let { it.second + it.third / q.drain } ?: (elapsed + bankLeft / q.drain),
        )
        val timedOut = forcedTimeout || elapsed >= timeLimit
        answerLock = true
        error = ""
        try {
            val result = engine.assessMastery(courseId, round.progress, q, choice, minOf(120.0, elapsed), round.streak, timedOut)
            val points = round.points + result.points
            val progress = result.progress.copy(best = maxOf(result.progress.best, points))
            storageWarning = !store.save(courseId, progress)
            answerSequence += 1
            val attemptId = "$roundId:${q.seed}:$answerSequence"
            val completedModule = (0 until 6).firstOrNull { progress.confirmed and (1 shl it) != 0 && round.progress.confirmed and (1 shl it) == 0 }
            practice.add(PracticeActivities.math(attemptId, courseId, course.subject, result.correct, completedModule, System.currentTimeMillis()))
            if (!result.correct) missed.add(MissedMathQuestion(attemptId, q, if (result.timedOut) null else choice))
            val missedTurn = result.timedOut
            sound.play(if (missedTurn) Cue.MathTimeout else if (result.correct) Cue.MathCorrect else Cue.MathWrong)
            val enteringFinal = result.question.phase == MathPhase.Final && q.phase != MathPhase.Final
            round = round.copy(
                elapsed = elapsed,
                progress = progress,
                points = points,
                streak = result.streak,
                lives = round.lives - if (result.correct) 0 else 1,
                bank = ArcadeClock.reserve(bankLeft, result.correct, missedTurn, result.fast, enteringFinal),
            )
            feedback = Feedback(result, if (missedTurn) null else choice)
            scope.launch {
                delay(if (result.correct) 650 else 1300)
                round = round.copy(question = result.question, elapsed = 0.0)
                feedback = null
                if (enteringFinal) sound.play(Cue.MathStart)
                result.milestone?.let {
                    milestone = it
                    completedCourse = it.courseComplete
                    sound.play(Cue.MathMastery)
                }
                answerLock = false
            }
        } catch (_: Exception) {
            error = "Não foi possível avaliar esta conta. Tente novamente ou volte à ilha."
            answerLock = false
        }
    }

    // Tempo esgotado: responde sozinho com a primeira alternativa errada.
    LaunchedEffect(clock <= 0, question, status, finished, feedback, milestone, error) {
        val q = question ?: return@LaunchedEffect
        if (clock > 0 || status != ArcadeStatus.Playing || finished || feedback != null || milestone != null || error.isNotEmpty()) return@LaunchedEffect
        answer(q.choices.first { it != q.answer }, true)
    }

    val reviewingBg = reviewing
    val statusIcons = LocalMathStatusIcons.current
    val darkIcons = reviewing && !OlenaTheme.colors.isDark
    androidx.compose.runtime.SideEffect { statusIcons(darkIcons) }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            // math-arrive 0,65 s ao abrir; is-leaving: math-depart 0,65 s.
            .cssAnimation(status == ArcadeStatus.Leaving, if (status == ArcadeStatus.Leaving) MathKeyframes.depart else MathKeyframes.arrive, 650)
            .background(if (reviewingBg) OlenaTheme.colors.page else tone.shade)
            .semantics { contentDescription = "Desafio de Matemática" },
    ) {
        val vw = maxWidth
        val vh = maxHeight
        ArcadeBackdrop(tone, placeArt(courseId), vw, vh, dim = reviewingBg)

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .then(if (reviewing) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(top = 85.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (reviewing) Arrangement.Top else Arrangement.Center,
        ) {
            val stageWidth = if (reviewing) vw else vw * 0.9f
            Box(Modifier.width(stageWidth)) {
                when {
                    status == ArcadeStatus.Ready || status == ArcadeStatus.Leaving && question == null -> ReadyView(courseId, avatarId, onStart = ::start)
                    status == ArcadeStatus.Countdown -> CountdownView(avatarId, countdown)
                    milestone != null -> MasteryView(
                        milestone = milestone!!,
                        avatarId = avatarId,
                        tone = tone,
                        nextTitle = nextCourse?.title,
                        nextTopic = course.topics.getOrNull(masteryCompletion(round.progress).level) ?: "",
                        onContinue = { milestone = null },
                    )
                    reviewing -> MathMistakeReview(
                        items = missed.toList(),
                        bank = bank,
                        onDone = { reviewDone = true },
                        onSound = { sound.play(it) },
                    )
                    finished -> ArcadeResults(
                        points = round.points,
                        avatarId = avatarId,
                        tone = tone,
                        topic = course.topics.getOrNull(masteryCompletion(round.progress).level) ?: "",
                        dust = earnedChest != null,
                        brightDust = round.points > MathLocalStore.COMMON_CHEST_POINTS,
                        blockedDust = round.points >= MathLocalStore.COMMON_CHEST_POINTS && !storageWarning,
                        onRetry = ::start,
                        onScoreComplete = { sound.play(Cue.MathXp) },
                        onCollectDust = { origin ->
                            sound.play(Cue.ChestUnlock)
                            onChestReturn(roundId, origin)
                        },
                        extra = if (completedCourse && nextCourse != null) {
                            { MathActionButton("Explorar ${nextCourse.title}", secondary = true, trailingArrow = true) { onNextCourse(nextCourse.id) } }
                        } else null,
                    )
                    question != null -> PlayingView(
                        round = round,
                        question = question,
                        clock = clock,
                        questionClock = questionClock,
                        feedback = feedback,
                        avatarId = avatarId,
                        tone = tone,
                        enabled = feedback == null && error.isEmpty(),
                        onAnswer = { answer(it) },
                    )
                }
            }
            if (error.isNotEmpty()) {
                Column(
                    Modifier.padding(top = 16.dp).widthIn(max = 340.dp).semantics { liveRegion = LiveRegionMode.Assertive },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(error, color = Color(0xFFFFF7E5), fontFamily = ManropeFamily, fontSize = 14.sp, textAlign = TextAlign.Center)
                    MathActionButton("Tentar novamente", secondary = true) {
                        error = ""
                        if (round.question == null || status == ArcadeStatus.Ready) start()
                    }
                }
            }
            if (storageWarning) {
                Text(
                    "Não foi possível salvar seu avanço neste aparelho.",
                    Modifier.padding(top = 12.dp),
                    color = Color(0xFFFFF7E5), fontFamily = ManropeFamily, fontSize = 13.sp, textAlign = TextAlign.Center,
                )
            }
        }

        WorldBackButton(
            "Voltar às ilhas",
            enabled = status != ArcadeStatus.Leaving,
            modifier = Modifier.statusBarsPadding().padding(start = 18.dp, top = 18.dp),
        ) { status = ArcadeStatus.Leaving }

        if (finished && rewardXp > 0) {
            MathRewardNotice(rewardXp, deferred = reviewing, modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Cenário

@Composable
internal fun ArcadeBackdrop(tone: CourseTone, art: Int, vw: Dp, vh: Dp, dim: Boolean) {
    val dimAlpha = if (dim) 0.04f else 1f
    Canvas(Modifier.fillMaxSize().graphicsLayer { this.alpha = dimAlpha }) {
        val w = size.width
        val h = size.height
        // ::before: cor do lugar a 45%, recortada em zigue-zague.
        drawPath(
            Path().apply {
                moveTo(0f, 0f); lineTo(w * .7f, 0f); lineTo(w * .47f, h * .24f); lineTo(w, h * .4f)
                lineTo(w, h); lineTo(0f, h); lineTo(0f, h * .7f); lineTo(w * .29f, h * .49f); close()
            },
            tone.color.copy(alpha = .45f),
        )
        // .math-game-floor: inset 60% 0 0, cor clara a 12%.
        val top = h * .6f
        val fh = h - top
        drawPath(
            Path().apply {
                moveTo(0f, top + fh * .15f); lineTo(w * .4f, top); lineTo(w, top + fh * .45f)
                lineTo(w, h); lineTo(0f, h); close()
            },
            tone.light.copy(alpha = .12f),
        )
    }
    if (!dim) {
        // .math-game-landscape: o lugar ao fundo, inclinado, a 9%.
        Image(
            painterResource(art),
            null,
            Modifier
                // medido na web (360 x 760): caixa girada em x 85, y 631, 352 de largura.
                .offset(x = vw * .236f, y = vh - 129.dp)
                .width(vw * .9f)
                .graphicsLayer { alpha = .09f; rotationZ = -12f },
            contentScale = ContentScale.FillWidth,
        )
        // .math-background-symbols
        Box(Modifier.fillMaxSize().graphicsLayer { this.alpha = .1f }) {
            SYMBOLS.forEachIndexed { i, s ->
                Text(
                    s,
                    Modifier
                        .offset(x = vw * ((i % 4) * .28f - .01f), y = vh * ((i / 4) * .34f + .1f))
                        .graphicsLayer { rotationZ = i * 17f - 15f },
                    color = tone.light, fontSize = 40.sp, fontWeight = FontWeight.Black, fontFamily = ManropeFamily,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Pronto e contagem

@Composable
private fun ReadyView(courseId: String, avatarId: String, onStart: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Box(Modifier.size(288.dp, 372.dp)) {
            // .math-course-emblem: o lugar animado. A imagem flutua (math-float 4 s) só enquanto o canvas
            // não está pronto; depois ela fica transparente e o canvas, que não flutua, assume.
            MathPlaceScene(
                course = courseId,
                active = true,
                animate = true,
                modifier = Modifier.size(288.dp).align(Alignment.TopCenter).offset(y = 40.dp),
                imageModifier = Modifier.cssLoop(MathKeyframes.float, 4000, CssEaseInOut),
            )
            MathPortrait(avatarId, 135.dp, Modifier.align(Alignment.BottomEnd).offset(x = 7.dp, y = (-17).dp).graphicsLayer { rotationZ = -8f })
        }
        MathActionButton(
            "Vamos calcular!",
            modifier = Modifier.size(220.dp, 58.dp),
            fontSize = 16,
            leading = { StartIcon(Modifier.size(32.dp)) },
            onClick = onStart,
        )
    }
}

@Composable
internal fun CountdownView(avatarId: String, value: Int) {
    Column(
        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive; contentDescription = "$value" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        MathPortrait(avatarId, 150.dp)
        // Na web o dígito sai com 16 px dentro de uma caixa de 140; aqui segue o tamanho desenhado.
        Box(Modifier.height(140.dp), contentAlignment = Alignment.Center) {
            // <span key={countdown}>: math-count 0,9 s a cada número.
            Box(Modifier.cssAnimation(value, MathKeyframes.count, 900)) {
                PaperDigitRun(value.toString(), 16.dp, ArcadeDigits)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Partida

private val StatShape = RoundedCornerShape(topStart = 6.dp, topEnd = 16.dp, bottomEnd = 4.dp, bottomStart = 6.dp)

@Composable
internal fun Modifier.statBox(): Modifier = this
    .drawBehind {
        val o = StatShape.createOutline(size, layoutDirection, this)
        translate(0f, 4.dp.toPx()) { drawOutline(o, Color(0x22000000)) }
    }
    .clip(StatShape)
    .background(Color(0x12FFFFFF))
    .padding(7.dp)

@Composable
private fun PlayingView(
    round: Round,
    question: MathQuestion,
    clock: Double,
    questionClock: Double,
    feedback: Feedback?,
    avatarId: String,
    tone: CourseTone,
    enabled: Boolean,
    onAnswer: (Double) -> Unit,
) {
    val expression = remember(question.expression) { MathNotation.format(question.expression) }
    Column(Modifier.fillMaxWidth()) {
        // Pontos, relógio e chances.
        Row(Modifier.fillMaxWidth().height(42.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.statBox().semantics { contentDescription = "${round.points} pontos" },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                PointsStar(Modifier.size(24.dp, 25.dp))
                MathNumber(round.points.toDouble(), 28.dp, ArcadeDigits, Color(0xFFFFF5D9))
            }
            Spacer(Modifier.weight(1f))
            val seconds = ceil(clock).toInt()
            Row(
                Modifier.statBox().semantics {
                    contentDescription = seconds.toString() + if (round.bank < questionClock) " segundos restantes na rodada" else " segundos para esta conta"
                },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ClockIcon(Modifier.size(24.dp, 25.dp), page = tone.shade)
                MathNumber(seconds.toDouble(), 28.dp, ArcadeDigits, Color(0xFFFFF5D9))
                SecondsUnit(Modifier.size(12.dp, 19.dp), ArcadeSecondsTone)
            }
            Spacer(Modifier.weight(1f))
            Hearts(round.lives, breaking = feedback != null && !feedback.result.correct)
        }
        // Reserva de tempo.
        Box(
            Modifier
                .padding(top = 22.dp)
                .fillMaxWidth()
                .height(11.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0x44000000))
                .semantics { contentDescription = "Reserva de tempo, ${minOf(60, round.bank.roundToInt())} de 60" },
        ) {
            val ratio = (round.bank / 60.0).coerceIn(0.0, 1.0).toFloat()
            Canvas(Modifier.fillMaxWidth(ratio).fillMaxHeight()) {
                val cut = 6.dp.toPx()
                drawPath(
                    Path().apply { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width - cut, size.height); lineTo(0f, size.height); close() },
                    tone.light,
                )
            }
        }
        // Pergunta.
        Box(Modifier.fillMaxWidth().padding(top = 22.dp)) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 15.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Text(
                    question.topic,
                    color = tone.light, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                    letterSpacing = (0.04f * 16).sp, lineHeight = 22.sp,
                )
                if (question.phase != MathPhase.Practice) PhaseBadge(question, round.progress)
                QuestionLine(expression, question, tone)
                if (round.streak > 3) Insane(round.streak)
                if (feedback?.result?.timedOut == true) TimeoutReaction(feedback.result.message)
            }
            MathPortrait(avatarId, 50.dp, Modifier.align(Alignment.TopEnd))
        }
        // Respostas.
        AnswerGrid(
            choices = question.choices,
            pressed = feedback?.choice,
            correct = feedback?.result?.correct,
            enabled = enabled,
            onAnswer = onAnswer,
            reaction = { choice ->
                if (feedback != null && feedback.choice == choice) {
                    AnswerReaction(
                        correct = feedback.result.correct,
                        message = feedback.result.message,
                        points = feedback.result.points,
                        answer = question.answer,
                    )
                }
            },
        )
    }
}

@Composable
internal fun Hearts(lives: Int, breaking: Boolean) {
    Row(
        Modifier.semantics { contentDescription = "$lives chances restantes" },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        repeat(3) { i ->
            val isBreaking = breaking && i == lives
            val empty = i >= lives && !isBreaking
            Box(Modifier.size(25.dp, 24.dp).graphicsLayer { alpha = if (empty) .17f else 1f }) {
                if (isBreaking) {
                    // .is-breaking: as duas metades recortadas caem em 1,2 s (math-heart-left/right).
                    Canvas(Modifier.fillMaxSize().cssAnimation(lives, MathKeyframes.heartLeft, 1200)) {
                        clipHalf(left = true) { drawSvg(50f, 48f, HeartLayers) }
                    }
                    Canvas(Modifier.fillMaxSize().cssAnimation(lives, MathKeyframes.heartRight, 1200)) {
                        clipHalf(left = false) { drawSvg(50f, 48f, HeartLayers) }
                    }
                } else {
                    val grey = empty
                    Canvas(Modifier.fillMaxSize()) {
                        drawSvg(50f, 48f, if (grey) HeartLayers.map { it.first to it.second.grey() } else HeartLayers)
                    }
                }
            }
        }
    }
}

private fun Color.grey(): Color {
    val l = red * .299f + green * .587f + blue * .114f
    return Color(l, l, l, alpha)
}

/** clip-path das metades: esquerda polygon(0 0, 55% 0, 43% 40%, 60% 60%, 45% 100%, 0 100%), direita o resto. */
private fun DrawScope.clipHalf(left: Boolean, block: DrawScope.() -> Unit) {
    val w = size.width
    val h = size.height
    val crack = listOf(Offset(w * .55f, 0f), Offset(w * .43f, h * .4f), Offset(w * .6f, h * .6f), Offset(w * .45f, h))
    val path = Path().apply {
        if (left) {
            moveTo(0f, 0f); crack.forEach { lineTo(it.x, it.y) }; lineTo(0f, h)
        } else {
            moveTo(w, 0f); lineTo(w, h); crack.reversed().forEach { lineTo(it.x, it.y) }
        }
        close()
    }
    clipPath(path) { block() }
}

@Composable
private fun PhaseBadge(question: MathQuestion, progress: MasteryProgress) {
    val final = question.phase == MathPhase.Final
    Row(
        Modifier.semantics {
            contentDescription = if (final) "Desafio final, questão ${(question.position ?: 0) + 1} de 5. Acerte quatro para avançar."
            else "Revanche: outra questão para reforçar esta habilidade."
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            if (final) "Final: 4 acertos em 5" else "Revanche",
            color = Color(0xFFFFF5D9), fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp,
        )
        if (final) {
            val position = question.position ?: 0
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(5) { i ->
                    val color = when {
                        i < position -> if (((progress.final?.correct ?: 0) and (1 shl i)) != 0) Color(0xFFA779EF) else Color(0xFFFF7485)
                        i == position -> Color(0xFFFACC15)
                        else -> Color(0xFF51465D)
                    }
                    // transition: background-color 180ms ease, transform 180ms ease.
                    val reduce = LocalReduceMotion.current
                    val shown by androidx.compose.animation.animateColorAsState(color, tween(if (reduce) 0 else 180, easing = CssEase), label = "peça-$i")
                    val lift by androidx.compose.animation.core.animateDpAsState(if (i == position) (-2).dp else 0.dp, tween(if (reduce) 0 else 180, easing = CssEase), label = "peça-y-$i")
                    Canvas(Modifier.size(11.dp, 9.dp).offset(y = lift)) {
                        drawPath(
                            Path().apply {
                                moveTo(size.width * .1f, 0f); lineTo(size.width, 0f); lineTo(size.width * .9f, size.height); lineTo(0f, size.height); close()
                            },
                            shown,
                        )
                    }
                }
            }
        }
    }
}

/** h1 da questão: dígitos de papel claros, texto na cor clara do lugar e, sem "?", o "= ?" final. */
@Composable
private fun QuestionLine(expression: String, question: MathQuestion, tone: CourseTone) {
    val long = expression.length > 24
    val fontSize = if (long) 22.dp else 28.8.dp
    val density = LocalDensity.current
    val sp = with(density) { fontSize.toSp() }
    val textStyle = TextStyle(
        color = tone.light, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = sp,
        shadow = Shadow(Color(0x55000000), Offset(with(density) { 2.dp.toPx() }, with(density) { 4.dp.toPx() }), 0f),
    )
    val showEquals = !question.expression.contains("?") && !Regex("[a-zA-ZÀ-ÿ]").containsMatchIn(question.expression)
    androidx.compose.foundation.layout.FlowRow(
        Modifier.fillMaxWidth().semantics { heading(); contentDescription = expression },
        horizontalArrangement = Arrangement.spacedBy(fontSize * .08f, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.Center,
    ) {
        // .math-expression: as partes ficam juntas (0,08 em); entre expressão, "=" e "?" o h1 usa 14.
        ExpressionParts(expression, fontSize, ArcadeDigits, textStyle)
        if (showEquals) {
            // o h1 separa expressão, "=" e "?" por 14.
            Text("=", style = textStyle, modifier = Modifier.align(Alignment.CenterVertically).padding(start = 14.dp - fontSize * .08f))
            QuestionMark(Modifier.padding(start = 14.dp - fontSize * .08f).size(fontSize * .6f * 1.2f, fontSize * .95f * 1.05f).align(Alignment.CenterVertically))
        }
    }
}

/** MathExpression: números em dígitos de papel, "?" como a interrogação de papel e o resto como texto. */
@Composable
internal fun ExpressionParts(value: String, fontSize: Dp, digits: olenastudy.app.ui.components.GlyphColors, textStyle: TextStyle) {
    for (part in Regex("[0-9]+|\\?|[^0-9?]+").findAll(value).map { it.value }) {
        when {
            part[0].isDigit() -> Box(Modifier.height(fontSize * 1.4f), contentAlignment = Alignment.Center) { PaperDigitRun(part, fontSize, digits) }
            part == "?" -> Box(Modifier.height(fontSize * 1.4f), contentAlignment = Alignment.Center) {
                QuestionMark(Modifier.size(fontSize * .72f, fontSize))
            }
            else -> for (word in part.split(Regex("(?<= )"))) if (word.isNotEmpty()) {
                Box(Modifier.height(fontSize * 1.4f), contentAlignment = Alignment.Center) { Text(word, style = textStyle, softWrap = false) }
            }
        }
    }
}

/** Cometa turquesa do combo de acertos. O fogo é só da sequência de dias. */
@Composable
private fun ComboComet(modifier: Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val unit = size.width / 32f
        fun shape(color: Color, vararg p: Float) {
            val path = androidx.compose.ui.graphics.Path()
            path.moveTo(p[0] * unit, p[1] * unit)
            for (i in 2 until p.size step 2) path.lineTo(p[i] * unit, p[i + 1] * unit)
            path.close()
            drawPath(path, color)
        }
        shape(Color(0xFF0F766E), 0f, 2f, 19f, 11f, 14f, 20f)
        shape(Color(0xFF2DD4BF), 3f, 13f, 20f, 12f, 17f, 23f)
        shape(Color(0xFF99F6E4), 9f, 27f, 17f, 16f, 23f, 23f)
        shape(Color(0xFF2DD4BF), 22f, 8f, 25f, 15f, 32f, 18f, 25f, 21f, 22f, 28f, 19f, 21f, 12f, 18f, 19f, 15f)
        shape(Color.White, 22f, 13f, 24f, 16f, 27f, 18f, 24f, 20f, 22f, 23f, 20f, 20f, 17f, 18f, 20f, 16f)
    }
}

@Composable
internal fun Insane(streak: Int) {
    // .math-insane: math-cheer 0,4 s ao aparecer; a chama em math-fire 0,5 s alternate infinite.
    Row(
        Modifier.cssAnimation(Unit, MathKeyframes.cheer, 400).semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ComboComet(Modifier.size(30.dp, 28.dp).cssLoop(MathKeyframes.fire, 500, alternate = true))
        Text("VOCÊ ESTÁ INSANO! ", color = Color(0xFFFFF5D9), fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 14.sp)
        Text("$streak×", color = Color(0xFFFACC15), fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 16.sp)
    }
}

/** .math-timeout-reaction: sem balão, texto #ffe9a1 sobre o cenário, mensagem e "−4 s" lado a lado (gap 12). */
@Composable
internal fun TimeoutReaction(message: String) {
    val ink = Color(0xFFFFE9A1)
    Row(
        Modifier
            .cssAnimation(message, MathKeyframes.cheer, 400)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(message, color = ink, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("−", color = ink, fontFamily = ManropeFamily, fontSize = 24.sp)
            PaperDigitRun("4", 24.dp, ArcadeDigits)
            SecondsUnit(Modifier.size(18.dp, 24.dp), ArcadeSecondsTone)
        }
    }
}

private val BubbleShape = RoundedCornerShape(topStart = 7.dp, topEnd = 18.dp, bottomEnd = 4.dp, bottomStart = 7.dp)

internal fun Modifier.reactionBubble(wrong: Boolean): Modifier = this
    .width(140.dp)
    .drawBehind {
        val o = BubbleShape.createOutline(size, layoutDirection, this)
        translate(0f, 5.dp.toPx()) { drawOutline(o, if (wrong) Color(0xFFBA6E69) else Color(0xFFBE9B59)) }
        drawOutline(o, if (wrong) Color(0xFFFFE0D1) else Color(0xFFFFF4CC))
    }
    .padding(6.dp)

@Composable
private fun AnswerReaction(correct: Boolean, message: String, points: Int, answer: Double) {
    val ink = if (correct) Color(0xFF244553) else Color(0xFF78383A)
    // math-reaction 0,3 s: sobe 15 e cresce de 0,8.
    Column(Modifier.cssAnimation(Unit, MathKeyframes.reaction, 300).reactionBubble(wrong = !correct).semantics { liveRegion = LiveRegionMode.Polite }) {
        Text(message, color = ink, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, lineHeight = 14.sp)
        // span: font-size 25, gap 3; ícone 22 x 22 e dígitos de 1em.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            if (correct) {
                PointsStar(Modifier.size(22.dp, 22.dp))
                Text("+", color = ink, fontFamily = ManropeFamily, fontSize = 25.sp)
                MathNumber(points.toDouble(), 25.dp, AnswerDigits, ink)
            } else {
                Text("Era", color = ink, fontFamily = ManropeFamily, fontSize = 25.sp)
                MathNumber(answer, 25.dp, AnswerDigits, ink)
            }
        }
    }
}

private val AnswerShape = RoundedCornerShape(topStart = 7.dp, topEnd = 24.dp, bottomEnd = 5.dp, bottomStart = 7.dp)

/** `.math-answers`: grade de 2 colunas (14 entre colunas, 22 entre linhas), botões de 105 de altura. */
@Composable
internal fun AnswerGrid(
    choices: List<Double>,
    pressed: Double?,
    correct: Boolean?,
    enabled: Boolean,
    onAnswer: (Double) -> Unit,
    reaction: @Composable (Double) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(22.dp)) {
        for (row in choices.indices.chunked(2)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                for (index in row) {
                    val choice = choices[index]
                    Box(Modifier.weight(1f)) {
                        AnswerButton(
                            index = index,
                            choice = choice,
                            feedback = if (pressed == choice) correct else null,
                            enabled = enabled,
                            onClick = { onAnswer(choice) },
                        )
                        Box(Modifier.align(Alignment.TopCenter).offset(y = (-38).dp)) { reaction(choice) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnswerButton(index: Int, choice: Double, feedback: Boolean?, enabled: Boolean, onClick: () -> Unit) {
    val text = mathNumberText(choice)
    val digitSize = if (text.length > 4) 30.dp else 40.dp
    AnswerShell(index, feedback, enabled, "Resposta $text", onClick) {
        MathNumber(choice, digitSize, AnswerDigits, Color(0xFF292432), Modifier.align(Alignment.Center))
    }
}

/** Corpo do botão de resposta de papel (face, dobra, número do botão e movimento); o conteúdo vem de fora. */
@Composable
internal fun AnswerShell(index: Int, feedback: Boolean?, enabled: Boolean, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, minHeight: Dp = 105.dp, content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) {
    val (face, depth) = AnswerTones[index % 4]
    // :active desce 5 e a sombra vira 2 (transition 0,17 s); data-feedback: math-cheer ou math-sigh 0,4 s.
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val reduce = LocalReduceMotion.current
    val press by androidx.compose.animation.core.animateFloatAsState(if (pressed) 1f else 0f, tween(if (reduce) 0 else 170, easing = CssEase), label = "resposta")
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .cssAnimation(feedback, feedback?.let { if (it) MathKeyframes.cheer else MathKeyframes.sigh }, 400)
            .graphicsLayer { translationY = 5.dp.toPx() * press }
            .drawBehind {
                val o = AnswerShape.createOutline(size, layoutDirection, this)
                translate(0f, 12.dp.toPx()) { drawOutline(o, Color(0x22000000).copy(alpha = 0x22 / 255f * (1 - press))) }
                translate(0f, (7 - 5 * press).dp.toPx()) { drawOutline(o, depth) }
            }
            .clip(AnswerShape)
            .background(face)
            .border(1.dp, Color(0x55FFFFFF), AnswerShape)
            .drawBehind {
                // brilho (#ffffff40) e dobra de 28 no canto inferior direito.
                drawPath(
                    // clip-path: polygon(0 0, 30% 0, 0 85%, 0 100%, 100% 0, 100% 20%, 40% 65%)
                    Path().apply {
                        val w = size.width; val h = size.height
                        moveTo(0f, 0f); lineTo(w * .3f, 0f); lineTo(0f, h * .85f); lineTo(0f, h); lineTo(w, 0f); lineTo(w, h * .2f); lineTo(w * .4f, h * .65f); close()
                    },
                    Color(0x40FFFFFF),
                )
                val f = 28.dp.toPx()
                drawPath(
                    Path().apply { moveTo(size.width, size.height - f); lineTo(size.width, size.height); lineTo(size.width - f, size.height); close() },
                    depth.copy(alpha = .4f),
                )
            }
            .semantics { contentDescription = description }
            .clickable(interactionSource = source, indication = null, enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick),
    ) {
        Text(
            "${index + 1}",
            Modifier.padding(start = 14.dp, top = 10.dp),
            color = Color(0xA6254353), fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 13.sp,
        )
        content()
    }
}

// ---------------------------------------------------------------------------------------------
// Etapa superada, resultado e aviso de XP

/** .math-result-burst: 16 losangos (13 x 22) saem do centro, a 38% da altura, em 1,6 s, um a cada 30 ms. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.Burst(tone: CourseTone) {
    if (LocalReduceMotion.current) return
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(1600 + 15 * 30, easing = LinearEasing)) }
    Canvas(Modifier.matchParentSize()) {
        val total = (1600 + 15 * 30).toFloat()
        val center = Offset(size.width / 2, size.height * .38f)
        val w = 13.dp.toPx()
        val h = 22.dp.toPx()
        repeat(16) { i ->
            val local = ((t.value * total - i * 30) / 1600f).coerceIn(0f, 1f)
            if (local <= 0f || local >= 1f) return@repeat
            // ease (cubic-bezier(.25,.1,.25,1)) aproximada por suavização.
            val e = local * local * (3 - 2 * local)
            val alpha = if (local < .3f) local / .3f else 1 - (local - .3f) / .7f
            val distance = (60 + 220 * e).dp.toPx()
            rotate(i * 22.5f, center) {
                val cy = center.y - distance
                drawPath(
                    Path().apply { moveTo(center.x, cy - h / 2); lineTo(center.x + w / 2, cy); lineTo(center.x, cy + h / 2); lineTo(center.x - w / 2, cy); close() },
                    tone.light.copy(alpha = alpha.coerceIn(0f, 1f)),
                )
            }
        }
    }
}

private val CardShape = RoundedCornerShape(topStart = 8.dp, topEnd = 30.dp, bottomEnd = 5.dp, bottomStart = 22.dp)

@Composable
private fun MasteryView(milestone: MathMilestone, avatarId: String, tone: CourseTone, nextTitle: String?, nextTopic: String, onContinue: () -> Unit) {
    // .math-mastery: math-arrive 0,5 s.
    Box(Modifier.fillMaxWidth().cssAnimation(Unit, MathKeyframes.arrive, 500).semantics { liveRegion = LiveRegionMode.Polite }) {
        Burst(tone)
        Column(
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    val o = CardShape.createOutline(size, layoutDirection, this)
                    translate(0f, 8.dp.toPx()) { drawOutline(o, Color(0xFFD7CBB6)) }
                    drawOutline(o, Color(0xFFFFF9EF))
                    val c = 48.dp.toPx()
                    drawPath(Path().apply { moveTo(size.width - c, 0f); lineTo(size.width, 0f); lineTo(size.width, c); close() }, Color(0xFFFFE88D))
                }
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MathPortrait(avatarId, 96.dp, Modifier.cssAnimation(Unit, MathKeyframes.cheer, 600))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PointsStar(Modifier.size(28.dp, 30.dp))
                PaperDigitRun("100", 30.dp, LightPageDigits)
                Text("%", color = Color(0xFF292432), fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 26.sp)
            }
            Text("Parabéns, você se superou!", Modifier.semantics { heading() }, color = Color(0xFF292432), fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, textAlign = TextAlign.Center)
            Text(milestone.topic, color = Color(0xFF7433E0), fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, textAlign = TextAlign.Center)
            Text("Etapa superada: treino variado e desafio final concluídos!", color = Color(0xFF5C5266), fontFamily = ManropeFamily, fontSize = 14.sp, textAlign = TextAlign.Center)
            Text(
                if (milestone.courseComplete) {
                    "Você concluiu as seis etapas deste lugar. " + (nextTitle?.let { "Próxima parada: $it." } ?: "Você chegou ao último lugar desta ilha!")
                } else "Próximo tema: $nextTopic.",
                color = Color(0xFF5C5266), fontFamily = ManropeFamily, fontSize = 14.sp, textAlign = TextAlign.Center,
            )
            MathActionButton(if (milestone.courseComplete) "Ver minha conquista" else "Continuar explorando", trailingArrow = true, onClick = onContinue)
        }
    }
}

@Composable
internal fun ArcadeResults(
    points: Int,
    avatarId: String,
    tone: CourseTone,
    topic: String,
    dust: Boolean,
    brightDust: Boolean,
    blockedDust: Boolean,
    onRetry: () -> Unit,
    onScoreComplete: () -> Unit,
    onCollectDust: (Offset) -> Unit,
    extra: (@Composable () -> Unit)?,
    message: String? = null,
    retryEnabled: Boolean = true,
) {
    val reduce = LocalReduceMotion.current
    var shown by remember(points) { mutableIntStateOf(if (reduce) points else 0) }
    LaunchedEffect(points) {
        val start = SystemClock.uptimeMillis()
        while (true) {
            val ratio = if (reduce) 1f else minOf(1f, (SystemClock.uptimeMillis() - start) / 1200f)
            shown = (points * (1 - (1 - ratio).pow(3))).roundToInt()
            if (ratio >= 1f) break
            delay(16)
        }
        if (points > 0) onScoreComplete()
    }
    Box(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        Burst(tone)
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MathPortrait(avatarId, 190.dp, Modifier.cssAnimation(Unit, MathKeyframes.cheer, 600))
            Row(
                Modifier.semantics { contentDescription = "$points pontos" },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PointsStar(Modifier.size(45.dp, 47.dp))
                PaperDigitRun(shown.toString(), 70.dp, ArcadeDigits)
            }
            Text(
                message ?: if (points > 0) "Você mandou bem!" else "A próxima tentativa é uma nova chance!",
                color = tone.light, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, textAlign = TextAlign.Center,
            )
            Text(topic, color = Color(0xFFFFF7E5), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, textAlign = TextAlign.Center)
            extra?.invoke()
            if (dust) {
                // .math-earned-chest: math-chest-delivery 0,85 s; o centro vai junto para o voo até o espaço.
                var center by remember { mutableStateOf(Offset.Zero) }
                Column(
                    Modifier
                        .cssAnimation(Unit, MathKeyframes.chestDelivery, 850)
                        .onGloballyPositioned { center = it.boundsInWindow().center }
                        .semantics { contentDescription = "Levar Poeira cósmica aos espaços da ilha" }
                        .noRippleClick(onClick = { onCollectDust(center) }),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CosmicDust(Modifier.size(110.dp, 100.dp))
                    Text("Você ganhou Poeira cósmica!", color = Color(0xFFFFF5D9), fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                }
                if (brightDust) {
                    Text(
                        "Poeira brilhante: mais chance de cartas Épicas e Lendárias.",
                        color = Color(0xFFFFF7E5), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, textAlign = TextAlign.Center,
                    )
                }
            } else if (blockedDust) {
                Text(
                    "Os três espaços de Poeira cósmica estão ocupados. Seus pontos foram guardados.",
                    color = Color(0xFFFFF7E5), fontFamily = ManropeFamily, fontSize = 14.sp, textAlign = TextAlign.Center,
                )
            }
            if (retryEnabled)             MathActionButton(
                "Tentar de novo",
                modifier = Modifier.size(220.dp, 58.dp),
                fontSize = 16,
                leading = { RetryIcon(Modifier.size(32.dp)) },
                onClick = onRetry,
            )
        }
    }
}

/** RoomRewardNotice: "+N XP pela prática de Matemática!" depois de 1,2 s, por 6 s; espera a revisão acabar. */
@Composable
internal fun MathRewardNotice(xp: Int, deferred: Boolean, modifier: Modifier, subject: String = "Matemática") {
    val reduce = LocalReduceMotion.current
    var visible by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }
    LaunchedEffect(deferred) {
        if (deferred || done) return@LaunchedEffect
        delay(if (reduce) 0 else 1200)
        visible = true
        delay(6000)
        visible = false
        done = true
    }
    if (!visible) return
    Row(
        modifier
            .padding(bottom = 28.dp, start = 18.dp, end = 18.dp)
            .cssAnimation(Unit, MathKeyframes.arrive, 350)
            .drawBehind {
                val o = BubbleShape.createOutline(size, layoutDirection, this)
                translate(0f, 5.dp.toPx()) { drawOutline(o, Color(0xFFBE9B59)) }
                drawOutline(o, Color(0xFFFFF4CC))
            }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PointsStar(Modifier.size(22.dp, 23.dp))
        Text("+$xp XP pela prática de $subject!", color = Color(0xFF244553), fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
    }
}

// ---------------------------------------------------------------------------------------------
// Botão de papel roxo (`.primary-button` do jogo) e o secundário creme.

private val ActionShape = RoundedCornerShape(topStart = 5.dp, topEnd = 13.dp, bottomEnd = 6.dp, bottomStart = 11.dp)

@Composable
internal fun MathActionButton(
    text: String,
    modifier: Modifier = Modifier,
    secondary: Boolean = false,
    fontSize: Int = 14,
    trailingArrow: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val face = if (secondary) Color(0xFFFFF9EF) else Color(0xFF7433E0)
    val depth = if (secondary) Color(0xFFD5C8B0) else Color(0xFF4B209B)
    val ink = if (secondary) Color(0xFF292432) else Color(0xFFFFF9EF)
    Box(
        modifier
            .heightIn(min = 48.dp)
            .drawBehind {
                val o = ActionShape.createOutline(size, layoutDirection, this)
                translate(0f, 4.dp.toPx()) { drawOutline(o, depth) }
            }
            .clip(ActionShape)
            .background(face)
            .drawBehind {
                if (!secondary) {
                    drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width * .09f * 2, 0f); lineTo(0f, size.height * .09f * 2 * size.width / size.height.coerceAtLeast(1f)); close() }, Color(0xFF8A4CE5))
                    val c = size.width * .12f
                    drawPath(Path().apply { moveTo(size.width, size.height); lineTo(size.width - c, size.height); lineTo(size.width, size.height - c.coerceAtMost(size.height)); close() }, Color(0xFF5924B4))
                }
            }
            .then(if (secondary) Modifier.border(1.dp, Color(0xFFD5C8B0), ActionShape) else Modifier)
            .noRippleClick(onClick = onClick)
            .padding(horizontal = if (leading != null) 18.dp else 25.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (leading != null) 12.dp else 14.dp)) {
            leading?.invoke()
            Text(text, color = ink, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = fontSize.sp, textAlign = TextAlign.Center, softWrap = leading == null, maxLines = if (leading == null) Int.MAX_VALUE else 1)
            if (trailingArrow) PaperArrowIcon(Modifier.size(24.dp))
        }
    }
}
