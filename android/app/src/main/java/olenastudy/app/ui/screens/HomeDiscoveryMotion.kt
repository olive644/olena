package olenastudy.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import olenastudy.app.ui.LocalReduceMotion

/** Um único conjunto de movimentos para alinhar discos, recortes e o pouso da personagem. */
internal class DiscoveryEntrance {
    val trail = Animatable(0f)
    val circles = List(DiscoveryStops.size) { Animatable(0f) }
    val olena = Animatable(0f)

    suspend fun snap(value: Float) {
        trail.snapTo(value)
        circles.forEach { it.snapTo(value) }
        olena.snapTo(value)
    }
}

@Composable
internal fun rememberDiscoveryEntrance(visible: Boolean, replayKey: Int): DiscoveryEntrance {
    val motion = remember { DiscoveryEntrance() }
    val reduceMotion = LocalReduceMotion.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val inspection = LocalInspectionMode.current
    var resumes by remember { mutableIntStateOf(0) }
    var resumed by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) { resumed = true; resumes++ }
            if (event == Lifecycle.Event.ON_PAUSE) resumed = false
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(reduceMotion, visible, replayKey, resumes, resumed) {
        if (reduceMotion) { motion.snap(1f); return@LaunchedEffect }
        motion.snap(0f)
        if (!visible || (!resumed && !inspection)) return@LaunchedEffect
        coroutineScope {
            launch { motion.trail.animateTo(1f, tween(1500, easing = LinearOutSlowInEasing)) }
            motion.circles.forEachIndexed { index, circle ->
                launch {
                    delay(100L + index * 120L)
                    circle.animateTo(1f, spring(dampingRatio = .62f, stiffness = 235f))
                }
            }
            launch {
                delay(1000L)
                motion.olena.animateTo(1f, spring(dampingRatio = .62f, stiffness = 170f))
            }
        }
    }
    return motion
}
