package olenastudy.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import olenastudy.app.focus.FocusSound
import olenastudy.app.focus.biteKey
import olenastudy.app.olenaApp
import olenastudy.app.focus.FocusSounds
import olenastudy.app.focus.soundEffectsEnabled
import olenastudy.app.data.settings.AppPreferences
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.ZoneId
import kotlinx.coroutines.delay
import olenastudy.app.R
import olenastudy.app.data.focus.FocusMode
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.domain.focus.FocusFlower
import olenastudy.app.domain.focus.FocusPhase
import olenastudy.app.domain.focus.FocusWeek
import olenastudy.app.domain.focus.Pomodoro
import olenastudy.app.domain.focus.canChangeFocusMode
import olenastudy.app.focus.FocusController
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.components.PaperDigits
import olenastudy.app.ui.components.ReadStateContent



internal val TomatoStages = intArrayOf(
    R.drawable.art_tomato_0, R.drawable.art_tomato_1, R.drawable.art_tomato_2, R.drawable.art_tomato_3, R.drawable.art_tomato_4,
    R.drawable.art_tomato_5, R.drawable.art_tomato_6, R.drawable.art_tomato_7, R.drawable.art_tomato_8,
)

/** "25:00" ou "1:05:00". Arredonda para cima: com 0,4 s sobrando ainda mostra 00:01. */
fun formatClock(remainingMs: Long): String {
    val total = (remainingMs.coerceAtLeast(0) + 999) / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

/** Relógio do cronômetro, sempre "HH:MM:SS" como no site. Aqui o tempo sobe: arredonda para baixo. */
fun formatStopwatch(elapsedMs: Long): String {
    val total = elapsedMs.coerceAtLeast(0) / 1000
    return "%02d:%02d:%02d".format(total / 3600, (total % 3600) / 60, total % 60)
}

/** Ações da tela do Foco. A tela de verdade liga isto ao controlador; os testes de imagem usam vazias. */
data class FocusActions(
    val onMode: () -> Unit = {},
    val onPrimary: () -> Unit = {},
    val onStopwatchReset: () -> Unit = {},
    val onStopwatchFinish: () -> Unit = {},
    val onSkip: () -> Unit = {},
    val onRestartPhase: () -> Unit = {},
    val onPomodoroFinish: () -> Unit = {},
    val onFocusMinutes: (Int) -> Unit = {},
)

@Composable
fun FocusScreen(controller: FocusController) {
    val state by controller.state.collectAsStateWithLifecycle()
    ReadStateContent(state, controller::retryRead, stringResource(R.string.loading_focus)) { snapshot ->
        LoadedFocusScreen(controller, snapshot)
    }
}

@Composable
private fun LoadedFocusScreen(controller: FocusController, snapshot: FocusSnapshot) {
    val pomodoro = snapshot.pomodoro
    val stopwatch = snapshot.stopwatch
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val anyRunning = pomodoro.running || stopwatch.running

    // Relógio da tela: só corre enquanto algo está rodando. No Pomodoro, ao vencer avisa o controlador.
    LaunchedEffect(pomodoro.running, pomodoro.deadlineMs, stopwatch.running) {
        while (anyRunning) {
            now = System.currentTimeMillis()
            if (pomodoro.isExpiredAt(now)) {
                controller.onForegroundExpired()
                break
            }
            delay(200)
        }
        now = System.currentTimeMillis()
    }

    // Android 13 pede permissão para mostrar o aviso de fim de fase. Pedimos ao iniciar o Pomodoro.
    val context = LocalContext.current
    // Efeitos sonoros: respeita a preferência das Configurações, lida a cada toque.
    val soundPrefs by remember { AppPreferences(context.applicationContext).snapshot }.collectAsStateWithLifecycle(null)
    val soundsEnabled by rememberUpdatedState(soundEffectsEnabled(soundPrefs))
    val sounds = remember { FocusSounds(context) { soundsEnabled } }
    DisposableEffect(Unit) { onDispose { sounds.release() } }
    // Mordida: toca quando o tomate avança um estágio com o Pomodoro de foco correndo, como no site.
    val stage =
        if (pomodoro.phase == FocusPhase.Focus) Pomodoro.tomatoStage(pomodoro.remainingAt(now).toDouble() / (pomodoro.durationMinutes * 60_000.0)) else 0
    var lastStage by remember { mutableIntStateOf(stage) }
    // Livro de mordidas do app, compartilhado com o balão: depois que o balão toca a mordida N, esta tela (que ficou um
    // estágio atrás enquanto o app estava em segundo plano) não toca a mesma de novo ao voltar.
    val bites = remember { context.applicationContext.olenaApp.biteLedger }
    LaunchedEffect(stage) {
        val key = biteKey(snapshot)
        bites.observe(key, stage)
        if (pomodoro.running && stage == lastStage + 1 && bites.tryPlay(key, stage)) sounds.play(FocusSound.Bite)
        lastStage = stage
    }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val isTimer = snapshot.mode == FocusMode.Timer
    val balloon = rememberBalloonActivation()
    val timerNotificationFailed by context.olenaApp.timerNotifications.failed.collectAsStateWithLifecycle()
    FocusContent(
        snapshot = snapshot,
        nowMs = now,
        actions = FocusActions(
            onMode = { controller.setMode(if (isTimer) FocusMode.Pomodoro else FocusMode.Timer) },
            onPrimary = {
                val startingPomodoro = !isTimer && !pomodoro.running
                // Iniciar ou retomar a contagem do Pomodoro liga o balão (o gesto explícito é o único gatilho). Sem a
                // permissão de sobreposição, o gesto abre a tela do sistema uma vez; nesse caso o aviso de notificação
                // espera o próximo início, para não empilhar dois pedidos.
                val openedOverlayPermission = startingPomodoro && balloon.onPomodoroStart()
                val startingTimer = isTimer && !stopwatch.running
                if ((startingPomodoro || startingTimer) && !openedOverlayPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                val wasRunning = if (isTimer) stopwatch.running else pomodoro.running
                sounds.play(if (wasRunning) FocusSound.Pause else FocusSound.Start)
                if (isTimer) controller.toggleStopwatch() else controller.togglePomodoro()
            },
            onStopwatchReset = {
                sounds.play(FocusSound.Restart)
                controller.resetStopwatch()
            },
            onStopwatchFinish = {
                sounds.play(FocusSound.Restart)
                controller.finishStopwatch()
            },
            onSkip = controller::skip,
            onRestartPhase = {
                sounds.play(FocusSound.Restart)
                controller.restartPhase()
            },
            onPomodoroFinish = {
                sounds.play(FocusSound.Restart)
                controller.finishPomodoro()
            },
            onFocusMinutes = controller::setFocusMinutes,
        ),
        balloonMessage = if (isTimer) {
            if (timerNotificationFailed) R.string.focus_timer_notification_unavailable else null
        } else balloon.message,
    )
}

/** Conteúdo do Foco, sem estado: recebe o retrato do relógio e a hora, e devolve ações. */
@Composable
fun FocusContent(
    snapshot: FocusSnapshot,
    nowMs: Long,
    actions: FocusActions,
    animateEntrance: Boolean = true,
    // Situação do balão do Pomodoro quando algo o impede ou o desfez (negada, revogada, falha): só texto, sem botão.
    balloonMessage: Int? = null,
) {
    val pomodoro = snapshot.pomodoro
    val stopwatch = snapshot.stopwatch
    val now = nowMs
    val colors = OlenaTheme.colors
    val motion = animateEntrance && !LocalReduceMotion.current
    val isTimer = snapshot.mode == FocusMode.Timer
    val elapsedMs = stopwatch.elapsedAt(now)
    val flower = FocusFlower.state(snapshot.records, now, ZoneId.systemDefault(), if (isTimer && stopwatch.running) elapsedMs / 60000.0 else 0.0)
    val locked = !canChangeFocusMode(pomodoro, stopwatch, now)
    var direction by remember { mutableIntStateOf(1) }
    var swipeOffset by remember { mutableFloatStateOf(0f) }
    val swipeThreshold = with(LocalDensity.current) { 56.dp.toPx() }
    val latestModeAction by rememberUpdatedState(actions.onMode)
    // Feedback visual ao apertar os botões do contador (afundar, pulinho do tomate e confete), como na web.
    val press = remember { FocusPressState() }
    // Só a troca de modo desliza, sem esmaecer. Abrir a aba já tem a entrada própria da tela.
    val entrance = remember { Animatable(1f) }
    val openedMode = remember { snapshot.mode }
    var switched by remember { mutableStateOf(false) }
    LaunchedEffect(snapshot.mode, motion) {
        if (snapshot.mode != openedMode) switched = true
        if (motion && switched) {
            entrance.snapTo(0f)
            entrance.animateTo(1f, tween(320, easing = CubicBezierEasing(0f, 0f, .58f, 1f)))
        } else {
            entrance.snapTo(1f)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(if (isTimer) R.string.focus_mode_timer else R.string.focus_mode_pomodoro).uppercase(),
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = .88.sp,
            color = colors.violet,
            modifier = Modifier.padding(top = 8.dp),
        )
        Box(Modifier.fillMaxWidth().clipToBounds().testTag("focus_mode_carousel").pointerInput(locked, swipeThreshold) {
            if (!locked) detectHorizontalDragGestures(
                onDragStart = { swipeOffset = 0f },
                onDragCancel = { swipeOffset = 0f },
                onDragEnd = {
                    val nextDirection = focusSwipeDirection(swipeOffset, swipeThreshold, locked)
                    swipeOffset = 0f
                    if (nextDirection != 0) {
                        direction = nextDirection
                        latestModeAction()
                    }
                },
                onHorizontalDrag = { _, amount -> swipeOffset += amount },
            )
        }) {
        Column(
            modifier = Modifier.fillMaxWidth().graphicsLayer {
                translationX = (1f - entrance.value) * size.width * direction + swipeOffset.coerceIn(-120.dp.toPx(), 120.dp.toPx())
            },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(44.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (isTimer) {
                    FocusRose(flower.progress, flower.wilted, Modifier.width(roseWidth(LocalConfiguration.current.screenWidthDp).dp), animated = motion)
                } else {
                    PomodoroDial(snapshot, now, maxDialWidth = pomodoroScreenDialWidth(LocalConfiguration.current.screenWidthDp).dp, animated = motion, press = press)
                }
            }
            Spacer(Modifier.width(44.dp))
        }
        if (isTimer) {
            Text(stringResource(R.string.focus_flower_label).uppercase(), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = .88.sp, color = colors.violet)
            val message =
                when {
                    !flower.hasHistory && !stopwatch.running -> R.string.focus_flower_sleeping
                    flower.wilted && flower.minutesToday == 0 -> R.string.focus_flower_missed
                    flower.minutesToday > 0 -> R.string.focus_flower_safe
                    else -> R.string.focus_flower_start
                }
            CenterTitle(stringResource(message))
            Text(
                "${minOf(FocusFlower.FULL_BLOOM_MINUTES, (flower.minutesToday + elapsedMs / 60000.0).toInt())}/${FocusFlower.FULL_BLOOM_MINUTES} " +
                    stringResource(R.string.focus_flower_progress),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.muted,
            )
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                PaperDigits(formatStopwatch(elapsedMs), digitHeight = minOf(48.dp, maxWidth / 6.2f), modifier = Modifier.padding(top = 4.dp))
            }
        } else {
            if (pomodoro.phase != FocusPhase.Focus) {
                Text(
                    stringResource(if (pomodoro.phase == FocusPhase.LongBreak) R.string.focus_phase_long_break else R.string.focus_phase_short_break).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    letterSpacing = 1.5.sp,
                    color = colors.violet,
                )
                CenterTitle(
                    stringResource(
                        if (pomodoro.phase == FocusPhase.LongBreak) R.string.focus_long_break_text else R.string.focus_short_break_text,
                    ),
                )
            }
            PomodoroWeek(snapshot, now)
        }

        FocusControls(snapshot, now, actions, press = press)
        if (balloonMessage != null) {
            Text(stringResource(balloonMessage), style = MaterialTheme.typography.bodyMedium, color = colors.muted, textAlign = TextAlign.Center)
        }
        }
        Box(Modifier.align(Alignment.TopStart).offset(y = 96.dp)) {
            ModeArrow(R.drawable.art_arrow_prev, !locked, stringResource(R.string.focus_mode_previous)) {
                direction = -1
                actions.onMode()
            }
        }
        Box(Modifier.align(Alignment.TopEnd).offset(y = 96.dp)) {
            ModeArrow(R.drawable.art_arrow_next, !locked, stringResource(R.string.focus_mode_next)) {
                direction = 1
                actions.onMode()
            }
        }
        }
    }
}
/** Gesto horizontal intencional; os mesmos bloqueios das setas continuam valendo. */
internal fun focusSwipeDirection(distance: Float, threshold: Float, locked: Boolean): Int = when {
    locked || kotlin.math.abs(distance) < threshold -> 0
    distance < 0f -> 1
    else -> -1
}
/** Mesmos vértices, facetas e cores de FocusPaperControlIcon na web. */
@Composable
private fun PlayGlyph(paused: Boolean) {
    androidx.compose.foundation.Canvas(Modifier.size(25.dp)) {
        fun polygon(vararg coordinates: Float): androidx.compose.ui.graphics.Path =
            androidx.compose.ui.graphics.Path().apply {
                coordinates.toList().chunked(2).forEachIndexed { index, point ->
                    val x = point[0] * size.width / 48f
                    val y = point[1] * size.height / 48f
                    if (index == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
        drawPath(polygon(7f, 7f, 42f, 25f, 9f, 44f), Color(if (paused) 0xFF4C1D95 else 0xFFCBBFA9))
        if (paused) {
            drawPath(polygon(8f, 5f, 22f, 9f, 20f, 42f, 7f, 40f), Color(0xFFFFF9EF))
            drawPath(polygon(27f, 8f, 41f, 5f, 40f, 40f, 27f, 43f), Color(0xFFFFF9EF))
            drawPath(polygon(8f, 5f, 22f, 9f, 16f, 15f, 8f, 13f), Color(0xFFFACC15))
        } else {
            drawPath(polygon(5f, 4f, 40f, 22f, 7f, 41f), Color(0xFFFFF9EF))
            drawPath(polygon(5f, 4f, 40f, 22f, 19f, 23f), Color.White)
        }
    }
}
@Composable
private fun CenterTitle(text: String) {
    Text(
        text = text,
        fontFamily = ManropeFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        textAlign = TextAlign.Center,
        color = OlenaTheme.colors.text,
        modifier = Modifier.padding(horizontal = 12.dp),
    )
}

@Composable
private fun ModeArrow(@DrawableRes art: Int, enabled: Boolean, description: String, onClick: () -> Unit) {
    Image(
        painter = painterResource(art),
        contentDescription = description,
        modifier = Modifier
            .width(44.dp)
            .height(52.dp)
            .size(44.dp, 52.dp)
            .let { if (enabled) it.clickable(onClick = onClick) else it }
            .padding(0.dp),
        alpha = if (enabled) 1f else 0.35f,
    )
}

/** Semana de tomates e resumo das durações, como no Pomodoro do site. */
@Composable
private fun PomodoroWeek(snapshot: FocusSnapshot, nowMs: Long) {
    val colors = OlenaTheme.colors
    val zone = ZoneId.systemDefault()
    val today = java.time.Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
    val active = FocusWeek.activeDays(snapshot.records, zone)
    val config = snapshot.config
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
        Text(stringResource(R.string.focus_week_title), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = colors.text)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FocusWeek.days(today).forEachIndexed { index, day ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val res =
                        when {
                            day in active -> if (colors.isDark) R.drawable.art_streak_on_dark else R.drawable.art_streak_on
                            else -> if (colors.isDark) R.drawable.art_streak_off_dark else R.drawable.art_streak_off
                        }
                    Image(painterResource(res), null, Modifier.size(width = 36.dp, height = 40.dp))
                    Text(FocusWeek.LABELS[index].toString(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = colors.muted)
                }
            }
        }
        val summary =
            stringResource(R.string.focus_summary_study_break, FocusWeek.formatDuration(config.focusMinutes), FocusWeek.formatDuration(config.shortBreakMinutes)) +
                if (config.longBreaks) {
                    " · " + stringResource(R.string.focus_summary_long_break, FocusWeek.formatDuration(config.longBreakMinutes))
                } else {
                    stringResource(R.string.focus_summary_no_long_break)
                }
        Text(summary, style = MaterialTheme.typography.bodyMedium, color = colors.text, textAlign = TextAlign.Center)
    }
}

/**
 * Geometria final do site em mobile (paper-buttons.css, até 899px):
 * o viewport perde 0,9rem por lado no main, 10px por lado no carrossel e 112px no dial.
 * Não aplicar à janela do balão, que informa seu próprio maxDialWidth.
 */
internal fun pomodoroScreenDialWidth(viewportWidthDp: Int): Float {
    if (viewportWidthDp > 899) return 250f // Preserva a tela ampla existente.
    val mainGutters = 2 * .9f * 16f
    val carouselGutters = 2 * 10f
    return minOf(280f, (viewportWidthDp - mainGutters - carouselGutters - 112f).coerceAtLeast(0f))
}

/** Relógio do Pomodoro: tomate, minhoca e dígitos. Só projeta o retrato recebido, sem contador, sessão nem sons. */
@Composable
internal fun PomodoroDial(
    snapshot: FocusSnapshot,
    nowMs: Long,
    modifier: Modifier = Modifier,
    maxDialWidth: androidx.compose.ui.unit.Dp = 250.dp,
    animated: Boolean = true,
    darkDigits: Boolean = OlenaTheme.colors.isDark,
    // Quando passado, o tomate reage ao apertar dos botões do contador (encolhe, pulinho elástico e confete).
    press: FocusPressState? = null,
) {
    val pomodoro = snapshot.pomodoro
    val fraction = pomodoro.remainingAt(nowMs).toDouble() / (pomodoro.durationMinutes * 60_000.0)
    val stage = if (pomodoro.phase == FocusPhase.Focus) Pomodoro.tomatoStage(fraction) else 0
    // Como no site: o relógio fica sobre a minhoca colada no tomate.
    BoxWithConstraints(modifier.fillMaxWidth().focusPressDial(press), contentAlignment = Alignment.Center) {
        val dialWidth = minOf(maxDialWidth, maxWidth)
        var animatedWorm by remember { mutableStateOf(false) }
        Box(Modifier.width(dialWidth).aspectRatio(454f / 430f), contentAlignment = Alignment.Center) {
            FocusTomato(stage, TomatoStages[stage], Modifier.fillMaxSize(), animated = animated, onReady = { animatedWorm = it })
            Box(
                Modifier.align(Alignment.Center).offset(y = dialWidth * .076f).width(dialWidth * .84f).aspectRatio(320f / 120f),
                contentAlignment = Alignment.Center,
            ) {
                if (!animatedWorm) Image(painterResource(R.drawable.art_pomodoro_worm), null, Modifier.fillMaxSize())
                PaperDigits(
                    formatClock(pomodoro.remainingAt(nowMs)),
                    digitHeight = dialWidth * (if (pomodoro.durationMinutes >= 60) .105f else .14f),
                    modifier = Modifier.padding(end = dialWidth * .134f),
                    darkDigits = darkDigits,
                )
            }
            // Confete de papel em volta do tomate (a caixa dele é maior que o tomate: o pai não recorta).
            if (press != null) FocusPressConfetti(press, Modifier.matchParentSize())
        }
    }
}

/** Começar/pausar, reiniciar e encerrar. Usado pela tela e pela janela flutuante com a mesma instância de [FocusActions]. */
@Composable
internal fun FocusControls(snapshot: FocusSnapshot, nowMs: Long, actions: FocusActions, press: FocusPressState? = null) {
    val isTimer = snapshot.mode == FocusMode.Timer
    val stopwatch = snapshot.stopwatch
    val pomodoro = snapshot.pomodoro
    val modeElapsedMs = if (isTimer) stopwatch.elapsedAt(nowMs) else pomodoro.durationMinutes * 60_000L - pomodoro.remainingAt(nowMs)
    val running = if (isTimer) stopwatch.running else pomodoro.running
    val label = if (running) R.string.focus_pause else if (modeElapsedMs > 0) R.string.focus_resume else R.string.focus_start
    val sources = remember { List(3) { MutableInteractionSource() } }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // O site põe a ação secundária em linha inteira até 420px de viewport (380dp úteis).
        val separateFinish = isTimer && (maxWidth <= 380.dp || LocalDensity.current.fontScale > 1.2f)
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                PaperButton(
                    text = stringResource(label), onClick = actions.onPrimary, modifier = Modifier.weight(1.2f).focusPressButton(sources[0], true, press, 0), horizontalPadding = 8.dp,
                    interactionSource = sources[0], pressFeedback = press == null,
                    leading = { PlayGlyph(paused = running) },
                )
                PaperButton(
                    text = "", onClick = if (isTimer) actions.onStopwatchReset else actions.onRestartPhase,
                    modifier = Modifier.width(44.dp).focusPressButton(sources[1], true, press, 1), horizontalPadding = 8.dp,
                    interactionSource = sources[1], pressFeedback = press == null,
                    leading = {
                        Image(painterResource(R.drawable.art_focus_reset), stringResource(R.string.focus_restart), Modifier.size(28.dp))
                    },
                )
                if (!separateFinish) {
                    FocusFinishButton(isTimer, modeElapsedMs, actions, Modifier.weight(if (isTimer) 1f else 1.45f), press, sources[2])
                }
            }
            if (separateFinish) {
                FocusFinishButton(isTimer, modeElapsedMs, actions, Modifier.fillMaxWidth(), press, sources[2])
            }
        }
    }
}

@Composable
private fun FocusFinishButton(isTimer: Boolean, elapsedMs: Long, actions: FocusActions, modifier: Modifier, press: FocusPressState?, source: MutableInteractionSource) {
    PaperButton(
        text = stringResource(R.string.focus_finish_pomodoro),
        onClick = if (isTimer) actions.onStopwatchFinish else actions.onPomodoroFinish,
        modifier = modifier.focusPressButton(source, elapsedMs >= 1000, press, 2), horizontalPadding = 8.dp,
        interactionSource = source, pressFeedback = press == null,
        style = if (isTimer) PaperButtonStyle.Quiet else PaperButtonStyle.Primary, enabled = elapsedMs >= 1000,
    )
}
