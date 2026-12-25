package olenastudy.app.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import olenastudy.app.R
import olenastudy.app.ui.components.GlyphColors
import olenastudy.app.ui.components.drawPaperText
import olenastudy.app.ui.LocalReduceMotion

/*
 * O que cada tela do onboarding tem de só dela: como a Olena se mexe, como cada ícone se mexe e o
 * que ela responde a cada escolha. Nada estica: os recortes só giram, deslizam ou mudam de tamanho por igual.
 */

/** Segundos desde que a tela abriu; parado no movimento reduzido e nas imagens de teste. */
@Composable
internal fun sceneClock(still: Float = 1f): FloatState {
    val quiet = LocalReduceMotion.current || LocalInspectionMode.current
    val clock = remember { mutableFloatStateOf(if (quiet) still else 0f) }
    LaunchedEffect(quiet) {
        if (quiet) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) withFrameNanos { clock.floatValue = (it - start) / 1_000_000_000f }
    }
    return clock
}

/** O movimento próprio de cada ícone, quando chega a vez dele na fila. */
internal enum class PaperMotion { Swing, Hop, Beat, Shake, Roll }

internal fun motionOf(id: String): PaperMotion = when (id) {
    "delay", "5 minutos", "15 minutos", "30 minutos", "speed", "Química" -> PaperMotion.Shake
    "Visual", "Foco contínuo", "Matemática", "Private", "Python", "Não é meu foco agora", "Agora não", "Ouvindo e conversando" -> PaperMotion.Beat
    "Prefiro decidir a cada dia", "Ciências", "Ainda estou descobrindo" -> PaperMotion.Roll
    "grades", "college", "Aprender algo novo", "Passo a passo", "Praticar com minha turma", "Alternar estudo e pausas", "Idiomas", "Female", "Male", "NonBinary" -> PaperMotion.Hop
    else -> PaperMotion.Swing
}

/** A pose do ícone no andamento [u] (0 a 1): ângulo, altura em frações do tamanho e escala. Começa e termina no repouso. */
internal fun motionPose(motion: PaperMotion, u: Float): Triple<Float, Float, Float> {
    if (u <= 0f || u >= 1f) return Triple(0f, 0f, 1f)
    val fade = 1f - u
    return when (motion) {
        PaperMotion.Swing -> Triple(15f * sin(u * 4f * PI.toFloat()) * fade, 0f, 1f)
        PaperMotion.Hop -> { val n = (u * 2f).toInt(); val x = u * 2f - n; Triple(0f, -.2f * 4f * x * (1f - x) * (if (n == 0) 1f else .45f), 1f) }
        PaperMotion.Beat -> Triple(0f, 0f, 1f + .15f * abs(sin(u * 2f * PI.toFloat())))
        PaperMotion.Shake -> Triple(12f * sin(u * 12f * PI.toFloat()) * sin(u * PI.toFloat()), 0f, 1f)
        PaperMotion.Roll -> { val k = u * u * (3f - 2f * u); Triple(360f * k, -.12f * sin(u * PI.toFloat()), 1f) }
    }
}

private const val TURN_S = .85f

/** Um ícone por vez se mexe, de cima para baixo, com uma pausa no fim da fila. */
internal fun tileTurn(t: Float, index: Int, count: Int): Float {
    val at = t - 1.6f
    if (at < 0f) return 0f
    val round = TURN_S * (count + 2)
    return ((at % round) / TURN_S - index).takeIf { it in 0f..1f } ?: 0f
}

private val StepMoves = mapOf(
    OnbStep.Name to listOf(OlenaMove.Curious, OlenaMove.Rock, OlenaMove.Think),
    OnbStep.Gender to listOf(OlenaMove.Scan, OlenaMove.Proud, OlenaMove.Curious),
    OnbStep.Phase to listOf(OlenaMove.Think, OlenaMove.Scan, OlenaMove.Rock),
    OnbStep.Level to listOf(OlenaMove.Lean, OlenaMove.Scan, OlenaMove.Proud),
    OnbStep.Year to listOf(OlenaMove.Bounce, OlenaMove.Scan, OlenaMove.TailPlay),
    OnbStep.Wish to listOf(OlenaMove.Think, OlenaMove.Dance, OlenaMove.Proud),
    OnbStep.Learn to listOf(OlenaMove.Groove, OlenaMove.Curious, OlenaMove.Scan),
    OnbStep.Commit to listOf(OlenaMove.Startle, OlenaMove.Scan, OlenaMove.TailPlay),
    OnbStep.FindSchool to listOf(OlenaMove.Search, OlenaMove.Scan),
    OnbStep.Subject to listOf(OlenaMove.Scan, OlenaMove.Think, OlenaMove.Lean),
    OnbStep.Language to listOf(OlenaMove.Curious, OlenaMove.Proud, OlenaMove.Scan),
    OnbStep.Start to listOf(OlenaMove.Search, OlenaMove.Think, OlenaMove.Rock),
    OnbStep.Organize to listOf(OlenaMove.Think, OlenaMove.Lean, OlenaMove.Scan),
    OnbStep.Rhythm to listOf(OlenaMove.Count, OlenaMove.Sleepy, OlenaMove.Groove),
    OnbStep.Code to listOf(OlenaMove.Scan, OlenaMove.Count, OlenaMove.Proud),
    OnbStep.Time to listOf(OlenaMove.Count, OlenaMove.Scan, OlenaMove.Startle),
)

/** Como a Olena se mexe em cada pergunta. */
internal fun movesOf(step: OnbStep): List<OlenaMove> = StepMoves[step] ?: OlenaMoves

/** O que a Olena diz a cada resposta, no instante antes de a próxima tela abrir. */
internal val Reactions: Map<String, String> = mapOf(
    "Female" to "Anotado, obrigada!", "Male" to "Anotado, obrigada!", "NonBinary" to "Anotado, obrigada!", "Private" to "Tudo bem, sem problema!",
    "Ensino médio" to "Bora para a aula!", "Ensino superior" to "Olha a faculdade aí!", "Estudo por conta própria" to "Adoro essa coragem!",
    "Ensino fundamental" to "Que fase boa!", "Bacharelado Internacional" to "Uau, que desafio!",
    "grades" to "Vamos subir essas notas!", "college" to "Essa vaga vai ser sua!", "speed" to "Rápido como um raio!", "delay" to "Então começa hoje!",
    "Visual" to "Olhos bem abertos!", "Ouvindo e conversando" to "Sou toda ouvidos!", "Lendo e escrevendo" to "Lápis na mão!", "Praticando" to "Hora do treino!",
    "3" to "Um bom começo!", "7" to "Uma semana, combinado!", "14" to "Uau, 14 dias!", "30" to "Um mês? Que coragem!",
    "Idiomas" to "Let's go!", "Português" to "Vamos caprichar!", "Matemática" to "Vamos somar forças!", "Química" to "Vai dar reação!", "Biologia" to "Cheia de vida!",
    "Ciências" to "Que tal explorar?", "História e geografia" to "Era uma vez...", "Programação" to "Olá, mundo!", "Ainda estou descobrindo" to "Descobrimos juntos!",
    "Inglês" to "Hello!", "Espanhol" to "¡Hola!", "Japonês" to "Konnichiwa!", "Chinês" to "Ni hao!", "Não é meu foco agora" to "Fica para depois!",
    "Criar uma rotina" to "Um dia de cada vez!", "Revisar para provas" to "Essa prova é nossa!", "Aprender algo novo" to "Tive uma ideia!", "Praticar com minha turma" to "Junto é melhor!",
    "Passo a passo" to "Degrau por degrau!", "Visão geral primeiro" to "Mapa aberto!", "Foco contínuo" to "Bem no alvo!", "Alternar estudo e pausas" to "Adoro uma pausa!",
    "Python" to "Uma cobrinha!", "JavaScript" to "Abre chaves!", "HTML e CSS" to "Vamos montar páginas!", "Agora não" to "Sem pressa!",
    "5 minutos" to "Pouquinho e sempre!", "15 minutos" to "Na medida certa!", "30 minutos" to "Meia hora de foco!", "Prefiro decidir a cada dia" to "O dado decide!",
)

internal fun reactionOf(option: PickOption): String = Reactions[option.id] ?: "Combinado, ${option.label}!"

/** O quanto o celular treme quando o aviso chega: na chegada do cartão e de novo de tempos em tempos. */
internal fun phoneRing(t: Float): Float {
    val u = ((t - .8f) % 5f) / .6f
    return if (t < .8f || u > 1f) 0f else 1.7f * sin(u * 10f * PI.toFloat()) * (1f - u)
}

/** O quanto a Olena de trás do botão já subiu, de 0 (escondida) a 1. Primeiro só os olhos, confere se está tudo bem, e então sobe inteira. */
internal fun peekRise(t: Float): Float {
    fun ease(from: Float, to: Float, v: Float): Float { val x = ((v - from) / (to - from)).coerceIn(0f, 1f); return x * x * (3f - 2f * x) }
    fun climb(s: Float) = .62f * ease(0f, .45f, s) + .44f * ease(1.35f, 1.62f, s) - .06f * ease(1.62f, 1.85f, s)
    if (t < .5f) return 0f
    val first = t - .5f
    if (first < 9f) return climb(first) * (1f - ease(8.5f, 8.85f, first))
    val s = (first - 9f) % 9f
    return climb(s) * (1f - ease(8.5f, 8.85f, s))
}

private val PeekEyeLeft by lazy { EyeShape(297f, 493f, 435f, 454f, 499f, 527f, 513f, 636f, 462f, 716f, 366f, 765f, 270f, 726f, 223f, 624f) }
private val PeekEyeRight by lazy { EyeShape(638f, 607f, 742f, 578f, 842f, 690f, 805f, 820f, 657f, 874f, 557f, 802f, 539f, 710f) }

/** Onde ficam as patas na arte de 1254. */
private const val PAWS = 1173f / 1254f

/**
 * A Olena escondida atrás de um botão ou de um cartão: fica logo acima dele, sobe de dentro da borda e apoia as patas nela. O quadro corta o
 * que está abaixo da borda. Fica firme no lugar, sem balançar: só pisca e, às vezes, se abaixa e volta; um toque nela faz o mesmo na hora.
 */
@Composable
internal fun PeekingOlena(size: Dp, modifier: Modifier = Modifier) {
    val sounds = LocalOnbSounds.current
    val image = ImageBitmap.imageResource(R.drawable.art_olena_discovery_peeking)
    val art = remember(image) { image.also { it.asAndroidBitmap().setHasMipMap(true) } }
    val clock = sceneClock(still = 4f)
    val quiet = LocalReduceMotion.current || LocalInspectionMode.current
    var taps by remember { mutableIntStateOf(0) }
    val duck = remember { Animatable(1f) }
    LaunchedEffect(taps) {
        if (taps > 0) sounds?.play("onb-poke-0") { olenastudy.app.sound.OnboardingSounds.poke(0) }
        if (quiet || taps == 0) return@LaunchedEffect
        duck.snapTo(0f); duck.animateTo(1f, tween(620, easing = LinearEasing))
    }
    Canvas(modifier.clipToBounds().pointerInput(Unit) { detectTapGestures { taps++ } }) {
        val t = clock.floatValue
        val side = size.toPx()
        val down = maxOf(1f - peekRise(t), .7f * sin(duck.value * PI.toFloat()))
        withTransform({
            translate((this@Canvas.size.width - side) / 2f, this@Canvas.size.height - side * PAWS + down * side * PAWS)
            scale(side / OLENA_BOARD, side / OLENA_BOARD, Offset.Zero)
        }) {
            withTransform({ scale(OLENA_BOARD / art.width, OLENA_BOARD / art.width, Offset.Zero) }) { drawImage(art, filterQuality = FilterQuality.High) }
            val lid = if (quiet) 0f else olenaBlink(t)
            eyelids(PeekEyeLeft, lid, 0f); eyelids(PeekEyeRight, lid, 0f)
        }
    }
}

/** O movimento de [motion] que se repete a cada [every] segundos, para um ícone solto na tela. */
internal fun Modifier.idle(motion: PaperMotion, every: Float, clock: () -> Float) = graphicsLayer {
    val (angle, lift, k) = motionPose(motion, (clock() % every) / TURN_S)
    rotationZ = angle; translationY = lift * size.height; scaleX = k; scaleY = k
}

/** O que salta de cada resposta, no alfabeto de papel do app. Quem não está aqui solta lascas da própria cor. */
private val Bits = mapOf(
    "Matemática" to "+-=7", "Química" to "H2O", "Português" to "AÇÃO", "Idiomas" to "OI!", "Programação" to "#01", "Inglês" to "HEY", "Espanhol" to "HOLA", "Lendo e escrevendo" to "ABC",
    "Python" to "#=1", "JavaScript" to "0#1", "HTML e CSS" to "H1#", "grades" to "A10", "Passo a passo" to "123", "5 minutos" to "+5", "15 minutos" to "+15", "30 minutos" to "+30",
    "3" to "+3", "7" to "+7", "14" to "+14", "30" to "+30", "Ensino fundamental" to "ABC",
)
internal fun bitsOf(option: String): String = Bits[option].orEmpty()

/** Poucos recortes que pulam do ícone escolhido e caem ali perto: letras e sinais de [bits], ou lascas da cor dele. [u] de 0 a 1. */
internal fun DrawScope.scatter(from: Offset, tone: PaperTone, u: Float, bits: String = "") {
    if (u <= 0f || u >= 1f) return
    val count = if (bits.isEmpty()) 5 else bits.length
    val fade = ((1f - u) / .35f).coerceAtMost(1f)
    for (i in 0 until count) {
        // Um leque para cima, cada recorte no seu tempo, com a queda do papel.
        val t = ((u - .05f * i) / (1f - .05f * count)).coerceIn(0f, 1f)
        if (t <= 0f) continue
        val across = if (count == 1) 0f else i / (count - 1f) * 2f - 1f
        val p = from + Offset((across * 15f * (count - 1) * (1f - (1f - t) * (1f - t))).dp.toPx(), ((-66f + 12f * abs(across)) * (1f - (2f * t.coerceAtMost(.5f) - 1f) * (2f * t.coerceAtMost(.5f) - 1f)) + 26f * ((t - .5f).coerceAtLeast(0f) * 2f).let { it * it }).dp.toPx())
        val side = (if (bits.isEmpty()) 11f else 30f).dp.toPx()
        withTransform({ rotate(across * 16f * t, p) }) {
            if (bits.isEmpty()) withTransform({ translate(p.x - side / 2f, p.y - side / 2f); rotate(200f * t + i * 40f, Offset(side / 2f, side / 2f)) }) { paperArt(ChipArt, tone, side, fade) }
            else drawPaperText(bits[i].toString(), p.x, p.y - side / 2f, side, 0f, GlyphColors(tone.main.copy(alpha = fade), tone.depth.copy(alpha = fade)))
        }
    }
}
