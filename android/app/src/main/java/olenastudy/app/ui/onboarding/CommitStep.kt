package olenastudy.app.ui.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import kotlinx.coroutines.delay
import olenastudy.app.sound.OnboardingSounds
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.screens.FireStages
import olenastudy.app.ui.screens.fire

/** A meta de dias seguidos, cada uma com o fogo que a sequência tem nesse tamanho. */
internal val GoalDays = listOf(3, 7, 14, 30)
internal val GoalOptions by lazy {
    listOf("Para pegar o jeito", "Uma semana inteira", "Duas semanas no ritmo", "Um mês de fogo aceso")
        .zip(listOf(PaperTone.Yellow, PaperTone.Orange, PaperTone.Coral, PaperTone.Pink))
        .mapIndexed { i, (sub, tone) -> PickOption("${GoalDays[i]}", "${GoalDays[i]} dias seguidos", tone, null, sub, FireStages.of(GoalDays[i])) }
}

@Composable
internal fun CommitScreen(picked: String, onPick: (String) -> Unit, onNext: () -> Unit) =
    PickScreen("Vamos nos comprometer com seus estudos?", 3, GoalOptions, picked, onPick, onNext, movesOf(OnbStep.Commit))

internal const val TORCH_SCENE_MS = 5_200L

private fun DrawScope.cut(color: Color, vararg p: Float) = drawPath(Path().apply { for (i in p.indices step 2) if (i == 0) moveTo(p[0], p[1]) else lineTo(p[i], p[i + 1]); close() }, color)

/** A tocha na mão dela: o cabo sai da pata para fora e o fogo da sequência queima em pé na ponta. Medidas da prancheta da Olena. */
private fun DrawScope.torch(hand: Offset, t: Float) {
    val tip = hand + Offset(-140f, -92f)
    val low = hand + Offset(46f, 34f)
    val n = Offset(-(tip - low).y, (tip - low).x) / (tip - low).getDistance() * 11f
    fun quad(color: Color, a: Offset, b: Offset, c: Offset, d: Offset) = cut(color, a.x, a.y, b.x, b.y, c.x, c.y, d.x, d.y)
    val unit = 3.9f
    withTransform({ translate(tip.x - 24f * unit, tip.y - 51f * unit) }) { fire(FireStages.of(3), unit, (t / .9f) % 1f) }
    quad(Color(0xFF6B3A1E), low - n, tip - n, tip + n, low + n)
    quad(Color(0xFFB27243), low, tip, tip + n, low + n)
    // O copo dourado que segura o fogo.
    cut(Color(0xFF9A6100), tip.x - 46f, tip.y - 12f, tip.x + 46f, tip.y - 12f, tip.x + 26f, tip.y + 36f, tip.x - 26f, tip.y + 36f)
    cut(Color(0xFFFACC15), tip.x - 46f, tip.y - 18f, tip.x + 46f, tip.y - 18f, tip.x + 26f, tip.y + 28f, tip.x - 26f, tip.y + 28f)
    cut(Color(0xFFFFE985), tip.x - 46f, tip.y - 18f, tip.x + 14f, tip.y - 18f, tip.x - 26f, tip.y + 28f)
    cut(Color(0xFFE09B0B), tip.x + 46f, tip.y - 18f, tip.x + 26f, tip.y + 28f, tip.x + 2f, tip.y + 28f)
}

/** Depois da meta: a Olena segura a tocha com medo do fogo, promete seguir junto e a próxima tela abre sozinha. [at] congela o segundo. */
@Composable
internal fun TorchScreen(days: String, at: Float? = null, onNext: () -> Unit) {
    val still = LocalReduceMotion.current || LocalInspectionMode.current
    var clock by remember { mutableFloatStateOf(at ?: if (still) .9f else 0f) }
    LaunchedEffect(at, still) {
        if (at != null || still) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) withFrameNanos { clock = (it - start) / 1_000_000_000f }
    }
    val next by rememberUpdatedState(onNext)
    LaunchedEffect(Unit) { if (at == null) { delay(TORCH_SCENE_MS); next() } }
    SoundOnce("onb-torch", render = OnboardingSounds::torch)
    val said = "Meta definida: $days dias! Vamos segui-la!"
    val typed = typedLength(said, "tocha")
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.widthIn(max = 380.dp).fillMaxWidth().semantics { heading(); liveRegion = LiveRegionMode.Polite }) { OlenaSpeech(said, typed, 4, key = "tocha") }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f, fill = false), contentAlignment = Alignment.TopCenter) {
            val side = min(maxWidth * .84f, maxHeight)
            Box(Modifier.offset(x = side * .1f).size(side)) {
                // O calor no chão, do lado do fogo, e a sombra debaixo dos pés.
                Canvas(Modifier.fillMaxSize()) {
                    val w = size.width; val y = size.height * .965f
                    cut(Color(0xFFD9C7A3).copy(alpha = .8f), w * .16f, y, w * .28f, y - w * .025f, w * .55f, y - w * .03f, w * .8f, y - w * .015f, w * .88f, y + w * .006f, w * .7f, y + w * .028f, w * .36f, y + w * .032f)
                }
                // Gotas de papel que saltam da cabeça, para o lado contrário ao do fogo.
                Canvas(Modifier.fillMaxSize()) {
                    for (i in 0 until 3) {
                        val u = (clock / 1.1f + i / 3f) % 1f
                        val x = size.width * (.9f + .13f * u + .02f * i); val y = size.height * (.16f + .13f * i - .1f * u + .16f * u * u); val r = size.width * .022f * (1f - u * .5f)
                        val fade = if (u > .7f) (1f - u) / .3f else 1f
                        cut(Color(0xFF8FD3FF).copy(alpha = fade), x, y - r * 1.7f, x + r, y + r * .2f, x + r * .5f, y + r, x - r * .5f, y + r, x - r, y + r * .2f)
                        cut(Color(0xFF3E9BE0).copy(alpha = fade), x, y - r * 1.7f, x + r, y + r * .2f, x + r * .5f, y + r, x, y + r)
                    }
                }
                OlenaFigure(Modifier.fillMaxSize(), held = { hand -> torch(hand, clock) }) { olenaScared(clock) }
            }
        }
    }
}
