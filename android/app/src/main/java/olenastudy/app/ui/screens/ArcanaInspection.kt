package olenastudy.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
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
    val angle = CardAngle(angleX, angleY)
    fun setAngle(next: CardAngle) {
        angleX = next.x
        angleY = next.y
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wide = maxWidth > 600.dp
        val stageWidth: Dp = minOf(310.dp, maxWidth * .78f)
        val stageHeight = stageWidth / ARCANA_CARD_ASPECT
        val stageLabel = stringResource(R.string.arcana_stage_label)
        val left = stringResource(R.string.arcana_turn_left)
        val right = stringResource(R.string.arcana_turn_right)
        val up = stringResource(R.string.arcana_tilt_up)
        val down = stringResource(R.string.arcana_tilt_down)
        val recenter = stringResource(R.string.arcana_recenter)
        // Giro atual lido pelo leitor de tela e pelos testes de aparelho (a imagem sozinha não prova o gesto).
        val stageState = stringResource(R.string.arcana_stage_state, angle.y.roundToInt(), angle.x.roundToInt())
        val density = LocalDensity.current.density
        val stage: @Composable () -> Unit = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(
                    Modifier
                        .size(stageWidth, stageHeight)
                        .testTag(STAGE_TAG)
                        .semantics {
                            role = Role.Button
                            contentDescription = stageLabel
                            stateDescription = stageState
                            customActions = listOf(
                                CustomAccessibilityAction(left) { setAngle(angle.nudged(-1, 0)); true },
                                CustomAccessibilityAction(right) { setAngle(angle.nudged(1, 0)); true },
                                CustomAccessibilityAction(up) { setAngle(angle.nudged(0, -1)); true },
                                CustomAccessibilityAction(down) { setAngle(angle.nudged(0, 1)); true },
                                CustomAccessibilityAction(recenter) { setAngle(CardAngle.Centered); true },
                            )
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                setAngle(CardAngle(angleX, angleY).dragged(drag.x, drag.y))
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
                        Modifier.fillMaxWidth().then(if (angle.front) Modifier else Modifier.graphicsLayer { rotationY = 180f }),
                        muted = !owned,
                        back = !angle.front,
                        describe = false,
                    )
                    // Brilhos em volta da frente da carta (ArcanaRadiance): 4, 6, 8 ou 12 conforme a raridade.
                    if (angle.front) CardGlints(rank = card.rarity, key = card.id, modifier = Modifier.matchParentSize())
                }
                Box(
                    Modifier.size(44.dp).clickable(
                        interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button,
                    ) { setAngle(CardAngle.Centered) }.semantics { contentDescription = recenter },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(painterResource(if (colors.isDark) R.drawable.art_icon_reset_light else R.drawable.art_icon_reset), null, Modifier.size(28.dp))
                }
                ObtainedLine(owned, earnedAtMs)
            }
        }
        if (wide) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                Box(Modifier.width(stageWidth)) { stage() }
                Interpretation(card, meaning, Modifier.weight(1f))
            }
        } else {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp)) {
                stage()
                Interpretation(card, meaning, Modifier.fillMaxWidth())
            }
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
    Column(modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(if (card.group == "major") R.string.arcana_tab_major else R.string.arcana_tab_minor),
            fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, letterSpacing = .88.sp, color = colors.violet,
        )
        Text(card.name, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = colors.text)
        Image(painterResource(arcanaRarityIcon(card.rarity)), card.rarityLabel, Modifier.size(width = arcanaRarityWidth(card.rarity), height = 24.dp))
        if (card.meaning.isNotBlank()) Text(card.meaning, fontFamily = ManropeFamily, fontSize = 14.sp, lineHeight = 21.sp, color = colors.text)
        if (card.characters.isNotEmpty()) {
            Text(
                stringResource(R.string.arcana_characters) + ": " + card.characters.joinToString(" · "),
                fontFamily = ManropeFamily, fontSize = 12.sp, lineHeight = 18.sp, color = colors.muted,
            )
        }
        if (meaning == null) {
            Text(stringResource(R.string.arcana_text_unavailable), fontFamily = ManropeFamily, fontSize = 13.sp, color = colors.muted)
        } else {
            Topic(stringResource(R.string.arcana_meaning), meaning.upright)
            Topic(stringResource(R.string.arcana_reversed), meaning.reversed)
            Column(Modifier.fillMaxWidth()) {
                Text(
                    (if (open) "− " else "+ ") + stringResource(R.string.arcana_symbolism),
                    fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = colors.text,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button) { open = !open },
                )
                if (open) {
                    TarotMeanings.paragraphs(meaning.description).forEach {
                        Text(it, fontFamily = ManropeFamily, fontSize = 13.sp, lineHeight = 20.sp, color = colors.text, modifier = Modifier.padding(bottom = 8.dp))
                    }
                }
            }
        }
        Text(stringResource(R.string.arcana_source), fontFamily = ManropeFamily, fontSize = 11.sp, lineHeight = 16.sp, color = colors.muted)
    }
}

@Composable
private fun Topic(title: String, text: String) {
    val colors = OlenaTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = colors.text)
        Text(text, fontFamily = ManropeFamily, fontSize = 13.sp, lineHeight = 20.sp, color = colors.text)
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
