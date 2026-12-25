package olenastudy.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin
import olenastudy.app.domain.profile.ProfileStreak
import olenastudy.app.domain.chess.ChessRanks
import olenastudy.app.domain.chess.OlenaXpTiers
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.plan.ChessIslandStore
import olenastudy.app.ui.plan.OlenaTierNames
import olenastudy.app.ui.plan.RankStage
import olenastudy.app.ui.plan.WinsTrophy
import olenastudy.app.ui.plan.rememberPracticeXpTotal
import olenastudy.app.ui.components.PaperDigits

@Composable
private fun loop(millis: Int): Float {
    if (LocalReduceMotion.current) return 0f
    val phase by rememberInfiniteTransition(label = "bubble").animateFloat(
        0f, 1f, infiniteRepeatable(tween(millis, easing = LinearEasing), RepeatMode.Restart), label = "bubble-phase",
    )
    return phase
}

/** O que o balão conta de uma pessoa: o fogo, o Elo de xadrez e o troféu das Olenas. Zero: aquela parte não aparece. */
internal data class BubbleInfo(val streak: Int, val lit: Boolean, val elo: Int, val xp: Long)

internal enum class BubblePage { Fire, Chess, Olena }

internal fun bubblePages(info: BubbleInfo): List<BubblePage> = listOfNotNull(
    BubblePage.Fire.takeIf { info.streak > 0 },
    BubblePage.Chess.takeIf { info.elo > 0 },
    BubblePage.Olena.takeIf { OlenaXpTiers.tier(info.xp) > 0 },
)

/** O balão do próprio aluno, no perfil: o toque no fogo abre a sequência. */
@Composable
internal fun ProfileStreakBubble(streaks: List<ProfileStreak>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val streak = streaks.firstOrNull { it.days > 0 }
    val chess = remember { ChessIslandStore(context.applicationContext) }
    val elo = if (LocalInspectionMode.current || chess.games == 0) 0 else chess.elo
    ProfileBubble(
        BubbleInfo(
            streak?.days ?: 0,
            streak?.record?.let { record -> streak.today?.let { record.status(it).activeToday } } ?: false,
            elo, rememberPracticeXpTotal() ?: 0L,
        ),
        modifier, LocalOpenStreak.current,
    )
}

private const val PAGE_MS = 3_400L

/** Balão de fala de papel, com o rabicho apontando para o personagem: vira de página entre o fogo, o Elo e o troféu das Olenas. */
@Composable
internal fun ProfileBubble(info: BubbleInfo, modifier: Modifier = Modifier, onFire: (() -> Unit)? = null, first: Int = 0) {
    val pages = bubblePages(info)
    if (pages.isEmpty()) return
    val reduce = LocalReduceMotion.current
    var turn by remember(pages) { mutableIntStateOf(first) }
    LaunchedEffect(pages, turn) {
        if (pages.size > 1) { delay(PAGE_MS); turn++ }
    }
    val page = pages[turn % pages.size]
    val pop = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(.45f, Spring.StiffnessMediumLow)) }
    // A troca de página: o balão fecha como uma folha virando e abre com o próximo.
    val flip = remember { Animatable(1f) }
    var shown by remember { mutableStateOf(page) }
    LaunchedEffect(page) {
        if (shown == page) return@LaunchedEffect
        if (reduce) { shown = page; return@LaunchedEffect }
        flip.animateTo(0f, tween(150, easing = FastOutLinearInEasing))
        shown = page
        flip.animateTo(1f, spring(.5f, Spring.StiffnessMedium))
    }
    val phase = loop(3600)
    val face by animateColorAsState(when (shown) {
        BubblePage.Fire -> if (info.lit) Color(0xFFFFF0ED) else Color(0xFFF1EEF4)
        BubblePage.Chess -> Color(0xFFF3EEFF)
        BubblePage.Olena -> Color(0xFFFFF6D6)
    }, tween(if (reduce) 0 else 180), label = "balao")
    val edge by animateColorAsState(when (shown) {
        BubblePage.Fire -> if (info.lit) Color(0xFFE2A098) else Color(0xFFBDB5C6)
        BubblePage.Chess -> Color(0xFFA99BD9)
        BubblePage.Olena -> Color(0xFFD9B75A)
    }, tween(if (reduce) 0 else 180), label = "balao-borda")
    val tier = OlenaXpTiers.tier(info.xp)
    val spoken = pages.joinToString(". ") {
        when (it) {
            BubblePage.Fire -> "Sequência de dias: ${info.streak}, " + if (info.lit) "fogo aceso" else "fogo apagado hoje"
            BubblePage.Chess -> "Xadrez: ${ChessRanks.of(info.elo).name}, Elo ${info.elo}"
            BubblePage.Olena -> "Troféu: Olena de ${OlenaTierNames[tier - 1]}"
        }
    }
    val tap: (() -> Unit)? = if (shown == BubblePage.Fire && onFire != null) onFire else if (pages.size > 1) ({ turn++ }) else null
    Row(
        modifier
            .graphicsLayer {
                // Nasce do rabicho, flutua e dá uma sacudida curta a cada volta.
                transformOrigin = TransformOrigin(.85f, 1f)
                scaleX = pop.value * (.35f + .65f * flip.value)
                scaleY = pop.value * (.8f + .2f * flip.value)
                translationY = sin(phase * 2f * PI.toFloat()) * 3.dp.toPx()
                rotationZ = (if (phase > .82f) sin((phase - .82f) / .18f * 4f * PI.toFloat()) * 5f else 0f) + (1f - flip.value) * -10f
            }
            .testTag("profile-streak-trigger")
            .then(if (tap != null) Modifier.profileAction(role = Role.Button, onClick = tap) else Modifier)
            .clearAndSetSemantics { contentDescription = "$spoken." }
            .drawBehind {
                val tail = 10.dp.toPx()
                val body = Size(size.width, size.height - tail)
                val corner = CornerRadius(16.dp.toPx())
                fun tailPath(drop: Float) = Path().apply {
                    moveTo(body.width - 30.dp.toPx(), body.height - 1f + drop)
                    lineTo(body.width - 4.dp.toPx(), size.height + drop)
                    lineTo(body.width - 12.dp.toPx(), body.height - 1f + drop)
                    close()
                }
                val shadow = 3.dp.toPx()
                drawRoundRect(edge, Offset(0f, shadow), body, corner)
                drawPath(tailPath(shadow), edge)
                drawRoundRect(face, Offset.Zero, body, corner)
                drawPath(tailPath(0f), face)
                // Dobra de papel no canto e uma faísca que pisca.
                drawPath(Path().apply {
                    moveTo(8.dp.toPx(), 3.dp.toPx()); lineTo(24.dp.toPx(), 3.dp.toPx()); lineTo(4.dp.toPx(), 22.dp.toPx()); close()
                }, Color.White.copy(alpha = .75f))
                if (shown != BubblePage.Fire || info.lit) {
                    val spark = sin(phase * 4f * PI.toFloat()).coerceAtLeast(0f) * 5.dp.toPx()
                    val x = size.width - 5.dp.toPx()
                    val y = 4.dp.toPx()
                    rotate(phase * 180f, Offset(x, y)) {
                        drawPath(Path().apply {
                            moveTo(x, y - spark); lineTo(x + spark * .3f, y); lineTo(x, y + spark); lineTo(x - spark * .3f, y); close()
                        }, Color(0xFFFACC15))
                    }
                }
            }
            .padding(start = 10.dp, end = 12.dp, top = 6.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        when (shown) {
            BubblePage.Fire -> {
                PaperFlame(Modifier.size(24.dp, 30.dp), lit = info.lit, days = info.streak)
                PaperDigits(info.streak.toString(), digitHeight = 24.dp, darkDigits = false)
            }
            BubblePage.Chess -> {
                RankStage(ChessRanks.of(info.elo), false, 32.dp, effects = false)
                PaperDigits(info.elo.toString(), digitHeight = 22.dp, darkDigits = false)
            }
            BubblePage.Olena -> {
                WinsTrophy(tier, 34.dp, still = reduce)
                Text(OlenaTierNames[tier - 1], color = Color(0xFF292432), fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 13.sp, maxLines = 1)
            }
        }
    }
}

/** O sino de papel verde-limão: balança de tempos em tempos, com o badalo atrasado. */
@Composable
internal fun PaperBell(modifier: Modifier = Modifier) {
    val phase = loop(3200)
    val swing = if (phase > .62f) sin((phase - .62f) / .38f * 6f * PI.toFloat()) * (1f - phase) / .38f else 0f
    Canvas(modifier) {
        val unit = size.width / 40f
        val top = Offset(20f * unit, 4f * unit)
        // Badalo atrás da boca, indo contra o balanço.
        facet(Color(0xFF3F6212), unit, 20f - swing * 5f, 32f, 25f - swing * 5f, 36f, 20f - swing * 5f, 41f, 15f - swing * 5f, 36f)
        rotate(swing * 16f, top) {
            facet(Color(0xFF3F6212), unit, 20f, 0f, 24f, 4f, 20f, 8f, 16f, 4f)
            facet(Color(0xFF4D7C0F), unit, 20f, 6f, 30f, 11f, 32f, 24f, 38f, 31f, 36f, 35f, 4f, 35f, 2f, 31f, 8f, 24f, 10f, 11f)
            facet(Color(0xFF84CC16), unit, 20f, 5f, 30f, 10f, 32f, 23f, 37f, 30f, 3f, 30f, 8f, 23f, 10f, 10f)
            facet(Color(0xFFBEF264), unit, 20f, 5f, 17f, 30f, 3f, 30f, 8f, 23f, 10f, 10f)
            facet(Color(0xFFF7FEE7), unit, 15f, 10f, 18f, 11f, 12f, 24f, 11f, 19f)
        }
        // Traços de toque dos dois lados enquanto balança.
        if (swing != 0f) {
            val show = Color(0xFF65A30D).copy(alpha = (kotlin.math.abs(swing) * 2f).coerceAtMost(1f))
            facet(show, unit, 0f, 9f, 5f, 12f, 4f, 14f)
            facet(show, unit, 40f, 9f, 35f, 12f, 36f, 14f)
        }
    }
}
