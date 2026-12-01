package olenastudy.app.ui.screens

import androidx.activity.compose.LocalActivity
import olenastudy.app.data.auth.GoogleSignInResult
import olenastudy.app.data.auth.requestGoogleSignIn

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import olenastudy.app.R
import olenastudy.app.data.account.ActionState
import olenastudy.app.data.account.ConnectionActionName
import olenastudy.app.data.account.Loadable
import olenastudy.app.data.account.SocialFeedData
import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountState
import olenastudy.app.domain.profile.ConnectionsState
import olenastudy.app.domain.profile.SocialPerson
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.components.paperPanel

internal fun ConnectionKind.wire() = if (this == ConnectionKind.Followers) "followers" else "following"

/** Campo de texto no papel dos diálogos sociais. Senha: sem sugestão de texto, mascarada e nunca salva no estado da tela. */
@Composable
private fun AccountField(label: String, value: String, onValueChange: (String) -> Unit, keyboardType: KeyboardType, secret: Boolean, enabled: Boolean, imeAction: ImeAction, onDone: () -> Unit = {}) {
    val p = palette()
    Text(label, fontFamily = ManropeFamily, fontSize = 16.sp, color = p.text)
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 12.dp)
            .heightIn(min = 48.dp)
            .paperPanel(fill = p.inputFill, base = p.line, facetLight = Color.Transparent, facetDark = Color.Transparent, border = p.inputLine, shape = InputShape, radius = 14.dp, facet = 0.dp, shift = 3.dp)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicTextField(
            value = value,
            onValueChange = { onValueChange(it.take(if (secret) 256 else 254)) },
            singleLine = true,
            enabled = enabled,
            textStyle = TextStyle(fontFamily = ManropeFamily, fontSize = 16.sp, color = p.text),
            cursorBrush = SolidColor(p.text),
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
            keyboardActions = KeyboardActions(onDone = { onDone() }, onNext = { onDone() }),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        )
    }
}

/**
 * Entrar com e-mail e senha (o mesmo acesso do site). A senha vive só neste campo, é apagada ao enviar e nunca
 * vai para o estado salvo da tela. Google usa o seletor oficial do Android.
 */
@Composable
fun AccountSignInDialog(onDismiss: () -> Unit) {
    val runtime = LocalAccountRuntime.current
    val scope = rememberCoroutineScope()
    val activity = LocalActivity.current
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<AccountFailure?>(null) }
    var googleFailed by remember { mutableStateOf(false) }
    var googleNotConfigured by remember { mutableStateOf(false) }
    SocialDialog(stringResource(R.string.account_sign_in), stringResource(R.string.account_close), onDismiss) {
        if (runtime == null || !runtime.session.configured) {
            SocialAlert(stringResource(R.string.account_unavailable))
            return@SocialDialog
        }
        val submit = {
            if (!busy && email.isNotBlank() && password.isNotEmpty()) {
                busy = true
                failure = null
                val sent = password
                password = ""
                scope.launch {
                    when (val result = runtime.signIn(email, sent)) {
                        is AccountResult.Ok -> onDismiss()
                        is AccountResult.Err -> {
                            busy = false
                            failure = result.failure
                        }
                    }
                }
                Unit
            }
        }
        SocialButton(
            onClick = {
                val host = activity
                if (host != null && !busy) {
                    busy = true
                    failure = null
                    googleFailed = false
                    googleNotConfigured = false
                    scope.launch {
                        try {
                            when (val credential = requestGoogleSignIn(host)) {
                                is GoogleSignInResult.Token -> when (val result = runtime.signInWithGoogle(credential.value)) {
                                    is AccountResult.Ok -> onDismiss()
                                    is AccountResult.Err -> failure = result.failure
                                }
                                GoogleSignInResult.Cancelled -> Unit
                                GoogleSignInResult.Failed -> googleFailed = true
                                GoogleSignInResult.NotConfigured -> googleNotConfigured = true
                            }
                        } finally { busy = false }
                    }
                }
            },
            enabled = !busy && activity != null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 47.dp),
        ) { ButtonLabel(stringResource(R.string.account_google)) }
        if (googleFailed) SocialAlert(stringResource(R.string.account_google_failed))
        if (googleNotConfigured) SocialAlert(stringResource(R.string.account_google_unconfigured))
        Spacer(Modifier.height(16.dp))
        AccountField(stringResource(R.string.account_email), email, { email = it }, KeyboardType.Email, secret = false, enabled = !busy, imeAction = ImeAction.Next)
        AccountField(stringResource(R.string.account_password), password, { password = it }, KeyboardType.Password, secret = true, enabled = !busy, imeAction = ImeAction.Done, onDone = { submit() })
        failure?.let { SocialAlert(stringResource(if (it == AccountFailure.InvalidCredentials) R.string.account_err_credentials else it.messageRes())) }
        Spacer(Modifier.height(12.dp))
        SocialButton(onClick = { submit() }, enabled = !busy && email.isNotBlank() && password.isNotEmpty(), modifier = Modifier.fillMaxWidth().heightIn(min = 47.dp)) {
            ButtonLabel(stringResource(if (busy) R.string.account_signing_in else R.string.account_sign_in))
        }
    }
}

@Composable
private fun ConfirmAction(title: String, username: String, confirmLabel: String, onConfirm: () -> Unit, onCancel: () -> Unit) {
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        SocialDialogSurface(title, stringResource(R.string.social_cancel), onCancel, Modifier.padding(horizontal = 19.dp, vertical = 40.dp)) {
            Text("@$username", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = palette().text)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                SocialButton(onClick = onCancel) { ButtonLabel(stringResource(R.string.social_cancel)) }
                SocialButton(onClick = onConfirm) { ButtonLabel(confirmLabel) }
            }
        }
    }
}

/** "Encontre seus amigos" com a conta: sem conta mostra o aviso e "Entrar"; com conta a busca funciona e mostra pessoas reais. */
@Composable
fun AccountFriendsDialog(onDismiss: () -> Unit, onOpenShare: () -> Unit, initialQuery: String = "", ownAvatarId: String? = null, onBack: (() -> Unit)? = null) {
    val runtime = LocalAccountRuntime.current
    if (runtime == null) {
        FriendsDialog(onDismiss, onOpenShare)
        return
    }
    val session by runtime.session.state.collectAsStateWithLifecycle()
    val search by runtime.search.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    var signIn by rememberSaveable { mutableStateOf(false) }
    var visiting by rememberSaveable { mutableStateOf<String?>(null) }
    var directory by remember(session) { mutableStateOf<Loadable<SocialFeedData>>(Loadable.Loading) }
    var directoryRevision by remember { mutableStateOf(0) }
    val directoryUid = (session as? AccountState.SignedIn)?.uid
    LaunchedEffect(directoryUid, directoryRevision) {
        if (directoryUid != null) {
            directory = Loadable.Loading
            directory = when (val result = runtime.readPublicDirectory()) {
                is AccountResult.Ok -> Loadable.Ready(result.value)
                is AccountResult.Err -> Loadable.Failed(result.failure)
            }
        }
    }
    DisposableEffect(Unit) { onDispose { runtime.clearSearch() } }
    val configured = runtime.session.configured
    val signedIn = session as? AccountState.SignedIn
    val message =
        when {
            !configured -> stringResource(R.string.account_unavailable)
            session is AccountState.Restoring -> null
            signedIn == null -> stringResource(R.string.social_needs_account)
            else -> null
        }
    val contacts = rememberContactNamePicker { query = it }
    if (visiting != null) {
        AccountPublicProfileDialog(visiting!!, onDismiss, onBack = { visiting = null; if (query.isNotBlank()) runtime.search(query) })
        return
    }
    SocialDialog(stringResource(R.string.social_title), stringResource(R.string.social_close), onDismiss) {
        FriendsContent(query, { query = it }, message, onSearch = { runtime.search(query) }, onOpenShare = onOpenShare, searchEnabled = signedIn != null, ownAvatarId = ownAvatarId, onContacts = contacts)
        if (onBack != null) SocialButton(onClick = onBack) { ButtonLabel(stringResource(R.string.social_back)) }
        if (signedIn != null) {
            Spacer(Modifier.height(12.dp))
            when (val found = search) {
                Loadable.Idle -> Unit
                Loadable.Loading -> SocialAlert(stringResource(R.string.social_loading))
                is Loadable.Failed -> SocialAlert(stringResource(found.failure.messageRes()))
                is Loadable.Ready ->
                    if (found.value.isEmpty()) {
                        SocialAlert(stringResource(R.string.social_search_empty))
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            found.value.forEach { person ->
                                PersonRow(person, { visiting = person.username }, Modifier.fillMaxWidth())
                            }
                        }
                    }
            }
            Spacer(Modifier.height(16.dp))
            Text("Sugestões para você", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = palette().text)
            when (val loaded = directory) {
                is Loadable.Ready -> {
                    val suggestions = loaded.value.suggestions.orEmpty()
                    if (suggestions.isEmpty()) Text("Ainda não há sugestões para você.", fontFamily = ManropeFamily, color = palette().text)
                    suggestions.forEach { suggestion ->
                        PersonRow(suggestion.person.toPerson(), { visiting = suggestion.person.username }, Modifier.fillMaxWidth().padding(top = 12.dp))
                        Text("${suggestion.mutualCount} amigos em comum", fontFamily = ManropeFamily, fontSize = 12.sp, color = palette().placeholder)
                    }
                }
                is Loadable.Failed -> {
                    SocialAlert(stringResource(loaded.failure.messageRes()))
                    SocialButton(onClick = { directoryRevision++ }) { ButtonLabel(stringResource(R.string.social_retry)) }
                }
                else -> olenastudy.app.ui.components.HelenaLoading(stringResource(R.string.social_loading), Modifier.fillMaxWidth())
            }
        } else if (configured && session is AccountState.SignedOut) {
            Spacer(Modifier.height(12.dp))
            SocialButton(onClick = { signIn = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 47.dp)) { ButtonLabel(stringResource(R.string.account_sign_in)) }
        }
    }
    if (signIn) AccountSignInDialog(onDismiss = { signIn = false })
}

/** Seguidores e Seguindo com dados reais. Sem conta ou sem rede não afirma lista vazia; remover e deixar de seguir pedem confirmação. */
@Composable
fun AccountConnectionsDialog(initial: ConnectionKind, onDismiss: () -> Unit, onBack: () -> Unit, onOpenShare: () -> Unit, ownAvatarId: String? = null) {
    val runtime = LocalAccountRuntime.current
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var visiting by rememberSaveable { mutableStateOf<String?>(null) }
    if (runtime == null) {
        ConnectionsDialog(initial = initial, onDismiss = onDismiss, onBack = onBack, directory = {
            FriendsContent(query, { query = it }, null, {}, onOpenShare, searchEnabled = false, ownAvatarId = ownAvatarId)
        })
        return
    }
    val session by runtime.session.state.collectAsStateWithLifecycle()
    val lists by runtime.lists.collectAsStateWithLifecycle()
    val action by runtime.action.collectAsStateWithLifecycle()
    var kind by rememberSaveable { mutableStateOf(initial) }
    var signIn by rememberSaveable { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Pair<ConnectionActionName, SocialPerson>?>(null) }
    val uid = (session as? AccountState.SignedIn)?.uid
    LaunchedEffect(uid, kind) { if (uid != null) runtime.loadConnections(kind.wire()) }
    DisposableEffect(Unit) { onDispose { runtime.dismissActionError() } }
    val state =
        when {
            !runtime.session.configured -> ConnectionsState.Unavailable
            session is AccountState.Restoring -> ConnectionsState.Loading
            uid == null -> ConnectionsState.SignedOut
            else -> lists[kind.wire()]?.state ?: ConnectionsState.Loading
        }
    val notice = (action as? ActionState.Failed)?.let { stringResource(it.failure.messageRes()) }
    val contacts = rememberContactNamePicker { query = it }
    if (visiting != null) {
        AccountPublicProfileDialog(visiting!!, onDismiss, onBack = { visiting = null; runtime.loadConnections(kind.wire()) })
        return
    }
    if (searching) {
        AccountFriendsDialog(onDismiss = onDismiss, onOpenShare = onOpenShare, initialQuery = query, ownAvatarId = ownAvatarId, onBack = { searching = false })
        return
    }
    ConnectionsDialog(
        initial = kind,
        onDismiss = onDismiss,
        onBack = onBack,
        state = state,
        onKind = { kind = it },
        onRetry = { runtime.loadConnections(kind.wire()) },
        onMore = { runtime.loadConnections(kind.wire(), more = true) },
        onVisit = { visiting = it.username },
        onFollow = { person -> if (person.followed) pending = ConnectionActionName.Unfollow to person else runtime.act(ConnectionActionName.Follow, person, kind.wire()) },
        onRemoveFollower = { person -> pending = ConnectionActionName.RemoveFollower to person },
        onSignIn = if (uid == null && runtime.session.configured && session is AccountState.SignedOut) ({ signIn = true }) else null,
        notice = notice,
        directory = {
            FriendsContent(query, { query = it }, null,
                onSearch = { runtime.search(query); searching = true },
                onOpenShare = onOpenShare, searchEnabled = uid != null, ownAvatarId = ownAvatarId, onContacts = contacts)
        },
    )
    pending?.let { (name, person) ->
        val remove = name == ConnectionActionName.RemoveFollower
        ConfirmAction(
            title = stringResource(if (remove) R.string.social_confirm_remove else R.string.social_confirm_unfollow),
            username = person.username,
            confirmLabel = stringResource(if (remove) R.string.social_confirm_remove_action else R.string.social_confirm_unfollow),
            onConfirm = {
                pending = null
                runtime.act(name, person, kind.wire())
            },
            onCancel = { pending = null },
        )
    }
    if (signIn) AccountSignInDialog(onDismiss = { signIn = false })
}
