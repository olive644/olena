package olenastudy.app.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.rive.runtime.kotlin.RiveAnimationView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import olenastudy.app.R
import olenastudy.app.domain.home.HeroPriority
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperDigits
import olenastudy.app.ui.screens.FocusRiveRuntime

private val MathCyan = Color(0xFF26BDD3)
private val SlideShape = RoundedCornerShape(topStart = 10.dp, topEnd = 36.dp, bottomEnd = 10.dp, bottomStart = 24.dp)

/**
 * `MathPracticeHero` do site no celular: um cartão por modalidade (Oliver na Matemática, Olena no Inglês), com a
 * sequência quando ela existe. Abre na modalidade prioritária; troca arrastando ou pelos dois traços de baixo.
 */
@Composable
internal fun HeroCarousel(priority: HeroPriority, onPractice: () -> Unit, onEnglishPractice: () -> Unit) {
    // 0 = segue a prioridade; 1 = Matemática; 2 = Inglês.
    var selection by rememberSaveable { mutableIntStateOf(0) }
    val english = if (selection == 0) priority.preferEnglish else selection == 2
    Column(
        Modifier.fillMaxWidth()
            .semantics { contentDescription = "Descobertas com Oliver e Olena" }
            .pointerInput(Unit) {
                var dx = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dx = 0f },
                    onDragEnd = { if (kotlin.math.abs(dx) > 50.dp.toPx()) selection = if (dx < 0) 2 else 1 },
                ) { change, amount ->
                    change.consume()
                    dx += amount
                }
            },
    ) {
        HeroSlide(priority, english, if (english) onEnglishPractice else onPractice)
        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        ) {
            PageDot("Mostrar Matemática", !english, MathCyan) { selection = 1 }
            PageDot("Mostrar Inglês", english, OlenaTheme.colors.violet) { selection = 2 }
        }
    }
}

@Composable
private fun PageDot(label: String, active: Boolean, activeColor: Color, onClick: () -> Unit) {
    val colors = OlenaTheme.colors
    val width by animateDpAsState(if (active) 28.dp else 16.dp, tween(if (LocalReduceMotion.current) 0 else 150), label = "dot")
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    Box(
        Modifier.size(width = 48.dp, height = 44.dp)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label; selected = active },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(width = width, height = 7.dp)
                .background(if (active) activeColor else colors.muted.copy(alpha = 0.45f), RoundedCornerShape(topStart = 2.dp, topEnd = 5.dp, bottomEnd = 2.dp, bottomStart = 5.dp)),
        )
        // Foco de teclado em papel: sublinhado amarelo, sem moldura.
        if (focused) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp).size(width = 28.dp, height = 3.dp).background(colors.yellow))
    }
}

@Composable
private fun HeroSlide(priority: HeroPriority, english: Boolean, onAction: () -> Unit) {
    val colors = OlenaTheme.colors
    val practice = if (english) priority.english else priority.math
    val accent = if (english) colors.violet else Color(0xFF30BFC3)
    val wave = if (english) colors.yellow else Color(0xFF184DB3)
    BoxWithConstraints(
        Modifier.fillMaxWidth()
            .clip(SlideShape)
            .background(colors.line)
            .padding(start = 1.dp, end = 1.dp, top = 1.dp, bottom = 6.dp)
            .clip(SlideShape)
            .background(colors.surface)
            .drawBehind {
                val w = size.width
                val h = size.height
                drawPath(polygon(w * .76f to 0f, w to 0f, w to h, w * .55f to h, w * .72f to h * .72f, w * .61f to h * .35f), accent.copy(alpha = .06f))
                val left = w * .58f
                val span = w - left
                val tall = 14.dp.toPx()
                val top = h - tall
                drawPath(
                    polygon(
                        left to top + tall * .7f, left + span * .12f to top + tall * .2f, left + span * .38f to top + tall * .45f,
                        left + span * .55f to top, left + span * .76f to top + tall * .45f, w to top + tall * .2f, w to h, left to h,
                    ),
                    wave.copy(alpha = .65f),
                )
            },
    ) {
        val artWidth = min(310.dp, maxWidth * .88f)
        val artHeight = artWidth * (2f / 3f)
        // Decoração de fundo (caderno de Inglês ou geometria), a 40% no celular.
        HeroDecoration(english, if (english) colors.violet else Color(0xFF24ACBA), Modifier.matchParentSize().graphicsLayer { alpha = .4f })
        // A arte fica 18 px (6 no Inglês) abaixo da borda e é cortada pelo cartão, como no site.
        Box(Modifier.align(Alignment.BottomEnd).offset(y = if (english) 0.dp else 12.dp).size(artWidth, artHeight)) {
            if (english) {
                Image(painterResource(R.drawable.art_olena_english), "Olena convida você a praticar Inglês", Modifier.fillMaxSize())
            } else {
                OliverPeeking(Modifier.fillMaxSize())
            }
        }
        Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 24.dp, bottom = if (english) 184.dp else 172.dp)) {
            if (practice.streak > 0) {
                Text(
                    if (english) "Seu inglês está ganhando ritmo!" else "Seu fogo matemático está aceso!",
                    style = MaterialTheme.typography.headlineSmall,
                    fontSize = 23.sp,
                    lineHeight = 27.sp,
                    color = colors.text,
                    modifier = Modifier.widthIn(max = 260.dp).padding(top = 4.dp, bottom = 10.dp).semantics { heading() },
                )
            }
            if (practice.streak == 0) {
                Text(
                    if (english) "Explore o Inglês com a Olena. Cada descoberta aproxima você de novas conversas."
                    else "Explore as ilhas de Matemática comigo. Cada resposta abre um novo caminho!",
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = colors.muted,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else if (practice.minutesLeft <= 60) {
                Text(
                    if (english) "Sua ofensiva de Inglês termina em ${practice.minutesLeft} min. Vamos praticar?"
                    else "Seu fogo azul apaga em ${practice.minutesLeft} min. Vamos praticar?",
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = colors.text,
                    modifier = Modifier.padding(vertical = 8.dp)
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 10.dp, bottomEnd = 4.dp, bottomStart = 10.dp))
                        .background(colors.soft)
                        .drawBehind { drawRect(Color(0xFFFACC15), size = Size(4.dp.toPx(), size.height)) }
                        .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                )
            }
            if (practice.streak > 0) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Image(painterResource(if (english) R.drawable.art_flame_english else R.drawable.art_flame_math), null, Modifier.size(width = 25.dp, height = 28.dp))
                    PaperDigits(practice.streak.toString(), digitHeight = 24.dp)
                    Text(if (practice.streak == 1) "dia de ofensiva" else "dias de ofensiva", fontSize = 12.sp, color = colors.text)
                }
            }
            PaperButton(
                if (practice.streak > 0) "Continuar minha ofensiva" else if (english) "Explorar Inglês" else "Explorar Matemática",
                onAction,
                Modifier.padding(top = 10.dp),
                horizontalPadding = 14.dp,
                trailing = { Image(painterResource(R.drawable.ic_paper_arrow), null, Modifier.size(22.dp)) },
            )
        }
    }
}

private fun polygon(vararg points: Pair<Float, Float>) = Path().apply {
    moveTo(points[0].first, points[0].second)
    points.drop(1).forEach { lineTo(it.first, it.second) }
    close()
}

private fun svgPath(data: String) = PathParser().parsePathString(data).toPath()

/** Os dois SVGs decorativos do site, num quadro de 280×200 que começa a 15% da altura e ocupa 80% dela. */
@Composable
private fun HeroDecoration(english: Boolean, color: Color, modifier: Modifier) {
    val paths = remember(english) {
        if (english) listOf(
            svgPath("M30 58 105 36l75 22v110l-75-22-75 22V58Zm75-22v110M47 76l40-12m-40 32 40-12m37-17 39 11m-39 10 39 12") to 3f,
            svgPath("m202 47 22-8 32 89-22 8-32-89Zm32 89 13 17 9-25M200 43l-3-9a12 12 0 0 1 23-8l4 13") to 3f,
            svgPath("M145 15h10v12h-10V15Zm20 0h10v12h-10V15ZM44 29l8-18 8 18m-13-6h10") to 2f,
        ) else listOf(svgPath("m32 164 54-96 55 96H32Zm147-29 47-64 33 85-80-21Z") to 3f)
    }
    val grid = remember { svgPath("M0 40H280M0 80H280M0 120H280M0 160H280M40 0V200M80 0V200M120 0V200M160 0V200M200 0V200M240 0V200") }
    val slice = remember { svgPath("M28 2v26h26A26 26 0 0 0 28 2Z") }
    val spokes = remember { svgPath("M28 28 10 47M28 28 46 47") }
    val cube = remember { svgPath("m12 35 14-8 14 8v18l-14 8-14-8V35Z") }
    val cubeEdges = remember { svgPath("m12 35 14 8 14-8m-14 8v18") }
    Canvas(modifier) {
        val boxTop = size.height * .15f
        val boxHeight = size.height * .8f
        val factor = kotlin.math.min(size.width / 280f, boxHeight / 200f)
        translate((size.width - 280f * factor) / 2f, boxTop + (boxHeight - 200f * factor) / 2f) {
            scale(factor, factor, Offset.Zero) {
                val ink = color.copy(alpha = .55f)
                if (!english) drawPath(grid, color.copy(alpha = .55f * .15f), style = Stroke(1f))
                paths.forEach { (path, width) -> drawPath(path, ink, style = Stroke(width)) }
                if (!english) {
                    drawCircle(ink, 6f, Offset(86f, 68f))
                    translate(178f, 20f) {
                        drawCircle(ink, 26f, Offset(28f, 28f), style = Stroke(3f))
                        drawPath(slice, Color(0xFFFACC15).copy(alpha = .55f))
                        drawPath(spokes, ink, style = Stroke(2f))
                    }
                    drawPath(cube, Color(0xFF2563D9).copy(alpha = .55f))
                    drawPath(cubeEdges, Color(0xFFA8DBEA).copy(alpha = .55f), style = Stroke(2f))
                }
            }
        }
    }
}

/**
 * `OliverHeroArt`: a imagem é o primeiro quadro e o Rive entra por cima depois de 900 ms. Ele acena sozinho e reage
 * a um toque (pulo, balanço, coração). Com "Reduzir movimento" fica só a imagem.
 */
@Composable
private fun OliverPeeking(modifier: Modifier) {
    val context = LocalContext.current
    val motion = !LocalReduceMotion.current && !LocalInspectionMode.current
    var active by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    var rive by remember { mutableStateOf<RiveAnimationView?>(null) }
    var reaction by remember { mutableIntStateOf(0) }
    val arrive = remember { Animatable(if (motion) 0f else 1f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(motion) {
        if (!motion) {
            arrive.snapTo(1f)
            active = false
            ready = false
            return@LaunchedEffect
        }
        scope.launch { arrive.animateTo(1f, tween(600, easing = LinearOutSlowInEasing)) }
        delay(900)
        active = true
    }
    fun react(value: Int) {
        val view = rive ?: return
        scope.launch {
            view.setNumberState("Oliver", "clique", value.toFloat())
            delay(90)
            view.setNumberState("Oliver", "clique", 0f)
        }
    }
    LaunchedEffect(ready) {
        if (ready) {
            delay(700)
            react(2)
        }
    }
    Box(
        modifier.clickable(enabled = ready, interactionSource = remember { MutableInteractionSource() }, indication = null) {
            react(reaction % 3 + 1)
            reaction++
        },
    ) {
        if (!ready) {
            Image(
                painterResource(R.drawable.art_oliver_peeking),
                "Oliver aparece por trás do widget de Matemática",
                Modifier.fillMaxSize().graphicsLayer { alpha = arrive.value; translationY = (1f - arrive.value) * 12.dp.toPx() },
            )
        }
        if (active) {
            AndroidView(
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = if (ready) 1f else 0f },
                factory = { host ->
                    android.widget.FrameLayout(host).apply {
                        try {
                            FocusRiveRuntime.ensure(context)
                            val view = RiveAnimationView(host).apply {
                                setRiveResource(R.raw.oliver_peeking, stateMachineName = "Oliver", fit = app.rive.runtime.kotlin.core.Fit.CONTAIN)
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
                                        view.post { rive = view; ready = true }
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
                onRelease = { holder -> (holder.getChildAt(0) as? RiveAnimationView)?.stop() },
            )
        }
    }
}
