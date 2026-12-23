package olenastudy.app.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalTime
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import olenastudy.app.domain.notifications.greeting
import olenastudy.app.ui.OlenaTheme

/** Espaço do aluno: saudação e convite para descobrir com a Olena. */
@Composable
fun HomeScreen(
    name: String, hour: Int? = null, onDiscover: (() -> Unit)? = null, entranceVisible: Boolean = true, entranceKey: Int = 0, onLeap: () -> Unit = {},
    plan: (@Composable (Modifier) -> Unit)? = null,
) {
    val dark = OlenaTheme.colors.isDark
    val ink = if (dark) Color(0xFFFFF9EF) else Color(0xFF17151C)
    val depth = if (dark) Color(0xFF77707F) else Color(0xFFBDB3A2)
    val first = name.trim().substringBefore(' ')
    val hello: @Composable () -> Unit = {
        PaperLine("${greeting(hour ?: rememberGreetingHour())},", ink, depth, 20.dp,
            Modifier.fillMaxWidth().semantics { heading() }, alignment = Alignment.CenterStart)
        if (first.isNotEmpty()) PaperLine(first, Color(0xFFFACC15), Color(0xFFB45309), if (plan == null) 52.dp else 40.dp,
            Modifier.fillMaxWidth(), alignment = Alignment.CenterStart)
    }
    // Com um plano criado, a trilha dele ocupa o lugar do convite, logo abaixo da saudação.
    if (plan != null) {
        Column(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 8.dp)) {
            Column(Modifier.fillMaxWidth(.62f)) { hello() }
            plan(Modifier.weight(1f))
        }
    } else Box(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 12.dp)) {
        HomeDiscoveryInvitation(onDiscover, Modifier.fillMaxSize(), entranceVisible, entranceKey, topInset = 88.dp, onLeap = onLeap)
        // A saudação fica à esquerda, por cima, com o canto direito livre para o começo da trilha.
        Column(Modifier.fillMaxWidth(.62f)) { hello() }
    }
}

/** Atualiza ao voltar ao app e quando a hora muda, sem depender de outro toque. */
@Composable
private fun rememberGreetingHour(): Int {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var hour by remember { mutableIntStateOf(LocalTime.now().hour) }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                hour = LocalTime.now().hour
                delay(60_000L)
            }
        }
    }
    return hour
}
