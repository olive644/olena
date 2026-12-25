package olenastudy.app.ui.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin
import olenastudy.app.R
import olenastudy.app.sound.OnboardingSounds
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.components.PaperDigits
import olenastudy.app.ui.plan.Lettering
import olenastudy.app.ui.plan.PaperBurst
import olenastudy.app.ui.plan.paperBar

/** Uma ilha do app: o nome como aparece nas letras de papel, a arte e as cores do nome. */
internal class Isle(val name: String, val art: Int, val tone: PaperTone)

private val Isles = listOf(
    Isle("matemática", R.drawable.art_island_mathematics, PaperTone.Blue), Isle("inglês", R.drawable.art_island_english, PaperTone.Teal), Isle("xadrez", R.drawable.art_island_chess, PaperTone.Purple),
    Isle("português", R.drawable.art_island_portuguese, PaperTone.Coral), Isle("biologia", R.drawable.art_island_biology, PaperTone.Green), Isle("química", R.drawable.art_island_chemistry, PaperTone.Teal),
    Isle("programação", R.drawable.art_island_programming, PaperTone.Indigo), Isle("espanhol", R.drawable.art_island_spanish, PaperTone.Orange), Isle("japonês", R.drawable.art_island_japanese, PaperTone.Pink), Isle("chinês", R.drawable.art_island_chinese, PaperTone.Coral),
)

/** As ilhas que passam: cinco do app e, por último, a do assunto que a pessoa escolheu. */
internal fun islesFor(subject: String, language: String): List<Isle> {
    val mine = Isles.firstOrNull { it.name == (if (subject == "Idiomas") language else subject).lowercase() } ?: Isles[0]
    return Isles.filter { it !== mine }.take(5) + mine
}

private const val ISLE_S = .82f
internal const val PREPARE_S = 5.6f

/** As respostas viram o espaço: as ilhas passam voando, a da pessoa fica no meio e o que ela escolheu vai sendo colado embaixo. */
@Composable
internal fun PrepareScreen(name: String, isles: List<Isle>, picks: List<PickOption>, at: Float? = null, onDone: () -> Unit) {
    val still = LocalReduceMotion.current || LocalInspectionMode.current
    var clock by remember { mutableFloatStateOf(at ?: if (still) PREPARE_S else 0f) }
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(at, still) {
        if (at != null) return@LaunchedEffect
        if (!still) {
            val start = withFrameNanos { it }
            while (clock < PREPARE_S + .9f) withFrameNanos { clock = (it - start) / 1_000_000_000f }
        }
        done()
    }
    val progress = (clock / PREPARE_S).coerceIn(0f, 1f)
    val current = (clock / ISLE_S).toInt().coerceAtMost(isles.lastIndex)
    val c = onbColors()
    if (!LocalReduceMotion.current) {
        SoundOnce("onb-prepare") { OnboardingSounds.prepare(PREPARE_S.toDouble(), ISLE_S.toDouble(), isles.size, picks.size) }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Column(Modifier.fillMaxWidth().clearAndSetSemantics { heading(); contentDescription = if (name.isBlank()) "Montando o seu espaço" else "$name, estou montando o seu espaço" }, horizontalAlignment = Alignment.CenterHorizontally) {
            Lettering("montando o", Color(0xFF292432), Color(0xFFD9C7A3), 44.dp, Modifier.fillMaxWidth(), Alignment.Center)
            Lettering("seu espaço", Color(0xFF7433E0), Color(0xFF4B209B), 44.dp, Modifier.fillMaxWidth(), Alignment.Center)
        }
        Box(Modifier.widthIn(max = 400.dp).fillMaxWidth().height(286.dp).clearAndSetSemantics {}, contentAlignment = Alignment.TopCenter) {
            // As vizinhas ficam ao fundo: a que acabou de passar e a que vem.
            isles.getOrNull(current - 1)?.let { Drift(it, clock, .3f, Modifier.align(Alignment.CenterStart).offset(x = (-34).dp, y = (-46).dp).size(120.dp), .6f) }
            isles.getOrNull(current + 1)?.let { Drift(it, clock, .7f, Modifier.align(Alignment.CenterEnd).offset(x = 34.dp, y = (-46).dp).size(120.dp), .6f) }
            key(current) { Drift(isles[current], clock, 0f, Modifier.popIn(rise = 34.dp, from = .55f, tilt = -7f, duration = 420).size(244.dp), 1f) }
            // No fim estouram os recortes.
            PaperBurst(if (progress >= 1f) 1 else 0, Modifier.fillMaxSize())
            Lettering(isles[current].name, isles[current].tone.main, isles[current].tone.depth, 34.dp, Modifier.align(Alignment.BottomCenter).fillMaxWidth(), Alignment.Center)
        }
        Row(Modifier.widthIn(max = 400.dp).fillMaxWidth().padding(top = 14.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Canvas(Modifier.weight(1f).height(26.dp).semantics { progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f) }) { paperBar(progress, Color(0xFFEFE4CC), Color(0xFFD7CBB7)) }
            Box(Modifier.widthIn(min = 66.dp).clearAndSetSemantics {}, contentAlignment = Alignment.CenterEnd) { PaperDigits("${(progress * 100).toInt()}", digitHeight = 30.dp, darkDigits = false) }
        }
        Column(Modifier.widthIn(max = 400.dp).fillMaxWidth().padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            picks.forEachIndexed { i, pick -> Ready(pick, progress >= (i + 1f) / picks.size) }
        }
    }
}

/** Uma ilha boiando no lugar. */
@Composable
private fun Drift(isle: Isle, time: Float, phase: Float, modifier: Modifier, opacity: Float) {
    Image(painterResource(isle.art), null, modifier.graphicsLayer {
        translationY = 6.dp.toPx() * sin((time / 2.6f + phase) * 2f * PI.toFloat()); rotationZ = 1.6f * sin((time / 3.4f + phase) * 2f * PI.toFloat()); alpha = opacity
    })
}

/** Uma escolha da pessoa: chega apagada e, quando fica pronta, ganha a cor dela e o visto. */
@Composable
private fun Ready(pick: PickOption, ready: Boolean) {
    val paper = Color(0xFFFFFDF6)
    val tone = pick.tone
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { if (ready) contentDescription = "${pick.label}, pronto" }
            .onbPanel(if (ready) lerp(paper, tone.light, .4f) else paper, if (ready) lerp(paper, tone.main, .7f) else Color(0xFFE3D5BC), lerp(paper, tone.light, if (ready) .12f else 0f), lerp(paper, tone.light, if (ready) .62f else .08f),
                if (ready) lerp(paper, tone.main, .6f) else Color(0xFFEBDFC8), RoundedCornerShape(6.dp, 17.dp, 12.dp, 7.dp), 14.dp, 20.dp, 4.dp)
            .heightIn(min = 54.dp).padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.graphicsLayer { alpha = if (ready) 1f else .35f }) { PickArt(pick, 38.dp) }
        Text(pick.label, Modifier.weight(1f), fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 16.sp, lineHeight = 20.sp, color = if (ready) Color(0xFF292432) else Color(0xFF8C8194))
        if (ready) Canvas(Modifier.popIn(rise = 0.dp, from = .2f, tilt = -25f, duration = 380).size(22.dp)) {
            fun check(down: Float) = Path().apply { listOf(.02f to .52f, .2f to .36f, .4f to .56f, .8f to .1f, .98f to .26f, .42f to .88f).forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x * size.width, y * size.height + down) else lineTo(x * size.width, y * size.height + down) }; close() }
            drawPath(check(2.dp.toPx()), tone.depth); drawPath(check(0f), tone.dark)
        }
    }
}
