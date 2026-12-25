package olenastudy.app.ui.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import olenastudy.app.sound.CuePlayer
import olenastudy.app.sound.OnboardingSounds
import olenastudy.app.sound.rememberCuePlayer

/** Quem toca os sons do onboarding. [place] é a altura do caminho em que a pessoa está, que escolhe a nota da melodia. */
internal abstract class OnbSounds {
    var place = 0
    abstract fun play(key: String, render: () -> ShortArray)
    /** Sintetiza antes da hora, fora da tela principal. */
    open fun warm(key: String, render: () -> ShortArray) {}
    /** Esquece as respostas de uma pergunta que já passou. */
    open fun forget(prefix: String) {}
    open fun stop() {}

    fun answer(id: String) = place.let { at -> play("onb-answer-$at-$id") { OnboardingSounds.answer(id, at) } }
    fun warmAnswers(ids: List<String>) = place.let { at -> ids.forEach { id -> warm("onb-answer-$at-$id") { OnboardingSounds.answer(id, at) } } }
    fun button() = play("onb-button", OnboardingSounds::button)
}

private class PlayerSounds(private val player: CuePlayer, private val scope: CoroutineScope) : OnbSounds() {
    override fun play(key: String, render: () -> ShortArray) {
        scope.launch {
            // As preferências de som chegam um instante depois da primeira tela.
            if (!player.ready) withTimeoutOrNull(700) { snapshotFlow { player.ready }.first { it } }
            withContext(Dispatchers.Default) { player.prepare(key, render) }
            player.play(key, render)
        }
    }
    override fun warm(key: String, render: () -> ShortArray) { scope.launch(Dispatchers.Default) { player.prepare(key, render) } }
    override fun forget(prefix: String) = player.forget(prefix)
    override fun stop() = player.release()
}

/** Sem provedor (prévias e testes) o onboarding fica mudo. */
internal val LocalOnbSounds = compositionLocalOf<OnbSounds?> { null }

/** Liga os sons do onboarding, que obedecem a "Efeitos sonoros" das Configurações. */
@Composable
internal fun OnbSoundStage(content: @Composable () -> Unit) {
    val player = rememberCuePlayer()
    val scope = rememberCoroutineScope()
    val sounds = remember(player) { PlayerSounds(player, scope) }
    CompositionLocalProvider(LocalOnbSounds provides sounds, content = content)
}

/** Um som que toca uma vez quando a tela (ou [key]) aparece. */
@Composable
internal fun SoundOnce(name: String, key: Any? = Unit, render: () -> ShortArray) {
    val sounds = LocalOnbSounds.current
    LaunchedEffect(key) { sounds?.play(name, render) }
}
