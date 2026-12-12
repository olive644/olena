package olenastudy.app.ui.english

import olenastudy.app.data.practice.PracticeQueue
import olenastudy.app.data.practice.practiceStorage
import olenastudy.app.domain.practice.PracticeActivities
import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import olenastudy.app.data.english.EnglishLocalStore
import olenastudy.app.data.english.EnglishSpeechEngine
import olenastudy.app.data.math.MathLocalStore
import olenastudy.app.domain.english.EnglishCourse
import olenastudy.app.domain.english.EnglishGame
import olenastudy.app.domain.english.EnglishMiss
import olenastudy.app.domain.english.EnglishPartCatalog
import olenastudy.app.domain.english.EnglishPartState
import olenastudy.app.domain.english.EnglishQuestion
import olenastudy.app.domain.english.EnglishQuestions
import olenastudy.app.domain.english.EnglishRules
import olenastudy.app.domain.english.EnglishSpeaking
import olenastudy.app.domain.math.ArcadeClock
import olenastudy.app.sound.Cue
import olenastudy.app.sound.rememberCuePlayer
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.HelenaLoading
import olenastudy.app.ui.math.ArcadeBackdrop
import olenastudy.app.ui.math.ArcadeDigits
import olenastudy.app.ui.math.ArcadeResults
import olenastudy.app.ui.math.ArcadeSecondsTone
import olenastudy.app.ui.math.AnswerShell
import olenastudy.app.ui.math.ClockIcon
import olenastudy.app.ui.math.CountdownView
import olenastudy.app.ui.math.CourseTone
import olenastudy.app.ui.math.Hearts
import olenastudy.app.ui.math.Insane
import olenastudy.app.ui.math.LocalMathStatusIcons
import olenastudy.app.ui.math.MathActionButton
import olenastudy.app.ui.math.MathKeyframes
import olenastudy.app.ui.math.MathNumber
import olenastudy.app.ui.math.MathPortrait
import olenastudy.app.ui.math.MathRewardNotice
import olenastudy.app.ui.math.PointsStar
import olenastudy.app.ui.math.SecondsUnit
import olenastudy.app.ui.math.StartIcon
import olenastudy.app.ui.math.TimeoutReaction
import olenastudy.app.ui.math.WorldBackButton
import olenastudy.app.ui.math.cssAnimation
import olenastudy.app.ui.math.reactionBubble
import olenastudy.app.ui.math.statBox

private enum class ArcadeStatus { Ready, Countdown, Playing, Leaving }

/** A rodada em andamento (Round do english-island-journey.tsx). */
private data class Round(
    val id: String,
    val mode: String,
    val ids: List<Int>,
    val correct: List<Int>,
    val at: Int,
    val lives: Int,
    val streak: Int,
    val bank: Double,
    val elapsed: Double,
    val missed: List<EnglishMiss>,
    val ended: Boolean,
)

/** O resumo da rodada que acabou: respostas e acertos (a atividade da web). */
private data class Summary(val id: String, val mode: String, val answers: Int, val correct: Int)

private val EnglishTone = CourseTone(Color(0xFF16869A), Color(0xFF123F52), Color(0xFF64D0D5))

/**
 * Partida de Inglês (src/components/english-island-journey.tsx): guia "Aprender antes de praticar", contagem 3-2-1,
 * relógio por questão com reserva da rodada, três chances, quatro formatos (significado, lacuna, resposta, ordem),
 * revisão com a Olena, confirmação de cinco questões (quatro certas) e resultado. O progresso vai para o livro de
 * Inglês do aparelho e, com ele, para a conta (EnglishAccountSync).
 */
@Composable
fun EnglishArcade(rules: EnglishRules, store: MathLocalStore, part: Int, avatarId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    var course by remember { mutableStateOf<EnglishCourse?>(null) }
    var failed by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    LaunchedEffect(revision) {
        failed = false
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                EnglishCourse.parse(
                    context.assets.open("english/english-v4.json").bufferedReader().use { it.readText() },
                    context.assets.open("english/english-a1-v1.json").bufferedReader().use { it.readText() },
                    rules,
                )
            }.getOrNull()
        }
        if (loaded == null) failed = true else course = loaded
    }
    val loaded = course
    if (loaded != null) {
        EnglishArcadeContent(loaded, rules, store, part, avatarId, onBack)
        return
    }
    val statusIcons = LocalMathStatusIcons.current
    androidx.compose.runtime.SideEffect { statusIcons(false) }
    Box(Modifier.fillMaxSize().background(EnglishTone.shade).statusBarsPadding(), contentAlignment = Alignment.Center) {
        if (failed) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive }) {
                Text("Não foi possível carregar os materiais desta parte.", color = Color(0xFFFFF7E5), fontFamily = ManropeFamily, fontSize = 14.sp, textAlign = TextAlign.Center)
                MathActionButton("Tentar novamente", secondary = true) { revision++ }
            }
        } else HelenaLoading("Preparando conta")
        WorldBackButton("Voltar", enabled = true, modifier = Modifier.align(Alignment.TopStart).padding(start = 18.dp, top = 18.dp), onClick = onBack)
    }
}

@Composable
private fun EnglishArcadeContent(course: EnglishCourse, rules: EnglishRules, store: MathLocalStore, part: Int, avatarId: String, onBack: () -> Unit) {
    val reduce = LocalReduceMotion.current
    val context = LocalContext.current
    val sound = rememberCuePlayer()
    val scope = rememberCoroutineScope()
    val english = remember { EnglishLocalStore(store, rules) }
    val info = EnglishPartCatalog.parts[part]
    val a1 = EnglishGame.isA1(part, course)
    val unlocked = remember { english.progress().unlocked(part) }
    val data = course.parts[part]

    var partState by remember { mutableStateOf(english.state(part)) }
    var round by remember { mutableStateOf<Round?>(null) }
    var status by remember { mutableStateOf(ArcadeStatus.Ready) }
    var countdown by remember { mutableIntStateOf(ArcadeClock.COUNTDOWN) }
    var feedback by remember { mutableStateOf<Boolean?>(null) }
    var choice by remember { mutableStateOf<String?>(null) }
    var words by remember { mutableStateOf<List<Int>>(emptyList()) }
    var typing by remember { mutableStateOf(false) }
    var written by remember { mutableStateOf("") }
    var reviewing by remember { mutableStateOf(false) }
    var reviewIndex by remember { mutableIntStateOf(0) }
    var summary by remember { mutableStateOf<Summary?>(null) }
    var warning by remember { mutableStateOf("") }
    var hasVoice by remember { mutableStateOf(false) }
    var answerLock by remember { mutableStateOf(false) }
    var earnedChest by remember { mutableStateOf(false) }
    var settled by remember { mutableStateOf(false) }
    // Início monotônico da questão: (relógio, tempo e reserva de partida).
    var clockStart by remember { mutableStateOf<Triple<Long, Double, Double>?>(null) }
    var advanceJob by remember { mutableStateOf<Job?>(null) }

    val speech = remember { EnglishSpeech(context) { hasVoice = it } }
    DisposableEffect(Unit) { onDispose { speech.shutdown() } }
    // Prática de fala (microfone): o motor vem de LocalEnglishSpeechEngineFactory para os testes poderem trocá-lo.
    val speechFactory = LocalEnglishSpeechEngineFactory.current
    val speechEngine = remember { speechFactory(context) }
    DisposableEffect(Unit) { onDispose { speechEngine.release() } }

    val question: EnglishQuestion? = round?.let { r ->
        val id = if (reviewing) r.missed.getOrNull(reviewIndex)?.id else r.ids.getOrNull(r.at)
        id?.let { EnglishQuestions.question(course, rules, part, it) }
    }
    // "Agora não posso falar" vale só para esta questão; o relógio só corre enquanto o aluno fala (como na web).
    var speechFallback by remember(round?.id, round?.at, reviewing) { mutableStateOf(false) }
    var speechPaused by remember(round?.id, round?.at, reviewing) { mutableStateOf(true) }
    val speaking = question != null && !reviewing && EnglishSpeaking.isSpeakingQuestion(question.kind, question.level, question.answer) && !speechFallback && speechEngine.supported
    val (budget, drain) = question?.let { EnglishGame.timing(it, round?.mode == "final") } ?: Pair(0, 1)
    val clock = round?.let { maxOf(0.0, minOf(budget - it.elapsed * drain, it.bank)) } ?: 0.0
    val canConfirm = EnglishGame.canConfirm(rules, part, a1, partState.solved)
    val playing = round != null && round?.ended == false && !reviewing

    fun warn(message: String) { warning = message }

    // Contagem 3, 2, 1 com um bipe por número.
    LaunchedEffect(status, countdown) {
        if (status != ArcadeStatus.Countdown) return@LaunchedEffect
        sound.play(when (countdown) { 3 -> Cue.Count3; 2 -> Cue.Count2; else -> Cue.Count1 })
        delay(1000)
        if (countdown == 1) status = ArcadeStatus.Playing else countdown -= 1
    }

    fun elapsedNow(): Double = clockStart?.let { (at, elapsed, _) -> elapsed + (SystemClock.elapsedRealtime() - at) / 1000.0 } ?: (round?.elapsed ?: 0.0)

    fun saveFinalCheckpoint(r: Round) {
        val saved = english.saveCheckpoint(
            part, "final", r.ids.getOrNull(r.at),
            olenastudy.app.data.english.EnglishCheckpoint(part, "final", r.ids.getOrNull(r.at), r.id, r.ids, r.at, r.correct, r.missed),
        )
        if (!saved) warn("Não foi possível guardar a questão para retomar. Tente novamente antes de sair.")
    }

    fun resetQuestion() {
        feedback = null
        words = emptyList()
        written = ""
        choice = null
        reviewing = false
        answerLock = false
    }

    val practice = remember(store) { PracticeQueue(store.practiceStorage()) }

    fun finishRound(active: Round) {
        val answers = active.at + 1
        val correct = active.correct.size
        val ids = active.ids.take(answers)
        try {
            if (active.mode == "final") {
                partState = english.record(part, "final", active.id, ids, active.correct, finalFailure = answers != EnglishGame.FINAL_QUESTIONS)
                PracticeActivities.englishFinal(active.id, part, ids, active.correct, System.currentTimeMillis())?.let { practice.add(it) }
                if (correct > 0) {
                    store.finishEnglishPlace(active.id, EnglishGame.points(correct))
                    store.recordXp(active.id, EnglishGame.xp(correct), System.currentTimeMillis())
                }
                english.saveCheckpoint(part, "final", null)
                if (correct < EnglishGame.FINAL_PASS && active.missed.isNotEmpty()) english.saveCheckpoint(part, "practice", active.missed.last().id)
            } else {
                store.finishEnglishRound(active.id, EnglishGame.points(correct))
                english.completeRound(active.id)
            }
            val receipt = if (active.mode == "practice") active.id + ":completed" else active.id
            earnedChest = store.rewards(MathLocalStore.ENGLISH_COURSE, MathLocalStore.ENGLISH_REWARDS_KEY).chests.any { it.id == receipt }
            settled = true
        } catch (_: Exception) {
            warn("Não foi possível guardar a recompensa. Tente novamente antes de sair.")
        }
        summary = Summary(active.id, active.mode, answers, correct)
        round = if (active.missed.isNotEmpty()) active.copy(ended = true) else null
        reviewing = active.missed.isNotEmpty()
        reviewIndex = 0
        feedback = null
        choice = null
        answerLock = false
        sound.play(Cue.MathFinish)
    }

    fun advance(active: Round) {
        speech.stop()
        if (active.ended) {
            finishRound(active)
            return
        }
        val nextId = if (active.mode == "final") active.ids[active.at + 1]
        else english.next(part, a1, partState, active.id, active.ids, active.correct)
        val next = active.copy(at = active.at + 1, elapsed = 0.0, ids = if (active.mode == "final") active.ids else active.ids + nextId)
        if (active.mode == "practice" && !english.saveCheckpoint(part, "practice", nextId)) warn("Não foi possível guardar a questão para retomar. Tente novamente antes de sair.")
        round = next
        resetQuestion()
    }

    fun answer(value: String, forcedTimeout: Boolean = false) {
        val r = round ?: return
        val q = question ?: return
        if (status != ArcadeStatus.Playing || countdown > 0 && status == ArcadeStatus.Countdown || r.ended || answerLock || reviewing) return
        answerLock = true
        val started = clockStart
        val elapsed = elapsedNow()
        val bank = started?.let { maxOf(0.0, it.third - (elapsed - it.second) * drain) } ?: r.bank
        val timedOut = forcedTimeout || minOf(budget - elapsed * drain, bank) <= 0
        val correct = EnglishGame.isCorrect(q, value, timedOut)
        val lives = r.lives - if (correct) 0 else 1
        val correctIds = if (correct) r.correct + q.id else r.correct
        val solvedAfter = partState.solved + correctIds
        val ended = lives == 0 ||
            if (r.mode == "final") r.at + 1 == EnglishGame.FINAL_QUESTIONS
            else EnglishGame.practiceEnded(rules, part, a1, solvedAfter, r.at + 1)
        val updated = r.copy(
            streak = if (correct) r.streak + 1 else 0,
            correct = correctIds,
            lives = lives,
            elapsed = elapsed,
            ended = ended,
            bank = ArcadeClock.reserve(bank, correct, timedOut, EnglishGame.fast(elapsed, budget, drain)),
            missed = if (correct) r.missed else r.missed + EnglishMiss(q.id, value, timedOut),
        )
        try {
            if (r.mode == "practice") {
                val entry = r.id + ":" + r.at + if (ended) ":completed" else ""
                partState = english.record(part, "practice", r.id, listOf(q.id), if (correct) listOf(q.id) else emptyList())
                practice.add(PracticeActivities.englishPractice(entry, part, q.id, correct, System.currentTimeMillis()))
                if (correct) {
                    store.finishEnglishPlace(entry, EnglishGame.POINTS_PER_CORRECT)
                    store.recordXp(entry, EnglishGame.XP_PER_CORRECT, System.currentTimeMillis())
                }
                if (!english.saveCheckpoint(part, "practice", if (correct) null else q.id)) warn("Não foi possível guardar a questão para retomar. Tente novamente antes de sair.")
            } else if (!ended) saveFinalCheckpoint(updated.copy(at = updated.at + 1))
        } catch (_: Exception) {
            warn("Não foi possível guardar o seu avanço neste aparelho.")
        }
        round = updated
        choice = value
        feedback = correct
        sound.play(if (timedOut) Cue.MathTimeout else if (correct) Cue.MathCorrect else Cue.MathWrong)
        advanceJob = scope.launch {
            delay(if (correct) 650 else 1300)
            advance(updated)
        }
    }

    // Relógio: a cada 100 ms o tempo da questão e a reserva escoam juntos; zerar responde sozinho como tempo esgotado.
    LaunchedEffect(round?.at, playing, status, feedback, question?.id, speaking, speechPaused) {
        val r = round
        if (!playing || status != ArcadeStatus.Playing || feedback != null || r == null || question == null || (speaking && speechPaused)) {
            clockStart = null
            return@LaunchedEffect
        }
        val start = Triple(SystemClock.elapsedRealtime(), r.elapsed, r.bank)
        clockStart = start
        while (true) {
            delay(100)
            val elapsed = start.second + (SystemClock.elapsedRealtime() - start.first) / 1000.0
            val bankLeft = maxOf(0.0, start.third - (elapsed - start.second) * drain)
            round = round?.copy(elapsed = elapsed, bank = bankLeft)
            if (minOf(budget - elapsed * drain, bankLeft) <= 0) {
                answer("", true)
                return@LaunchedEffect
            }
        }
    }

    fun start(mode: String) {
        if (!unlocked) return
        if (mode == "final" && (!canConfirm || partState.review > 0 || partState.confirmed)) return
        try {
            val checkpoint = english.checkpoint(part, mode)
            val resumed = if (mode == "final") checkpoint?.takeIf { it.finalId != null && it.finalIds.size == EnglishGame.FINAL_QUESTIONS } else null
            val first = if (mode == "practice") checkpoint?.question ?: english.next(part, a1, partState, null, emptyList(), emptyList()) else 0
            val ids = if (mode == "final") resumed?.finalIds ?: EnglishGame.finalIds(rules, part, a1, english.attempts()) else listOf(first)
            val id = resumed?.finalId ?: "english:arcade:" + UUID.randomUUID()
            val started = Round(
                id = id, mode = mode, ids = ids, correct = resumed?.finalCorrect ?: emptyList(), at = resumed?.finalAt ?: 0,
                lives = ArcadeClock.LIVES, streak = 0, bank = ArcadeClock.RESERVE, elapsed = 0.0,
                missed = resumed?.finalMissed ?: emptyList(), ended = false,
            )
            sound.play(Cue.MathStart)
            round = started
            summary = null
            earnedChest = false
            settled = false
            warning = ""
            reviewIndex = 0
            resetQuestion()
            typing = false
            countdown = ArcadeClock.COUNTDOWN
            status = ArcadeStatus.Countdown
            if (!english.saveCheckpoint(part, mode, ids[started.at], if (mode == "final") olenastudy.app.data.english.EnglishCheckpoint(part, "final", ids[started.at], id, ids, started.at, started.correct, started.missed) else null)) {
                warn("Não foi possível guardar a questão para retomar. Tente novamente antes de sair.")
            }
        } catch (_: Exception) {
            warn("Não foi possível preparar a partida.")
        }
    }

    LaunchedEffect(status) {
        if (status != ArcadeStatus.Leaving) return@LaunchedEffect
        if (!reduce) delay(650)
        onBack()
    }

    fun back() {
        advanceJob?.cancel()
        speech.stop()
        status = ArcadeStatus.Leaving
    }

    val statusIcons = LocalMathStatusIcons.current
    val darkIcons = reviewing && !OlenaTheme.colors.isDark
    androidx.compose.runtime.SideEffect { statusIcons(darkIcons) }
    val art = EnglishPartArt.getValue(info.art)
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .cssAnimation(status == ArcadeStatus.Leaving, if (status == ArcadeStatus.Leaving) MathKeyframes.depart else MathKeyframes.arrive, 650)
            .background(if (reviewing) OlenaTheme.colors.page else EnglishTone.shade)
            .semantics { contentDescription = "Cais dos Encontros · Inglês" },
    ) {
        val vw = maxWidth
        ArcadeBackdrop(EnglishTone, art, vw, maxHeight, dim = reviewing)
        val q = question
        val r = round
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(top = 85.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (reviewing || r == null) Arrangement.Top else Arrangement.Center,
        ) {
            Box(Modifier.width(if (reviewing) vw else vw * 0.9f)) {
                when {
                    status == ArcadeStatus.Countdown -> CountdownView(avatarId, countdown)
                    r != null && q != null && reviewing -> MentorReview(course, rules, part, q, r.missed[reviewIndex], isLast = reviewIndex + 1 >= r.missed.size) {
                        if (reviewIndex + 1 < r.missed.size) reviewIndex += 1
                        else {
                            reviewing = false
                            round = null
                        }
                    }
                    r != null && q != null -> PlayView(
                        round = r, question = q, clock = clock, feedback = feedback, choice = choice, words = words, typing = typing,
                        written = written, hasVoice = hasVoice, avatarId = avatarId, enabled = feedback == null,
                        onWords = { words = it }, onTyping = { typing = it; written = ""; words = emptyList() }, onWritten = { written = it },
                        onAnswer = { answer(it) }, onListen = { speech.speak(q.phrase) },
                        speaking = speaking, speechEngine = speechEngine,
                        onSpeechPause = { speechPaused = it }, onSpeechFallback = { speechFallback = true },
                        onSpeechStart = { sound.play(Cue.CosmicTap) }, onSpeechRetry = { sound.play(Cue.MathWrong) },
                    )
                    summary != null -> {
                        val s = summary!!
                        val canNow = canConfirm && partState.review == 0 && !partState.confirmed
                        ArcadeResults(
                            points = EnglishGame.points(s.correct), avatarId = avatarId, tone = EnglishTone, topic = info.title,
                            dust = earnedChest, brightDust = false, blockedDust = settled && EnglishGame.points(s.correct) >= MathLocalStore.COMMON_CHEST_POINTS && !earnedChest && warning.isEmpty(),
                            onRetry = { start("practice") }, onScoreComplete = { sound.play(Cue.MathXp) },
                            onCollectDust = { sound.play(Cue.ChestUnlock); status = ArcadeStatus.Leaving },
                            extra = if (canNow) {
                                { MathActionButton("Confirmar esta parte", secondary = true, trailingArrow = true) { start("final") } }
                            } else null,
                            message = if (s.mode == "final") {
                                if (s.correct >= EnglishGame.FINAL_PASS) "Parte confirmada! O próximo caminho está aberto."
                                else "Revise quatro respostas corretas antes de tentar a confirmação novamente."
                            } else null,
                        )
                    }
                    else -> ReadyView(
                        course = course, part = part, a1 = a1, data = data, avatarId = avatarId, unlocked = unlocked,
                        canConfirm = canConfirm && partState.review == 0 && !partState.confirmed,
                        onPractice = { start("practice") }, onConfirm = { start("final") },
                    )
                }
            }
            if (warning.isNotEmpty()) {
                Text(warning, Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Assertive }, color = Color(0xFFFFF7E5), fontFamily = ManropeFamily, fontSize = 13.sp, textAlign = TextAlign.Center)
            }
        }
        WorldBackButton("Voltar", enabled = status != ArcadeStatus.Leaving, modifier = Modifier.statusBarsPadding().padding(start = 18.dp, top = 18.dp)) { back() }
        val s = summary
        if (s != null && settled && s.correct > 0) {
            MathRewardNotice(EnglishGame.xp(s.correct), deferred = reviewing, modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(), subject = "Inglês")
        }
    }

}

// ---------------------------------------------------------------------------------------------
// Pronto: guia, prática e confirmação

private val PaperShape = RoundedCornerShape(topStart = 5.dp, topEnd = 30.dp, bottomEnd = 5.dp, bottomStart = 18.dp)

@Composable
private fun ReadyView(
    course: EnglishCourse,
    part: Int,
    a1: Boolean,
    data: olenastudy.app.domain.english.EnglishPart,
    avatarId: String,
    unlocked: Boolean,
    canConfirm: Boolean,
    onPractice: () -> Unit,
    onConfirm: () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Text(EnglishPartCatalog.parts[part].title, Modifier.semantics { contentDescription = EnglishPartCatalog.parts[part].title }, color = Color(0xFFFFF7E5), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 0.sp)
        MathPortrait(avatarId, 135.dp)
        StudyGuide(data, if (a1) course.a1?.units?.flatMap { it.guide } ?: data.guide else data.guide)
        if (!unlocked) {
            Text("Confirme a parte anterior para liberar esta prática.", color = Color(0xFFFFF7E5), fontFamily = ManropeFamily, fontSize = 14.sp, textAlign = TextAlign.Center)
        }
        if (unlocked) {
            MathActionButton("Praticar", modifier = Modifier.size(220.dp, 58.dp), fontSize = 16, leading = { StartIcon(Modifier.size(32.dp)) }, onClick = onPractice)
            if (canConfirm) MathActionButton("Confirmar esta parte", secondary = true, trailingArrow = true, onClick = onConfirm)
        }
    }
}

/** `EnglishStudyGuide`: sem relógio, tentativa ou recompensa; só ler. */
@Composable
private fun StudyGuide(part: olenastudy.app.domain.english.EnglishPart, guides: List<olenastudy.app.domain.english.EnglishGuide>) {
    var open by remember { mutableStateOf(false) }
    val colors = OlenaTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                val o = PaperShape.createOutline(size, layoutDirection, this)
                translate(0f, 5.dp.toPx()) { drawOutline(o, if (colors.isDark) Color(0xFF37313E) else Color(0xFFDED3BF)) }
            }
            .clip(PaperShape)
            .background(if (colors.isDark) Color(0xFF24202B) else Color(0xFFFFFDF8))
            .border(1.dp, if (colors.isDark) Color(0xFF494151) else Color(0xFFE2D4BC), PaperShape)
            .padding(18.dp),
    ) {
        Text(
            (if (open) "▾ " else "▸ ") + "Aprender antes de praticar",
            Modifier.fillMaxWidth().clickable(role = androidx.compose.ui.semantics.Role.Button) { open = !open }.padding(vertical = 6.dp)
                .semantics { contentDescription = "Aprender antes de praticar, " + if (open) "aberto" else "fechado" },
            color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp,
        )
        if (open) {
            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(part.objective.pt, color = colors.text, fontFamily = ManropeFamily, fontSize = 15.sp, lineHeight = 24.sp)
                Text(part.lesson.pt, color = colors.text, fontFamily = ManropeFamily, fontSize = 15.sp, lineHeight = 24.sp)
                guides.forEach { guide ->
                    Spacer(Modifier.height(6.dp))
                    Text(guide.title.pt, color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(guide.text.pt, color = colors.text, fontFamily = ManropeFamily, fontSize = 15.sp, lineHeight = 24.sp)
                    ExampleQuote(guide.example)
                    Text(guide.meaning.pt, color = colors.text, fontFamily = ManropeFamily, fontSize = 15.sp, lineHeight = 24.sp)
                }
            }
        }
    }
}

private val QuoteShape = RoundedCornerShape(topStart = 4.dp, topEnd = 20.dp, bottomEnd = 4.dp, bottomStart = 14.dp)

@Composable
private fun ExampleQuote(text: String) {
    Text(
        text,
        Modifier
            .fillMaxWidth()
            .drawBehind {
                val o = QuoteShape.createOutline(size, layoutDirection, this)
                translate(0f, 4.dp.toPx()) { drawOutline(o, Color(0xFFB58B2E)) }
            }
            .clip(QuoteShape)
            .background(Color(0xFFFFE17D))
            .border(1.dp, Color(0xFFE9C45D), QuoteShape)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        color = Color(0xFF292432), fontFamily = ManropeFamily, fontWeight = FontWeight(650), fontSize = 16.sp, lineHeight = 24.sp,
    )
}

// ---------------------------------------------------------------------------------------------
// Partida

@Composable
private fun PlayView(
    round: Round,
    question: EnglishQuestion,
    clock: Double,
    feedback: Boolean?,
    choice: String?,
    words: List<Int>,
    typing: Boolean,
    written: String,
    hasVoice: Boolean,
    avatarId: String,
    enabled: Boolean,
    onWords: (List<Int>) -> Unit,
    onTyping: (Boolean) -> Unit,
    onWritten: (String) -> Unit,
    onAnswer: (String) -> Unit,
    onListen: () -> Unit,
    speaking: Boolean,
    speechEngine: EnglishSpeechEngine,
    onSpeechPause: (Boolean) -> Unit,
    onSpeechFallback: () -> Unit,
    onSpeechStart: () -> Unit,
    onSpeechRetry: () -> Unit,
) {
    val colors = OlenaTheme.colors
    val split = remember(question.phrase) { question.phrase.split(" ") }
    val tokens = remember(question.phrase) { EnglishRules.scrambledWordOrder(question.phrase).map { split[it] to it } }
    val points = round.correct.size * EnglishGame.POINTS_PER_CORRECT
    val seconds = ceil(clock).toInt()
    Column(Modifier.fillMaxWidth()) {
        // Pontos, relógio e chances.
        Row(Modifier.fillMaxWidth().height(42.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.statBox().semantics { contentDescription = "$points pontos" },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                PointsStar(Modifier.size(24.dp, 25.dp))
                MathNumber(points.toDouble(), 28.dp, ArcadeDigits, Color(0xFFFFF5D9))
            }
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.statBox().semantics { contentDescription = "$seconds segundos" },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ClockIcon(Modifier.size(24.dp, 25.dp), page = EnglishTone.shade)
                MathNumber(seconds.toDouble(), 28.dp, if (seconds <= 5) ArcadeDigits else ArcadeDigits, Color(0xFFFFF5D9))
                SecondsUnit(Modifier.size(12.dp, 19.dp), ArcadeSecondsTone)
            }
            Spacer(Modifier.weight(1f))
            Hearts(round.lives, breaking = feedback == false)
        }
        // Reserva de tempo.
        Box(
            Modifier
                .padding(top = 22.dp)
                .fillMaxWidth()
                .height(11.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0x44000000))
                .semantics {
                    contentDescription = "Reserva de tempo, ${minOf(60, round.bank.roundToInt())} de 60"
                    progressBarRangeInfo = ProgressBarRangeInfo(minOf(60, round.bank.roundToInt()).toFloat(), 0f..60f)
                },
        ) {
            val ratio = (round.bank / 60.0).coerceIn(0.0, 1.0).toFloat()
            Canvas(Modifier.fillMaxWidth(ratio).fillMaxHeight()) {
                val cut = 6.dp.toPx()
                drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width - cut, size.height); lineTo(0f, size.height); close() }, EnglishTone.light)
            }
        }
        if (feedback == false && round.missed.lastOrNull()?.timedOut == true) {
            Box(Modifier.fillMaxWidth().padding(top = 14.dp), contentAlignment = Alignment.Center) { TimeoutReaction("Tempo esgotado") }
        }
        // A fala da Olena.
        Column(
            Modifier
                .padding(top = 22.dp)
                .fillMaxWidth()
                .drawBehind {
                    val o = DialogueShape.createOutline(size, layoutDirection, this)
                    translate(0f, 4.dp.toPx()) { drawOutline(o, if (colors.isDark) Color(0xFF3A3042) else Color(0xFFDFD4BE)) }
                }
                .clip(DialogueShape)
                .background(if (colors.isDark) Color(0xFF302735) else Color(0xFFF7EFDF))
                .border(1.dp, if (colors.isDark) Color(0xFF574665) else Color(0xFFE0D0B5), DialogueShape)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Olena", color = if (colors.isDark) Color(0xFFC49AFF) else Color(0xFF6331BB), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, letterSpacing = 0.75.sp)
            Text(
                when (if (speaking && question.level <= 2) "read" else question.kind) {
                    "gap" -> question.phrase.replace(Regex("\\b" + Regex.escape(question.answer) + "\\b"), "____")
                    "order" -> question.meaning
                    else -> question.phrase
                },
                Modifier.padding(vertical = 6.dp), color = if (colors.isDark) Color(0xFFFFF8EF) else Color(0xFF292432),
                fontFamily = ManropeFamily, fontSize = 17.sp, lineHeight = 25.sp, textAlign = TextAlign.Center,
            )
            if (hasVoice && !speaking) MathActionButton("Ouvir a fala", secondary = true, fontSize = 13, onClick = onListen)
        }
        Text(if (speaking) (if (question.level <= 2) "Leia a frase em voz alta." else "Fale a frase estudada em inglês.") else question.prompt, Modifier.fillMaxWidth().padding(vertical = 14.dp), color = Color(0xFFFFF9EF), fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, lineHeight = 29.sp, textAlign = TextAlign.Center)
        if (round.streak > 3) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Insane(round.streak) }
        if (question.kind == "gap") IntentLine("A fala quer dizer: " + question.meaning)
        if (question.kind == "reply") IntentLine("Você quer dizer: " + question.replyMeaning)
        if (speaking) {
            androidx.compose.runtime.key(round.id, round.at) {
                EnglishSpeakingInput(
                    engine = speechEngine, expected = question.answer, disabled = feedback != null,
                    onPause = onSpeechPause, onAnswer = { onAnswer(question.answer) }, onAlternative = onSpeechFallback,
                    onListen = if (hasVoice) onListen else null, onStartSound = onSpeechStart, onRetrySound = onSpeechRetry,
                )
            }
            if (feedback != null) Box(Modifier.fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.Center) { Reaction(feedback) }
        }
        if (!speaking && question.kind == "order" && !typing) {
            Text(
                words.joinToString(" ") { split[it] }.ifEmpty { "Escolha as palavras na ordem." },
                Modifier
                    .padding(vertical = 10.dp)
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .background(Color(0x1A7B38E8))
                    .drawBehind { drawLine(Color(0xFF7B38E8), androidx.compose.ui.geometry.Offset(0f, size.height), androidx.compose.ui.geometry.Offset(size.width, size.height), 3.dp.toPx()) }
                    .padding(14.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                color = Color(0xFFFFF9EF), fontFamily = ManropeFamily, fontSize = 17.sp, lineHeight = 27.sp,
            )
        }
        if (!speaking && question.kind == "order" && typing) {
            WrittenAnswer(written, enabled, onWritten) { if (written.isNotBlank()) onAnswer(written) }
        }
        if (!speaking && !(question.kind == "order" && typing)) {
            if (question.kind == "order") {
                Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    for (row in tokens.indices.chunked(2)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            for (index in row) {
                                val (text, id) = tokens[index]
                                val used = id in words
                                Box(Modifier.weight(1f)) {
                                    AnswerOption(
                                        index, text, null, enabled && !used, Modifier.fillMaxWidth(), minHeight = 56.dp, faded = used && feedback == null, horizontal = 12.dp,
                                    ) {
                                        val selected = words + id
                                        onWords(selected)
                                        if (selected.size == tokens.size) onAnswer(selected.joinToString(" ") { split[it] })
                                    }
                                    if (index == 0 && feedback != null) Box(Modifier.align(Alignment.TopCenter).offset(y = (-38).dp)) { Reaction(feedback) }
                                }
                            }
                            repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            } else {
                Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    question.options.forEachIndexed { index, option ->
                        val picked = choice == option
                        Box(Modifier.fillMaxWidth()) {
                            AnswerOption(index, option, if (picked) feedback else null, enabled, Modifier.fillMaxWidth(), minHeight = 64.dp) { onAnswer(option) }
                            if (picked && feedback != null) Box(Modifier.align(Alignment.TopCenter).offset(y = (-38).dp)) { Reaction(feedback) }
                        }
                    }
                }
            }
        }
        if (!speaking && question.kind == "order" && feedback == null) {
            Column(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                MathActionButton(if (typing) "Usar palavras de apoio" else "Responder sem as palavras", secondary = true, fontSize = 14) { onTyping(!typing) }
                if (!typing) {
                    MathActionButton("Desfazer", secondary = true, fontSize = 14) { if (words.isNotEmpty()) onWords(words.dropLast(1)) }
                }
            }
        }
    }
}

private val DialogueShape = RoundedCornerShape(topStart = 4.dp, topEnd = 24.dp, bottomEnd = 4.dp, bottomStart = 16.dp)


@Composable
private fun IntentLine(text: String) {
    Text(text, Modifier.fillMaxWidth().padding(bottom = 6.dp), color = Color(0xFFFFF9EF), fontFamily = ManropeFamily, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
}

/** Botão de resposta de texto: o mesmo papel dobrado dos números, com a fala em inglês, a opção e sua letra. */
@Composable
private fun AnswerOption(index: Int, text: String, feedback: Boolean?, enabled: Boolean, modifier: Modifier, minHeight: androidx.compose.ui.unit.Dp, faded: Boolean = false, horizontal: androidx.compose.ui.unit.Dp = 30.dp, onClick: () -> Unit) {
    AnswerShell(
        index = index, feedback = feedback, enabled = enabled, description = "Resposta $text", onClick = onClick,
        modifier = modifier.then(if (faded) Modifier.alpha(0.45f) else Modifier), minHeight = minHeight,
    ) {
        Text(
            text,
            Modifier.align(Alignment.Center).padding(horizontal = horizontal, vertical = 14.dp),
            color = Color(0xFF292432), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 23.sp, textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Reaction(correct: Boolean) {
    val ink = if (correct) Color(0xFF244553) else Color(0xFF78383A)
    Column(Modifier.cssAnimation(Unit, MathKeyframes.reaction, 300).reactionBubble(wrong = !correct).semantics { liveRegion = LiveRegionMode.Polite }) {
        Text(if (correct) "Muito bem!" else "Vamos entender juntos?", color = ink, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 14.sp)
        if (correct) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                PointsStar(Modifier.size(22.dp, 22.dp))
                Text("+", color = ink, fontFamily = ManropeFamily, fontSize = 25.sp)
                MathNumber(EnglishGame.POINTS_PER_CORRECT.toDouble(), 25.dp, olenastudy.app.ui.math.AnswerDigits, ink)
            }
        }
    }
}

@Composable
private fun WrittenAnswer(value: String, enabled: Boolean, onChange: (String) -> Unit, onSubmit: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Escreva a fala em inglês", color = Color(0xFFFFF9EF), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        BasicTextField(
            value = value,
            onValueChange = { if (it.length <= 500) onChange(it) },
            enabled = enabled,
            textStyle = TextStyle(color = Color(0xFF292432), fontFamily = ManropeFamily, fontSize = 17.sp, lineHeight = 24.sp),
            cursorBrush = SolidColor(Color(0xFF7B38E8)),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onDone = { onSubmit() }),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFFFFF9EF))
                .border(BorderStroke(1.dp, Color(0xFFD5C8B0)), RoundedCornerShape(6.dp))
                .padding(14.dp)
                .semantics { contentDescription = "Escreva a fala em inglês" },
        )
        MathActionButton("Conferir resposta", trailingArrow = true) { if (enabled) onSubmit() }
    }
}

// ---------------------------------------------------------------------------------------------
// Revisão com a Olena

@Composable
private fun MentorReview(course: EnglishCourse, rules: EnglishRules, part: Int, q: EnglishQuestion, miss: EnglishMiss, isLast: Boolean, onNext: () -> Unit) {
    val colors = OlenaTheme.colors
    val chosenMeaning = if (q.kind == "reply" && !miss.timedOut) EnglishQuestions.replyMeaning(course, part, miss.choice) else null
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(PaperShape)
            .background(if (colors.isDark) Color(0xFF24202B) else Color(0xFFFFFDF8))
            .border(1.dp, if (colors.isDark) Color(0xFF494151) else Color(0xFFDED3BF), PaperShape)
            .padding(horizontal = 18.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val ink = colors.text
        val text = TextStyle(color = ink, fontFamily = ManropeFamily, fontSize = 16.sp, lineHeight = 26.sp)
        Text("Vamos entender juntos?", Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = text.copy(fontWeight = FontWeight.ExtraBold, fontSize = 25.sp, lineHeight = 32.sp))
        Text("Sua resposta: " + if (miss.timedOut) "Tempo esgotado" else miss.choice, style = text)
        Text("Nesta conversa, a fala significa: " + q.meaning, style = text)
        ExampleQuote(q.phrase)
        Text("${q.focus}: ${q.explanation}", style = text)
        if (chosenMeaning != null) Text("A resposta escolhida significa: $chosenMeaning", style = text)
        if (q.kind == "gap") Text("Nesta lacuna, ${q.answer} mantém o sentido da fala: ${q.meaning}", style = text)
        Text(
            when (q.kind) {
                "reply" -> "Você precisa comunicar: " + q.replyMeaning
                "order" -> "Leia a frase por blocos e observe a posição de cada palavra."
                else -> "Compare a resposta com a fala inteira antes de escolher uma palavra isolada."
            },
            style = text,
        )
        Column {
            Text("Resposta explicada", style = text.copy(fontWeight = FontWeight.ExtraBold))
            Text(q.answer, style = text)
        }
        MathActionButton(if (isLast) "Ver resultado" else "Próxima explicação", trailingArrow = true, onClick = onNext)
    }
}
