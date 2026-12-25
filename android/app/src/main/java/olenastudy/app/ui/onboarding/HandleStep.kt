package olenastudy.app.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.domain.profile.HandleIdeas
import olenastudy.app.domain.profile.ProfileRules
import olenastudy.app.sound.OnboardingSounds
import olenastudy.app.ui.LocalHighlightSelections
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.plan.QualityMark

/** O que se sabe do @ que está no campo. */
internal enum class HandleState { Thinking, Mine, Checking, Free, Taken, Unknown, Failed }

/**
 * Conta sem @: a Olena já chega com um livre e reservado, feito do primeiro nome. A pessoa aceita ou troca ali mesmo.
 * Sem conexão ninguém fica preso: aparece "Agora não" e o balão do Perfil volta a pedir.
 */
@Composable
internal fun HandleRequest(
    suggest: suspend () -> AccountResult<String>,
    isFree: suspend (String) -> Boolean?,
    claim: suspend (String) -> AccountResult<Boolean>,
    onDone: (String) -> Unit,
    onLater: () -> Unit,
) {
    var handle by rememberSaveable { mutableStateOf("") }
    var mine by rememberSaveable { mutableStateOf("") }
    var state by remember { mutableStateOf(if (mine.isEmpty()) HandleState.Thinking else HandleState.Checking) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        if (mine.isNotEmpty()) return@LaunchedEffect
        when (val reply = suggest()) {
            is AccountResult.Ok -> { mine = reply.value; if (handle.isEmpty()) handle = reply.value; state = HandleState.Mine }
            is AccountResult.Err -> state = HandleState.Failed
        }
    }
    // Pergunta ao servidor só quando a pessoa para de digitar.
    LaunchedEffect(handle) {
        if (state == HandleState.Thinking || handle.isEmpty()) return@LaunchedEffect
        if (handle == mine) { state = HandleState.Mine; return@LaunchedEffect }
        state = HandleState.Checking
        delay(650)
        state = when (isFree(handle)) { true -> HandleState.Free; false -> HandleState.Taken; null -> HandleState.Unknown }
    }
    fun accept() {
        if (saving || handle.isEmpty() || state == HandleState.Thinking || state == HandleState.Taken) return
        if (handle == mine) { onDone(handle); return }
        saving = true
        scope.launch {
            when (val reply = claim(handle)) {
                is AccountResult.Ok -> if (reply.value) onDone(handle) else state = HandleState.Taken
                is AccountResult.Err -> state = HandleState.Failed
            }
            saving = false
        }
    }
    OlenaTheme(darkTheme = false, reduceMotion = LocalReduceMotion.current, highlightSelections = LocalHighlightSelections.current) {
        OnbSoundStage { OnboardingPage { HandleStep(handle, state, saving, { handle = HandleIdeas.clean(it) }, ::accept, onLater, Modifier.weight(1f)) } }
    }
}

@Composable
internal fun HandleStep(handle: String, state: HandleState, saving: Boolean, onHandle: (String) -> Unit, onAccept: () -> Unit, onLater: () -> Unit, modifier: Modifier = Modifier) {
    val c = onbColors()
    val sounds = LocalOnbSounds.current
    var letters by remember { mutableIntStateOf(0) }
    val speech = when {
        state == HandleState.Thinking -> "Pensando em um @ para você..."
        state == HandleState.Taken -> "Ops, esse @ já tem dono!"
        state == HandleState.Failed && handle.isEmpty() -> "Qual vai ser o seu @?"
        else -> "Esse vai ser o seu @!"
    }
    LaunchedEffect(state) {
        if (state == HandleState.Mine || state == HandleState.Free) sounds?.play("onb-handle-free") { OnboardingSounds.found(4) }
        if (state == HandleState.Taken) sounds?.play("onb-back", OnboardingSounds::back)
    }
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Column(Modifier.widthIn(max = 380.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().heightIn(min = 150.dp).semantics { liveRegion = LiveRegionMode.Polite }, contentAlignment = Alignment.BottomCenter) {
                    OlenaSpeech(speech, speech.length, 0, key = speech)
                }
                Box(Modifier.offset(y = (-14).dp).fillMaxWidth().height(230.dp), contentAlignment = Alignment.TopCenter) {
                    OlenaArt(
                        Modifier.offset(x = 9.dp).size(230.dp), moves = HandleMoves, nudge = letters,
                        look = if (letters > 0) Offset((-12f + handle.length * 1.4f).coerceAtMost(12f), 17f) else null,
                    )
                }
                OnbField(
                    handle, {
                        letters += 1
                        val note = (it.length - 1).coerceAtLeast(0) % 10
                        sounds?.play("onb-letter-$note") { OnboardingSounds.letter(note) }
                        onHandle(it)
                    }, "seu.nome", Modifier.fillMaxWidth().testTag("handle-field"), maxLength = ProfileRules.USERNAME_MAX + 1,
                    enabled = !saving && state != HandleState.Thinking, imeAction = ImeAction.Done, onDone = onAccept,
                    leading = { Text("@", fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 26.sp, color = c.strong) },
                )
                Row(Modifier.padding(top = 10.dp).heightIn(min = 26.dp).semantics { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (handle.isNotEmpty() || state == HandleState.Failed) {
                        when (state) { HandleState.Mine, HandleState.Free -> QualityMark(true, 24.dp); HandleState.Taken -> QualityMark(false, 24.dp); else -> Unit }
                        Text(
                            when (state) {
                                HandleState.Mine -> "Está guardado para você"
                                HandleState.Free -> "Livre! Pode ser seu"
                                HandleState.Taken -> "Tente mudar uma letra ou um número"
                                HandleState.Checking -> "Vendo se está livre..."
                                HandleState.Unknown -> "Toque em Gostei para tentar ficar com ele"
                                HandleState.Failed -> "Não consegui guardar agora. Tente de novo."
                                HandleState.Thinking -> ""
                            }, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.text,
                        )
                    }
                }
                Text("É assim que seus amigos te encontram. Dá para trocar depois, no Perfil.", Modifier.padding(top = 4.dp), fontFamily = ManropeFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, color = c.muted, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state == HandleState.Failed) OnbButton("Agora não", Modifier.weight(1f), enabled = !saving, onClick = onLater)
            OnbButton(if (saving) "Guardando..." else "Gostei", Modifier.weight(1f), primary = true, arrow = true,
                enabled = !saving && handle.isNotEmpty() && state != HandleState.Thinking && state != HandleState.Taken && state != HandleState.Checking, onClick = onAccept)
        }
    }
}

private val HandleMoves = listOf(OlenaMove.Proud, OlenaMove.Curious, OlenaMove.Bounce)
