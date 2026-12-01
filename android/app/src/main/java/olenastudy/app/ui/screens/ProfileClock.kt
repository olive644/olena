package olenastudy.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import olenastudy.app.domain.focus.FocusRecord
import olenastudy.app.domain.profile.ProfileStreak
import olenastudy.app.domain.profile.ProfileStreaks
import olenastudy.app.data.account.Loadable
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountState
import androidx.compose.ui.res.stringResource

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
    val runtime = LocalAccountRuntime.current ?: return ProfileStreaks.values(records, now, ZoneId.systemDefault())
    val session by runtime.session.state.collectAsStateWithLifecycle()
    val snapshot by runtime.snapshot.collectAsStateWithLifecycle()
    return when (val account = session) {
        AccountState.SignedOut -> ProfileStreaks.values(records, now, ZoneId.systemDefault())
        AccountState.Restoring -> emptyList()
        is AccountState.SignedIn -> {
            val ready = (snapshot as? Loadable.Ready)?.value?.takeIf { it.uid == account.uid }
            (ready?.streaks as? AccountResult.Ok)?.value?.valuesFor(account.uid, now)?.streaks.orEmpty()
        }
    }
}

/** Ausência de atividade confirmada não é a mesma coisa que falha de leitura. */
@Composable
internal fun accountStreakNotice(): String? {
    val runtime = LocalAccountRuntime.current ?: return null
    val session by runtime.session.state.collectAsStateWithLifecycle()
    val snapshot by runtime.snapshot.collectAsStateWithLifecycle()
    val uid = (session as? AccountState.SignedIn)?.uid ?: return null
    val current = snapshot
    val failure = when (current) {
        is Loadable.Failed -> current.failure
        is Loadable.Ready -> if (current.value.uid == uid) (current.value.streaks as? AccountResult.Err)?.failure else null
        else -> null
    }
    if (failure != null) return "Sequências: ${stringResource(failure.messageRes())}"
    return if (current !is Loadable.Ready || current.value.uid != uid || current.value.streaksPending) "Carregando sequências…" else null
}
