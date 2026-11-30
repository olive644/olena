package olenastudy.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.runtime.key
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import olenastudy.app.domain.profile.ConnectionAction
import olenastudy.app.domain.profile.ConnectionsState
import olenastudy.app.domain.profile.ConnectionsView
import olenastudy.app.domain.profile.SocialPerson
import olenastudy.app.domain.profile.connectionAction
import olenastudy.app.domain.profile.validPeople
import olenastudy.app.domain.profile.view
import olenastudy.app.ui.LocalHighlightSelections
import olenastudy.app.ui.components.HelenaLoading
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import olenastudy.app.R
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.domain.profile.ProfileShare
import olenastudy.app.domain.qr.QrCode
import olenastudy.app.domain.qr.QrLevel
import olenastudy.app.domain.qr.QrMatrix
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.paperPanel

/** Medidas do site (px CSS = dp): .social-directory, .social-share-card e .secondary-button, 390 de largura. */
private val DialogShape = RoundedCornerShape(topStart = 8.dp, topEnd = 28.dp, bottomEnd = 8.dp, bottomStart = 16.dp)
private val ButtonShape = RoundedCornerShape(topStart = 5.dp, topEnd = 13.dp, bottomEnd = 6.dp, bottomStart = 11.dp)
internal val InputShape = RoundedCornerShape(topStart = 4.dp, topEnd = 14.dp, bottomEnd = 4.dp, bottomStart = 8.dp)
private val CardShape = RoundedCornerShape(topStart = 5.dp, topEnd = 26.dp, bottomEnd = 5.dp, bottomStart = 16.dp)
private val Cream = Color(0xFFFFF9EF)
private val CardInk = Color(0xFF292432)

internal class SocialPalette(val dark: Boolean) {
    val line = if (dark) Color(0xFF35313E) else Color(0xFFE6DDC9)
    val surface = if (dark) Color(0xFF262230) else Color.White
    val button = if (dark) Color(0xFF201D26) else Color.White
    val facet = if (dark) Color(0xFF262230) else Color(0xFFFBF2E2)
    val soft = if (dark) Color(0xFF262230) else Color(0xFFFBF2E2)
    val inputFill = if (dark) Color(0xFF292432) else Color.White
    val inputLine = if (dark) Color(0xFF51465D) else Color(0xFFE6DDC9)
    val text = if (dark) Color(0xFFF4F2EE) else Color(0xFF0F0F14)
    val placeholder = if (dark) Color(0xFFA9A2B0) else Color(0xFF6B6570)
}

@Composable
internal fun palette() = SocialPalette(OlenaTheme.colors.isDark)

/** Moldura dos diálogos sociais (`dialog.social-directory`): papel com base de 7 dp, título e X no topo. */
@Composable
fun SocialDialogSurface(title: String, closeLabel: String, onClose: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    SocialDialogSurfaceScrolled(title, closeLabel, onClose, modifier, rememberScrollState(), content)
}

@Composable
internal fun SocialDialogSurfaceScrolled(title: String, closeLabel: String, onClose: () -> Unit, modifier: Modifier = Modifier, scroll: ScrollState, content: @Composable ColumnScope.() -> Unit) {
    val p = palette()
    Column(
        modifier
            .fillMaxWidth()
            .paperPanel(fill = p.surface, base = p.line, facetLight = Color.Transparent, facetDark = Color.Transparent, border = p.line, shape = DialogShape, radius = 28.dp, facet = 0.dp, shift = 7.dp)
            .verticalScroll(scroll)
            .padding(24.dp),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 22.4.sp, color = p.text, modifier = Modifier.weight(1f))
            Box(Modifier.size(44.dp).plainClickable(onClick = onClose).semantics { contentDescription = closeLabel }, contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.art_close), null, Modifier.size(28.dp))
            }
        }
        Spacer(Modifier.height(18.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
        Spacer(Modifier.height(24.dp))
        content()
    }
}

@Composable
internal fun SocialDialog(title: String, closeLabel: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        SocialDialogSurface(title, closeLabel, onDismiss, Modifier.padding(horizontal = 19.dp, vertical = 40.dp), content = content)
    }
}

/**
 * Clique sem nenhum realce pintado (ripple, fundo, sublinhado ou borda): a regra global só os permite com
 * "Realçar seleções" ligado, e aqui nem então. O foco de teclado aparece por uma mudança discreta no
 * próprio conteúdo (leve transparência), sem placa nem contorno.
 */
@Composable
private fun Modifier.plainClickable(enabled: Boolean = true, role: Role = Role.Button, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    return alpha(if (focused) 0.85f else 1f).clickable(interactionSource = source, indication = null, enabled = enabled, role = role, onClick = onClick)
}

/**
 * `.secondary-button`: papel claro com faceta no canto e base de 4 dp. O selecionado só fica amarelo com
 * "Realçar seleções" ligado; desligado, quem usa marca a seleção no conteúdo (ver [ButtonLabel]) e em `selected`.
 */
@Composable
internal fun SocialButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, selected: Boolean? = null, gap: Dp = 12.dp, primary: Boolean = false, content: @Composable RowScope.() -> Unit) {
    val p = palette()
    val on = selected == true && LocalHighlightSelections.current
    Row(
        modifier
            .heightIn(min = 44.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .paperPanel(
                fill = if (primary) Color(0xFF7431E8) else if (on) Color(0xFFFACC15) else p.button,
                base = if (primary) Color(0xFF52209D) else if (on) Color(0xFFB88C13) else p.line,
                facetLight = if (primary) Color(0xFF9252F2) else if (on) Color.Transparent else p.facet,
                facetDark = if (primary) Color(0xFF6323BE) else Color.Transparent,
                border = if (primary) Color(0xFF7431E8) else if (on) Color(0xFFB88C13) else p.line,
                shape = ButtonShape,
                radius = 13.dp,
                facet = 10.dp,
                shift = 4.dp,
            )
            .plainClickable(enabled = enabled, onClick = onClick)
            .then(if (selected != null) Modifier.semantics { this.selected = selected } else Modifier)
            .padding(horizontal = 13.6.dp, vertical = 10.4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(gap),
        content = content,
    )
}

@Composable
internal fun ButtonLabel(text: String, marked: Boolean = false, color: Color = palette().text) {
    // marked: indicação da seleção no próprio texto, para valer também sem o realce amarelo.
    Text(if (marked) "✓ $text" else text, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 12.16.sp, lineHeight = if (LocalDensity.current.fontScale > 1.3f) 17.024.sp else androidx.compose.ui.unit.TextUnit.Unspecified, color = color)
}

/** Caixa de aviso do diálogo: fundo suave e barra rosa de 4 dp à esquerda. */
@Composable
internal fun SocialAlert(text: String) {
    val p = palette()
    // Aviso anunciado pelo leitor de tela ao aparecer, como o role="status"/"alert" do site.
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).background(p.soft).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(Color(0xFFED729D)))
        Text(text, fontFamily = ManropeFamily, fontSize = 16.sp, color = p.text, modifier = Modifier.weight(1f).padding(12.dp))
    }
}

// ---------------------------------------------------------------------------------------------
// Encontre seus amigos
// ---------------------------------------------------------------------------------------------

/**
 * Conteúdo de "Encontre seus amigos". Sem conta o app não consulta ninguém: o aviso é o do site
 * para quem não entrou ("Entre na conta para adicionar amigos."), sem fingir busca nem envio.
 */
@Composable
fun FriendsContent(
    query: String,
    onQueryChange: (String) -> Unit,
    message: String?,
    onSearch: () -> Unit,
    onOpenShare: () -> Unit,
    searchFocus: FocusRequester = remember { FocusRequester() },
    /** Falso quando o app não tem conta conectada: campo e botão ficam desativados, sem fingir busca. */
    searchEnabled: Boolean = true,
    ownAvatarId: String? = null,
    onContacts: (() -> Unit)? = null,
) {
    val p = palette()
    Column {
        val actions = stringResource(R.string.social_actions)
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp).semantics { contentDescription = actions }, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SocialButton(onClick = { onContacts?.invoke() }, enabled = searchEnabled && onContacts != null, modifier = Modifier.fillMaxWidth().heightIn(min = 47.dp)) {
                Image(painterResource(R.drawable.art_friends_contacts), null, Modifier.size(24.dp))
                ButtonLabel(stringResource(R.string.social_contacts))
            }
            SocialButton(onClick = { searchFocus.requestFocus() }, enabled = searchEnabled, modifier = Modifier.fillMaxWidth().heightIn(min = 47.dp)) {
                Image(painterResource(R.drawable.art_friends_search), null, Modifier.size(24.dp))
                ButtonLabel(stringResource(R.string.social_search_by_name))
            }
            SocialButton(onClick = onOpenShare, modifier = Modifier.fillMaxWidth().heightIn(min = 53.dp)) {
                ownAvatarId?.let { Image(painterResource(avatarArt(it)), null, Modifier.size(32.dp)) }
                Image(painterResource(if (p.dark) R.drawable.art_friends_share_dark else R.drawable.art_friends_share_light), null, Modifier.size(24.dp))
                ButtonLabel(stringResource(R.string.social_share_profile))
            }
        }
        Text(stringResource(R.string.social_search_label), fontFamily = ManropeFamily, fontSize = 16.sp, color = p.text)
        Row(Modifier.padding(top = 0.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .alpha(if (searchEnabled) 1f else 0.45f)
                    .paperPanel(fill = p.inputFill, base = p.line, facetLight = Color.Transparent, facetDark = Color.Transparent, border = p.inputLine, shape = InputShape, radius = 14.dp, facet = 0.dp, shift = 3.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                BasicTextField(
                    value = query,
                    onValueChange = { onQueryChange(it.take(80)) },
                    singleLine = true,
                    enabled = searchEnabled,
                    textStyle = TextStyle(fontFamily = ManropeFamily, fontSize = 16.sp, color = if (p.dark) Cream else p.text),
                    cursorBrush = SolidColor(p.text),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(searchFocus),
                    decorationBox = { inner ->
                        if (query.isEmpty()) Text(stringResource(R.string.social_search_placeholder), fontFamily = ManropeFamily, fontSize = 16.sp, lineHeight = 22.4.sp, color = p.placeholder, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Clip)
                        inner()
                    },
                )
            }
            SocialButton(onClick = onSearch, enabled = searchEnabled, modifier = Modifier.heightIn(min = 44.dp)) { ButtonLabel(stringResource(R.string.social_search_button)) }
        }
        if (message != null) {
            Spacer(Modifier.height(0.dp))
            SocialAlert(message)
        }
    }
}

@Composable
fun FriendsDialog(onDismiss: () -> Unit, onOpenShare: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val message = stringResource(R.string.social_needs_account)
    SocialDialog(stringResource(R.string.social_title), stringResource(R.string.social_close), onDismiss) {
        // O app ainda não tem conta conectada (sem login nem permissão de rede): busca desativada e aviso honesto.
        FriendsContent(query, { query = it }, message, onSearch = {}, onOpenShare = onOpenShare, searchEnabled = false)
    }
}

// ---------------------------------------------------------------------------------------------
// Seguidores e Seguindo
// ---------------------------------------------------------------------------------------------

enum class ConnectionKind { Followers, Following }

/**
 * Lista de conexões: alternância Seguindo/Seguidores e o conteúdo conforme [state].
 *
 * Sem conta ([ConnectionsState.SignedOut], o padrão) a tela diz que precisa entrar: não afirma
 * "nenhum seguidor", porque não sabe. Só [ConnectionsState.Loaded] sem pessoas mostra "Nenhum seguidor
 * ainda." ou "Ainda não segue ninguém." Os callbacks ficam sem efeito até existir uma fonte real.
 * As listas são sempre as do próprio aluno, então em Seguidores a ação da linha é remover.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConnectionsContent(
    kind: ConnectionKind,
    onKind: (ConnectionKind) -> Unit,
    onBack: () -> Unit,
    state: ConnectionsState = ConnectionsState.SignedOut,
    onRetry: () -> Unit = {},
    onMore: () -> Unit = {},
    /** Nulo = a linha não abre nada (o app ainda não tem tela de perfil de outras pessoas). */
    onVisit: ((SocialPerson) -> Unit)? = null,
    onFollow: (SocialPerson) -> Unit = {},
    onRemoveFollower: (SocialPerson) -> Unit = {},
    /** Quando há conta configurada mas nenhuma conectada, o aviso ganha o botão "Entrar na conta". */
    onSignIn: (() -> Unit)? = null,
    /** Aviso de uma ação que falhou (seguir, remover), mostrado acima da lista. */
    notice: String? = null,
    ownList: Boolean = true,
    ownUsername: String? = null,
) {
    val p = palette()
    val listLabel = stringResource(R.string.social_list_label)
    val backLabel = stringResource(R.string.social_back)
    val toggleLabel = stringResource(R.string.social_list_toggle)
    Column(Modifier.semantics { contentDescription = listLabel }) {
        Box(Modifier.size(44.dp).plainClickable(onClick = onBack).semantics { contentDescription = backLabel }, contentAlignment = Alignment.Center) {
            Image(painterResource(R.drawable.ic_paper_arrow), null, Modifier.size(32.dp).rotate(180f))
        }
        FlowRow(
            Modifier.fillMaxWidth().padding(vertical = 12.dp).semantics { contentDescription = toggleLabel },
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(ConnectionKind.Following to R.string.profile_following, ConnectionKind.Followers to R.string.profile_followers).forEach { (item, label) ->
                SocialButton(onClick = { onKind(item) }, enabled = state != ConnectionsState.Loading, selected = kind == item) { ButtonLabel(stringResource(label), marked = kind == item && !LocalHighlightSelections.current, color = if (kind == item && LocalHighlightSelections.current) CardInk else p.text) }
            }
        }
        when (state.view()) {
            ConnectionsView.SignedOut -> {
                SocialAlert(stringResource(R.string.social_lists_need_account))
                if (onSignIn != null) {
                    Spacer(Modifier.height(12.dp))
                    SocialButton(onClick = onSignIn) { ButtonLabel(stringResource(R.string.account_sign_in)) }
                }
            }
            ConnectionsView.NeedsHandle -> SocialAlert(stringResource(R.string.social_needs_handle))
            ConnectionsView.Unavailable -> SocialAlert(stringResource(R.string.account_unavailable))
            ConnectionsView.Loading -> HelenaLoading(stringResource(R.string.social_loading), Modifier.fillMaxWidth())
            ConnectionsView.Failed -> {
                SocialAlert(stringResource(R.string.social_list_failed))
                Spacer(Modifier.height(12.dp))
                SocialButton(onClick = onRetry) { ButtonLabel(stringResource(R.string.social_retry)) }
            }
            ConnectionsView.Empty ->
                Text(
                    stringResource(if (kind == ConnectionKind.Followers) R.string.social_no_followers else R.string.social_no_following),
                    fontFamily = ManropeFamily, fontSize = 16.sp, color = p.text,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            ConnectionsView.People -> {
                val loaded = state as ConnectionsState.Loaded
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (notice != null) SocialAlert(notice)
                    loaded.validPeople().forEach { person ->
                        key(person.username) {
                            if (person.username == ownUsername) PersonRow(person, onVisit?.let { { it(person) } })
                            else ConnectionPersonRow(person, kind, onVisit, onFollow, onRemoveFollower, ownList)
                        }
                    }
                    if (loaded.hasMore) SocialButton(onClick = onMore) { ButtonLabel(stringResource(R.string.social_more)) }
                }
            }
        }
    }
}

/** At enlarged text sizes, preserve reading width by moving the action below the person card. */
@Composable
private fun ConnectionPersonRow(person: SocialPerson, kind: ConnectionKind, onVisit: ((SocialPerson) -> Unit)?,
    onFollow: (SocialPerson) -> Unit, onRemoveFollower: (SocialPerson) -> Unit, ownList: Boolean = true) {
    val action = connectionAction(ownList && kind == ConnectionKind.Followers, person)
    val label = stringResource(when (action) {
        ConnectionAction.RemoveFollower -> R.string.social_remove_follower
        ConnectionAction.Unfollow -> R.string.profile_following
        ConnectionAction.Follow -> R.string.social_follow
    })
    PersonActionRow(person, label, onAction = {
        if (action == ConnectionAction.RemoveFollower) onRemoveFollower(person) else onFollow(person)
    }, onVisit = onVisit?.let { visit -> { visit(person) } })
}

@Composable
internal fun PersonActionRow(person: SocialPerson, label: String, onAction: () -> Unit,
    enabled: Boolean = true, onVisit: (() -> Unit)? = null) {
    val p = palette()
    val button: @Composable (Modifier) -> Unit = { modifier ->
        SocialButton(onClick = { onAction() },
            enabled = enabled, modifier = modifier.semantics { contentDescription = "$label @${person.username}" }) { ButtonLabel(label) }
    }
    val row = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 1.dp).drawBehind {
        drawRect(p.line, Offset(0f, size.height - 1.dp.toPx()), Size(size.width, 1.dp.toPx()))
    }
    if (LocalDensity.current.fontScale > 1.3f) {
        Column(row.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PersonRow(person, onVisit, Modifier.fillMaxWidth())
            button(Modifier.align(Alignment.End))
        }
    } else {
        Row(row, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PersonRow(person, onVisit, Modifier.weight(1f))
            button(Modifier)
        }
    }
}

/** Linha da pessoa (`Person` do site): avatar, nome, @ e "Segue você". Toda a linha abre o perfil. */
@Composable
internal fun PersonRow(person: SocialPerson, onClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    val p = palette()
    val visit = stringResource(R.string.social_visit_person, person.username)
    // Sem destino a linha é só informação (o app ainda não abre o perfil de outras pessoas): nada de botão que não faz nada.
    val base = modifier.heightIn(min = 48.dp)
        .paperPanel(fill = p.surface, base = p.line, facetLight = p.facet, facetDark = Color.Transparent,
            border = p.line, shape = RoundedCornerShape(5.dp, 14.dp, 5.dp, 10.dp), radius = 14.dp, facet = 10.dp, shift = 3.dp)
        .padding(horizontal = 6.dp, vertical = 10.dp)
    Row(
        if (onClick != null) base.plainClickable(onClick = onClick).semantics(mergeDescendants = true) { contentDescription = visit } else base.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
            Image(painterResource(avatarArt(person.avatarId)), null, Modifier.size(36.dp))
            frameArt(person.frameId)?.let { Image(painterResource(it), null, Modifier.size(44.64.dp)) }
        }
        Column(Modifier.weight(1f)) {
            Text(person.name, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 22.4.sp, color = p.text)
            Text("@${person.username}", fontFamily = ManropeFamily, fontSize = 13.sp, lineHeight = 18.2.sp, color = p.placeholder)
            if (person.followsYou) Text(stringResource(R.string.social_follows_you), fontFamily = ManropeFamily, fontSize = 11.2.sp, lineHeight = 15.68.sp, color = p.placeholder)
        }
    }
}

/**
 * Diálogo de Seguidores e Seguindo. [state] padrão é [ConnectionsState.SignedOut]: sem fonte real de
 * dados o ProfileScreen não precisa passar nada e o diálogo fica honesto. Quando existir sessão e rede,
 * o dono dessa camada passa [ConnectionsState] e os callbacks (seguir, remover, mais, tentar de novo).
 */
@Composable
fun ConnectionsDialog(
    initial: ConnectionKind,
    onDismiss: () -> Unit,
    onBack: () -> Unit,
    state: ConnectionsState = ConnectionsState.SignedOut,
    onKind: (ConnectionKind) -> Unit = {},
    onRetry: () -> Unit = {},
    onMore: () -> Unit = {},
    onVisit: ((SocialPerson) -> Unit)? = null,
    onFollow: (SocialPerson) -> Unit = {},
    onRemoveFollower: (SocialPerson) -> Unit = {},
    onSignIn: (() -> Unit)? = null,
    notice: String? = null,
    directory: (@Composable () -> Unit)? = null,
) {
    var kind by rememberSaveable { mutableStateOf(initial) }
    SocialDialog(stringResource(R.string.social_title), stringResource(R.string.social_close), onDismiss) {
        ConnectionDirectoryLayout(directory) {
            ConnectionsContent(kind, { kind = it; onKind(it) }, onBack, state, onRetry, onMore, onVisit, onFollow, onRemoveFollower, onSignIn, notice)
        }
    }
}

/** Both list modes retain the directory actions and search form, as in SocialDirectory. */
@Composable
internal fun ConnectionDirectoryLayout(directory: (@Composable () -> Unit)?, content: @Composable () -> Unit) {
    directory?.invoke()
    content()
}

// ---------------------------------------------------------------------------------------------
// Cartão de compartilhar perfil
// ---------------------------------------------------------------------------------------------

/** QR do perfil, gerado no aparelho: células arredondadas, três finders de papel e a estrela no centro, como o site. */
@Composable
fun ProfileQr(matrix: QrMatrix, size: Dp, description: String) {
    Box(Modifier.size(size).semantics { contentDescription = description }) {
        Canvas(Modifier.size(size)) {
            val total = this.size.width
            val count = matrix.size
            val quiet = total * 4f / (count + 8)
            val cell = (total - quiet * 2) / count
            drawRect(Cream)
            fun finder(x: Float, y: Float, side: Float, color: Color, radius: Float) =
                drawRoundRect(color, Offset(x, y), Size(side, side), CornerRadius(radius))
            for (row in 0 until count) for (column in 0 until count) {
                val inFinder = (row < 7 && column < 7) || (row < 7 && column >= count - 7) || (row >= count - 7 && column < 7)
                if (inFinder || !matrix.dark(row, column)) continue
                drawRoundRect(CardInk, Offset(quiet + column * cell, quiet + row * cell), Size(cell, cell), CornerRadius(cell * 0.18f))
            }
            for ((column, row) in listOf(0 to 0, count - 7 to 0, 0 to count - 7)) {
                val x = quiet + column * cell
                val y = quiet + row * cell
                finder(x, y, cell * 7, Color(0xFF0B5C66), cell * 0.12f)
                finder(x + cell, y + cell, cell * 5, Cream, cell * 0.1f)
                finder(x + cell * 2, y + cell * 2, cell * 3, CardInk, cell * 0.08f)
            }
        }
        val logo = size * (1 - 8f / (matrix.size + 8)) * 0.24f
        Image(painterResource(R.drawable.art_friends_logo), null, Modifier.align(Alignment.Center).size(logo))
    }
}

/**
 * Cartão do perfil (`.social-share-card`): capa, marca, avatar com nível, nome, @, QR e a frase
 * "Vamos estudar juntos?". Sem conta não há @: o QR abre o OlenaStudy e o aviso diz isso.
 */
@Composable
fun ShareCardContent(
    name: String,
    username: String,
    look: ProfileLook,
    link: String,
    status: String?,
    onBack: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDownload: () -> Unit = {},
) = ShareCardContent(name, username, look, link, status, onBack, onCopy, onShare, onDownload, ProfileShareDetails.Empty)

/** Explicit highlights overload; the original overload also preserves existing trailing-lambda calls. */
@Composable
fun ShareCardContent(
    name: String,
    username: String,
    look: ProfileLook,
    link: String,
    status: String?,
    onBack: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDownload: () -> Unit = {},
    details: ProfileShareDetails,
) {
    val p = palette()
    val matrix = remember(link) { QrCode.encode(link, QrLevel.H) }
    Column {
        SocialButton(onClick = onBack) {
            Image(painterResource(R.drawable.art_arrow_prev), null, Modifier.size(24.dp))
            ButtonLabel(stringResource(R.string.social_back_to_friends))
        }
        OlenaTheme(darkTheme = false, reduceMotion = true) {
            Box(Modifier.padding(vertical = 20.dp).fillMaxWidth().clip(CardShape).background(Color(0xFFCFC4AF)).padding(bottom = 6.dp)) {
                Box(Modifier.fillMaxWidth().background(Cream).profileBackground(look.backgroundId, topDp = 120f, shareCard = true)) {
                    Image(painterResource(coverArt(look.coverId)), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(120.dp))
                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            stringResource(R.string.share_brand),
                            fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Cream,
                            style = TextStyle(shadow = Shadow(CardInk, Offset(0f, 2f), 0f)),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 22.dp),
                        )
                        Spacer(Modifier.height(16.dp))
                        Box(Modifier.size(160.dp)) {
                            Image(painterResource(avatarArt(look.avatarId)), contentDescription = null, modifier = Modifier.fillMaxSize())
                            frameArt(look.frameId)?.let { Image(painterResource(it), null, Modifier.align(Alignment.Center).requiredSize(198.4.dp)) }
                            details.level?.let { ShareProfileLevel(it, Modifier.align(Alignment.BottomEnd)) }
                        }
                        Spacer(Modifier.height(if (look.frameId != "none") 24.dp else 6.dp))
                        Text(name, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 18.72.sp, color = CardInk, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 0.dp))
                        ShareProfileLabels(details.labels)
                        if (username.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text("@$username", fontFamily = ManropeFamily, fontSize = 16.sp, color = CardInk, textAlign = TextAlign.Center)
                        }
                        ShareProfileHighlights(details)
                        Spacer(Modifier.height(18.dp))
                        ProfileQr(matrix, 180.dp, stringResource(R.string.share_qr_description))
                        Spacer(Modifier.height(6.dp))
                        Text(stringResource(R.string.share_tagline), fontFamily = ManropeFamily, fontSize = 16.sp, color = CardInk, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            val copy = stringResource(R.string.share_copy)
            val send = stringResource(R.string.share_send)
            SocialButton(onClick = onCopy, modifier = Modifier.height(44.dp).semantics { contentDescription = copy }) {
                Image(painterResource(R.drawable.art_friends_copy), null, Modifier.size(24.dp))
            }
            SocialButton(onClick = onShare, modifier = Modifier.height(44.dp).semantics { contentDescription = send }) {
                Image(painterResource(if (p.dark) R.drawable.art_friends_share_dark else R.drawable.art_friends_share_light), null, Modifier.size(24.dp))
            }
            val save = stringResource(R.string.share_save)
            SocialButton(onClick = onDownload, modifier = Modifier.height(44.dp).semantics { contentDescription = save }) {
                Image(painterResource(if (p.dark) R.drawable.art_icon_download_dark else R.drawable.art_icon_download), null, Modifier.size(24.dp))
            }
        }
        if (status != null) Text(status, fontFamily = ManropeFamily, fontSize = 16.sp, color = p.text, modifier = Modifier.padding(top = 12.dp).fillMaxWidth(), textAlign = TextAlign.Center)
        if (username.isBlank()) Text(stringResource(R.string.share_no_handle), fontFamily = ManropeFamily, fontSize = 12.sp, color = p.placeholder, modifier = Modifier.padding(top = 12.dp).fillMaxWidth(), textAlign = TextAlign.Center)
    }
}

/** Light-card labels: profile-social.css:487 and profile-labels.css, with wrapping for narrow/large-font cards. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShareProfileLabels(labels: List<ProfileShareLabel>) {
    if (labels.isEmpty()) return
    FlowRow(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        labels.forEach { label ->
            Text(label.text, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 9.sp,
                letterSpacing = .9.sp, color = Color(label.ink), modifier = Modifier
                    .semantics { contentDescription = "Etiqueta ${label.text}" }
                    .drawBehind {
                        val w = size.width; val h = size.height
                        val cut = Path().apply {
                            moveTo(w * .07f, 0f); lineTo(w, 0f); lineTo(w, h * .75f)
                            lineTo(w * .93f, h); lineTo(0f, h); lineTo(0f, h * .25f); close()
                        }
                        clipPath(cut) {
                            drawRect(Color(label.face))
                            drawRect(Color(label.shade), Offset(0f, h - 3.dp.toPx()), Size(w, 3.dp.toPx()))
                        }
                    }.padding(horizontal = 7.dp, vertical = 3.dp))
        }
    }
}

/** Static real miniatures, reusing the gallery drawing and shipped artwork without selection or drag controls. */
@Composable
private fun ShareProfileHighlights(details: ProfileShareDetails) {
    if (details.unavailableHighlights) {
        Text(stringResource(R.string.share_highlights_unavailable), fontFamily = ManropeFamily, fontSize = 12.sp,
            color = Color(0xFF51465D), textAlign = TextAlign.Center)
    }
    if (details.achievements.isNotEmpty()) {
        Row(Modifier.padding(vertical = 8.dp).semantics { contentDescription = "Conquistas destacadas" },
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
            details.achievements.forEach { entry ->
                val art = rememberAchievementArt(entry, full = false)
                Canvas(Modifier.size(56.dp).semantics { contentDescription = entry.name }) { drawAchievementPlate(entry, art) }
            }
        }
    }
    if (details.cards.isNotEmpty()) {
        Row(Modifier.padding(vertical = 12.dp).semantics { contentDescription = "Cartas destacadas" },
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
            details.cards.forEach { card ->
                ArcanaCardView(card, rememberArcanaArt(card, full = false), Modifier.width(56.dp), thumbnail = true)
            }
        }
    }
}

@Composable
private fun ShareProfileLevel(level: Int, modifier: Modifier) {
    Box(modifier.widthIn(min = 48.dp).height(42.dp).semantics { contentDescription = "Nível $level" }.drawBehind {
        drawPath(Path().apply {
            moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height * .72f)
            lineTo(size.width / 2, size.height); lineTo(0f, size.height * .72f); close()
        }, Color(0xFFFACC15))
    }, contentAlignment = Alignment.Center) {
        Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("NV", fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 8.8.sp, color = CardInk)
            Text(level.toString(), fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 18.sp, color = CardInk)
        }
    }
}

/** Diálogo do cartão: copiar usa a área de transferência e compartilhar abre o seletor do sistema (ACTION_SEND). */
@Composable
fun ProfileShareDialog(name: String, username: String, look: ProfileLook, onBack: () -> Unit, onDismiss: () -> Unit) =
    ProfileShareDialog(name, username, look, onBack, onDismiss, ProfileShareDetails.Empty)

@Composable
fun ProfileShareDialog(name: String, username: String, look: ProfileLook, onBack: () -> Unit, onDismiss: () -> Unit,
    details: ProfileShareDetails,
) {
    val context = LocalContext.current
    val link = remember(username) { ProfileShare.link(username) }
    var status by rememberSaveable { mutableStateOf<Int?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val title = stringResource(R.string.share_title, name)
    val tagline = stringResource(R.string.share_tagline)
    SocialDialog(stringResource(R.string.social_share_profile), stringResource(R.string.social_close), onDismiss) {
        ShareCardContent(
            name = name, username = username, look = look, link = link,
            details = details,
            status = status?.let { stringResource(it) },
            onBack = onBack,
            onCopy = { status = if (copyToClipboard(context, link)) R.string.share_copied else R.string.share_copy_failed },
            onShare = { if (!sendLink(context, title, ProfileShare.shareText(tagline, link))) status = R.string.share_send_failed },
            onDownload = {
                scope.launch {
                    val bitmap = try {
                        kotlinx.coroutines.withContext(Dispatchers.Default) { ShareCardPng.render(context, name, username, look, link, details = details) }
                    } catch (failure: Exception) {
                        if (failure is kotlinx.coroutines.CancellationException) throw failure
                        status = R.string.share_save_failed
                        return@launch
                    }
                    try {
                        status = if (saveCard(context, bitmap, "olena-perfil-${username.ifBlank { "cartao" }}.png")) R.string.share_saved else R.string.share_save_failed
                    } finally { bitmap.recycle() }
                }
            },
        )
    }
}

/** Salva o cartão como PNG em Imagens/OlenaStudy (Android 10 ou mais novo, sem pedir permissão). */
private suspend fun saveCard(context: Context, bitmap: android.graphics.Bitmap, fileName: String): Boolean =
    withContext(Dispatchers.IO) {
        try {
            if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) return@withContext false
            val values =
                android.content.ContentValues().apply {
                    put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/OlenaStudy")
                }
            val uri = context.contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext false
            context.contentResolver.openOutputStream(uri)?.use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } ?: return@withContext false
            true
        } catch (_: Exception) {
            false
        }
    }

private fun copyToClipboard(context: Context, text: String): Boolean =
    try {
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("OlenaStudy", text))
        true
    } catch (_: RuntimeException) {
        false
    }

private fun sendLink(context: Context, title: String, text: String): Boolean {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, title).putExtra(Intent.EXTRA_TEXT, text)
    return try {
        context.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
