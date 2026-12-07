package olenastudy.app.ui.onboarding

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
    val isDark: Boolean,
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
    isDark = false, page = Color(0xFFFFF9EF), bar = Color(0xFFFBF7EF), bubble = Color(0xFFFFFDF8), bubbleLine = Color(0xFFE3D5BC), bubbleFacet = Color(0xFFF6EBD6),
    chip = Color(0xFFFFFDF8), chipLine = Color(0xFFD7CBB7), chipBase = Color(0xFFDDD2BE), chipSelected = Color(0xFFEFE5FF), chipSelectedLine = Color(0xFF7433E0),
    chipSelectedBase = Color(0xFF8A4CE5), text = Color(0xFF292432), strong = Color(0xFF7645D1), muted = Color(0xFF5D5368), button = Color.White, buttonLine = Color(0xFFD7CBB7),
    buttonBase = Color(0xFFDDD2BE), buttonFacet = Color(0xFFE9DDC6), field = Color.White, fieldLine = Color(0xFF767676),
)

private val DarkOnb = OnbColors(
    isDark = true, page = Color(0xFF191621), bar = Color(0xFF1D1924), bubble = Color(0xFF292432), bubbleLine = Color(0xFF3D3648), bubbleFacet = Color(0xFF322C3D),
    chip = Color(0xFF292432), chipLine = Color(0xFF433B50), chipBase = Color(0xFF14111A), chipSelected = Color(0xFF3A2A5C), chipSelectedLine = Color(0xFFA685FA),
    chipSelectedBase = Color(0xFF6D3FC0), text = Color(0xFFFFF5DF), strong = Color(0xFFC8A7FF), muted = Color(0xFFB9B0C2), button = Color(0xFF292432), buttonLine = Color(0xFF433B50),
    buttonBase = Color(0xFF14111A), buttonFacet = Color(0xFF322C3D), field = Color(0xFF292432), fieldLine = Color(0xFF51465D),
)

@Composable
internal fun onbColors(): OnbColors = if (OlenaTheme.colors.isDark) DarkOnb else LightOnb

private val BubbleShape = RoundedCornerShape(topStart = 8.dp, topEnd = 26.dp, bottomEnd = 18.dp, bottomStart = 8.dp)
private val ChipShape = RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomEnd = 14.dp, bottomStart = 7.dp)
private val ButtonShape = RoundedCornerShape(topStart = 5.dp, topEnd = 13.dp, bottomEnd = 11.dp, bottomStart = 6.dp)

/** Fala da Olena: balão de papel creme com a faceta clara no canto de cima. */
@Composable
internal fun OlenaBubble(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val c = onbColors()
    Box(
        modifier.popIn().onbPanel(c.bubble, c.bubbleLine, c.bubbleFacet, Color.Transparent, c.bubbleLine, BubbleShape, 18.dp, 22.dp, 4.dp).padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 15.dp),
    ) { content() }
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
internal fun OnbButton(text: String, modifier: Modifier = Modifier, primary: Boolean = false, enabled: Boolean = true, arrow: Boolean? = null, onClick: () -> Unit) {
    val c = onbColors()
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
            .clickable(source, null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (arrow == false) Image(painterResource(R.drawable.ic_paper_arrow), null, Modifier.size(24.dp).graphicsLayer { rotationZ = 180f })
        Text(text, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = if (primary) Color.White else c.text, textAlign = TextAlign.Center)
        if (arrow == true) Image(painterResource(R.drawable.ic_paper_arrow), null, Modifier.size(24.dp))
    }
}

/** Opção de resposta: ícone de papel e texto; selecionada fica lilás com base mais forte. */
@Composable
internal fun OnbChoice(label: String, selected: Boolean, modifier: Modifier = Modifier, icon: Int? = null, sub: String? = null, leading: (@Composable () -> Unit)? = null, index: Int = 0, onClick: () -> Unit) {
    val c = onbColors()
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        modifier
            .popIn(delayMillis = 60 * index, rise = 14.dp, from = .92f, tilt = 0f, duration = 400)
            .pressable(source)
                .heightIn(min = 56.dp)
            .semantics { this.selected = selected }
            .onbPanel(
                fill = if (selected) c.chipSelected else c.chip,
                base = if (selected) c.chipSelectedBase else c.chipBase,
                facetLight = Color.Transparent,
                facetDark = Color.Transparent,
                border = if (selected) c.chipSelectedLine else c.chipLine,
                shape = ChipShape,
                radius = 14.dp,
                facet = 0.dp,
                shift = 4.dp,
            )
            .clickable(source, null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        if (icon != null) Image(painterResource(icon), null, Modifier.size(28.dp))
        Column(Modifier.weight(1f)) {
            Text(label, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 16.sp, color = c.text)
            if (sub != null) Text(sub, fontFamily = ManropeFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, color = c.muted)
        }
    }
}

/** Campo de texto de uma linha com a borda do site (sem moldura de foco: o cursor e o rótulo bastam). */
@Composable
internal fun OnbField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, maxLength: Int = 80, enabled: Boolean = true, imeAction: ImeAction = ImeAction.Next, onDone: () -> Unit = {}, leading: (@Composable () -> Unit)? = null) {
    val c = onbColors()
    Row(
        modifier.heightIn(min = 56.dp).semantics { contentDescription = label }
            .onbPanel(c.field, c.chipBase, Color.Transparent, Color.Transparent, c.chipLine, RoundedCornerShape(18.dp), 18.dp, 0.dp, 4.dp)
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
 * A Olena lendo, animada com o mesmo arquivo Rive da web (olena_reading.riv, máquina "Olena"). A imagem estática é o
 * primeiro quadro, o que fica com movimento reduzido e o que aparece se o Rive não carregar. A prancheta do Rive tem
 * 720 x 720 para uma arte de 640 x 640, por isso ela passa 6,25% para cada lado. Outras artes (a que espia o login)
 * ficam estáticas e só balançam de leve quando falam.
 */
@Composable
internal fun OlenaArt(modifier: Modifier = Modifier, talking: Boolean = false, description: String? = null, art: Int = R.drawable.art_onb_olena) {
    val reduced = LocalReduceMotion.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val rive = art == R.drawable.art_onb_olena && !reduced && !androidx.compose.ui.platform.LocalInspectionMode.current &&
        android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
    var ready by remember(rive) { mutableStateOf(false) }
    val bob =
        if (talking && !reduced && !rive) {
            val transition = rememberInfiniteTransition(label = "olena")
            transition.animateFloat(0f, -7f, infiniteRepeatable(tween(550), RepeatMode.Reverse), label = "bob").value
        } else 0f
    Box(modifier.popIn(rise = 26.dp, from = .82f, tilt = -7f, duration = 700, peak = 1.25f).graphicsLayer { translationY = bob.dp.toPx() }.semantics { if (description != null) contentDescription = description }) {
        if (!ready) Image(painterResource(art), null, Modifier.matchParentSize())
        if (rive) {
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.matchParentSize()) {
                androidx.compose.ui.viewinterop.AndroidView(
                    modifier = Modifier.offset(x = maxWidth * -.0625f, y = maxHeight * -.0625f)
                        .wrapContentSize(Alignment.TopStart, unbounded = true)
                        .requiredSize(maxWidth * 1.125f, maxHeight * 1.125f),
                    factory = { host ->
                        android.widget.FrameLayout(host).apply {
                            clipChildren = false
                            try {
                                olenastudy.app.ui.screens.FocusRiveRuntime.ensure(host)
                                val view = app.rive.runtime.kotlin.RiveAnimationView(host).apply {
                                    setRiveResource(R.raw.olena_reading, stateMachineName = "Olena", fit = app.rive.runtime.kotlin.core.Fit.CONTAIN)
                                }
                                addView(view, android.widget.FrameLayout.LayoutParams(-1, -1))
                                var drawn = false
                                view.registerListener(
                                    object : app.rive.runtime.kotlin.controllers.RiveFileController.Listener {
                                        override fun notifyPlay(animation: app.rive.runtime.kotlin.core.PlayableInstance) {}
                                        override fun notifyPause(animation: app.rive.runtime.kotlin.core.PlayableInstance) {}
                                        override fun notifyStop(animation: app.rive.runtime.kotlin.core.PlayableInstance) {}
                                        override fun notifyLoop(animation: app.rive.runtime.kotlin.core.PlayableInstance) {}
                                        override fun notifyStateChanged(stateMachineName: String, stateName: String) {}
                                        override fun notifyAdvance(elapsed: Float) {
                                            if (drawn) return
                                            drawn = true
                                            view.post { ready = true }
                                        }
                                    },
                                )
                            } catch (_: RuntimeException) {
                                ready = false
                            } catch (_: UnsatisfiedLinkError) {
                                ready = false
                            }
                        }
                    },
                    onRelease = { holder -> (holder.getChildAt(0) as? app.rive.runtime.kotlin.RiveAnimationView)?.stop() },
                )
            }
        }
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
