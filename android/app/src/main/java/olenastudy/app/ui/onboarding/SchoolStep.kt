package olenastudy.app.ui.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.sin
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import olenastudy.app.domain.onboarding.Institution
import olenastudy.app.domain.profile.AvatarComposition
import olenastudy.app.sound.OnboardingSounds
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.components.AvatarView
import olenastudy.app.ui.ManropeFamily

private val Octagon = GenericShape { size, _ ->
    val a = size.width * .29f; val w = size.width; val h = size.height
    moveTo(a, 0f); lineTo(w - a, 0f); lineTo(w, a); lineTo(w, h - a); lineTo(w - a, h); lineTo(a, h); lineTo(0f, h - a); lineTo(0f, a); close()
}

/** Um retrato: uma pessoa do app dentro de um octógono de papel, encenando a expressão dela. Tocar faz ela dar um pulinho. */
@Composable
private fun Portrait(tone: PaperTone, size: Dp, delayMs: Int, modifier: Modifier, clock: () -> Float, person: AvatarComposition) {
    var taps by remember { mutableIntStateOf(0) }
    val poke = remember { Animatable(1f) }
    LaunchedEffect(taps) { if (taps > 0) { poke.snapTo(0f); poke.animateTo(1f, tween(900, easing = LinearEasing)) } }
    Box(modifier.graphicsLayer { val a = (clock() / 3.8f + delayMs / 400f) * 6.2832f; translationY = 5.dp.toPx() * sin(a); rotationZ = 2f * sin(a * .5f) }.pointerInput(Unit) { detectTapGestures { taps++ } }.size(size).popIn(delayMillis = delayMs, rise = 22.dp, from = .5f, tilt = -10f, duration = 620)) {
        Canvas(Modifier.fillMaxSize()) {
            ring(50f, 50f, 54f, 40f).forEach { cut ->
                fun path(down: Float) = Path().apply { cut.points.forEachIndexed { i, p -> val x = p.x / 100f * this@Canvas.size.width; val y = (p.y + down) / 100f * this@Canvas.size.height; if (i == 0) moveTo(x, y) else lineTo(x, y) }; close() }
                drawPath(path(5f), tone.depth)
            }
            ring(50f, 50f, 54f, 40f).forEach { cut ->
                drawPath(Path().apply { cut.points.forEachIndexed { i, p -> val x = p.x / 100f * this@Canvas.size.width; val y = p.y / 100f * this@Canvas.size.height; if (i == 0) moveTo(x, y) else lineTo(x, y) }; close() }, when (cut.tone) { 0 -> tone.light; 1 -> tone.main; else -> tone.dark })
            }
        }
        Box(Modifier.padding(size * .055f).fillMaxSize().clip(Octagon).background(tone.main), contentAlignment = Alignment.TopCenter) {
            AvatarView(
                person,
                Modifier.offset(y = size * .09f).requiredSize(size * .82f, size * .82f * 382f / 296f).graphicsLayer { val u = poke.value; translationY = -.1f * this.size.height * 4f * u * (1f - u) },
                acts = !LocalReduceMotion.current, actWait = delayMs * 4,
            )
        }
    }
}

/** Pessoas de exemplo, montadas com as mesmas peças do editor de avatar. */
private val People = listOf(
    AvatarComposition(clothes = 4, skin = 1, hair = 8, eyes = 6, brows = 5, nose = 2, mouth = 1),
    AvatarComposition(clothes = 5, skin = 6, hair = 20, eyes = 15, brows = 3, nose = 0, mouth = 0),
    AvatarComposition(clothes = 1, skin = 3, hair = 6, eyes = 4, brows = 2, nose = 1, mouth = 1, accessory = 0),
)

/** Antes da busca: para que serve dizer a escola, sem prometer o que o app não faz. A lista mora no app e a localização não é usada. */
@Composable
internal fun SchoolIntroScreen(university: Boolean, onNext: () -> Unit) {
    val c = onbColors()
    SoundOnce("onb-school", render = OnboardingSounds::school)
    val still = LocalReduceMotion.current || LocalInspectionMode.current
    var clock by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(still) {
        if (still) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) withFrameNanos { clock = (it - start) / 1_000_000_000f }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.weight(1f).widthIn(max = 420.dp).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(Modifier.size(300.dp, 270.dp).clearAndSetSemantics {}) {
                Portrait(PaperTone.Orange, 104.dp, 240, Modifier.align(Alignment.TopCenter).offset(x = 6.dp), { clock }, People[0])
                Portrait(PaperTone.Purple, 128.dp, 120, Modifier.align(Alignment.BottomStart).offset(y = (-14).dp), { clock }, People[1])
                Portrait(PaperTone.Pink, 150.dp, 0, Modifier.align(Alignment.BottomEnd), { clock }, People[2])
            }
            Text(
                if (university) "Sua universidade deve estar aqui. Dá uma olhada!" else "Sua escola deve estar aqui. Dá uma olhada!",
                Modifier.padding(top = 26.dp, bottom = 22.dp).semantics { heading() }, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 29.sp, lineHeight = 36.sp, color = c.text, textAlign = TextAlign.Center,
            )
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Benefit(Magnifier, PaperTone.Orange, if (university) "Procure entre mais de 2.500 instituições do Brasil" else "Procure entre mais de 180 mil escolas do Brasil")
                Benefit(GenderCuts.getValue(Gender.Private), PaperTone.Purple, "Fica guardada só na sua conta e não aparece no seu perfil")
            }
        }
        Row(Modifier.padding(top = 10.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.idle(PaperMotion.Hop, 3.6f) { clock }) { PaperIcon(MapPin, PaperTone.Green, 22.dp) }
            Text("Não usamos a sua localização.", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.muted)
        }
        OnbButton(if (university) "Encontrar minha universidade" else "Encontrar minha escola", Modifier.padding(bottom = 12.dp).fillMaxWidth().heightIn(min = 60.dp), primary = true, onClick = onNext)
    }
}

@Composable
private fun Benefit(art: PaperArt, tone: PaperTone, text: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        PaperIcon(art, tone, 40.dp)
        Text(text, Modifier.weight(1f), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 23.sp, color = onbColors().text)
    }
}

private val RowTones = listOf(PaperTone.Purple, PaperTone.Orange, PaperTone.Pink, PaperTone.Blue, PaperTone.Green)

/** A busca: tocar numa escola da lista já avança; um nome que não está nela segue pelo botão. */
@Composable
internal fun FindSchoolScreen(
    university: Boolean, name: String, city: String, onName: (String) -> Unit, onCity: (String) -> Unit,
    search: suspend (Boolean, String, String) -> List<Institution>, onNext: () -> Unit, initial: List<Institution> = emptyList(),
) {
    val question = if (university) "Em qual universidade você estuda?" else "Onde você estuda?"
    val typed = typedLength(question, question)
    val matches by produceState(initial, name, city, university) {
        delay(250)
        value = search(university, name, city)
    }
    val sounds = LocalOnbSounds.current
    var picked by remember { mutableStateOf<Institution?>(null) }
    LaunchedEffect(picked) { if (picked != null) { delay(PICK_MS); onNext() } }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.weight(1f).widthIn(max = 420.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().semantics { heading() }) { if (picked == null) OlenaSpeech(question, typed, if (university) 3 else 1, key = question) else "Achei! Anotado.".let { OlenaSpeech(it, it.length, 1, key = it) } }
            var letters by remember { mutableIntStateOf(0) }
            var before by remember { mutableStateOf(name + city) }
            LaunchedEffect(name, city) { if (picked == null && name + city != before) { before = name + city; letters += 1; val note = (before.length - 1).coerceAtLeast(0) % 10; sounds?.play("onb-letter-$note") { OnboardingSounds.letter(note) } } }
            Box(Modifier.offset(y = (-12).dp).fillMaxWidth().height(136.dp), contentAlignment = Alignment.TopCenter) {
                OlenaArt(
                    Modifier.offset(x = 6.dp).size(136.dp), talking = typed < question.length, cheer = if (picked != null) 1 else 0, moves = movesOf(OnbStep.FindSchool),
                    look = if (letters > 0 && picked == null) Offset((-12f + name.length).coerceAtMost(12f), 17f) else null, nudge = letters,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OnbField(name, onName, if (university) "Nome da universidade" else "Nome da escola", Modifier.fillMaxWidth(), leading = { PaperIcon(Magnifier, PaperTone.Purple, 26.dp) })
                OnbField(city, onCity, "Município", Modifier.fillMaxWidth(), leading = { PaperIcon(MapPin, PaperTone.Green, 26.dp) })
                matches.forEachIndexed { i, item ->
                    val option = PickOption("$i", item.title, RowTones[i % RowTones.size], SchoolHouse, "${item.city} · ${item.state}")
                    PickTile(option, i, picked == item, true, dim = picked != null && picked != item) { if (picked == null) { sounds?.place?.let { at -> sounds.play("onb-found") { OnboardingSounds.found(at) } }; picked = item; onName(item.name); onCity(item.city) } }
                }
            }
        }
        if (name.isNotBlank() && picked == null) OnbButton("Usar este nome", Modifier.padding(vertical = 10.dp).fillMaxWidth().heightIn(min = 56.dp), primary = true, arrow = true, onClick = onNext)
    }
}
