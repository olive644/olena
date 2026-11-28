package olenastudy.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import olenastudy.app.R
import olenastudy.app.data.account.AccountFavoriteCallbacks
import olenastudy.app.data.account.FavoriteEditStatus
import olenastudy.app.data.account.Loadable
import olenastudy.app.data.auth.AccountState

internal data class AccountFavoritesUi(
    val callbacks: AccountFavoriteCallbacks? = null,
    val notice: String? = null,
    val actionLabel: String? = null,
    val retry: (() -> Unit)? = null,
)

/** Callbacks pertencem ao uid exibido. Rebase exige recarregar e uma nova escolha explícita. */
@Composable
internal fun rememberAccountFavorites(): AccountFavoritesUi {
    val runtime = LocalAccountRuntime.current ?: return AccountFavoritesUi()
    val session by runtime.session.state.collectAsStateWithLifecycle()
    val snapshot by runtime.snapshot.collectAsStateWithLifecycle()
    val source by runtime.favoriteSource.collectAsStateWithLifecycle()
    val saves by runtime.favoriteSaves.collectAsStateWithLifecycle()
    val uid = (session as? AccountState.SignedIn)?.uid ?: return AccountFavoritesUi()
    var rebaseNext by remember(uid) { mutableStateOf(false) }
    val displayed = (snapshot as? Loadable.Ready)?.value?.takeIf { it.uid == uid }
    val callbacks = displayed?.let { runtime.favoriteCallbacks(uid, rebasePending = rebaseNext) }
    val bound = callbacks?.copy(
        cards = callbacks.cards?.let { save -> { ids -> save(ids); rebaseNext = false } },
        achievements = callbacks.achievements?.let { save -> { ids -> save(ids); rebaseNext = false } },
    )
    val results = saves.values.mapNotNull { (it as? Loadable.Ready)?.value }
    val rejected = results.any { it is FavoriteEditStatus.Rejected }
    val pending = results.any { it is FavoriteEditStatus.Pending }
    val failure = saves.values.filterIsInstance<Loadable.Failed>().firstOrNull()?.failure
        ?: (source as? Loadable.Failed)?.failure
    val loading = saves.values.any { it is Loadable.Loading } || source is Loadable.Loading
    val notice = when {
        saves.values.any { it is Loadable.Loading } -> stringResource(R.string.profile_account_saving)
        source is Loadable.Loading -> stringResource(R.string.profile_account_loading)
        rejected -> stringResource(R.string.profile_account_conflict)
        failure != null -> stringResource(failure.messageRes())
        pending -> stringResource(R.string.profile_account_pending)
        else -> null
    }
    val action = if (notice != null && !loading) ({
        if (rejected) rebaseNext = true else runtime.retryFavoriteEdits(uid)
        runtime.refresh()
    }) else null
    return AccountFavoritesUi(bound, notice,
        if (action == null) null else stringResource(if (rejected) R.string.profile_favorites_reload_choose else R.string.profile_account_retry), action)
}
