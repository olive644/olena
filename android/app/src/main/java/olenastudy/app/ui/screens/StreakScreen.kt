package olenastudy.app.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.Dp
import olenastudy.app.data.account.FriendStreaks
import olenastudy.app.data.account.SocialFeedData
import olenastudy.app.ui.components.GlyphColors
import olenastudy.app.ui.components.HelenaLoading
import olenastudy.app.ui.components.drawPaperText
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import olenastudy.app.R
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.account.Loadable
import olenastudy.app.domain.profile.DailyStreak
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.components.PaperDigits
import olenastudy.app.ui.components.paperPanel

/** Abre a tela da Sequência. Nulo fora do app (prévias e testes) e o toque segue o comportamento antigo. */
internal val LocalOpenStreak = staticCompositionLocalOf<(() -> Unit)?> { null }

private val Coral = Color(0xFFD7263D)
private val CoralSoft = Color(0xFFFF5A36)
private val Ice = Color(0xFF8FCBFF)
private val IceDeep = Color(0xFF12508F)
private val Sun = Color(0xFFFACC15)
private val TAU = (2 * PI).toFloat()

private val Months = listOf("janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro")

@Composable
private fun streakPhase(millis: Int): Float {
    if (LocalReduceMotion.current) return 0f
    val phase by rememberInfiniteTransition(label = "streak-screen").animateFloat(
        0f, 1f, infiniteRepeatable(tween(millis, easing = LinearEasing), RepeatMode.Restart), label = "streak-screen-phase",
    )
    return phase
}

/** Entrada em cascata: cada bloco sobe e aparece um pouco depois do anterior. */
@Composable
private fun Modifier.rise(order: Int): Modifier {
    val reduce = LocalReduceMotion.current
    val value = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        delay(90L * order)
        value.animateTo(1f, spring(.75f, Spring.StiffnessLow))
    }
    return graphicsLayer {
        alpha = value.value.coerceIn(0f, 1f)
        translationY = (1f - value.value) * 40.dp.toPx()
    }
}

@Composable
private fun label(text: String, size: Int, color: Color, modifier: Modifier = Modifier, weight: FontWeight = FontWeight.Bold) =
    Text(text, modifier, color = color, fontFamily = ManropeFamily, fontWeight = weight, fontSize = size.sp, textAlign = TextAlign.Center)

/** Cristal de gelo com gotas, do cartão de congelamentos. */
@Composable
private fun FreezeCrystal(modifier: Modifier, phase: Float) {
    Canvas(modifier) {
        val unit = size.width / 40f
        val bob = sin(phase * TAU) * 1.5f
        translateY(bob * unit) {
            facet(Color(0xFF3B8FE0), unit, 20f, 2f, 34f, 14f, 34f, 34f, 30f, 42f, 26f, 34f, 20f, 40f, 14f, 34f, 10f, 44f, 6f, 30f, 6f, 14f)
            facet(Ice, unit, 20f, 2f, 34f, 14f, 30f, 30f, 20f, 36f, 10f, 30f, 6f, 14f)
            facet(Color(0xFFE8F8FF), unit, 20f, 2f, 20f, 18f, 6f, 14f)
            facet(Color.White, unit, 12f, 17f, 15f, 20f, 12f, 23f, 9f, 20f)
            facet(Color.White, unit, 27f, 23f, 29f, 25f, 27f, 27f, 25f, 25f)
        }
    }
}

private inline fun androidx.compose.ui.graphics.drawscope.DrawScope.translateY(
    y: Float,
    block: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit,
) {
    drawContext.transform.translate(0f, y)
    block()
    drawContext.transform.translate(0f, -y)
}

@Composable
internal fun StreakScreen(onClose: () -> Unit) {
    val colors = OlenaTheme.colors
    val reduce = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    val item = rememberDaily(emptyList()).firstOrNull()
    val record = item?.record ?: DailyStreak()
    val today = item?.today ?: LocalDate.now()
    val count = item?.days ?: 0
    val context = LocalContext.current
    // A meta de dias escolhida no onboarding, que mora no registro da conta.
    val goal = remember { olenastudy.app.data.onboarding.OnboardingStore(olenastudy.app.data.math.MathLocalStore(context.applicationContext)).read()?.details?.get("streakGoal")?.toIntOrNull() }
    var tab by rememberSaveable { mutableStateOf(0) }
    var sharing by rememberSaveable { mutableStateOf(false) }
    var friends by rememberSaveable { mutableStateOf(false) }
    val enter = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, spring(.85f, Spring.StiffnessMediumLow)) }
    fun close() {
        scope.launch {
            if (!reduce) enter.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
            onClose()
        }
    }
    Dialog(onDismissRequest = ::close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        BackHandler { if (sharing) sharing = false else close() }
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                translationY = (1f - enter.value) * size.height * .35f
                alpha = enter.value.coerceIn(0f, 1f)
            }.background(colors.page),
        ) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(48.dp).profileAction(role = Role.Button) { if (sharing) sharing = false else close() }
                            .semantics { contentDescription = if (sharing) "Voltar" else "Fechar" },
                        contentAlignment = Alignment.Center,
                    ) { Image(painterResource(R.drawable.art_close), null, Modifier.size(30.dp)) }
                    label(if (sharing) "Compartilhar sequência" else "Sequência", 20, colors.text,
                        Modifier.weight(1f).semantics { heading() }, FontWeight.ExtraBold)
                    if (sharing) Spacer(Modifier.size(48.dp))
                    else Box(
                        Modifier.size(48.dp).profileAction(role = Role.Button) { sharing = true }
                            .semantics { contentDescription = "Compartilhar sequência" },
                        contentAlignment = Alignment.Center,
                    ) { Image(painterResource(if (colors.isDark) R.drawable.art_friends_share_dark else R.drawable.art_friends_share_light), null, Modifier.size(30.dp)) }
                }
                AnimatedContent(
                    sharing,
                    Modifier.weight(1f).fillMaxWidth(),
                    transitionSpec = {
                        if (reduce) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        else if (targetState) slideInVertically(tween(380, easing = FastOutSlowInEasing)) { it / 3 } + fadeIn(tween(300)) togetherWith fadeOut(tween(160))
                        else fadeIn(tween(300)) togetherWith slideOutVertically(tween(280)) { it / 3 } + fadeOut(tween(220))
                    },
                    label = "streak-share",
                ) { share ->
                    if (share) StreakShare(count, record.status(today).activeToday, today)
                    else Column(Modifier.fillMaxSize()) {
                        StreakTabs(tab) { tab = it }
                        AnimatedContent(
                            tab,
                            Modifier.weight(1f).fillMaxWidth(),
                            transitionSpec = {
                                val side = if (targetState > initialState) 1 else -1
                                if (reduce) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                else slideInHorizontally(tween(340, easing = FastOutSlowInEasing)) { side * it } + fadeIn(tween(240)) togetherWith
                                    slideOutHorizontally(tween(340, easing = FastOutSlowInEasing)) { -side * it } + fadeOut(tween(200))
                            },
                            label = "streak-tab",
                        ) { page ->
                            if (page == 0) PersonalStreak(count, record, today, goal) else FriendStreakTab(record, today) { friends = true }
                        }
                    }
                }
            }
        }
    }
    if (friends) AccountFriendsDialog(onDismiss = { friends = false }, onOpenShare = { friends = false })
}

@Composable
internal fun StreakTabs(selected: Int, onSelect: (Int) -> Unit) {
    val colors = OlenaTheme.colors
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        val half = maxWidth / 2
        val position by animateDpAsState(half * selected, spring(.7f, Spring.StiffnessMediumLow), label = "streak-indicator")
        Column {
            Row(Modifier.fillMaxWidth()) {
                listOf("Pessoal", "Amigos").forEachIndexed { index, name ->
                    Row(
                        Modifier.weight(1f).height(52.dp).profileAction(role = Role.Tab) { onSelect(index) }
                            .semantics { this.selected = selected == index; contentDescription = name },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy((-6).dp), verticalAlignment = Alignment.Bottom) {
                            PaperFlame(Modifier.size(18.dp, 24.dp))
                            if (index == 1) FriendFlame(Modifier.size(15.dp, 19.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        label(name, 16, if (selected == index) colors.text else colors.muted, weight = FontWeight.ExtraBold)
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(4.dp).background(colors.line)) {
                Box(Modifier.offset(x = position).width(half).height(4.dp).background(Sun))
            }
        }
    }
}

/** A chama do amigo: o mesmo recorte espelhado, em turquesa. */
@Composable
private fun FriendFlame(modifier: Modifier) {
    Canvas(modifier) {
        val unit = size.width / 48f
        facet(Color(0xFF0F766E), unit, 23f, 0f, 17f, 21f, 7f, 15f, 1f, 34f, 9f, 51f, 25f, 56f, 43f, 47f, 48f, 32f, 35f, 15f, 33f, 28f)
        facet(Color(0xFF2DD4BF), unit, 23f, 0f, 33f, 28f, 18f, 36f, 17f, 21f)
        facet(Color(0xFFCCFBF1), unit, 25f, 25f, 12f, 43f, 22f, 53f, 34f, 44f)
    }
}

/** O andamento da meta do onboarding. */
internal fun streakGoalLine(count: Int, goal: Int): String =
    if (count >= goal) "Sua meta de $goal dias está cumprida!" else "Sua meta: $goal dias. " + if (goal - count == 1) "Falta 1." else "Faltam ${goal - count}."

@Composable
internal fun PersonalStreak(count: Int, record: DailyStreak, today: LocalDate, goal: Int? = null) {
    val colors = OlenaTheme.colors
    val dark = colors.isDark
    val lit = record.status(today).activeToday
    val phase = streakPhase(2800)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        val face = if (lit) (if (dark) Color(0xFF3A2129) else Color(0xFFFFF0ED)) else colors.surface
        val edge = if (lit) Color(0xFFE2A098) else colors.line
        Row(
            Modifier.rise(0).fillMaxWidth()
                .paperPanel(face, edge, if (lit) CoralSoft.copy(alpha = .22f) else colors.soft, Color.Transparent, edge,
                    RoundedCornerShape(8.dp, 24.dp, 12.dp, 20.dp), radius = 24.dp, facet = 46.dp, shift = 5.dp)
                .padding(20.dp)
                .clearAndSetSemantics {
                    contentDescription = "$count dias de sequência. " + (if (lit) "Hoje já conta." else "Faça uma atividade hoje para acender a chama.") + (goal?.let { " " + streakGoalLine(count, it) } ?: "")
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                StreakNumber(count, height = 64.dp)
                Spacer(Modifier.height(8.dp))
                Text(if (count == 1) "dia de sequência!" else "dias de sequência!", color = colors.text,
                    fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 20.sp)
                Text(if (lit) "Hoje já conta." else "Estude hoje para acender.", color = colors.muted,
                    fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                if (goal != null) Text(streakGoalLine(count, goal), Modifier.padding(top = 4.dp), color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            }
            Box(contentAlignment = Alignment.Center) {
                if (lit) Canvas(Modifier.size(120.dp, 150.dp)) {
                    // Brasas que sobem em volta da chama acesa.
                    val unit = size.width / 100f
                    listOf(14f, 30f, 72f, 88f, 52f).forEachIndexed { index, x ->
                        val turn = (phase + index * .2f) % 1f
                        val y = 110f - turn * 100f
                        val alpha = sin(turn * PI.toFloat())
                        facet((if (index % 2 == 0) CoralSoft else Sun).copy(alpha = alpha.coerceIn(0f, 1f)), unit, x, y - 4f, x + 2.6f, y, x, y + 4f, x - 2.6f, y)
                    }
                }
                PaperFlame(Modifier.size(96.dp, 116.dp), lit = lit, days = count)
            }
        }
        val freezes = record.freezesLeft
        Row(
            Modifier.rise(1).fillMaxWidth()
                .paperPanel(colors.surface, colors.line, colors.soft, Color.Transparent, colors.line,
                    RoundedCornerShape(6.dp, 18.dp, 8.dp, 14.dp), radius = 18.dp, facet = 24.dp, shift = 4.dp)
                .padding(16.dp)
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            FreezeCrystal(Modifier.size(48.dp, 56.dp).graphicsLayer { alpha = if (freezes == 0) .45f else 1f }, phase)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    when (freezes) {
                        0 -> "Você está sem congelamentos"
                        1 -> "Você tem 1 congelamento"
                        else -> "Você tem $freezes congelamentos"
                    },
                    color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaperCoin(Modifier.size(24.dp))
                    Text("Em breve na loja de Poeira estelar", color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
        val missed = record.rescue(today)
        if (missed.isNotEmpty()) {
            var thawing by remember { mutableStateOf<FireScene?>(null) }
            val thaw = rememberThaw()
            PaperButton("Descongelar meu fogo", { thawing = FireScene(record.thaw(today), today, missed) }, Modifier.rise(2).fillMaxWidth(), style = PaperButtonStyle.Accent)
            thawing?.let { scene -> StreakFireDialog(scene, onThaw = { thaw(scene.missed) }) { thawing = null } }
        }
        FireShelf(count, record, Modifier.rise(2))
        label("Calendário da sequência", 20, colors.text, Modifier.rise(2).semantics { heading() }, FontWeight.ExtraBold)
        StreakCalendar(record, today, Modifier.rise(3))
        Spacer(Modifier.height(8.dp))
    }
}

/** Todos os fogos, do primeiro ao de 500 dias: os que o aluno já alcançou queimam, os outros são cinza e mostram quantos dias pedem. */
@Composable
internal fun FireShelf(count: Int, record: DailyStreak, modifier: Modifier = Modifier) {
    val colors = OlenaTheme.colors
    val best = maxOf(count, olenastudy.app.domain.notifications.Milestones.longestRun(record.days, record.frozen))
    val now = FireStages.of(count)
    val next = FireStages.next(count)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        label("Seus fogos", 20, colors.text, Modifier.semantics { heading() }, FontWeight.ExtraBold)
        if (next != null) label((next.days - count).let { if (it == 1) "Falta 1 dia" else "Faltam $it dias" } + " para o fogo ${next.name}.", 14, colors.muted)
        FireStages.all.chunked(4).forEach { line ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                line.forEach { stage ->
                    val won = best >= stage.days
                    Column(
                        Modifier.weight(1f).clearAndSetSemantics {
                            contentDescription = "Fogo ${stage.name}, ${stage.days} dias. " + if (stage == now) "É o seu agora." else if (won) "Conquistado." else "Ainda apagado."
                        },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        PaperFlame(Modifier.size(58.dp, 74.dp), lit = won, stage = stage)
                        PaperDigits(stage.days.toString(), digitHeight = 19.dp)
                        label(stage.name, 12, if (won) colors.text else colors.muted, weight = FontWeight.ExtraBold)
                        Box(Modifier.size(34.dp, 4.dp).background(if (stage == now) Sun else Color.Transparent))
                    }
                }
                repeat(4 - line.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun StreakCalendar(record: DailyStreak, today: LocalDate, modifier: Modifier) {
    val colors = OlenaTheme.colors
    val reduce = LocalReduceMotion.current
    var shift by rememberSaveable { mutableStateOf(0) }
    val month = YearMonth.from(today).plusMonths(shift.toLong())
    Column(
        modifier.fillMaxWidth()
            .paperPanel(colors.surface, colors.line, colors.soft, Color.Transparent, colors.line,
                RoundedCornerShape(8.dp, 22.dp, 10.dp, 18.dp), radius = 22.dp, facet = 28.dp, shift = 5.dp)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MonthArrow("Mês anterior", back = true, enabled = true) { shift-- }
            label("${Months[month.monthValue - 1]} de ${month.year}", 16, colors.text, Modifier.weight(1f), FontWeight.ExtraBold)
            MonthArrow("Próximo mês", back = false, enabled = shift < 0) { shift++ }
        }
        Row(Modifier.fillMaxWidth()) {
            listOf("Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb").forEach {
                label(it, 11, colors.muted, Modifier.weight(1f))
            }
        }
        AnimatedContent(
            month,
            transitionSpec = {
                val side = if (targetState > initialState) 1 else -1
                if (reduce) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                else slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { side * it } + fadeIn() togetherWith
                    slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { -side * it } + fadeOut()
            },
            label = "streak-month",
        ) { shown ->
            val lead = shown.atDay(1).dayOfWeek.value % 7
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // Sempre seis linhas, para o cartão não pular de tamanho ao trocar de mês.
                for (week in 0 until 6) Row(Modifier.fillMaxWidth()) {
                    for (column in 0 until 7) {
                        val number = week * 7 + column - lead + 1
                        val day = if (number in 1..shown.lengthOfMonth()) shown.atDay(number) else null
                        CalendarDay(day, column, record, today, Modifier.weight(1f).height(38.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthArrow(description: String, back: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp)
            .then(if (enabled) Modifier.profileAction(role = Role.Button, onClick = onClick) else Modifier)
            .semantics { contentDescription = description }
            .graphicsLayer { alpha = if (enabled) 1f else .25f },
        contentAlignment = Alignment.Center,
    ) { Image(painterResource(R.drawable.ic_paper_arrow), null, Modifier.size(24.dp).graphicsLayer { rotationZ = if (back) 180f else 0f }) }
}

@Composable
private fun CalendarDay(day: LocalDate?, column: Int, record: DailyStreak, today: LocalDate, modifier: Modifier) {
    val colors = OlenaTheme.colors
    if (day == null) {
        Box(modifier)
        return
    }
    val done = day in record.days
    val frozen = day in record.frozen
    fun covered(other: LocalDate) = other in record.days || other in record.frozen
    val status = when {
        done -> "dia cumprido"
        frozen -> "dia congelado"
        day == today -> "hoje, ainda sem atividade"
        else -> "sem atividade"
    }
    Box(
        modifier.clearAndSetSemantics { contentDescription = "${day.dayOfMonth} de ${Months[day.monthValue - 1]}: $status" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            if (done || frozen) {
                // Faixa que liga dias seguidos da mesma semana.
                val band = (if (done) CoralSoft else Ice).copy(alpha = .28f)
                val top = size.height * .2f
                val tall = size.height * .6f
                val month = YearMonth.from(day)
                val before = day.minusDays(1)
                val after = day.plusDays(1)
                if (column > 0 && YearMonth.from(before) == month && covered(before)) drawRect(band, Offset(0f, top), Size(size.width / 2, tall))
                if (column < 6 && YearMonth.from(after) == month && covered(after)) drawRect(band, Offset(size.width / 2, top), Size(size.width / 2, tall))
                val unit = 34.dp.toPx() / 34f
                val left = (size.width - 34f * unit) / 2
                drawContext.transform.translate(left, (size.height - 36f * unit) / 2)
                if (done) {
                    facet(Color(0xFF8F1526), unit, 17f, 2f, 24f, 8f, 30f, 7f, 33f, 22f, 27f, 33f, 17f, 37f, 7f, 33f, 1f, 22f, 4f, 7f, 10f, 8f)
                    facet(Coral, unit, 17f, 0f, 24f, 6f, 30f, 5f, 33f, 20f, 27f, 31f, 17f, 35f, 7f, 31f, 1f, 20f, 4f, 5f, 10f, 6f)
                    facet(CoralSoft, unit, 17f, 0f, 24f, 6f, 8f, 20f, 1f, 20f, 4f, 5f, 10f, 6f)
                } else {
                    facet(Color(0xFF2774C9), unit, 17f, 2f, 31f, 11f, 31f, 25f, 27f, 36f, 23f, 29f, 17f, 35f, 11f, 29f, 7f, 36f, 3f, 25f, 3f, 11f)
                    facet(Ice, unit, 17f, 0f, 31f, 9f, 31f, 23f, 17f, 32f, 3f, 23f, 3f, 9f)
                    facet(Color(0xFFE8F8FF), unit, 17f, 0f, 17f, 12f, 3f, 9f)
                }
                drawContext.transform.translate(-left, -(size.height - 36f * unit) / 2)
            }
            if (day == today) drawRect(Sun, Offset(size.width * .28f, size.height - 4.dp.toPx()), Size(size.width * .44f, 4.dp.toPx()))
        }
        label(
            day.dayOfMonth.toString(), 13,
            when {
                done -> Color.White
                frozen -> IceDeep
                day > today -> colors.muted.copy(alpha = .5f)
                day == today -> colors.text
                else -> colors.muted
            },
            weight = FontWeight.ExtraBold,
        )
    }
}

/** O que a aba Amigos sabe: carregando, sem conta, falha, servidor antigo ou a lista. */
internal sealed interface FriendStreakUi {
    data object Loading : FriendStreakUi
    data object SignedOut : FriendStreakUi
    data object Failed : FriendStreakUi
    data object Unavailable : FriendStreakUi
    data class Ready(val streaks: FriendStreaks) : FriendStreakUi
}

@Composable
private fun FriendStreakTab(record: DailyStreak, today: LocalDate, onAdd: () -> Unit) {
    val runtime = olenastudy.app.ui.screens.LocalAccountRuntime.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<FriendStreakUi>(FriendStreakUi.Loading) }
    var notice by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var attempt by remember { mutableStateOf(0) }
    fun show(result: AccountResult<SocialFeedData>): Boolean {
        val streaks = (result as? AccountResult.Ok)?.value?.friendStreaks
        if (streaks != null) state = FriendStreakUi.Ready(streaks)
        else if (state !is FriendStreakUi.Ready) state = if (result is AccountResult.Ok) FriendStreakUi.Unavailable else FriendStreakUi.Failed
        return result is AccountResult.Ok
    }
    LaunchedEffect(runtime, attempt, record) {
        if (runtime == null) {
            state = FriendStreakUi.SignedOut
            return@LaunchedEffect
        }
        if (state !is FriendStreakUi.Ready) state = FriendStreakUi.Loading
        // Primeiro envia os dias deste aparelho, depois lê: assim a contagem já inclui hoje.
        runtime.syncStreak(record, today)
        show(runtime.friendStreaks(today))
    }
    fun act(action: String, username: String) {
        val account = runtime ?: return
        if (busy) return
        busy = true
        notice = ""
        scope.launch {
            val result = account.streakAct(action, username, today)
            if (!show(result)) notice = "Não foi possível agora. Tente de novo."
            else if (action == "accept" || action == "invite") {
                // O servidor só guarda os dias de quem tem dupla ou convite: com o primeiro, manda os que já existem.
                account.syncStreak(record, today)
                show(account.friendStreaks(today))
            }
            busy = false
        }
    }
    FriendsStreak(state, notice, ::act, onAdd) { attempt++ }
}

@Composable
internal fun FriendsStreak(
    state: FriendStreakUi,
    notice: String,
    onAct: (String, String) -> Unit,
    onAdd: () -> Unit,
    onRetry: () -> Unit,
) {
    val colors = OlenaTheme.colors
    val phase = streakPhase(2200)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.rise(0).size(220.dp, 140.dp), contentAlignment = Alignment.BottomCenter) {
            val lean = sin(phase * TAU) * 4f
            PaperFlame(Modifier.align(Alignment.BottomStart).padding(start = 38.dp, bottom = 12.dp).size(78.dp, 100.dp)
                .graphicsLayer { rotationZ = 6f + lean; transformOrigin = TransformOrigin(.5f, 1f) })
            FriendFlame(Modifier.align(Alignment.BottomEnd).padding(end = 38.dp, bottom = 12.dp).size(68.dp, 82.dp)
                .graphicsLayer { rotationZ = -6f - lean; transformOrigin = TransformOrigin(.5f, 1f) })
            Canvas(Modifier.fillMaxSize()) {
                val unit = size.width / 220f
                val y = 28f + sin(phase * TAU * 2f) * 5f
                facet(Sun, unit, 110f, y - 14f, 115f, y - 4f, 125f, y, 115f, y + 4f, 110f, y + 14f, 105f, y + 4f, 95f, y, 105f, y - 4f)
                facet(colors.line, unit, 20f, 128f, 200f, 128f, 192f, 138f, 28f, 138f)
            }
        }
        label("Sequência com amigos", 22, colors.text, Modifier.rise(1).semantics { heading() }, FontWeight.Black)
        label("A chama da dupla cresce no dia em que os dois estudam. Até 5 duplas.", 14, colors.muted, Modifier.rise(2))
        if (notice.isNotEmpty()) label(notice, 13, Coral)
        when (state) {
            FriendStreakUi.Loading -> HelenaLoading("Acendendo as duplas…")
            FriendStreakUi.SignedOut -> label("Entre na sua conta para criar uma dupla.", 15, colors.muted)
            FriendStreakUi.Unavailable -> label("A sequência em dupla chega na próxima atualização do servidor.", 15, colors.muted)
            FriendStreakUi.Failed -> {
                label("Não foi possível carregar as duplas.", 15, colors.muted)
                PaperButton("Tentar de novo", onRetry, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
            }
            is FriendStreakUi.Ready -> FriendPairs(state.streaks, onAct)
        }
        if (state != FriendStreakUi.SignedOut) PaperButton("Adicionar amigos", onAdd, Modifier.rise(3).fillMaxWidth(), style = PaperButtonStyle.Quiet)
    }
}

@Composable
private fun FriendPairs(streaks: FriendStreaks, onAct: (String, String) -> Unit) {
    val colors = OlenaTheme.colors
    var ending by remember { mutableStateOf("") }
    val pairs = streaks.pairs.sortedBy { listOf("received", "active", "sent").indexOf(it.status) }
    pairs.forEachIndexed { index, pair ->
        val name = pair.person.username
        val together = pair.status == "active" && pair.meToday && pair.friendToday
        FriendPanel(index, highlight = together || pair.status == "received") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PersonRow(pair.person.toPerson(), null, Modifier.weight(1f))
                if (pair.status == "active") Column(horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clearAndSetSemantics { contentDescription = "${pair.count} dias em dupla" }) {
                    Row(horizontalArrangement = Arrangement.spacedBy((-8).dp), verticalAlignment = Alignment.Bottom) {
                        PaperFlame(Modifier.size(26.dp, 34.dp), lit = pair.meToday)
                        FriendFlame(Modifier.size(22.dp, 28.dp).graphicsLayer { alpha = if (pair.friendToday) 1f else .3f })
                    }
                    PaperDigits(pair.count.toString(), digitHeight = 26.dp)
                }
            }
            label(
                when {
                    pair.status == "received" -> "Quer manter uma chama com você."
                    pair.status == "sent" -> "Convite enviado, aguardando aceite."
                    pair.nudgedMe && !pair.meToday -> "Te deu um toque: estude hoje!"
                    together -> "Vocês dois já estudaram hoje."
                    pair.meToday -> "Falta só quem está com você."
                    pair.friendToday -> "Só falta você."
                    else -> "Ninguém estudou hoje ainda."
                },
                13, if (pair.nudgedMe && !pair.meToday) Coral else colors.muted,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (pair.status) {
                    "received" -> {
                        PaperButton("Aceitar", { onAct("accept", name) }, Modifier.weight(1f), style = PaperButtonStyle.Accent)
                        PaperButton("Recusar", { onAct("end", name) }, Modifier.weight(1f), style = PaperButtonStyle.Quiet)
                    }
                    "sent" -> PaperButton("Cancelar convite", { onAct("end", name) }, Modifier.weight(1f), style = PaperButtonStyle.Quiet)
                    else -> {
                        if (!pair.friendToday) PaperButton(if (pair.nudged) "Toque enviado" else "Cutucar",
                            { if (!pair.nudged) onAct("nudge", name) }, Modifier.weight(1f), style = PaperButtonStyle.Accent)
                        PaperButton(if (ending == name) "Confirmar" else "Encerrar",
                            { if (ending == name) onAct("end", name) else ending = name }, Modifier.weight(1f), style = PaperButtonStyle.Quiet)
                    }
                }
            }
        }
    }
    val used = streaks.pairs.count { it.status != "received" }
    if (used < streaks.limit && streaks.candidates.isNotEmpty()) {
        label("Convidar", 18, colors.text, Modifier.semantics { heading() }, FontWeight.ExtraBold)
        streaks.candidates.forEachIndexed { index, person ->
            FriendPanel(pairs.size + index, highlight = false) {
                PersonRow(person.toPerson(), null, Modifier.fillMaxWidth())
                PaperButton("Convidar para a dupla", { onAct("invite", person.username) }, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
            }
        }
    } else if (streaks.pairs.isEmpty()) label("Quando alguém que você segue também seguir você, aparece aqui para convidar.", 14, colors.muted)
}

@Composable
private fun FriendPanel(order: Int, highlight: Boolean, content: @Composable () -> Unit) {
    val colors = OlenaTheme.colors
    val edge = if (highlight) Color(0xFFE2A098) else colors.line
    Column(
        Modifier.rise(3 + order).fillMaxWidth()
            .paperPanel(colors.surface, edge, colors.soft, Color.Transparent, edge,
                RoundedCornerShape(6.dp, 20.dp, 8.dp, 16.dp), radius = 20.dp, facet = 24.dp, shift = 4.dp)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { content() }
}

/** Uma linha de letras e números de papel que encolhe para caber na largura. */
@Composable
internal fun PaperLine(text: String, face: Color, depth: Color, height: Dp, modifier: Modifier, alignment: Alignment = Alignment.Center) {
    val words = text.split(" ")
    // Cada letra ocupa 66 de 122 da altura do quadro, e o espaço entre palavras 0,3 dela.
    val ratio = words.sumOf { it.length } * 66f / 122f + (words.size - 1) * .3f
    BoxWithConstraints(modifier.semantics { contentDescription = text }, contentAlignment = alignment) {
        val fitted = minOf(height, (maxWidth - 2.dp) / ratio)
        Canvas(Modifier.size(fitted * ratio + 2.dp, fitted)) {
            drawPaperText(text, fitted.toPx() * ratio / 2f, 0f, fitted.toPx(), fitted.toPx() * .3f, GlyphColors(face, depth))
        }
    }
}

/** Cartão que vira imagem: cores fixas de papel claro, para sair igual nos dois temas. */
@Composable
internal fun StreakShareCard(count: Int, lit: Boolean, username: String, today: LocalDate, modifier: Modifier) {
    Column(
        modifier.background(Color(0xFFFFF9EF))
            .paperPanel(Color(0xFFFFF9EF), Color(0xFFFFF9EF), Color(0xFFFFE3DC), Color(0xFFF1E7D3), Color(0xFFD7CBB7),
                RoundedCornerShape(10.dp, 30.dp, 14.dp, 26.dp), radius = 30.dp, facet = 60.dp, shift = 0.dp)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Image(painterResource(R.drawable.ic_launcher_olena), null, Modifier.size(38.dp).clip(RoundedCornerShape(9.dp)))
            PaperLine("OLENASTUDY", Color(0xFF17151C), Color(0xFFBDB3A2), 30.dp, Modifier.weight(1f, fill = false))
        }
        PaperFlame(Modifier.size(120.dp, 150.dp), lit = lit, days = count)
        PaperDigits(count.toString(), digitHeight = 72.dp, darkDigits = false)
        PaperLine(if (count == 1) "dia de sequência" else "dias de sequência", Coral, Color(0xFF8F1526), 28.dp, Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        PaperLine(today.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")), Color(0xFF17151C), Color(0xFFBDB3A2), 26.dp, Modifier.fillMaxWidth())
        if (username.isNotBlank()) label("@$username", 12, Color(0xFF6E6779))
    }
}

@Composable
private fun StreakShare(count: Int, lit: Boolean, today: LocalDate) {
    val context = LocalContext.current
    val colors = OlenaTheme.colors
    val scope = rememberCoroutineScope()
    val runtime = olenastudy.app.ui.screens.LocalAccountRuntime.current
    val snapshot = runtime?.snapshot?.collectAsStateWithLifecycle()?.value
    val username = (((snapshot as? Loadable.Ready)?.value?.profile as? AccountResult.Ok)?.value?.username).orEmpty()
    val targets = remember { ShareTargets.installed(context) }
    val layer = rememberGraphicsLayer()
    var status by remember { mutableStateOf("") }
    val text = if (count == 1) "1 dia de sequência no OlenaStudy" else "$count dias de sequência no OlenaStudy"
    fun withCard(use: suspend (Bitmap) -> Unit) {
        scope.launch {
            try {
                use(layer.toImageBitmap().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false))
            } catch (failure: Exception) {
                if (failure is kotlinx.coroutines.CancellationException) throw failure
                status = "Não foi possível compartilhar. Tente de novo."
            }
        }
    }
    fun send(packageName: String?) = withCard { bitmap ->
        val uri = withContext(Dispatchers.IO) { ShareFiles.write(context, bitmap, "sequencia.png") }
        context.startActivity(ShareTargets.intent(uri, "Compartilhar sequência", text, packageName))
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        StreakShareCard(count, lit, username, today, Modifier.widthIn(max = 300.dp).fillMaxWidth().drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
        })
        ShareTargetsRow(targets, { send(it.packageName) }, {
            withCard { bitmap ->
                status = if (saveCard(context, bitmap, "sequencia-$today.png")) "" else "Não foi possível salvar."
            }
        }, { send(null) }, colors.text)
        if (status.isNotEmpty()) label(status, 13, colors.muted)
    }
}
