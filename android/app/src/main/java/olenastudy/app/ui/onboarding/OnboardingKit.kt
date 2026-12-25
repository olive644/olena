package olenastudy.app.ui.onboarding

import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import olenastudy.app.R
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.paperPanel

/** Cores do onboarding: o papel creme do site no claro, e as mesmas peças em tons escuros no escuro. */
internal class OnbColors(
    val page: Color,
    val bar: Color,
    val bubble: Color,
    val bubbleLine: Color,
    val bubbleFacet: Color,
    val chip: Color,
    val chipLine: Color,
    val chipBase: Color,
    val chipSelected: Color,
    val chipSelectedLine: Color,
    val chipSelectedBase: Color,
    val text: Color,
    val strong: Color,
    val muted: Color,
    val button: Color,
    val buttonLine: Color,
    val buttonBase: Color,
    val buttonFacet: Color,
    val primary: Color = Color(0xFF7433E0),
    val primaryBase: Color = Color(0xFF4B209B),
    val field: Color,
    val fieldLine: Color,
)

private val LightOnb = OnbColors(
    page = Color(0xFFFFF9EF), bar = Color(0xFFFBF7EF), bubble = Color(0xFFFFFDF8), bubbleLine = Color(0xFFE3D5BC), bubbleFacet = Color(0xFFF6EBD6),
    chip = Color(0xFFFFFDF8), chipLine = Color(0xFFD7CBB7), chipBase = Color(0xFFDDD2BE), chipSelected = Color(0xFFEFE5FF), chipSelectedLine = Color(0xFF7433E0),
    chipSelectedBase = Color(0xFF8A4CE5), text = Color(0xFF292432), strong = Color(0xFF7645D1), muted = Color(0xFF5D5368), button = Color.White, buttonLine = Color(0xFFD7CBB7),
    buttonBase = Color(0xFFDDD2BE), buttonFacet = Color(0xFFE9DDC6), field = Color.White, fieldLine = Color(0xFF767676),
)

/** As perguntas e as telas de conta são sempre claras, também com o app no tema escuro. */
internal fun onbColors(): OnbColors = LightOnb

private val BubbleShape = RoundedCornerShape(topStart = 8.dp, topEnd = 26.dp, bottomEnd = 18.dp, bottomStart = 8.dp)
private val ChipShape = RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomEnd = 14.dp, bottomStart = 7.dp)
/** O recorte original dos botões de papel: quatro cantos diferentes. */
internal val ButtonShape = RoundedCornerShape(topStart = 5.dp, topEnd = 13.dp, bottomEnd = 11.dp, bottomStart = 6.dp)

/** Fala da Olena: balão de papel creme com a faceta clara no canto de cima. */
@Composable
internal fun OlenaBubble(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val c = onbColors()
    Box(
        modifier.popIn().onbPanel(c.bubble, c.bubbleLine, c.bubbleFacet, Color.Transparent, c.bubbleLine, BubbleShape, 18.dp, 22.dp, 4.dp).padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 15.dp),
    ) { content() }
}

/** Quanto a ponta do balão de fala desce além do papel. */
private val SpeechTail = 28.dp

/**
 * Balão de fala recortado em papel: contorno de cantos cortados, base grossa, dobras claras no alto e a ponta no meio, descendo até a
 * cabeça da Olena. A frase [full] já ocupa o lugar dela e as [typed] primeiras letras vão ganhando tinta, então nada anda enquanto ela fala. A cada [key] um balão novo salta.
 */
@Composable
internal fun OlenaSpeech(full: String, typed: Int, strongWords: Int, key: Any, modifier: Modifier = Modifier) {
    val c = onbColors()
    Box(
        modifier.popIn(key = key, rise = 16.dp, from = .8f, tilt = -4f, duration = 520).drawBehind {
            val w = size.width
            val h = size.height - SpeechTail.toPx()
            val u = 1.dp.toPx()
            val tail = w / 2f
            fun cut(color: Color, down: Float, vararg p: Float) = drawPath(androidx.compose.ui.graphics.Path().apply {
                for (i in p.indices step 2) if (i == 0) moveTo(p[0], p[1] + down) else lineTo(p[i], p[i + 1] + down)
                close()
            }, color)
            val sheet = floatArrayOf(
                12 * u, 2 * u, w * .55f, 0f, w - 16 * u, 3 * u, w, 18 * u, w - 3 * u, h - 14 * u, w - 17 * u, h, tail + 20 * u, h - 1 * u,
                tail - 3 * u, h + SpeechTail.toPx() - 5 * u, tail - 16 * u, h - 2 * u, 11 * u, h - 4 * u, 0f, h - 18 * u, 3 * u, 14 * u,
            )
            val outline = androidx.compose.ui.graphics.Path().apply { for (i in sheet.indices step 2) if (i == 0) moveTo(sheet[0], sheet[1]) else lineTo(sheet[i], sheet[i + 1]); close() }
            cut(lerp(c.bubbleLine, c.text, .1f), 5 * u, *sheet)
            cut(c.bubble, 0f, *sheet)
            cut(lerp(c.bubbleFacet, c.bubble, .25f), 0f, 12 * u, 2 * u, w * .55f, 0f, 26 * u, 13 * u, 3 * u, 14 * u)
            cut(lerp(c.bubbleFacet, c.bubble, .6f), 0f, 3 * u, 14 * u, 26 * u, 13 * u, 1.5f * u, h * .55f)
            cut(lerp(c.bubbleLine, c.bubble, .62f), 0f, w - 3 * u, h - 14 * u, w - 17 * u, h, w * .72f, h, w - 1.6f * u, h * .62f)
            cut(lerp(c.bubbleLine, c.bubble, .55f), 0f, tail + 20 * u, h - 1 * u, tail - 3 * u, h + SpeechTail.toPx() - 5 * u, tail + 3 * u, h - 1.5f * u)
            drawPath(outline, c.bubbleLine, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f * u, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        }.padding(start = 22.dp, end = 20.dp, top = 22.dp, bottom = 24.dp + SpeechTail),
        contentAlignment = Alignment.Center,
    ) {
        val strong = full.split(" ").take(strongWords).joinToString(" ").length
        Text(
            buildAnnotatedString {
                append(full)
                addStyle(SpanStyle(color = c.strong), 0, strong)
                addStyle(SpanStyle(color = Color.Transparent), typed.coerceIn(0, full.length), full.length)
            },
            Modifier.fillMaxWidth(), fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 25.sp, lineHeight = 31.sp, color = c.text, textAlign = TextAlign.Center,
        )
    }
}

/** Texto em que as primeiras [strongWords] palavras vêm em destaque, como o título digitado do site. */
@Composable
internal fun AccentText(text: String, strongWords: Int, fontSize: Float, modifier: Modifier = Modifier, weight: FontWeight = FontWeight.ExtraBold, textAlign: TextAlign = TextAlign.Start) {
    val c = onbColors()
    val end = text.split(" ").take(strongWords).joinToString(" ").length
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = c.strong)) { append(text.take(end)) }
            append(text.drop(end))
        },
        modifier,
        fontFamily = ManropeFamily,
        fontWeight = weight,
        fontSize = fontSize.sp,
        lineHeight = (fontSize * 1.2f).sp,
        color = c.text,
        textAlign = textAlign,
    )
}

/**
 * Quantos caracteres do [text] já apareceram: a Olena "digita" (um a cada [delayMs], medido pelo relógio dos quadros,
 * sem acumular o atraso de cada espera, como o temporizador do site). Com movimento reduzido, ou com [skip] (pergunta
 * já vista), tudo aparece de uma vez.
 */
@Composable
internal fun typedLength(text: String, key: Any, delayMs: Long = 22, skip: Boolean = false): Int {
    val reduced = LocalReduceMotion.current || skip
    val first = text.split(" ").take(2).joinToString(" ").length.coerceAtLeast(1)
    var length by remember(key, text) { mutableIntStateOf(if (reduced) text.length else first) }
    LaunchedEffect(key, text, reduced) {
        if (reduced) { length = text.length; return@LaunchedEffect }
        val start = androidx.compose.runtime.withFrameNanos { it }
        while (length < text.length) {
            val elapsed = androidx.compose.runtime.withFrameNanos { it } - start
            length = (first + (elapsed / (delayMs * 1_000_000L)).toInt()).coerceAtMost(text.length)
        }
    }
    return length.coerceAtMost(text.length)
}

/** Botão de papel do site: o principal é roxo com base escura, o secundário é claro. */
@Composable
internal fun OnbButton(text: String, modifier: Modifier = Modifier, primary: Boolean = false, enabled: Boolean = true, arrow: Boolean = false, onClick: () -> Unit) {
    val c = onbColors()
    val sounds = LocalOnbSounds.current
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        modifier
            .pressable(source)
            .heightIn(min = 48.dp)
            .alpha(if (enabled) 1f else .45f)
            .semantics { if (!enabled) disabled() }
            .onbPanel(
                fill = if (primary) c.primary else c.button,
                base = if (primary) c.primaryBase else c.buttonBase,
                facetLight = if (primary) Color(0xFF8A4CE5) else c.buttonFacet,
                facetDark = if (primary) Color(0xFF5924B4) else Color.Transparent,
                border = if (primary) c.primary else c.buttonLine,
                shape = ButtonShape,
                radius = 13.dp,
                facet = 14.dp,
                shift = 5.dp,
            )
            .clickable(source, null, enabled = enabled, role = Role.Button) { sounds?.button(); onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = if (primary) Color.White else c.text, textAlign = TextAlign.Center)
        if (arrow) Image(painterResource(R.drawable.ic_paper_arrow), null, Modifier.size(24.dp))
    }
}

/** Campo de texto de uma linha com a borda do site (sem moldura de foco: o cursor e o rótulo bastam). */
@Composable
internal fun OnbField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, maxLength: Int = 80, enabled: Boolean = true, imeAction: ImeAction = ImeAction.Next, onDone: () -> Unit = {}, leading: (@Composable () -> Unit)? = null) {
    val c = onbColors()
    Row(
        modifier.heightIn(min = 56.dp).semantics { contentDescription = label }
            .onbPanel(c.field, c.chipBase, c.bubbleFacet, Color.Transparent, c.chipLine, ButtonShape, 13.dp, 18.dp, 4.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading?.invoke()
        BasicTextField(
            value = value,
            onValueChange = { if (it.length <= maxLength) onChange(it) },
            enabled = enabled,
            singleLine = true,
            textStyle = TextStyle(fontFamily = ManropeFamily, fontWeight = FontWeight.Medium, fontSize = 18.sp, color = c.text),
            cursorBrush = SolidColor(c.strong),
            keyboardOptions = KeyboardOptions(imeAction = imeAction),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onDone() }, onNext = { onDone() }),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                if (value.isEmpty()) Text(label, fontFamily = ManropeFamily, fontSize = 18.sp, color = c.muted)
                inner()
            },
        )
    }
}

/**
 * Painel de papel com a base deslocada DENTRO dos limites do componente: sem isso a base (desenhada para fora) era
 * cortada por camadas de transparência, rolagem e diálogos, e os botões apareciam cortados embaixo.
 */
internal fun Modifier.onbPanel(
    fill: Color,
    base: Color,
    facetLight: Color,
    facetDark: Color,
    border: Color,
    shape: androidx.compose.ui.graphics.Shape,
    radius: androidx.compose.ui.unit.Dp,
    facet: androidx.compose.ui.unit.Dp,
    shift: androidx.compose.ui.unit.Dp,
): Modifier = this.padding(bottom = shift).paperPanel(fill, base, facetLight, facetDark, border, shape, radius, facet, shift)

private val Overshoot = { peak: Float -> androidx.compose.animation.core.CubicBezierEasing(.2f, .9f, .3f, peak) }

/**
 * Entrada de papel do site (`onboarding-message-in`, `-chip-in`, `-pose-in`): sobe, cresce de leve com um tranco
 * (sobe e passa do ponto), gira um pouco e aparece. Sem movimento (preferência ou escala de animação zero) aparece pronto.
 */
internal fun Modifier.popIn(
    key: Any? = Unit,
    delayMillis: Int = 0,
    rise: androidx.compose.ui.unit.Dp = 18.dp,
    from: Float = .9f,
    tilt: Float = -1.2f,
    duration: Int = 450,
    peak: Float = 1.3f,
): Modifier = composed {
    val reduced = LocalReduceMotion.current
    val progress = remember(key) { androidx.compose.animation.core.Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(key, reduced) {
        if (reduced) { progress.snapTo(1f); return@LaunchedEffect }
        kotlinx.coroutines.delay(delayMillis.toLong())
        progress.animateTo(1f, tween(duration, easing = Overshoot(peak)))
    }
    graphicsLayer {
        val v = progress.value
        alpha = v.coerceIn(0f, 1f)
        val scale = from + (1f - from) * v
        scaleX = scale
        scaleY = scale
        translationY = rise.toPx() * (1f - v)
        rotationZ = tilt * (1f - v)
    }
}

/** Saída da tela (`onboarding-leave`): sobe 36 dp, encolhe um pouco e some em 380 ms. */
internal fun Modifier.leaving(active: Boolean): Modifier = composed {
    val reduced = LocalReduceMotion.current
    val progress by androidx.compose.animation.core.animateFloatAsState(if (active && !reduced) 1f else 0f, tween(380, easing = androidx.compose.animation.core.CubicBezierEasing(.5f, 0f, .9f, .4f)), label = "leave")
    graphicsLayer {
        alpha = 1f - progress
        translationY = -36.dp.toPx() * progress
        val scale = 1f - .04f * progress
        scaleX = scale
        scaleY = scale
    }
}

/** Afunda 2 dp enquanto o dedo aperta, no lugar do "hover" do site (que no toque não existe). */
internal fun Modifier.pressable(source: androidx.compose.foundation.interaction.MutableInteractionSource): Modifier = composed {
    val pressed by source.collectIsPressedAsState()
    val reduced = LocalReduceMotion.current
    graphicsLayer { translationY = if (pressed && !reduced) 2.dp.toPx() else 0f }
}
