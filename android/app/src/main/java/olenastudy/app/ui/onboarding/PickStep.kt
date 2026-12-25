package olenastudy.app.ui.onboarding

import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.height
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.screens.FireStage
import olenastudy.app.ui.screens.PaperFlame

/** Uma resposta de toque único: o texto, a cor de papel e o desenho só dela, que pode ser um dos fogos da sequência ([fire]). */
internal class PickOption(val id: String, val label: String, val tone: PaperTone, val art: PaperArt?, val sub: String? = null, val fire: FireStage? = null)

@Composable
internal fun PickArt(option: PickOption, size: Dp) {
    if (option.fire != null) Box(Modifier.size(size), contentAlignment = Alignment.Center) { PaperFlame(Modifier.size(size * .86f, size * 1.12f), stage = option.fire) }
    else if (option.art != null) PaperIcon(option.art, option.tone, size)
}

internal const val PICK_MS = 1_150L
private val TileShape = RoundedCornerShape(topStart = 7.dp, topEnd = 20.dp, bottomEnd = 15.dp, bottomStart = 8.dp)

@Composable
internal fun PickTile(option: PickOption, index: Int, picked: Boolean, compact: Boolean, dim: Boolean = false, beat: () -> Float = { 0f }, onClick: () -> Unit) {
    val tone = option.tone
    val source = remember { MutableInteractionSource() }
    val grow = animateFloatAsState(if (picked) 1f else 0f, if (LocalReduceMotion.current) spring(stiffness = 100_000f) else spring(dampingRatio = .42f, stiffness = 420f), label = "escolha")
    val paper = Color(0xFFFFFDF6)
    // As outras respostas recuam e a escolhida solta recortes da cor dela.
    val back = animateFloatAsState(if (dim) 1f else 0f, tween(260), label = "recuo")
    val burst = remember { Animatable(1f) }
    val quiet = LocalReduceMotion.current
    var was by remember { mutableStateOf(picked) }
    LaunchedEffect(picked) { val now = picked && !was; was = picked; if (now && !quiet) { burst.snapTo(0f); burst.animateTo(1f, tween(1000, easing = LinearEasing)) } }
    val motion = motionOf(option.id)
    Box(
        Modifier.fillMaxWidth()
            .popIn(delayMillis = 60 * index, rise = 18.dp, from = .88f, tilt = 0f, duration = 460)
            .pressable(source)
            .graphicsLayer { alpha = 1f - .5f * back.value; val k = 1f - .03f * back.value; scaleX = k; scaleY = k }
            .drawWithContent { drawContent(); scatter(Offset((if (compact) 41.dp else 46.dp).toPx(), size.height / 2f), tone, burst.value, bitsOf(option.id)) }
            .semantics(mergeDescendants = true) { selected = picked }
            .onbPanel(
                fill = lerp(paper, tone.light, if (picked) .55f else .16f), base = if (picked) tone.dark else lerp(paper, tone.main, .5f),
                facetLight = lerp(paper, tone.light, if (picked) .2f else 0f), facetDark = lerp(paper, tone.light, if (picked) .8f else .34f),
                border = if (picked) tone.main else lerp(paper, tone.main, .34f), shape = TileShape, radius = 16.dp, facet = 24.dp, shift = 5.dp,
            )
            .clickable(source, null, role = Role.RadioButton, onClick = onClick),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = if (compact) 64.dp else 76.dp).padding(start = 18.dp, end = 48.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Box(Modifier.graphicsLayer {
                val (angle, lift, beatScale) = motionPose(motion, beat())
                val k = (1f + .16f * grow.value) * beatScale; scaleX = k; scaleY = k; rotationZ = angle - 6f * grow.value; translationY = lift * size.height
            }) { PickArt(option, if (compact) 46.dp else 56.dp) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(option.label, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 18.sp, lineHeight = 22.sp, color = Color(0xFF292432))
                if (option.sub != null) Text(option.sub, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp, color = Color(0xFF6B6075))
            }
        }
        // O visto recortado: a escolha não depende só da cor.
        if (picked) Canvas(Modifier.align(Alignment.CenterEnd).padding(end = 18.dp).size(24.dp)) {
            fun check(down: Float) = Path().apply { listOf(.02f to .52f, .2f to .36f, .4f to .56f, .8f to .1f, .98f to .26f, .42f to .88f).forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x * size.width, y * size.height + down) else lineTo(x * size.width, y * size.height + down) }; close() }
            drawPath(check(2.dp.toPx()), tone.depth); drawPath(check(0f), tone.dark)
        }
    }
}

/** Tocar numa resposta já avança: a escolha aparece por um instante ([PICK_MS]) e a próxima tela abre. */
@Composable
internal fun PickScreen(question: String, strongWords: Int, options: List<PickOption>, picked: String, onPick: (String) -> Unit, onNext: () -> Unit, moves: List<OlenaMove> = OlenaMoves) = key(question) {
    val compact = options.size > 4
    val typed = typedLength(question, question)
    var cheer by remember { mutableIntStateOf(0) }
    val next by rememberUpdatedState(onNext)
    val sounds = LocalOnbSounds.current
    DisposableEffect(Unit) { sounds?.warmAnswers(options.map { it.id }); onDispose { sounds?.forget("onb-answer-") } }
    val clock = sceneClock()
    // Depois do toque ela responde ao que foi escolhido. O balão guarda a altura da pergunta para nada pular.
    val chosen = if (cheer > 0) options.firstOrNull { it.id == picked } else null
    var tall by remember { mutableIntStateOf(0) }
    val said = chosen?.let(::reactionOf)
    // Tocar de novo antes da troca recomeça a espera, então nunca avança duas vezes.
    LaunchedEffect(cheer) { if (cheer > 0) { delay(PICK_MS); next() } }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.weight(1f).widthIn(max = 420.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(Modifier.fillMaxWidth().heightIn(min = with(LocalDensity.current) { tall.toDp() }).onSizeChanged { if (cheer == 0) tall = it.height }.semantics { heading(); liveRegion = LiveRegionMode.Polite }, contentAlignment = Alignment.BottomCenter) {
                if (said == null) OlenaSpeech(question, typed, strongWords, key = question) else OlenaSpeech(said, said.length, 1, key = said)
            }
            val side = if (compact) 136.dp else 164.dp
            Box(Modifier.offset(y = (-12).dp).fillMaxWidth().height(side), contentAlignment = Alignment.TopCenter) {
                OlenaArt(Modifier.offset(x = 6.dp).size(side), talking = typed < question.length, cheer = cheer, moves = moves)
            }
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 13.dp)) {
                options.forEachIndexed { i, option -> PickTile(option, i, picked == option.id, compact, dim = cheer > 0 && picked != option.id, beat = { if (cheer > 0) 0f else tileTurn(clock.floatValue, i, options.size) }) { sounds?.answer(option.id); onPick(option.id); cheer += 1 } }
            }
        }
    }
}
