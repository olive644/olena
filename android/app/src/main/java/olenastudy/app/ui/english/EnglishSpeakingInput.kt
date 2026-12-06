package olenastudy.app.ui.english

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import olenastudy.app.data.english.EnglishSpeechEngine
import olenastudy.app.data.english.MicStart
import olenastudy.app.domain.english.EnglishSpeaking
import olenastudy.app.domain.english.SpokenWordState
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.HelenaLoading
import olenastudy.app.ui.math.MathActionButton
import olenastudy.app.ui.math.SvgArt

/** Fábrica do motor de fala: os testes de aparelho trocam o microfone e o modelo por versões de mentira. */
internal val LocalEnglishSpeechEngineFactory = androidx.compose.runtime.staticCompositionLocalOf<(android.content.Context) -> EnglishSpeechEngine> { { context -> olenastudy.app.data.english.SherpaSpeechEngine(context) } }

/** Fases da prática de fala (as mesmas de `english-speaking-input.tsx`, antes de 05/11/2026). */
internal enum class SpeakingPhase { Setup, Loading, Requesting, Listening, Processing, Ready, Retry, Error }

private val TranscriptShape = RoundedCornerShape(topStart = 4.dp, topEnd = 20.dp, bottomEnd = 4.dp, bottomStart = 14.dp)
private val WordShape = RoundedCornerShape(topStart = 3.dp, topEnd = 8.dp, bottomEnd = 5.dp, bottomStart = 3.dp)

/** Ícone do microfone (`public/room-icons/microphone.svg`), viewBox 48 x 48. */
@Composable
internal fun MicrophoneIcon(modifier: Modifier) = SvgArt(
    48f, 48f,
    listOf(
        "M18 5 24 2l7 4 3 6v16l-6 7-8 1-7-7V13Z" to Color(0xFF006B83),
        "m18 5 6-3v33l-4 1-7-7V13Z" to Color(0xFF42D6DC),
        "m24 2 7 4 3 6v16l-6 7-4 0Z" to Color(0xFF159EB4),
        "m13 25 4 1 2 5 5 2 6-2 2-5 4-1-1 8-8 5v5h8v3H14v-3h8v-5l-8-5Z" to Color(0xFF292432),
        "m13 25 4 1 2 5 5 2v5l-10-5Z" to Color(0xFF51465D),
        "m21 10 4-2v12l-4 2Z" to Color(0xFFFFF9EF),
    ),
    modifier,
)

/**
 * Prática de fala de uma questão de ordenação: o aluno segura o botão, fala a frase e as palavras mudam de cor conforme
 * o reconhecimento (tudo no aparelho). Só a frase inteira certa conta; uma divergência pede outra tentativa sem tirar
 * coração. A alternativa de palavras ("Agora não posso falar") mantém o mesmo ID, o mesmo progresso e as mesmas
 * recompensas. A prática nunca é condição para concluir uma parte.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun EnglishSpeakingInput(
    engine: EnglishSpeechEngine,
    expected: String,
    disabled: Boolean,
    onPause: (Boolean) -> Unit,
    onAnswer: () -> Unit,
    onAlternative: () -> Unit,
    onListen: (() -> Unit)?,
    onStartSound: () -> Unit,
    onRetrySound: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduce = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf(if (!engine.loaded && engine.supported) SpeakingPhase.Loading else SpeakingPhase.Setup) }
    var transcript by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var loaded by remember { mutableStateOf(engine.loaded) }
    var holding by remember { mutableStateOf(false) }
    val pressedAt = remember { mutableLongStateOf(0L) }
    var job by remember { mutableStateOf<Job?>(null) }
    val currentPhase by rememberUpdatedState(phase)
    val answerNow by rememberUpdatedState(onAnswer)
    val pauseNow by rememberUpdatedState(onPause)
    val retrySoundNow by rememberUpdatedState(onRetrySound)

    // O relógio da partida só corre enquanto o aluno fala (como na web).
    LaunchedEffect(phase) { pauseNow(phase != SpeakingPhase.Listening && phase != SpeakingPhase.Ready) }
    DisposableEffect(engine) { onDispose { engine.cancel() } }
    LaunchedEffect(disabled) { if (disabled) engine.cancel() }

    // A voz vem dentro do app: só carrega o modelo na memória, sem download nem autorização.
    LaunchedEffect(engine) {
        if (loaded || !engine.supported) return@LaunchedEffect
        phase = SpeakingPhase.Loading
        if (engine.load()) {
            loaded = true
            phase = SpeakingPhase.Setup
        } else {
            error = "Não foi possível preparar a voz neste aparelho. Use palavras."
            phase = SpeakingPhase.Error
        }
    }

    fun stop() {
        if (currentPhase != SpeakingPhase.Listening) return
        phase = SpeakingPhase.Processing
        job?.cancel()
        job = scope.launch {
            val text = runCatching { engine.finish() }.getOrNull()
            if (text == null) {
                error = "Não foi possível transcrever no aparelho. Tente novamente ou use palavras."
                phase = SpeakingPhase.Error
            } else if (text.isBlank()) {
                error = "Não ouvimos uma frase. Tente novamente ou use palavras, sem perder coração."
                phase = SpeakingPhase.Error
            } else {
                transcript = text
                if (EnglishSpeaking.accepted(expected, text)) {
                    phase = SpeakingPhase.Ready
                    answerNow()
                } else {
                    phase = SpeakingPhase.Retry
                    retrySoundNow()
                }
            }
        }
    }

    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            error = ""
            phase = SpeakingPhase.Setup
        } else {
            error = "O microfone não foi autorizado. Libere nas permissões do aplicativo ou use palavras."
            phase = SpeakingPhase.Error
        }
    }

    fun start() {
        if (disabled || !loaded) return
        engine.cancel()
        transcript = ""
        error = ""
        when (engine.start()) {
            MicStart.Started -> {
                onStartSound()
                phase = SpeakingPhase.Listening
            }
            MicStart.NoPermission -> {
                phase = SpeakingPhase.Requesting
                askPermission.launch(Manifest.permission.RECORD_AUDIO)
            }
            MicStart.Failed -> {
                error = "Não foi possível abrir o microfone. Confira se ele está sendo usado por outro aplicativo."
                phase = SpeakingPhase.Error
            }
        }
    }

    // Enquanto grava: prévia contínua (assim que uma passada termina, começa outra com o áudio novo), limite de 12 s
    // e, no modo de toque, fim automático depois de 1,4 s de silêncio.
    LaunchedEffect(phase) {
        if (phase != SpeakingPhase.Listening) return@LaunchedEffect
        val limit = launch { delay(12_000); stop() }
        val watch = launch {
            while (true) {
                delay(150)
                if (!holding && engine.silenceMs() >= 1_400) { stop(); break }
            }
        }
        try {
            delay(300)
            while (true) {
                val text = runCatching { engine.partial() }.getOrDefault("")
                if (text.isNotBlank() && text.trim().split(Regex("\\s+")).size >= transcript.trim().split(Regex("\\s+")).size) transcript = text
                delay(120)
            }
        } finally {
            limit.cancel()
            watch.cancel()
        }
    }

    val busy = phase == SpeakingPhase.Loading || phase == SpeakingPhase.Processing
    val colors = OlenaTheme.colors
    Column(modifier.fillMaxWidth().semantics { contentDescription = "Prática de fala" }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SpeakingWave(phase == SpeakingPhase.Listening && !reduce)
        if (!engine.supported) {
            Text("Este aparelho não oferece a prática de fala. Faça a mesma questão com palavras.", Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = Color(0xFFFFF9EF), fontFamily = ManropeFamily, fontSize = 14.sp, textAlign = TextAlign.Center)
        } else {
            val visible = phase == SpeakingPhase.Loading || phase == SpeakingPhase.Listening || phase == SpeakingPhase.Processing || phase == SpeakingPhase.Requesting || phase == SpeakingPhase.Ready
            val status = when (phase) {
                SpeakingPhase.Loading -> "Preparando a voz neste aparelho…"
                SpeakingPhase.Listening -> if (holding) "Pode falar. Solte o botão para terminar." else "Pode falar. Toque para terminar."
                SpeakingPhase.Processing -> "Transcrevendo neste aparelho…"
                SpeakingPhase.Requesting -> "Aguardando o microfone…"
                SpeakingPhase.Retry -> "As palavras em vermelho precisam de outra tentativa. Fale a frase novamente."
                SpeakingPhase.Ready -> "Frase reconhecida!"
                else -> "Segure o botão e fale a frase em inglês. Solte para terminar. As palavras mudam de cor conforme são reconhecidas."
            }
            // Fora das fases ativas o aviso fica só para leitores de tela, como na web (visually-hidden).
            Text(
                status,
                (if (visible) Modifier.fillMaxWidth() else Modifier.size(1.dp).alpha(0f)).semantics { liveRegion = LiveRegionMode.Polite },
                color = Color(0xFFFFF9EF), fontFamily = ManropeFamily, fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center,
            )
            if (phase == SpeakingPhase.Retry && transcript.isNotBlank()) {
                Text("Ouvimos: “$transcript”", Modifier.fillMaxWidth(), color = Color(0xFFFFF9EF), fontFamily = ManropeFamily, fontSize = 15.sp, textAlign = TextAlign.Center)
            }
            if (busy) HelenaLoading(if (phase == SpeakingPhase.Loading) "Preparando a voz…" else "Transcrevendo…")
            SpokenWords(expected, transcript, final = phase == SpeakingPhase.Retry || phase == SpeakingPhase.Ready)
            if (error.isNotEmpty()) {
                Text(error, Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive }, color = Color(0xFFFFF9EF), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
            }
            if (loaded) {
                RecordButton(
                    phase = phase,
                    holding = holding,
                    enabled = !disabled && !(busy) && phase != SpeakingPhase.Ready,
                    label = when {
                        phase == SpeakingPhase.Listening -> "Terminar fala"
                        transcript.isNotEmpty() -> "Gravar novamente"
                        else -> "Falar agora"
                    },
                    onPress = {
                        if (phase == SpeakingPhase.Listening) { stop(); return@RecordButton }
                        holding = true
                        pressedAt.longValue = System.currentTimeMillis()
                        start()
                    },
                    onRelease = {
                        if (!holding) return@RecordButton
                        holding = false
                        // Toque curto liga o modo de toque (continua ouvindo até outro toque).
                        if (System.currentTimeMillis() - pressedAt.longValue < 400) return@RecordButton
                        // Mantém a gravação um instante: o fim da última palavra costuma sair depois de soltar.
                        scope.launch { delay(300); stop() }
                    },
                    onToggle = { if (phase == SpeakingPhase.Listening) stop() else start() },
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
            if (engine.supported && onListen != null) {
                MathActionButton("Ouvir a fala", Modifier.alpha(if (busy || phase == SpeakingPhase.Listening) 0.55f else 1f), secondary = true, fontSize = 13) { if (!busy && phase != SpeakingPhase.Listening) onListen() }
            }
            MathActionButton("Agora não posso falar", secondary = true, fontSize = 13) {
                if (disabled) return@MathActionButton
                job?.cancel()
                engine.cancel()
                onAlternative()
            }
        }
    }
}

/** As palavras da frase pedida, coloridas pelo reconhecimento: verde reconhecida, vermelho a repetir, neutra ainda não dita. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpokenWords(expected: String, heard: String, final: Boolean) {
    val words = remember(expected, heard, final) { EnglishSpeaking.speakingWords(expected, heard, final) }
    FlowRow(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                val o = TranscriptShape.createOutline(size, layoutDirection, this)
                translate(0f, 4.dp.toPx()) { drawOutline(o, Color(0xFFB58B2E)) }
            }
            .clip(TranscriptShape)
            .background(Color(0xFFFFE17D))
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .semantics(mergeDescendants = true) { contentDescription = expected },
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (item in words) {
            val correct = item.state == SpokenWordState.Correct
            val retry = item.state == SpokenWordState.Retry
            Text(
                item.word,
                Modifier
                    .drawBehind {
                        if (correct || retry) {
                            val o = WordShape.createOutline(size, layoutDirection, this)
                            translate(0f, 3.dp.toPx()) { drawOutline(o, if (correct) Color(0xFF619D82) else Color(0xFFB86777)) }
                        }
                    }
                    .clip(WordShape)
                    .background(if (correct) Color(0xFFB3ECD1) else if (retry) Color(0xFFFFC3CD) else Color.Transparent)
                    .drawBehind {
                        if (retry) {
                            // Sublinhado ondulado (a web usa `text-decoration: underline wavy`).
                            val y = size.height - 5.dp.toPx()
                            val step = 4.dp.toPx()
                            val path = Path().apply {
                                moveTo(6.dp.toPx(), y)
                                var x = 6.dp.toPx()
                                var up = true
                                while (x < size.width - 6.dp.toPx()) {
                                    x += step
                                    lineTo(x, if (up) y - 2.dp.toPx() else y)
                                    up = !up
                                }
                            }
                            drawPath(path, Color(0xFF6A202E), style = Stroke(1.2.dp.toPx()))
                        }
                    }
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                color = if (correct) Color(0xFF174B37) else if (retry) Color(0xFF6A202E) else Color(0xFF40392E),
                fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 26.sp,
                textDecoration = if (correct) TextDecoration.Underline else TextDecoration.None,
            )
        }
    }
}

/** Nove barras de papel. Pulsam enquanto se grava (nada de medidor acústico: é só um sinal visual). */
@Composable
private fun SpeakingWave(active: Boolean) {
    val pulse = if (active) {
        val t = rememberInfiniteTransition(label = "speaking-wave")
        val a by t.animateFloat(1f, 0.45f, infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "a")
        val b by t.animateFloat(0.45f, 1f, infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "b")
        a to b
    } else 1f to 1f
    Canvas(Modifier.size(width = 120.dp, height = 36.dp)) {
        val bar = 7.dp.toPx()
        val gap = 5.dp.toPx()
        val total = 9 * bar + 8 * gap
        var x = (size.width - total) / 2
        for (i in 1..9) {
            val tall = when { i % 2 == 0 -> 22.dp.toPx(); i % 3 == 0 -> 30.dp.toPx(); else -> 12.dp.toPx() }
            val height = (if (i % 6 == 0) 22.dp.toPx() else tall) * (if (i % 2 == 0) pulse.second else pulse.first)
            val top = (size.height - height) / 2
            val path = Path().apply {
                moveTo(x, top + height * 0.12f); lineTo(x + bar * 0.75f, top); lineTo(x + bar, top + height * 0.88f); lineTo(x + bar * 0.25f, top + height); close()
            }
            drawPath(path, if (i % 3 == 0) Color(0xFFB68AFF) else Color(0xFFFFDA19))
            x += bar + gap
        }
    }
}

/** Botão redondo de 88 dp: segurar grava e soltar termina; toque curto liga o modo de toque; o leitor de tela alterna. */
@Composable
private fun RecordButton(
    phase: SpeakingPhase,
    holding: Boolean,
    enabled: Boolean,
    label: String,
    onPress: () -> Unit,
    onRelease: () -> Unit,
    onToggle: () -> Unit,
) {
    val reduce = LocalReduceMotion.current
    val face = Color(0xFF7433E0)
    val press by rememberUpdatedState(onPress)
    val release by rememberUpdatedState(onRelease)
    val active by rememberUpdatedState(enabled || phase == SpeakingPhase.Listening)
    Box(
        Modifier
            .size(88.dp)
            .scale(if (holding && !reduce) 1.06f else 1f)
            .drawBehind { drawCircle(Color(0xFF4B209B), radius = size.minDimension / 2, center = Offset(size.width / 2, size.height / 2 + 4.dp.toPx())) }
            .clip(CircleShape)
            .background(face)
            .alpha(if (enabled || phase == SpeakingPhase.Listening || phase == SpeakingPhase.Requesting) 1f else 0.55f)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    if (!active) {
                        waitForUpOrCancellation()
                        return@awaitEachGesture
                    }
                    press()
                    waitForUpOrCancellation()
                    release()
                }
            }
            .semantics {
                role = Role.Button
                contentDescription = label
                if (!enabled && phase != SpeakingPhase.Listening) disabled()
                onClick { onToggle(); true }
            },
        contentAlignment = Alignment.Center,
    ) {
        MicrophoneIcon(Modifier.size(40.dp))
    }
}
