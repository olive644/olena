package olenastudy.app.ui.math

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import olenastudy.app.R
import olenastudy.app.domain.math.MathBank
import olenastudy.app.sound.Cue
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.GlyphColors

private enum class ReviewPhase { Explanation, Question, Complete }

private val SpeechShape = RoundedCornerShape(topStart = 16.dp, topEnd = 24.dp, bottomEnd = 12.dp, bottomStart = 20.dp)

/**
 * MathMistakeReview (math-mistake-review.tsx), no layout de celular: o Oliver explica cada questão errada,
 * sem tempo nem vidas, e a pessoa tenta de novo até acertar.
 */
@Composable
internal fun MathMistakeReview(items: List<MissedMathQuestion>, bank: MathBank, onDone: () -> Unit, onSound: (Cue) -> Unit) {
    val colors = OlenaTheme.colors
    var position by remember { mutableIntStateOf(0) }
    var phase by remember { mutableStateOf(ReviewPhase.Explanation) }
    var choice by remember { mutableStateOf<Double?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var feedbackVisible by remember { mutableStateOf(false) }
    val answersView = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    val nextView = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    val item = items[position]
    val correct = choice == item.question.answer
    val explanation = remember(item.id) {
        (item.question.explanation ?: emptyList()).filter { it != "Fonte da questão: ${item.question.source}" }
            .joinToString("\n")
            .ifEmpty { "Dica original: ${item.question.review}" }
    }
    // A web leva o foco (e a rolagem) às alternativas e, depois do acerto, ao botão de seguir.
    LaunchedEffect(phase, position, correct) {
        delay(50)
        if (phase == ReviewPhase.Question) (if (correct) nextView else answersView).bringIntoView()
    }
    LaunchedEffect(attempt) {
        if (attempt == 0) return@LaunchedEffect
        delay(1200)
        feedbackVisible = false
    }

    fun next() {
        if (!correct) return
        choice = null
        feedbackVisible = false
        attempt = 0
        if (position + 1 == items.size) {
            phase = ReviewPhase.Complete
            onSound(Cue.MathMastery)
        } else {
            position += 1
            phase = ReviewPhase.Explanation
            onSound(Cue.MathStart)
        }
    }

    Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 20.dp).semantics { contentDescription = "Revisão com Oliver" }) {
        Text(
            "Questão ${position + 1} de ${items.size}",
            Modifier.align(Alignment.End),
            color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp,
        )
        Row(Modifier.align(Alignment.End).padding(vertical = 8.dp).width(112.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            items.forEachIndexed { index, _ ->
                val c = when {
                    phase == ReviewPhase.Complete || index < position -> Color(0xFF8B5CF6)
                    index == position -> Color(0xFFFACC15)
                    else -> colors.line
                }
                Canvas(Modifier.weight(1f).height(8.dp)) {
                    drawPath(
                        Path().apply { moveTo(size.width * .05f, 0f); lineTo(size.width, 0f); lineTo(size.width * .95f, size.height); lineTo(0f, size.height); close() },
                        c,
                    )
                }
            }
        }
        // Oliver acima do balão, como no celular da web.
        Image(
            painterResource(R.drawable.math_oliver_review),
            "Oliver sentado, sorrindo e explicando com a mão levantada",
            Modifier.padding(start = 6.dp).width(100.dp).offset(y = 8.dp).graphicsLayer { },
        )
        val reduce = LocalReduceMotion.current
        val appear = remember(item.id, phase == ReviewPhase.Complete) { Animatable(if (reduce) 1f else 0f) }
        LaunchedEffect(item.id, phase == ReviewPhase.Complete) { if (!reduce) appear.animateTo(1f, tween(320)) }
        Column(
            Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = appear.value; translationY = 8.dp.toPx() * (1 - appear.value) }
                .drawBehind {
                    val o = SpeechShape.createOutline(size, layoutDirection, this)
                    translate(0f, 6.dp.toPx()) { drawOutline(o, colors.line) }
                    drawOutline(o, colors.surface)
                    // bico do balão apontando para o Oliver.
                    val x = 68.dp.toPx()
                    drawPath(
                        Path().apply { moveTo(x, 0f); lineTo(x + 22.dp.toPx(), 0f); lineTo(x + 1.dp.toPx(), -20.dp.toPx() + 6.dp.toPx()); close() },
                        colors.surface,
                    )
                }
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 16.dp),
        ) {
            Text(
                "Oliver",
                Modifier.padding(bottom = 4.dp),
                color = if (colors.isDark) Color(0xFF8ADCD5) else Color(0xFF147381),
                fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp,
            )
            Text(
                if (phase == ReviewPhase.Complete) "Você conseguiu!" else "Vamos entender juntos?",
                Modifier.padding(bottom = 8.dp).semantics { heading() },
                color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 24.sp,
            )
            if (phase == ReviewPhase.Complete) {
                Text(
                    "Você acertou as questões da revisão. Que tal levar esse jeito de pensar para a próxima partida?",
                    Modifier.padding(bottom = 12.dp),
                    color = colors.text, fontFamily = ManropeFamily, fontSize = 14.sp, lineHeight = 19.6.sp,
                )
                MathActionButton("Ver resultado", Modifier.heightIn(min = 44.dp), fontSize = 13, trailingArrow = true, onClick = onDone)
            } else {
                Text(
                    item.choice?.let { "Sua resposta anterior: ${mathNumberText(it)}." } ?: "Você deixou esta questão passar.",
                    Modifier.padding(bottom = 8.dp).graphicsLayer { alpha = .8f },
                    color = colors.text, fontFamily = ManropeFamily, fontSize = 12.sp,
                )
                Text(explanation, Modifier.padding(bottom = 10.dp), color = colors.text, fontFamily = ManropeFamily, fontSize = 14.sp, lineHeight = 19.6.sp)
                val density = LocalDensity.current
                val size = 20.dp
                val style = TextStyle(color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = with(density) { size.toSp() })
                FlowRow(
                    Modifier.padding(top = 10.dp, bottom = 14.dp).semantics { contentDescription = item.question.expression },
                    horizontalArrangement = Arrangement.spacedBy(size * .08f),
                ) {
                    ExpressionParts(item.question.expression, size, GlyphColors(colors.text, Color(0xFF51465D), Color(0xFF8C819A), Color(0xFF51465D)), style)
                }
                if (phase == ReviewPhase.Explanation) {
                    MathActionButton("Agora é sua vez", Modifier.heightIn(min = 44.dp), fontSize = 13, trailingArrow = true) {
                        phase = ReviewPhase.Question
                        onSound(Cue.MathStart)
                    }
                }
            }
        }
        if (phase == ReviewPhase.Question) {
            Box(Modifier.padding(top = 18.dp + 4.dp + 38.dp).bringIntoViewRequester(answersView)) {
                AnswerGrid(
                    choices = item.question.choices,
                    pressed = if (feedbackVisible) choice else null,
                    correct = correct,
                    enabled = !correct,
                    onAnswer = { value ->
                        feedbackVisible = true
                        choice = value
                        attempt += 1
                        onSound(if (value == item.question.answer) Cue.MathCorrect else Cue.MathWrong)
                    },
                    reaction = { value ->
                        if (feedbackVisible && choice == value) {
                            Box(
                                Modifier
                                    .drawBehind {
                                        val o = RoundedCornerShape(7.dp, 18.dp, 4.dp, 7.dp).createOutline(size, layoutDirection, this)
                                        translate(0f, 5.dp.toPx()) { drawOutline(o, if (correct) Color(0xFFBE9B59) else Color(0xFFBA6E69)) }
                                        drawOutline(o, if (correct) Color(0xFFFFF4CC) else Color(0xFFFFE0D1))
                                    }
                                    .width(140.dp)
                                    .padding(6.dp),
                            ) {
                                Text(
                                    if (correct) "Isso! Você encontrou a resposta." else "Quase! Olhe a explicação do Oliver e tente outra alternativa.",
                                    color = if (correct) Color(0xFF244553) else Color(0xFF78383A),
                                    fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, lineHeight = 14.sp,
                                )
                            }
                        }
                    },
                )
            }
            Box(Modifier.fillMaxWidth().heightIn(min = 80.dp).bringIntoViewRequester(nextView).padding(top = 10.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                if (choice != null && correct) {
                    MathActionButton(
                        if (position + 1 == items.size) "Concluir revisão" else "Próxima questão",
                        Modifier.fillMaxWidth().heightIn(min = 44.dp),
                        fontSize = 13,
                        trailingArrow = true,
                        onClick = ::next,
                    )
                }
            }
        }
    }
}
