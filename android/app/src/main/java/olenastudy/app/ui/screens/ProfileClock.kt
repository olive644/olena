package olenastudy.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import olenastudy.app.domain.focus.FocusRecord
import olenastudy.app.domain.profile.ProfileStreak
import olenastudy.app.domain.profile.ProfileStreaks

/** Reavalia à meia-noite e ao retornar ao app, sem contador ativo em segundo plano. */
@Composable
internal fun rememberProfileStreaks(records: List<FocusRecord>): List<ProfileStreak> {
    val owner = LocalLifecycleOwner.current
    val now by produceState(System.currentTimeMillis(), owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                value = System.currentTimeMillis()
                delay(60_000L - value % 60_000L)
            }
        }
    }
    return ProfileStreaks.values(records, now, ZoneId.systemDefault())
}
