package olenastudy.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.roundToInt
import olenastudy.app.R
import olenastudy.app.data.arcana.ArcanaCard
import olenastudy.app.data.arcana.ArcanaDates
import olenastudy.app.data.arcana.TarotMeaning
import olenastudy.app.data.arcana.TarotMeanings
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.paperDigitRes

/** Marca do palco da carta nos testes de aparelho. */
internal const val STAGE_TAG = "arcana-stage"

/** Estado do giro da carta: inclinação limitada a ±40° e giro livre no eixo vertical, como `PaperArtInspection`. */
internal data class CardAngle(val x: Float = 0f, val y: Float = 0f) {
    /** A frente aparece enquanto o cosseno do giro é positivo; passando de 90° mostra o verso. */
    val front: Boolean get() = cos(Math.toRadians(y.toDouble())) >= 0.0

    /** Arrasto do dedo: 0,25° de inclinação e 0,9° de giro por pixel (valores do site). */
    fun dragged(dxPx: Float, dyPx: Float): CardAngle = CardAngle((x - dyPx * .25f).coerceIn(-40f, 40f), y + dxPx * .9f)

    /** Equivalente às setas do site: ±10° de inclinação e ±25° de giro por toque. */
    fun nudged(dx: Int, dy: Int): CardAngle = CardAngle((x + dy * 10f).coerceIn(-40f, 40f), y + dx * 25f)

    companion object {
        val Centered = CardAngle()
    }
}

/**
 * Inspeção de uma carta, como `OliverCardInspection` do site: a carta grande que gira com o dedo (frente e verso),
 * o botão de recentralizar, a data de obtenção e a interpretação (significado, invertida e simbolismo de Waite).
 * Sem carta obtida não há data nem destaque: só a informação honesta de "Ainda não obtida".
 */
@Composable
internal fun ArcanaInspection(
    card: ArcanaCard,
    owned: Boolean,
    earnedAtMs: Long?,
    modifier: Modifier = Modifier,
    initialAngle: CardAngle = CardAngle.Centered,
) {
    val colors = OlenaTheme.colors
    val context = LocalContext.current
    val meaning = remember(card.apiId) { TarotMeanings.load(context)[card.apiId] }
    val art = rememberArcanaArt(card, full = true)
    var angleX by rememberSaveable { mutableFloatStateOf(initialAngle.x) }
    var angleY by rememberSaveable { mutableFloatStateOf(initialAngle.y) }
    // Só a troca frente/verso recompõe; o giro em si roda na camada gráfica, sem recompor o texto a cada quadro.
    val front by remember { derivedStateOf { CardAngle(angleX, angleY).front } }
    fun setAngle(next: CardAngle) {
        angleX = next.x
        angleY = next.y
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wide = LocalConfiguration.current.screenWidthDp > 600
        val viewportWidth = LocalConfiguration.current.screenWidthDp.dp
        val stageWidth: Dp = minOf(if (wide) minOf(310.dp, (maxWidth - 32.dp) / 2) else minOf(270.dp, viewportWidth - 80.dp), maxWidth)
        val stageHeight = stageWidth / ARCANA_CARD_ASPECT
        val stageLabel = stringResource(R.string.arcana_stage_label)
        val left = stringResource(R.string.arcana_turn_left)
        val right = stringResource(R.string.arcana_turn_right)
        val up = stringResource(R.string.arcana_tilt_up)
        val down = stringResource(R.string.arcana_tilt_down)
        val recenter = stringResource(R.string.arcana_recenter)
        val density = LocalDensity.current.density
        val stage: @Composable () -> Unit = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(
                    Modifier
                        .size(stageWidth, stageHeight)
                        .testTag(STAGE_TAG)
                        // Superfície de interação própria: não fundir o alvo/ângulo no diálogo clicável.
                        .semantics(mergeDescendants = true) {
                            role = Role.Button
                            contentDescription = stageLabel
                            // Giro atual lido pelo leitor de tela e pelos testes; lido aqui para não recompor a cada quadro.
                            stateDescription = context.getString(R.string.arcana_stage_state, angleY.roundToInt(), angleX.roundToInt())
                            customActions = listOf(
                                CustomAccessibilityAction(left) { setAngle(CardAngle(angleX, angleY).nudged(-1, 0)); true },
                                CustomAccessibilityAction(right) { setAngle(CardAngle(angleX, angleY).nudged(1, 0)); true },
                                CustomAccessibilityAction(up) { setAngle(CardAngle(angleX, angleY).nudged(0, -1)); true },
                                CustomAccessibilityAction(down) { setAngle(CardAngle(angleX, angleY).nudged(0, 1)); true },
                                CustomAccessibilityAction(recenter) { setAngle(CardAngle.Centered); true },
                            )
                        }
                        .pointerInput(Unit) {
                            // Sem folga de toque: o giro segue o dedo desde o primeiro pixel, como o pointermove do site.
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                drag(down.id) { change ->
                                    val delta = change.positionChange()
                                    change.consume()
                                    setAngle(CardAngle(angleX, angleY).dragged(delta.x, delta.y))
                                }
                            }
                        }
                        .graphicsLayer {
                            rotationX = angleX
                            rotationY = angleY
                            cameraDistance = 14f * density
                        },
                ) {
                    // O verso já gira 180° para não aparecer espelhado quando o cartão passa de 90°.
                    ArcanaCardView(
                        card, art,
                        Modifier.fillMaxWidth().then(if (front) Modifier else Modifier.graphicsLayer { rotationY = 180f }),
                        // OliverCardInspection mostra a arte completa mesmo antes de obter; só a galeria é cinza.
                        muted = false,
                        back = !front,
                        describe = false,
                    )
                    // Brilhos em volta da frente da carta (ArcanaRadiance): 4, 6, 8 ou 12 conforme a raridade.
                    if (front) CardGlints(rank = card.rarity, key = card.id, modifier = Modifier.matchParentSize())
                }
                Box(
                    Modifier.size(44.dp).clickable(
                        interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button,
                    ) { setAngle(CardAngle.Centered) }.semantics { contentDescription = recenter },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(painterResource(if (colors.isDark) R.drawable.art_icon_reset_light else R.drawable.art_icon_reset), null, Modifier.size(28.dp))
                }
            }
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp)) {
        if (wide) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) { stage() }
                Interpretation(card, meaning, Modifier.weight(1f))
            }
        } else {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp)) {
                stage()
                Interpretation(card, meaning, Modifier.fillMaxWidth())
            }
        }
        ObtainedLine(owned, earnedAtMs)
        }
    }
}

/** "Obtida em" com a data em dígitos de papel, ou "Ainda não obtida" (e nada mais) quando a carta não é da pessoa. */
@Composable
private fun ObtainedLine(owned: Boolean, earnedAtMs: Long?) {
    val colors = OlenaTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(if (owned) R.string.arcana_obtained_on else R.string.arcana_not_owned),
            fontFamily = ManropeFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = colors.muted, textAlign = TextAlign.Center,
        )
        if (owned) {
            if (earnedAtMs == null) {
                Text(stringResource(R.string.arcana_date_missing), fontFamily = ManropeFamily, fontSize = 13.sp, color = colors.muted)
            } else {
                val date = remember(earnedAtMs) { ArcanaDates.numeric(earnedAtMs) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    date.forEach { ch ->
                        if (ch in '0'..'9') {
                            Image(painterResource(paperDigitRes(ch - '0', colors.isDark)), null, Modifier.size(width = 12.dp, height = 18.dp))
                        } else {
                            Text(ch.toString(), fontFamily = ManropeFamily, fontSize = 14.sp, color = colors.text)
                        }
                    }
                }
            }
        }
    }
}

/** Interpretação da carta: grupo, nome, raridade, significado curto, personagens e o texto de Waite. */
@Composable
private fun Interpretation(card: ArcanaCard, meaning: TarotMeaning?, modifier: Modifier) {
    val colors = OlenaTheme.colors
    var open by rememberSaveable { mutableStateOf(false) }
    val padding = if (LocalConfiguration.current.screenWidthDp > 600) 24.dp else 16.dp
    val soft = if (colors.isDark) Color(0xFF262230) else Color(0xFFFBF2E2)
    val line = if (colors.isDark) Color(0xFF35313E) else Color(0xFFE6DDC9)
    Column(modifier.clip(CutCornerShape(topStart = 16.dp, bottomEnd = 16.dp)).background(soft)
        .drawBehind {
            drawRect(Color(0xFF6D28D9), Offset(0f, size.height - 5.dp.toPx()), Size(size.width, 5.dp.toPx()))
            val corner = 26.dp.toPx()
            drawPath(Path().apply { moveTo(size.width - corner, 0f); lineTo(size.width, 0f); lineTo(size.width, corner); close() }, Color(0xFF6D28D9))
        }
        .padding(padding).padding(bottom = 5.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.fillMaxWidth().drawBehind { drawRect(line, Offset(0f, size.height - 3.dp.toPx()), Size(size.width, 3.dp.toPx())) }.padding(bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        InterpretationIcon(if (card.group == "major") "major" else "minor")
        Text(
            stringResource(if (card.group == "major") R.string.arcana_tab_major else R.string.arcana_tab_minor),
            fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, letterSpacing = .88.sp, color = colors.violet,
        )
        }
        Text(card.name, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = colors.text)
        Image(painterResource(arcanaRarityIcon(card.rarity)), card.rarityLabel, Modifier.size(width = arcanaRarityWidth(card.rarity), height = 24.dp))
        }
        if (card.meaning.isNotBlank()) Text(card.meaning, fontFamily = ManropeFamily, fontSize = 16.sp, lineHeight = 24.sp, color = colors.text)
        if (card.characters.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            InterpretationIcon("characters")
            Text(
                card.characters.joinToString(" · "),
                fontFamily = ManropeFamily, fontSize = 16.sp, lineHeight = 24.sp, color = colors.text,
            )
            }
        }
        if (meaning == null) {
            Text(stringResource(R.string.arcana_text_unavailable), fontFamily = ManropeFamily, fontSize = 13.sp, color = colors.muted)
        } else {
            Topic(stringResource(R.string.arcana_meaning), meaning.upright, "meaning")
            Topic(stringResource(R.string.arcana_reversed), meaning.reversed, "reversed")
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().heightIn(min = 44.dp)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button) { open = !open }
                    .padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    InterpretationIcon("symbolism")
                    Text(stringResource(R.string.arcana_symbolism), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold,
                        fontSize = 16.sp, color = colors.text, modifier = Modifier.weight(1f))
                    Canvas(Modifier.size(12.dp, 9.dp).graphicsLayer { rotationZ = if (open) 180f else 0f }) {
                        drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2, size.height); close() }, Color(0xFF6D28D9))
                    }
                }
                if (open) {
                    TarotMeanings.paragraphs(meaning.description).forEach {
                        Text(it, fontFamily = ManropeFamily, fontSize = 16.sp, lineHeight = 24.sp, color = colors.text, modifier = Modifier.padding(bottom = 8.dp))
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            InterpretationIcon("source")
            Text(stringResource(R.string.arcana_source), fontFamily = ManropeFamily, fontSize = 11.sp, lineHeight = 16.sp, color = colors.muted)
        }
    }
}

@Composable
private fun Topic(title: String, text: String, icon: String) {
    val colors = OlenaTheme.colors
    val line = if (colors.isDark) Color(0xFF35313E) else Color(0xFFE6DDC9)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 2.dp, topEnd = 12.dp, bottomEnd = 2.dp, bottomStart = 8.dp)).background(colors.surface)
        .drawBehind { drawRect(line, Offset(0f, size.height - 3.dp.toPx()), Size(size.width, 3.dp.toPx())) }.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        InterpretationIcon(icon)
        Text(title, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = colors.text)
        }
        Text(text, fontFamily = ManropeFamily, fontSize = 16.sp, lineHeight = 24.sp, color = colors.text)
    }
}

/** Caminhos e cores originais de arcana-icon.tsx; nenhuma arte substituta. */
@Composable
private fun InterpretationIcon(name: String) {
    val shape = remember(name) { PathParser().parsePathString(when (name) {
        "major" -> "M26 2 32 17 49 20 36 31 39 47 26 39 12 47 15 31 2 20 20 17Z"
        "minor" -> "M10 4 38 4 44 10 44 44 14 44 8 38 8 10Z M17 14 27 8 37 14 32 24 36 35 26 31 16 35 20 24Z"
        "characters" -> "M18 4 26 8 28 19 20 27 10 24 7 13Z M34 9 43 12 46 22 38 29 30 25 29 16Z M4 46 6 32 18 28 30 32 32 46Z M32 33 39 31 47 36 49 46 36 46Z"
        "reversed" -> "M9 6 38 6 45 13 45 28 37 28 37 15 29 15 29 23 17 11Z M43 46 14 46 7 39 7 24 15 24 15 37 23 37 23 29 35 41Z"
        "symbolism" -> "M2 26 14 12 26 8 38 12 50 26 38 40 26 44 14 40Z"
        "source" -> "M3 8 15 5 26 11 37 5 49 8 49 43 37 40 26 46 15 40 3 43Z"
        else -> "M26 2 34 16 49 24 34 32 26 48 18 32 3 24 18 16Z"
    }).toPath() }
    val fold = remember { PathParser().parsePathString("M9 9 26 3 26 26 9 38Z").toPath() }
    val star = remember(name) { PathParser().parsePathString(if (name == "symbolism") "m26 14 10 12-10 12-10-12Z" else if (name == "source") "M23 13 26 16 29 13 29 40 26 42 23 40Z" else "m26 18 3 5 6 1-5 4 1 6-5-3-5 3 1-6-5-4 6-1Z").toPath() }
    Canvas(Modifier.size(26.dp, 28.dp)) {
        scale(size.width / 52f, size.height / 56f, Offset.Zero) {
            translate(top = 4f) { drawPath(shape, Color(0xFF51259B)) }
            drawPath(shape, Color(0xFF6D28D9))
            clipPath(shape) { drawPath(fold, Color(0xFF8B5CF6)) }
            drawPath(star, Color(0xFFFACC15))
            if (name == "symbolism") drawPath(PathParser().parsePathString("m26 20 4 6-4 6-4-6Z").toPath(), Color(0xFF51259B))
        }
    }
}

internal fun arcanaRarityIcon(rarity: Int): Int =
    when (rarity) {
        3 -> R.drawable.art_arcana_rarity_3
        2 -> R.drawable.art_arcana_rarity_2
        else -> R.drawable.art_arcana_rarity_0
    }

/** Largura do selo no site (Comum 82, Épica 68, Lendária 86 px de CSS). */
internal fun arcanaRarityWidth(rarity: Int): Dp = when (rarity) { 3 -> 86.dp; 2 -> 68.dp; else -> 82.dp }
