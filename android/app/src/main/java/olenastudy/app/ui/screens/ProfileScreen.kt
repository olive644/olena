package olenastudy.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import olenastudy.app.R
import olenastudy.app.data.arcana.ArcanaCatalog
import olenastudy.app.domain.profile.SocialNetwork
import olenastudy.app.domain.profile.ProfileInfo
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.domain.profile.ProfileRules
import olenastudy.app.domain.profile.ProfileStreak
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.LocalHighlightSelections
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.paperDigitRes
import olenastudy.app.ui.components.paperPanel

/** Medidas do site em px CSS (390 de largura): 1 px do site vira 1 dp. Fonte: varredura do /perfil. */
private val ButtonShape = RoundedCornerShape(topStart = 5.dp, topEnd = 13.dp, bottomEnd = 6.dp, bottomStart = 11.dp)
private val InnerShape = RoundedCornerShape(topStart = 3.dp, topEnd = 11.dp, bottomEnd = 3.dp, bottomStart = 8.dp)

@Composable
fun ProfileScreen(
    themeMode: olenastudy.app.data.settings.ThemeMode,
    look: ProfileLook = ProfileLook(),
    onLookChange: (ProfileLook) -> Unit = {},
    onThemeModeChange: (olenastudy.app.data.settings.ThemeMode) -> Unit = {},
    info: ProfileInfo = ProfileInfo(),
    onInfoChange: (ProfileInfo) -> Unit = {},
    streaks: List<ProfileStreak> = emptyList(),
    achievementTotal: Int? = null,
    onOpenSettings: () -> Unit = {},
) {
    val scroll = rememberScrollState()
    val context = LocalContext.current
    val achievementCount = achievementTotal ?: remember(context) { olenastudy.app.data.achievements.AchievementTotals.total(context) }
    val arcanaTotal = remember(context) { ArcanaCatalog.load(context).size.takeIf { it > 0 } }
    val reduceMotion = LocalReduceMotion.current
    var avatarOpen by rememberSaveable { mutableStateOf(false) }
    var coverTab by rememberSaveable { mutableStateOf(false) }
    var editOpen by rememberSaveable { mutableStateOf(false) }
    var achievementsOpen by rememberSaveable { mutableStateOf(false) }
    var arcanaOpen by rememberSaveable { mutableStateOf(false) }
    var friendsOpen by rememberSaveable { mutableStateOf(false) }
    var shareOpen by rememberSaveable { mutableStateOf(false) }
    var connections by rememberSaveable { mutableStateOf<ConnectionKind?>(null) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > 600.dp
        val progress = profileCollapseProgress(scroll.value, scroll.maxValue, with(LocalDensity.current) { (if (wide) 462.dp else 168.dp).toPx() }, reduceMotion)
        val opaqueToolbar = scroll.value > with(LocalDensity.current) { 32.dp.toPx() }
        Column(Modifier.fillMaxSize().verticalScroll(scroll), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 960.dp).fillMaxWidth()) {
                CoverCard(look = look, info = info, streaks = streaks, onAvatar = { coverTab = false; avatarOpen = true }, onCover = { coverTab = true; avatarOpen = true }, onEdit = { editOpen = true }, onFriends = { friendsOpen = true }, onQr = { shareOpen = true }, onConnections = { connections = it })
                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 36.dp)) {
                    SectionHeader(title = stringResource(R.string.profile_achievements), titleWidth = 118.dp, arrowSize = 30.dp, arrowEnd = 6.dp, total = achievementCount, onClick = { achievementsOpen = true })
                    Row(Modifier.padding(top = 24.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        repeat(3) { AchievementSlot(Modifier.weight(1f).height(110.dp).profileAction { achievementsOpen = true }) }
                    }
                    Box(Modifier.height(54.dp))
                    SectionHeader(title = stringResource(R.string.profile_arcana), titleWidth = 71.dp, arrowSize = 32.dp, arrowEnd = 4.dp, total = arcanaTotal, onClick = { arcanaOpen = true })
                    Row(Modifier.padding(top = 16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(3) { CardSlot(Modifier.weight(1f).profileAction { arcanaOpen = true }) }
                    }
                    Box(Modifier.height(130.dp))
                }
            }
        }
        CompactProfileHeader(info, look, onOpenSettings, progress = progress, opaque = opaqueToolbar, showIdentity = !wide)
    }
    if (achievementsOpen) AchievementsScreen(onDismiss = { achievementsOpen = false })
    if (arcanaOpen) ArcanaScreen(onDismiss = { arcanaOpen = false })
    if (friendsOpen) FriendsDialog(onDismiss = { friendsOpen = false }, onOpenShare = { friendsOpen = false; shareOpen = true })
    connections?.let { kind ->
        ConnectionsDialog(initial = kind, onDismiss = { connections = null }, onBack = { connections = null; friendsOpen = true })
    }
    if (shareOpen) {
        ProfileShareDialog(
            name = info.name.ifBlank { stringResource(R.string.profile_title) },
            username = info.username,
            look = look,
            onBack = { shareOpen = false; friendsOpen = true },
            onDismiss = { shareOpen = false },
        )
    }
    if (editOpen) {
        ProfileEditDialog(
            current = info,
            onDismiss = { editOpen = false },
            onSave = { next ->
                editOpen = false
                onInfoChange(next)
            },
        )
    }
    if (avatarOpen) {
        ProfileAvatarDialog(
            current = look,
            startOnCovers = coverTab,
            onDismiss = { avatarOpen = false },
            onSave = { next ->
                avatarOpen = false
                onLookChange(next)
            },
        )
    }
}

/** Cartão do topo: capa, avatar, nome, nível, XP, amigos e contagens, com as posições do site. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CoverCard(
    look: ProfileLook,
    info: ProfileInfo,
    streaks: List<ProfileStreak>,
    onAvatar: () -> Unit,
    onCover: () -> Unit,
    onEdit: () -> Unit,
    onFriends: () -> Unit,
    onQr: () -> Unit,
    onConnections: (ConnectionKind) -> Unit,
) {
    val colors = OlenaTheme.colors
    val dark = colors.isDark
    val line = if (dark) Color(0xFF35313E) else Color(0xFFE6DDC9)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = maxWidth > 600.dp
        val coverHeight = if (wide) 260.dp else 168.dp
        val avatarSize = if (wide) 144.dp else 112.dp
        val portraitTop = if (wide) 174.dp else 116.dp
        val inset = if (wide) 32.dp else 16.dp
        Box(
            Modifier
                .fillMaxWidth()
                .paperPanel(
                    fill = if (dark) Color(0xFF201D26) else Color.White,
                    base = line,
                    facetLight = Color.Transparent,
                    facetDark = Color.Transparent,
                    border = line,
                    shape = RoundedCornerShape(0.dp),
                    radius = 0.dp,
                    facet = 0.dp,
                    shift = 5.dp,
                )
                .profileBackground(look.backgroundId, topDp = coverHeight.value),
        ) {
            Image(painterResource(coverArt(look.coverId)), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(coverHeight))
            Box(Modifier.align(Alignment.TopEnd).padding(top = coverHeight - 56.dp, end = 12.dp).size(44.dp).profileAction(onClick = onCover).semantics { contentDescription = "Escolher o header do perfil" }, contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.art_icon_pen), null, Modifier.size(30.dp))
            }
            Box(Modifier.offset(inset, portraitTop).size(avatarSize).profileAction(onClick = onAvatar)) {
                Image(
                    painterResource(avatarArt(look.avatarId)),
                    contentDescription = profileAvatarDescription(look.avatarId),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                )
                frameArt(look.frameId)?.let { Image(painterResource(it), null, Modifier.align(Alignment.Center).requiredSize(avatarSize * 1.24f)) }
            }
            LevelBadge(Modifier.offset(inset + avatarSize - 39.dp, portraitTop + avatarSize - 37.dp))
            Column(Modifier.fillMaxWidth().padding(start = inset, end = inset, top = if (wide) 328.dp else 236.dp)) {
                Row(Modifier.height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        info.name.ifBlank { stringResource(R.string.profile_title) },
                        fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 24.sp, color = colors.text, maxLines = 1,
                        modifier = Modifier.weight(1f, fill = false).padding(top = 4.dp),
                        overflow = TextOverflow.Ellipsis,
                    )
                    Box(Modifier.size(44.dp).profileAction(onClick = onEdit).semantics { contentDescription = "Editar perfil" }, contentAlignment = Alignment.Center) {
                        Image(painterResource(R.drawable.art_icon_pen), null, Modifier.size(30.dp))
                    }
                }
                if (info.username.isNotBlank() || info.pronouns.isNotBlank()) {
                    Text(
                        listOfNotNull(info.username.takeIf { it.isNotBlank() }?.let { "@$it" }, info.pronouns.takeIf { it.isNotBlank() }).joinToString("  "),
                        fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = colors.muted,
                    )
                }
                Row(Modifier.padding(top = 6.dp).fillMaxWidth().semantics(mergeDescendants = true) {
                    stateDescription = "Nível e experiência ainda indisponíveis"
                }, verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.art_profile_star), null, Modifier.size(18.dp))
                    Text("Nível ?", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 10.4.sp,
                        color = colors.text, modifier = Modifier.padding(start = 6.dp).weight(1f))
                    Text("? / ? XP", fontFamily = ManropeFamily, fontSize = 10.4.sp, color = colors.text)
                }
                Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(9.dp)
                    .clip(RoundedCornerShape(2.dp, 6.dp, 2.dp, 4.dp)).background(line)
                    .semantics { contentDescription = "Experiência indisponível" })
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SiteButton(Modifier.size(width = 150.dp, height = 44.dp), stringResource(R.string.profile_add_friend), onClick = onFriends) {
                        Row(Modifier.padding(start = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Image(painterResource(R.drawable.ic_profile_friend), null, Modifier.size(24.dp))
                            Text(stringResource(R.string.profile_add_friend), fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = colors.text, maxLines = 1)
                        }
                    }
                    SiteButton(Modifier.size(44.dp), stringResource(R.string.profile_qr), Alignment.Center, onClick = onQr) {
                        Image(painterResource(if (colors.isDark) R.drawable.art_icon_qr_dark else R.drawable.art_icon_qr), null, Modifier.size(26.dp))
                    }
                }
                FlowRow(Modifier.padding(top = 6.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CountChip(Modifier.size(width = 114.dp, height = 44.dp), R.drawable.ic_profile_followers, stringResource(R.string.profile_followers)) { onConnections(ConnectionKind.Followers) }
                    CountChip(Modifier.size(width = 104.dp, height = 44.dp), R.drawable.ic_profile_following, stringResource(R.string.profile_following)) { onConnections(ConnectionKind.Following) }
                    ProfileStreakBadges(streaks)
                }
                if (info.bio.isNotBlank()) {
                    Text(info.bio, fontFamily = ManropeFamily, fontSize = 13.6.sp, color = colors.text, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                }
                ProfileNetworks(info)
                Box(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
internal fun LevelBadge(modifier: Modifier) {
    Box(
        modifier = modifier
            .size(width = 48.dp, height = 42.dp)
            .semantics { contentDescription = "Nível indisponível" }
            .drawBehind {
                val w = size.width
                val h = size.height
                drawPath(
                    Path().apply { moveTo(0f, 0f); lineTo(w, 0f); lineTo(w, h * 0.72f); lineTo(w / 2, h); lineTo(0f, h * 0.72f); close() },
                    Color(0xFFFACC15),
                )
            },
    ) {
        Text("NV", fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 8.8.sp, color = Color(0xFF292432), modifier = Modifier.offset(8.dp, 11.dp))
        Text("?", fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 18.sp,
            color = Color(0xFF292432), modifier = Modifier.offset(24.dp, 9.dp))
    }
}

/** Botão secundário do site: fundo claro em relevo, base de 4 dp e faceta no canto. */
@Composable
private fun SiteButton(modifier: Modifier, description: String, align: Alignment = Alignment.CenterStart, onClick: () -> Unit = {}, content: @Composable BoxScope.() -> Unit) {
    val dark = OlenaTheme.colors.isDark
    val line = if (dark) Color(0xFF35313E) else Color(0xFFE6DDC9)
    Box(
        modifier = modifier
            .semantics { contentDescription = description }
            .paperPanel(
                fill = if (dark) Color(0xFF201D26) else Color.White,
                base = line,
                facetLight = if (dark) Color(0xFF262230) else Color(0xFFFBF2E2),
                facetDark = Color.Transparent,
                border = line,
                shape = ButtonShape,
                radius = 13.dp,
                facet = 14.dp,
                shift = 4.dp,
            )
            .profileAction(onClick = onClick),
        contentAlignment = align,
        content = content,
    )
}

/** Gengrenagem (Configurações): peça creme com base de 3 dp, igual ao botão do cabeçalho do site. */
@Composable
private fun SiteTile(onClick: () -> Unit, description: String, modifier: Modifier, shift: Dp, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = modifier
            .semantics { contentDescription = description }
            .paperPanel(
                fill = Color(0xFFFFF9EF),
                base = Color(0xFFC8BAA4),
                facetLight = Color(0xFFE9DDC6),
                facetDark = Color.Transparent,
                border = Color(0xFFD7CBB7),
                shape = ButtonShape,
                radius = 13.dp,
                facet = 16.dp,
                shift = shift,
            )
            .profileAction(onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
private fun CountChip(modifier: Modifier, icon: Int, label: String, onClick: () -> Unit = {}) {
    val colors = OlenaTheme.colors
    Row(
        modifier.clip(ButtonShape).background(if (colors.isDark) Color(0xFF262230) else Color(0xFFFBF2E2)).profileAction(onClick = onClick).padding(start = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Image(painterResource(icon), null, Modifier.size(20.dp))
        Text(label, fontFamily = ManropeFamily, fontSize = 11.2.sp, color = colors.text, maxLines = 1)
    }
}

@Composable
private fun SectionHeader(title: String, titleWidth: Dp, arrowSize: Dp, arrowEnd: Dp, total: Int? = null, onClick: () -> Unit = {}) {
    val colors = OlenaTheme.colors
    Row(Modifier.fillMaxWidth().height(44.dp).profileAction(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 18.4.sp, color = colors.text, maxLines = 1, modifier = Modifier.width(titleWidth))
        Row(Modifier.padding(start = 8.dp).semantics(mergeDescendants = true) {
            contentDescription = "Quantidade adquirida indisponível. " +
                (total?.let { "Total do catálogo: $it" } ?: "Total do catálogo indisponível")
        }, verticalAlignment = Alignment.CenterVertically) {
            Text("? / ", fontFamily = ManropeFamily, fontSize = 14.sp, color = colors.muted)
            if (total == null) Text("?", fontFamily = ManropeFamily, fontSize = 14.sp, color = colors.muted)
            else total.toString().forEach { digit ->
                Image(painterResource(paperDigitRes(digit.digitToInt(), colors.isDark)), null, Modifier.size(10.dp, 18.dp))
            }
        }
        Box(Modifier.weight(1f))
        Image(painterResource(R.drawable.ic_paper_arrow), null, Modifier.padding(end = arrowEnd).size(arrowSize))
    }
}

/** Vaga de conquista vazia: fundo creme, borda e um "+", como no site. */
@Composable
private fun AchievementSlot(modifier: Modifier) {
    val label = stringResource(R.string.profile_achievements)
    val colors = OlenaTheme.colors
    val dark = colors.isDark
    val line = if (dark) Color(0xFF35313E) else Color(0xFFE6DDC9)
    Box(
        modifier
            .semantics { contentDescription = label }
            .clip(ButtonShape)
            .background(if (dark) Color(0xFF262230) else Color(0xFFFBF2E2))
            .drawBehind {
                val cut = 34.dp.toPx()
                drawPath(Path().apply { moveTo(0f, 0f); lineTo(cut, 0f); lineTo(0f, cut); close() }, line.copy(alpha = 0.35f))
                drawRoundRect(color = line, cornerRadius = CornerRadius(11.dp.toPx()), style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))))
            },
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(if (dark) R.drawable.art_profile_plus_dark else R.drawable.art_profile_plus), null, Modifier.size(31.dp))
    }
}

/** Vaga de carta responsiva: proporção original 348/598 e limite móvel de 110 dp. */
@Composable
private fun CardSlot(modifier: Modifier) {
    val colors = OlenaTheme.colors
    val dark = colors.isDark
    val line = if (dark) Color(0xFF35313E) else Color(0xFFE6DDC9)
    val label = stringResource(R.string.profile_arcana)
    Column(modifier.semantics { contentDescription = label }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .padding(top = 4.dp)
                .widthIn(max = 110.dp).fillMaxWidth().aspectRatio(348f / 598f)
                .clip(InnerShape)
                .background(if (dark) Color(0xFF262230) else Color(0xFFFBF2E2))
                .drawBehind { drawRoundRect(color = line, cornerRadius = CornerRadius(10.dp.toPx()), style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f)))) },
        ) {
            Image(painterResource(if (dark) R.drawable.art_profile_plus_card_dark else R.drawable.art_profile_plus_card), null, Modifier.fillMaxSize())
        }
        Text(
            stringResource(R.string.profile_favorite),
            fontFamily = ManropeFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.52.sp,
            color = colors.text,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/** Sem placas automáticas quando o realce está desligado; foco permanece no conteúdo. */
internal fun Modifier.profileAction(enabled: Boolean = true, role: Role = Role.Button, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val highlights = LocalHighlightSelections.current
    val indication = if (highlights) androidx.compose.foundation.LocalIndication.current else null
    graphicsLayer { alpha = if (focused && !highlights) 0.8f else 1f }
        .clickable(enabled = enabled, interactionSource = source, indication = indication, role = role, onClick = onClick)
}

/** Mesmo progresso da web: distância / min(intervalo, rolagem disponível). */
internal fun profileCollapseProgress(distancePx: Int, maxScrollPx: Int, rangePx: Float, reduceMotion: Boolean): Float {
    val range = minOf(rangePx, maxScrollPx.toFloat()).coerceAtLeast(1f)
    val progress = (distancePx / range).coerceIn(0f, 1f)
    return if (reduceMotion) if (progress > 0.5f) 1f else 0f else progress
}

/** Toolbar fixa móvel: settings permanece, identidade segue alpha/scale/translate da web. */
@Composable
internal fun CompactProfileHeader(
    info: ProfileInfo,
    look: ProfileLook,
    onSettings: () -> Unit,
    progress: Float = 1f,
    opaque: Boolean = true,
    showIdentity: Boolean = true,
) {
    val colors = OlenaTheme.colors
    val density = LocalDensity.current
    Box(Modifier.fillMaxWidth().height(if (showIdentity) 64.dp else 72.dp)
        .background(if (opaque) colors.surface else Color.Transparent)) {
        if (showIdentity && progress > 0f) {
            Row(Modifier.padding(start = 56.dp, end = 64.dp, top = 10.dp)
                .graphicsLayer {
                    alpha = progress
                    translationY = with(density) { (8.dp * (1f - progress)).toPx() }
                }, verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Image(painterResource(avatarArt(look.avatarId)), null,
                    Modifier.size(40.dp).graphicsLayer { scaleX = 0.85f + 0.15f * progress; scaleY = scaleX },
                    contentScale = ContentScale.Fit)
                Column(Modifier.weight(1f)) {
                    Text(info.name.ifBlank { stringResource(R.string.profile_title) }, fontFamily = ManropeFamily,
                        fontWeight = FontWeight.Bold, fontSize = 14.4.sp, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (info.username.isNotBlank() || info.pronouns.isNotBlank()) {
                        Text(listOfNotNull(info.username.takeIf { it.isNotBlank() }?.let { "@$it" },
                            info.pronouns.takeIf { it.isNotBlank() }).joinToString("  "), fontFamily = ManropeFamily,
                            fontSize = 10.4.sp, color = colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        SiteTile(onClick = onSettings, description = stringResource(R.string.profile_settings),
            modifier = Modifier.align(Alignment.TopEnd).padding(top = if (showIdentity) 8.dp else 10.dp, end = 8.dp).size(44.dp), shift = 0.dp) {
            Image(painterResource(R.drawable.art_icon_settings), null, Modifier.size(22.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileNetworks(info: ProfileInfo, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    val links = info.socialLinks.mapNotNull { ProfileRules.recognizeSocialLink(it) }
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        links.forEach { link ->
            val icon = when (link.network) {
                SocialNetwork.instagram -> R.drawable.art_profile_network_instagram
                SocialNetwork.facebook -> R.drawable.art_profile_network_facebook
                SocialNetwork.linkedin -> R.drawable.art_profile_network_linkedin
                SocialNetwork.github -> R.drawable.art_profile_network_github
                SocialNetwork.tiktok -> R.drawable.art_profile_network_tiktok
            }
            Box(Modifier.size(44.dp).profileAction { uriHandler.openUri(link.url) }
                .semantics { contentDescription = link.network.label }, contentAlignment = Alignment.Center) {
                Image(painterResource(icon), null, Modifier.size(32.dp))
            }
        }
    }
}
