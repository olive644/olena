package olenastudy.app.ui.screens

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import olenastudy.app.R
import olenastudy.app.data.account.AccountRuntime
import olenastudy.app.data.account.Loadable
import olenastudy.app.data.achievements.AchievementCollection
import olenastudy.app.data.arcana.ArcanaCollection
import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult

/**
 * Runtime da conta para as telas. Nulo (o padrão) = a tela está fora do app, em pré-visualização ou em teste:
 * tudo cai no estado "sem dados" de antes, sem pedir nada à rede.
 */
val LocalAccountRuntime = staticCompositionLocalOf<AccountRuntime?> { null }
val LocalIdentityActions = staticCompositionLocalOf<olenastudy.app.data.account.AccountIdentityActions?> { null }

@Immutable
data class AccountIdentityDisplay(val uid: String?, val identity: olenastudy.app.data.account.AccountIdentity?, val info: olenastudy.app.domain.profile.ProfileInfo, val look: olenastudy.app.domain.profile.ProfileLook, val local: Boolean = false)

/** Preferências do aparelho só aparecem sem conta. Durante troca/carga, não reaproveita outra identidade. */
@Composable
fun rememberAccountIdentity(info: olenastudy.app.domain.profile.ProfileInfo, look: olenastudy.app.domain.profile.ProfileLook): AccountIdentityDisplay {
    val runtime = LocalAccountRuntime.current ?: return AccountIdentityDisplay(null, null, info, look, local = true)
    val session by runtime.session.state.collectAsStateWithLifecycle()
    val snapshot by runtime.snapshot.collectAsStateWithLifecycle()
    if (session is olenastudy.app.data.auth.AccountState.SignedOut) return AccountIdentityDisplay(null, null, info, look, local = true)
    val uid = (session as? olenastudy.app.data.auth.AccountState.SignedIn)?.uid
    val ready = (snapshot as? Loadable.Ready)?.value?.takeIf { it.uid == uid }
    val identity = (ready?.identity as? AccountResult.Ok)?.value
    val social = (ready?.profile as? AccountResult.Ok)?.value
    val remote = identity?.info ?: olenastudy.app.domain.profile.ProfileInfo()
    return AccountIdentityDisplay(uid, identity,
        remote.copy(name = remote.name.ifBlank { social?.name.orEmpty() }, username = remote.username.ifBlank { social?.username.orEmpty() }),
        identity?.look ?: olenastudy.app.domain.profile.ProfileLook())
}

@Composable
internal fun accountIdentityNotice(): String? {
    val runtime = LocalAccountRuntime.current ?: return null
    val session by runtime.session.state.collectAsStateWithLifecycle()
    if (session is olenastudy.app.data.auth.AccountState.SignedOut) return null
    val actions = LocalIdentityActions.current
    val save = actions?.status?.collectAsStateWithLifecycle()?.value
    when (save) {
        is Loadable.Loading -> return stringResource(R.string.profile_account_saving)
        is Loadable.Failed -> return stringResource(save.failure.messageRes())
        is Loadable.Ready -> when (val result = save.value) {
            is olenastudy.app.data.account.FavoriteEditStatus.Pending -> return stringResource(R.string.profile_account_pending)
            is olenastudy.app.data.account.FavoriteEditStatus.Rejected -> return stringResource(R.string.profile_account_conflict)
            olenastudy.app.data.account.FavoriteEditStatus.Sent -> Unit
        }
        else -> Unit
    }
    val snapshot by runtime.snapshot.collectAsStateWithLifecycle()
    val uid = (session as? olenastudy.app.data.auth.AccountState.SignedIn)?.uid
    val ready = (snapshot as? Loadable.Ready)?.value?.takeIf { it.uid == uid }
    val error = (ready?.identity as? AccountResult.Err)?.failure ?: (snapshot as? Loadable.Failed)?.failure
    if (error != null) return stringResource(error.messageRes())
    return if (ready == null) stringResource(R.string.profile_account_loading) else null
}

/** A conta foi lida nesta sessão: só assim um campo vazio quer dizer "não preenchido", e não "ainda não chegou". */
@Composable
internal fun rememberAccountProfileRead(): Boolean {
    val runtime = LocalAccountRuntime.current ?: return false
    val session by runtime.session.state.collectAsStateWithLifecycle()
    val snapshot by runtime.snapshot.collectAsStateWithLifecycle()
    val uid = (session as? olenastudy.app.data.auth.AccountState.SignedIn)?.uid ?: return false
    return (snapshot as? Loadable.Ready)?.value?.takeIf { it.uid == uid }?.identity is AccountResult.Ok
}

/** O handle publicado, nunca o rascunho local, determina os rótulos da conta. */
@Composable
internal fun rememberConfirmedAccountUsername(): String? = rememberConfirmedAccountProfile()?.username

/** As etiquetas do próprio perfil: as fixas da conta e as que a equipe deu. */
@Composable
internal fun rememberAccountLabels(): List<ProfileShareLabel> =
    rememberConfirmedAccountProfile()?.let { ProfileShareLabel.of(it.username, it.tags) }.orEmpty()

@Composable
private fun rememberConfirmedAccountProfile(): olenastudy.app.data.account.SocialProfileData? {
    val runtime = LocalAccountRuntime.current ?: return null
    val session by runtime.session.state.collectAsStateWithLifecycle()
    val snapshot by runtime.snapshot.collectAsStateWithLifecycle()
    val uid = (session as? olenastudy.app.data.auth.AccountState.SignedIn)?.uid ?: return null
    val ready = (snapshot as? Loadable.Ready)?.value?.takeIf { it.uid == uid } ?: return null
    return (ready.profile as? AccountResult.Ok)?.value
}

/** Nível e XP do perfil como a barra do site: "Nível N" e "atual / próximo XP". [Unavailable] = sem fonte, com "?". */
@Immutable
data class XpDisplay(val level: Int?, val levelLabel: String, val xpLabel: String, val fraction: Float?, val description: String) {
    companion object {
        val Unavailable = XpDisplay(null, "Nível ?", "? / ? XP", null, "Nível e experiência ainda indisponíveis")
    }
}

@Composable
fun rememberXpDisplay(): XpDisplay {
    val runtime = LocalAccountRuntime.current ?: return XpDisplay.Unavailable
    val snapshot by runtime.snapshot.collectAsStateWithLifecycle()
    val xp = (((snapshot as? Loadable.Ready)?.value?.xp) as? AccountResult.Ok)?.value ?: return XpDisplay.Unavailable
    val level = xp.level
    val label = stringResource(R.string.profile_level_value, level.level)
    val progress = "${level.current} / ${level.next} XP"
    return XpDisplay(level.level.toInt(), label, progress, (level.current.toFloat() / level.next.toFloat()).coerceIn(0f, 1f), "$label, $progress")
}

/** "12 Seguidores" quando a conta já informou a contagem; só "Seguidores" caso contrário (nunca "0" inventado). */
@Composable
fun connectionLabel(kind: ConnectionKind): String {
    val base = stringResource(if (kind == ConnectionKind.Followers) R.string.profile_followers else R.string.profile_following)
    val runtime = LocalAccountRuntime.current ?: return base
    val snapshot by runtime.snapshot.collectAsStateWithLifecycle()
    val profile = (((snapshot as? Loadable.Ready)?.value?.profile) as? AccountResult.Ok)?.value ?: return base
    return "${if (kind == ConnectionKind.Followers) profile.followers else profile.following} $base"
}

/**
 * Coleções reais da conta. [arcana] vem do inventário de baús; [achievements] só tem o que a conta PUBLICOU no site
 * (a web calcula o resto no aparelho). Sem conta, offline ou com erro, ficam [Empty], o mesmo estado "sem fonte" de hoje.
 */
@Immutable
data class AccountCollections(val arcana: ArcanaCollection, val achievements: AchievementCollection, val achievementsPublished: Boolean, val arcanaKnown: Boolean)

@Composable
fun rememberAccountCollections(): AccountCollections {
    val empty = AccountCollections(ArcanaCollection.Empty, AchievementCollection.Empty, false, false)
    val runtime = LocalAccountRuntime.current ?: return empty
    val snapshot by runtime.snapshot.collectAsStateWithLifecycle()
    val ready = (snapshot as? Loadable.Ready)?.value ?: return empty
    val cards = (ready.cards as? AccountResult.Ok)?.value
    val published = (ready.achievements as? AccountResult.Ok)?.value
    return AccountCollections(cards ?: ArcanaCollection.Empty, published?.collection ?: AchievementCollection.Empty, published?.published == true, cards != null)
}

/** Texto próprio de cada falha. Nunca a mensagem crua do servidor. */
@StringRes
fun AccountFailure.messageRes(): Int =
    when (this) {
        AccountFailure.NotConfigured -> R.string.account_unavailable
        AccountFailure.NotSignedIn -> R.string.social_needs_account
        AccountFailure.Offline -> R.string.account_err_offline
        AccountFailure.Timeout -> R.string.account_err_timeout
        AccountFailure.InvalidCredentials -> R.string.account_err_credentials
        AccountFailure.TooManyAttempts, AccountFailure.RateLimited -> R.string.account_err_rate
        AccountFailure.AccountDisabled -> R.string.account_err_disabled
        AccountFailure.EmailInUse -> R.string.account_err_email_in_use
        AccountFailure.WeakPassword -> R.string.account_err_weak_password
        AccountFailure.SessionExpired -> R.string.account_err_session
        AccountFailure.NeedsHandle -> R.string.social_needs_handle
        AccountFailure.Forbidden, AccountFailure.Server -> R.string.account_err_server
        AccountFailure.InvalidResponse -> R.string.account_err_invalid
        AccountFailure.Conflict -> R.string.account_err_conflict
        AccountFailure.AccountChanged -> R.string.account_err_changed
        AccountFailure.Insecure -> R.string.account_err_insecure
    }

/** Preenchimento da barra de XP como a do site: roxo #7c3aed com borda inferior #51259b de 3 dp. Sem XP real não desenha nada. */
fun Modifier.xpFill(xp: XpDisplay): Modifier {
    val fraction = xp.fraction ?: return this
    return drawBehind {
        val width = size.width * fraction
        drawRect(Color(0xFF7C3AED), size = Size(width, size.height))
        drawRect(Color(0xFF51259B), topLeft = Offset(0f, size.height - 3.dp.toPx()), size = Size(width, 3.dp.toPx()))
    }
}

/** O @ da conta conectada neste aparelho, ou nulo sem conta ou enquanto o perfil não chegou. */
@Composable
fun ownAccountUsername(): String? {
    val runtime = LocalAccountRuntime.current ?: return null
    val snapshot by runtime.snapshot.collectAsStateWithLifecycle()
    return (((snapshot as? Loadable.Ready)?.value?.profile) as? AccountResult.Ok)?.value?.username
}
