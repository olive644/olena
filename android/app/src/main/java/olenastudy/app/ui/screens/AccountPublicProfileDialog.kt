package olenastudy.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import olenastudy.app.R
import olenastudy.app.data.account.*
import olenastudy.app.data.auth.*
import olenastudy.app.domain.profile.ConnectionsState
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.components.HelenaLoading
import olenastudy.app.ui.components.paperPanel

private data class PublicVisitPage(val username: String, val list: ConnectionKind? = null)

/** Navega apenas pelas projecoes publicas. A pilha preserva o retorno a lista e ao perfil anterior. */
@Composable
fun AccountPublicProfileDialog(username: String, onDismiss: () -> Unit, onBack: () -> Unit) {
    val runtime = LocalAccountRuntime.current ?: return
    val session by runtime.session.state.collectAsStateWithLifecycle()
    val ownSnapshot by runtime.snapshot.collectAsStateWithLifecycle()
    val uid = (session as? AccountState.SignedIn)?.uid
    var pages by remember(username, uid) { mutableStateOf(listOf(PublicVisitPage(username))) }
    val page = pages.last()
    var profile by remember(page, uid) { mutableStateOf<Loadable<SocialProfileData>>(Loadable.Loading) }
    var people by remember(page, uid) { mutableStateOf<Loadable<SocialConnectionsPage>>(Loadable.Loading) }
    var revision by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<Pair<ConnectionActionName, String>?>(null) }
    var reportTarget by remember { mutableStateOf<String?>(null) }
    var reason by remember { mutableStateOf("") }
    var requestId by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    fun back() {
        if (pages.size > 1) pages = pages.dropLast(1) else onBack()
    }
    LaunchedEffect(page, uid, revision) {
        scroll.scrollTo(0)
        if (uid == null) {
            profile = Loadable.Failed(AccountFailure.NotSignedIn)
            people = Loadable.Failed(AccountFailure.NotSignedIn)
        } else if (page.list == null) {
            profile = Loadable.Loading
            profile = when (val result = runtime.readPublicProfile(page.username)) {
                is AccountResult.Ok -> Loadable.Ready(result.value)
                is AccountResult.Err -> Loadable.Failed(result.failure)
            }
        } else {
            people = Loadable.Loading
            people = when (val result = runtime.readPublicConnections(page.list.wire(), page.username)) {
                is AccountResult.Ok -> Loadable.Ready(result.value)
                is AccountResult.Err -> Loadable.Failed(result.failure)
            }
        }
    }
    fun act(action: ConnectionActionName, target: String) {
        if (busy) return
        busy = true
        notice = null
        scope.launch {
            when (runtime.publicAction(action, target)) {
                is AccountResult.Ok -> revision++
                is AccountResult.Err -> notice = "Não foi possível aplicar a alteração. Tente novamente."
            }
            busy = false
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        PublicVisitSurface(onDismiss, { back() }, scroll) {
            if (page.list == null) when (val loaded = profile) {
                is Loadable.Ready -> {
                    val person = loaded.value
                    val self = ((ownSnapshot as? Loadable.Ready)?.value?.profile as? AccountResult.Ok)?.value?.username
                    PublicProfileVisitContent(person,
                        onConnections = { kind -> pages = pages + PublicVisitPage(person.username, kind) },
                        onFollow = {
                            if (person.followed) pending = ConnectionActionName.Unfollow to person.username
                            else act(ConnectionActionName.Follow, person.username)
                        },
                        onBlock = { pending = (if (person.blocked) ConnectionActionName.Unblock else ConnectionActionName.Block) to person.username },
                        onReport = { reason = ""; requestId = java.util.UUID.randomUUID().toString(); reportTarget = person.username },
                        isSelf = self == person.username, busy = busy, notice = notice)
                }
                is Loadable.Failed -> {
                    SocialAlert(stringResource(loaded.failure.messageRes()))
                    SocialButton(onClick = { revision++ }) { ButtonLabel(stringResource(R.string.social_retry)) }
                }
                else -> HelenaLoading(stringResource(R.string.social_loading), Modifier.fillMaxWidth())
            } else {
                Text("@${page.username}", fontFamily = ManropeFamily, fontSize = 18.sp, color = palette().text)
                val loaded = (people as? Loadable.Ready)?.value
                ConnectionsContent(page.list,
                    onKind = { kind -> pages = pages.dropLast(1) + PublicVisitPage(page.username, kind) },
                    onBack = { back() },
                    state = when (val current = people) {
                        is Loadable.Ready -> current.value.toState()
                        is Loadable.Failed -> connectionsStateFor(current.failure)
                        else -> ConnectionsState.Loading
                    },
                    onRetry = { revision++ },
                    onMore = {
                        val next = loaded?.next
                        if (next != null && !busy) {
                            busy = true
                            scope.launch {
                                when (val result = runtime.readPublicConnections(page.list.wire(), page.username, next)) {
                                    is AccountResult.Ok -> people = Loadable.Ready(result.value.copy(
                                        people = (loaded.people + result.value.people).distinctBy { it.username }))
                                    is AccountResult.Err -> notice = "Não foi possível carregar mais pessoas."
                                }
                                busy = false
                            }
                        }
                    },
                    onVisit = { person -> pages = pages + PublicVisitPage(person.username) },
                    onFollow = { person -> if (person.followed) pending = ConnectionActionName.Unfollow to person.username else act(ConnectionActionName.Follow, person.username) },
                    notice = notice, ownList = false, showBack = false,
                    ownUsername = ((ownSnapshot as? Loadable.Ready)?.value?.profile as? AccountResult.Ok)?.value?.username)
            }
        }
    }
    pending?.let { (action, target) ->
        val label = when (action) {
            ConnectionActionName.Block -> "Bloquear usuário"
            ConnectionActionName.Unblock -> "Desbloquear usuário"
            else -> "Deixar de seguir"
        }
        if (action == ConnectionActionName.Block || action == ConnectionActionName.Unblock) {
            ProfileSafetyDialog(if (action == ConnectionActionName.Block) ProfileSafetyMode.Block else ProfileSafetyMode.Unblock,
                target, onCancel = { pending = null }, onConfirm = { pending = null; act(action, target) }, busy = busy)
        } else SocialDialog(label, stringResource(R.string.social_cancel), { pending = null }) {
            Text("@$target", fontFamily = ManropeFamily, color = palette().text)
            if (action == ConnectionActionName.Block) SocialAlert("Vocês deixarão de seguir um ao outro.")
            if (action == ConnectionActionName.Unblock) SocialAlert("As conexões não serão restauradas automaticamente.")
            SocialButton(onClick = { pending = null }) { ButtonLabel(stringResource(R.string.social_cancel)) }
            SocialButton(onClick = { pending = null; act(action, target) }, enabled = !busy) { ButtonLabel("Confirmar") }
        }
    }
    reportTarget?.let { target ->
        ProfileSafetyDialog(ProfileSafetyMode.Report, target, onCancel = { reportTarget = null },
            reason = reason, onReasonChange = { reason = it }, busy = busy, notice = notice,
            onConfirm = {
                if (!busy) {
                    busy = true
                    scope.launch {
                        val result = runtime.reportPublicProfile(target, reason, requestId)
                        notice = if (result is AccountResult.Ok) "Denúncia enviada." else "Não foi possível enviar. Tente novamente."
                        if (result is AccountResult.Ok) reportTarget = null
                        busy = false
                    }
                }
            })
    }
}

@Composable
internal fun PublicVisitSurface(onDismiss: () -> Unit, onBack: () -> Unit,
    scroll: androidx.compose.foundation.ScrollState = rememberScrollState(), content: @Composable ColumnScope.() -> Unit) {
    // Tela cheia, como o perfil do próprio usuário: barra com voltar e fechar, e o conteúdo rolando embaixo.
    Box(Modifier.fillMaxSize().background(olenastudy.app.ui.OlenaTheme.colors.page).systemBarsPadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 780.dp).fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Box(Modifier.size(48.dp).profileAction(onClick = onBack)
                    .semantics { contentDescription = "Voltar" }, contentAlignment = Alignment.Center) {
                    Image(painterResource(R.drawable.ic_paper_arrow), null, Modifier.size(28.dp).rotate(180f))
                }
                Box(Modifier.size(48.dp).profileAction(onClick = onDismiss)
                    .semantics { contentDescription = "Fechar" }, contentAlignment = Alignment.Center) {
                    Image(painterResource(R.drawable.art_close), null, Modifier.size(28.dp))
                }
            }
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(scroll).padding(horizontal = 16.dp, vertical = 8.dp)) {
                content()
            }
        }
    }
}
