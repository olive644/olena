package olenastudy.app.ui.screens

import androidx.compose.foundation.layout.wrapContentSize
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.Canvas
import olenastudy.app.data.achievements.PracticeSubject
import olenastudy.app.data.achievements.PracticeCrests
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.heading
import olenastudy.app.ui.components.GlyphColors
import olenastudy.app.ui.components.drawPaperText
import olenastudy.app.ui.components.paperTextWidth
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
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
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import olenastudy.app.R
import olenastudy.app.data.arcana.ArcanaCatalog
import olenastudy.app.domain.profile.AvatarFraming
import olenastudy.app.domain.profile.ProfileGap
import olenastudy.app.domain.profile.gaps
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
    arcanaCollection: olenastudy.app.data.arcana.ArcanaCollection = olenastudy.app.data.arcana.ArcanaCollection.Empty,
    achievementCollection: olenastudy.app.data.achievements.AchievementCollection = olenastudy.app.data.achievements.AchievementCollection.Empty,
    onArcanaFavoritesChange: ((List<String>) -> Unit)? = null,
    scrollState: ScrollState = rememberScrollState(),
    onAchievementFavoritesChange: ((List<String>) -> Unit)? = null,
) {
    val scroll = scrollState
    val context = LocalContext.current
    val achievementCount = achievementTotal ?: remember(context) { olenastudy.app.data.achievements.AchievementTotals.total(context) }
    val arcanaTotal = remember(context) { ArcanaCatalog.load(context).size.takeIf { it > 0 } }
    val reduceMotion = LocalReduceMotion.current
    val account = rememberAccountCollections()
    val favorites = rememberAccountFavorites()
    val arcanaFavoritesChange = onArcanaFavoritesChange ?: favorites.callbacks?.cards
    val achievementFavoritesChange = onAchievementFavoritesChange ?: favorites.callbacks?.achievements
    // Esperas de leitura não viram texto: o módulo inteiro mostra o loading universal (HelenaLoading) até a conta chegar.
    // Falhas reais (sem conexão, tempo esgotado) continuam como aviso, com o botão de tentar de novo.
    val loadingTexts = setOf(stringResource(R.string.profile_account_loading), "Carregando sequências…")
    val streakRaw = accountStreakNotice()
    val identityRaw = accountIdentityNotice()
    val favoritesRaw = favorites.notice
    // Só a primeira leitura da conta cobre o Perfil. Sequências (histórico inteiro, a parte mais pesada) e a releitura
    // dos favoritos terminam depois, com a tela já visível.
    val moduleLoading = identityRaw in loadingTexts
    val streakNotice = streakRaw?.takeIf { it !in loadingTexts }
    val identityNotice = identityRaw?.takeIf { it !in loadingTexts }
    val identityActions = LocalIdentityActions.current
    val confirmedUsername = rememberConfirmedAccountUsername()
    val labels = confirmedUsername?.let(ProfileShareLabel::forAccountUsername).orEmpty()
    val effectiveArcana = if (account.arcanaKnown) account.arcana else arcanaCollection
    val effectiveAchievements = if (account.achievementsPublished) account.achievements else achievementCollection
    var avatarOpen by rememberSaveable { mutableStateOf(false) }
    var coverTab by rememberSaveable { mutableStateOf(false) }
    var editOpen by rememberSaveable { mutableStateOf(false) }
    var editAt by rememberSaveable { mutableStateOf<ProfileGap?>(null) }
    val profileRead = rememberAccountProfileRead()
    val gaps = if (profileRead) info.gaps() else emptyList()
    val openGap: (ProfileGap) -> Unit = { editAt = it; editOpen = true }
    var achievementsOpen by rememberSaveable { mutableStateOf(false) }
    // Brasão da matéria mais praticada, das conquistas de rodadas de matemática e de inglês.
    val practiceCatalog = remember(context) { olenastudy.app.data.achievements.AchievementTotals.load(context)?.achievements.orEmpty() }
    val practice = remember(practiceCatalog, effectiveAchievements) { PracticeCrests.pick(practiceCatalog, effectiveAchievements) }
    val practiceXp = rememberPracticeXp()
    // Ícone da matéria com mais XP; antes do XP chegar (ou sem conta), a de mais rodadas nas conquistas.
    val practiceSubject = (practiceXp as? PracticeXpState.Ready)?.entries?.firstOrNull { it.xp > 0 || it.rounds > 0 }?.subject ?: practice?.subject
    var practicesOpen by rememberSaveable { mutableStateOf(false) }
    var arcanaOpen by rememberSaveable { mutableStateOf(false) }
    var selectedArcana by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedAchievement by rememberSaveable { mutableStateOf<String?>(null) }
    var friendsOpen by rememberSaveable { mutableStateOf(false) }
    var shareOpen by rememberSaveable { mutableStateOf(false) }
    var connections by rememberSaveable { mutableStateOf<ConnectionKind?>(null) }
    BoxWithConstraints(Modifier.fillMaxSize().profilePageCanvas()) {
        val profileWidth = maxWidth
        val wide = profileWidth > 600.dp
        val statusInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        var statusCoverHeight by remember { mutableStateOf(ProfileCoverEstimate + statusInset) }
        val progress = profileCollapseProgress(scroll.value, scroll.maxValue, with(LocalDensity.current) { (if (wide) 462.dp else ProfileMobileCollapseRange).toPx() }, reduceMotion)
        val opaqueToolbar = scroll.value > with(LocalDensity.current) { 32.dp.toPx() }
        val coverDark = profileCoverHasDarkStatus(look.coverId, profileWidth,
            if (wide) 260.dp * (1f - progress) + statusInset else statusCoverHeight, statusInset,
            OlenaTheme.colors.surface, opacity = if (wide) 1f - progress else 1f)
        olenastudy.app.ui.onboarding.PaperSystemBars(
            dark = if (!wide && opaqueToolbar) OlenaTheme.colors.isDark else coverDark,
            navigationDark = OlenaTheme.colors.isDark,
        )
        Column(Modifier.fillMaxSize().verticalScroll(scroll), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.fillMaxWidth()) {
                if (wide) {
                    // CSS: chrome sticky de 136/88px seguido do spacer original de 462px.
                    Box(Modifier.height(((if (profileWidth <= 1050.dp) 136 else 88) + 462).dp + statusInset))
                } else {
                    CoverCard(look = look, info = info, streaks = streaks, onAvatar = { coverTab = false; avatarOpen = true }, onCover = { coverTab = true; avatarOpen = true }, onEdit = { editOpen = true }, onFriends = { friendsOpen = true }, onQr = { shareOpen = true }, onConnections = { connections = it },
                        practiceSubject = practiceSubject, onPractice = { practicesOpen = true },
                        statusInset = statusInset, onCoverHeight = { statusCoverHeight = it }, gaps = gaps, onGap = openGap)
                }
                Column(Modifier.fillMaxWidth()) {
                    if (wide) {
                        ProfileBio(info.bio, Modifier.padding(horizontal = 32.dp, vertical = 8.dp))
                        ProfileGapBubbles(gaps, openGap, Modifier.padding(horizontal = 32.dp, vertical = 8.dp))
                    }
                    favoritesRaw?.takeIf { it !in loadingTexts }?.let { notice ->
                        ProfileSyncNotice(notice, favorites.actionLabel, favorites.retry)
                    }
                    streakNotice?.let { SocialAlert(it) }
                    identityNotice?.let { notice ->
                        ProfileSyncNotice(notice, stringResource(R.string.profile_account_retry), identityActions?.let { { it.retry() } })
                    }
                    ProfileHighlights(
                        effectiveAchievements, effectiveArcana, achievementCount,
                        account.achievements.earnedIds.size.takeIf { account.achievementsPublished },
                        arcanaTotal, account.arcana.ownedCount.takeIf { account.arcanaKnown },
                        onOpenAchievements = { achievementsOpen = true },
                        onInspectAchievement = { selectedAchievement = it; achievementsOpen = true },
                        achievementFavoritesChange = achievementFavoritesChange,
                        onOpenArcana = { arcanaOpen = true },
                        onInspectArcana = { selectedArcana = it; arcanaOpen = true },
                        arcanaFavoritesChange = arcanaFavoritesChange,
                    )
                }
            }
        }
        if (wide) {
            WideProfileCover(look, info, streaks, progress,
                onAvatar = { coverTab = false; avatarOpen = true }, onCover = { coverTab = true; avatarOpen = true },
                onEdit = { editOpen = true }, onFriends = { friendsOpen = true }, onQr = { shareOpen = true },
                onConnections = { connections = it }, statusInset = statusInset)
        }
        if (moduleLoading) {
            Box(Modifier.fillMaxSize().background(OlenaTheme.colors.page), contentAlignment = Alignment.Center) { olenastudy.app.ui.components.HelenaLoading() }
        }
        CompactProfileHeader(info, look, onOpenSettings, progress = progress, opaque = opaqueToolbar && !wide, showIdentity = !wide, labels = labels, statusInset = statusInset)
    }
    if (practicesOpen) PracticesScreen(onDismiss = { practicesOpen = false }, name = info.name.ifBlank { stringResource(R.string.profile_title) }, username = confirmedUsername ?: info.username, look = look, state = practiceXp)
    if (achievementsOpen) AchievementsScreen(onDismiss = { achievementsOpen = false; selectedAchievement = null }, collection = effectiveAchievements, onFavoritesChange = achievementFavoritesChange, initialSelected = selectedAchievement, ownerName = info.name)
    if (arcanaOpen) ArcanaScreen(onDismiss = { arcanaOpen = false; selectedArcana = null }, collection = effectiveArcana, onFavoritesChange = arcanaFavoritesChange, initialSelected = selectedArcana, ownerName = info.name)
    if (friendsOpen) AccountFriendsDialog(onDismiss = { friendsOpen = false }, onOpenShare = { friendsOpen = false; shareOpen = true }, ownAvatarId = look.avatarId)
    connections?.let { kind ->
        AccountConnectionsDialog(initial = kind, onDismiss = { connections = null }, onBack = { connections = null; friendsOpen = true }, onOpenShare = { connections = null; shareOpen = true }, ownAvatarId = look.avatarId)
    }
    // Ninguém compartilha um cartão sem nome: antes o app pede o nome.
    LaunchedEffect(shareOpen) { if (shareOpen && ProfileRules.needsName(info.name)) { shareOpen = false; editOpen = true } }
    if (shareOpen && !ProfileRules.needsName(info.name)) {
        val shareDetails = ProfileShareDetails(
            labels = confirmedUsername?.let(ProfileShareLabel::forAccountUsername).orEmpty(),
            level = rememberXpDisplay().level,
        )
        ProfileShareDialog(
            name = info.name,
            username = confirmedUsername ?: info.username,
            look = look,
            details = shareDetails,
            onBack = { shareOpen = false; friendsOpen = true },
            onDismiss = { shareOpen = false },
        )
    }
    if (editOpen) {
        ProfileEditDialog(
            current = info,
            onDismiss = { editOpen = false; editAt = null },
            authenticated = profileRead,
            focus = editAt,
            onSave = { next ->
                editOpen = false
                editAt = null
                onInfoChange(next)
            },
        )
    }
    if (avatarOpen) {
        val context = androidx.compose.ui.platform.LocalContext.current
        val englishRevision by olenastudy.app.data.math.MathLocalStore.rewardsRevision.collectAsState()
        val englishCosmeticGoals = remember(englishRevision) { olenastudy.app.domain.english.EnglishCosmeticGoals.fromDevice(context) }
        ProfileAvatarDialog(
            current = look,
            earned = effectiveAchievements.earnedIds + englishCosmeticGoals,
            startOnCovers = coverTab,
            onDismiss = { avatarOpen = false },
            onSave = { next ->
                avatarOpen = false
                onLookChange(next)
            },
        )
    }
}

/** Keep the real error and its action together; no orphan retry text under the sticky identity. */
@Composable
internal fun Modifier.profilePageCanvas(): Modifier = background(OlenaTheme.colors.page)

@Composable
internal fun ProfileSyncNotice(message: String, actionLabel: String?, onRetry: (() -> Unit)?) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        SocialAlert(message)
        if (onRetry != null && !actionLabel.isNullOrBlank()) {
            SocialButton(onClick = onRetry, modifier = Modifier.padding(top = 8.dp).heightIn(min = 44.dp)) {
                ButtonLabel(actionLabel)
            }
        }
    }
}


/** Real profile wrappers; collection Rows keep their own art sizing and account callbacks. */
@Composable
internal fun ProfileHighlights(
    effectiveAchievements: olenastudy.app.data.achievements.AchievementCollection,
    effectiveArcana: olenastudy.app.data.arcana.ArcanaCollection,
    achievementCount: Int?, achievementOwned: Int?, arcanaTotal: Int?, arcanaOwned: Int?,
    onOpenAchievements: () -> Unit, onInspectAchievement: (String) -> Unit,
    achievementFavoritesChange: ((List<String>) -> Unit)? = null,
    onOpenArcana: () -> Unit, onInspectArcana: (String) -> Unit,
    arcanaFavoritesChange: ((List<String>) -> Unit)? = null,
) {
    Box(Modifier.fillMaxWidth().padding(top = 36.dp)) {
        Image(painterResource(R.drawable.art_profile_page_star), null,
            Modifier.offset(x = 58.dp, y = 120.dp).size(90.dp), alpha = if (OlenaTheme.colors.isDark) .12f else .48f)
        Column {
        SectionHeader(title = stringResource(R.string.profile_achievements), arrowSize = 30.dp, arrowEnd = 6.dp, total = achievementCount, owned = achievementOwned, onClick = onOpenAchievements)
        AchievementHighlightsRow(effectiveAchievements, onInspect = onInspectAchievement, modifier = Modifier.padding(top = 20.dp), onFavoritesChange = achievementFavoritesChange, onChooseEmpty = onOpenAchievements)
        Box(Modifier.height(54.dp))
        SectionHeader(title = stringResource(R.string.profile_arcana), arrowSize = 32.dp, arrowEnd = 4.dp, total = arcanaTotal, owned = arcanaOwned, onClick = onOpenArcana)
        ArcanaHighlightsRow(effectiveArcana, onInspect = onInspectArcana, modifier = Modifier.padding(top = 16.dp), onFavoritesChange = arcanaFavoritesChange, onChooseEmpty = onOpenArcana)
        Box(Modifier.height(118.dp))
        }
    }
}

/** Cartão do topo: capa, avatar, nome, nível, XP, amigos e contagens, com as posições do site. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CoverCard(
    look: ProfileLook,
    info: ProfileInfo,
    streaks: List<ProfileStreak>,
    onAvatar: () -> Unit,
    onCover: () -> Unit,
    onEdit: () -> Unit,
    onFriends: () -> Unit,
    onQr: () -> Unit,
    onConnections: (ConnectionKind) -> Unit,
    xp: XpDisplay = rememberXpDisplay(),
    labels: List<ProfileShareLabel> = rememberConfirmedAccountUsername()?.let(ProfileShareLabel::forAccountUsername).orEmpty(),
    practiceSubject: PracticeSubject? = null,
    onPractice: () -> Unit = {},
    statusInset: Dp = 0.dp,
    onCoverHeight: (Dp) -> Unit = {},
    gaps: List<ProfileGap> = emptyList(),
    onGap: (ProfileGap) -> Unit = {},
) {
    val colors = OlenaTheme.colors
    val dark = colors.isDark
    val line = if (dark) Color(0xFF35313E) else Color(0xFFE6DDC9)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val profileWidth = maxWidth
        val wide = profileWidth > 600.dp
        // Caixa na proporção do busto (296 x 382): numa caixa quadrada ele vazaria para cima e para baixo.
        val avatarHeight = if (wide) 190.dp else 150.dp
        val avatarWidth = avatarHeight * (296f / 382f)
        val inset = if (wide) 32.dp else 16.dp
        // A capa cresce com o nome em letras de papel e o personagem, que termina na borda de baixo dela;
        // o @ e as etiquetas vêm logo depois.
        val density = LocalDensity.current
        var coverPx by remember { mutableIntStateOf(0) }
        val coverHeight = if (coverPx > 0) with(density) { coverPx.toDp() } else if (wide) 260.dp else ProfileCoverEstimate
        Box(
            Modifier
                .fillMaxWidth()
                .paperPanel(
                    fill = if (dark) Color(0xFF201D26) else Color.White,
                    base = line,
                    facetLight = Color.Transparent,
                    facetDark = Color.Transparent,
                    border = if (statusInset > 0.dp) Color.Transparent else line,
                    shape = RoundedCornerShape(0.dp),
                    radius = 0.dp,
                    facet = 0.dp,
                    shift = 5.dp,
                ),
        ) {
          Column(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().testTag("profile-cover").onSizeChanged {
                coverPx = it.height; onCoverHeight(with(density) { it.height.toDp() })
            }) {
                Image(painterResource(coverArt(look.coverId)), null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                Column(
                    Modifier.fillMaxWidth().padding(top = statusInset + if (wide) 28.dp else 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Nome em maiúsculas com as letras de papel do site. A faixa deixa livres os cantos de cima
                    // (engrenagem); o lápis de editar fica na linha do @, logo abaixo da capa.
                    Row(Modifier.fillMaxWidth().padding(horizontal = 84.dp).heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center) {
                        ProfileNameLettering(info.name.ifBlank { stringResource(R.string.profile_title) },
                            Modifier.weight(1f, fill = false).testTag("profile-name"), maxLetterHeight = 34.dp)
                    }
                    // O personagem sobe da borda de baixo da capa, no centro.
                    Box(Modifier.padding(top = 6.dp).size(avatarWidth, avatarHeight)) {
                        Box(Modifier.fillMaxSize().testTag("profile-avatar").profileAction(onClick = onAvatar)) {
                            OwnAvatarImage(look.avatarId, Modifier.fillMaxSize(), profileAvatarDescription(look.avatarId), AvatarFraming.Bust)
                        }
                        LevelBadge(Modifier.offset(avatarWidth - 30.dp, avatarHeight - 60.dp), xp)
                        // A sequência é a fala do personagem, do lado esquerdo da cabeça.
                        ProfileStreakBubble(streaks, Modifier.align(Alignment.TopStart).wrapContentSize(Alignment.TopStart, unbounded = true)
                            .offset((-62).dp, (-4).dp))
                    }
                }
                // Lápis da personalização geral (personagem e header) no canto direito de baixo da capa.
                Box(Modifier.align(Alignment.BottomEnd).padding(end = 6.dp, bottom = 4.dp).size(44.dp).testTag("profile-cover-edit").profileAction(onClick = onCover)
                    .semantics { contentDescription = "Escolher o header do perfil" }, contentAlignment = Alignment.Center) {
                    Image(painterResource(R.drawable.art_icon_pen), null, Modifier.size(24.dp))
                }
            }
            Column(Modifier.fillMaxWidth().padding(start = inset, end = inset, top = 8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    // Espaço do tamanho do lápis do outro lado, para o @ continuar no centro da tela.
                    Box(Modifier.size(40.dp))
                    // Pronomes colados embaixo do @, menores que ele.
                    Column(Modifier.weight(1f, fill = false), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (info.username.isNotBlank()) {
                            Text("@${info.username}", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = colors.text,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("profile-username"))
                        }
                        if (info.pronouns.isNotBlank()) {
                            Text(info.pronouns, fontFamily = ManropeFamily, fontSize = 11.sp, lineHeight = 14.sp, color = colors.muted,
                                textAlign = TextAlign.Center, modifier = Modifier.testTag("profile-pronouns"))
                        }
                    }
                    Box(Modifier.size(40.dp).testTag("profile-edit").profileAction(onClick = onEdit).semantics { contentDescription = "Editar perfil" },
                        contentAlignment = Alignment.Center) {
                        Image(painterResource(R.drawable.art_icon_pen), null, Modifier.size(20.dp))
                    }
                }
                ProfileBio(info.bio, Modifier.padding(top = 6.dp))
                ProfileGapBubbles(gaps, onGap, Modifier.padding(top = 2.dp))
                FlowRow(Modifier.fillMaxWidth().padding(top = 6.dp).testTag("profile-tags"), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    ProfileAccountLabels(labels)
                }
                Row(Modifier.padding(top = 6.dp).fillMaxWidth().semantics(mergeDescendants = true) {
                    stateDescription = xp.description
                }, verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.ic_profile_xp_star), null, Modifier.size(18.dp))
                    Text(xp.levelLabel, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 10.4.sp,
                        color = colors.text, modifier = Modifier.padding(start = 4.dp).weight(1f))
                    Text(xp.xpLabel, fontFamily = ManropeFamily, fontSize = 10.4.sp, color = colors.text)
                }
                Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(9.dp)
                    .clip(RoundedCornerShape(2.dp, 6.dp, 2.dp, 4.dp)).background(line).xpFill(xp)
                    .semantics { contentDescription = if (xp.fraction == null) "Experiência indisponível" else xp.description })
                // Adicionar amigo ocupa a linha e o QR fecha a reta à direita, alinhado às contagens de baixo.
                Row(Modifier.padding(top = 6.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SiteButton(Modifier.weight(1f).height(44.dp).testTag("profile-add-friend"), stringResource(R.string.profile_add_friend), onClick = onFriends) {
                        Row(Modifier.padding(start = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Image(painterResource(R.drawable.ic_profile_friend), null, Modifier.size(24.dp))
                            Text(stringResource(R.string.profile_add_friend), fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = colors.text, maxLines = 1)
                        }
                    }
                    SiteButton(Modifier.size(44.dp).testTag("profile-qr"), stringResource(R.string.profile_qr), Alignment.Center, onClick = onQr) {
                        Image(painterResource(if (colors.isDark) R.drawable.art_icon_qr_dark else R.drawable.art_icon_qr), null, Modifier.size(26.dp))
                    }
                }
                // Práticas, Seguidores e Seguindo dividem a mesma linha.
                Row(Modifier.padding(top = 6.dp).fillMaxWidth().testTag("profile-counts"), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PracticeChip(practiceSubject, Modifier.weight(1f).height(44.dp).testTag("profile-practice"), onClick = onPractice)
                    CountChip(Modifier.weight(1f).height(44.dp), R.drawable.ic_profile_followers, connectionLabel(ConnectionKind.Followers)) { onConnections(ConnectionKind.Followers) }
                    CountChip(Modifier.weight(1f).height(44.dp), R.drawable.ic_profile_following, connectionLabel(ConnectionKind.Following)) { onConnections(ConnectionKind.Following) }
                }
                Box(Modifier.height(20.dp))
            }
          }
        }
    }
}

/** A bio, no centro, logo abaixo dos pronomes. */
@Composable
internal fun ProfileBio(bio: String, modifier: Modifier = Modifier) {
    if (bio.isBlank()) return
    Text(bio, modifier.fillMaxWidth().testTag("profile-bio"), fontFamily = ManropeFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp,
        color = OlenaTheme.colors.text, textAlign = TextAlign.Center)
}

/** Altura da capa móvel antes da primeira medição: 18 + 44 + 6 + 150. */
internal val ProfileCoverEstimate = 218.dp

/** Letras de papel do site sobre a capa: face creme e sombra de tinta, encolhendo para caber nomes longos. */
private val CoverLettering = GlyphColors(Color(0xFFFFF9EF), Color(0xFF17151C))

/**
 * Nome do perfil em maiúsculas com o alfabeto de papel do site (`drawPaperText`, o mesmo dos títulos dos Arcanos).
 * O alfabeto só tem letras: números e símbolos ficam como espaço; o nome inteiro segue no texto acessível.
 */
@Composable
internal fun ProfileNameLettering(name: String, modifier: Modifier = Modifier, maxLetterHeight: Dp = 44.dp, heading: Boolean = true,
    colors: GlyphColors = CoverLettering) {
    BoxWithConstraints(modifier.semantics { contentDescription = name; if (heading) heading() }) {
        val density = LocalDensity.current
        val unitWidth = paperTextWidth(name, 1f, .3f).coerceAtLeast(.01f)
        val svgHeight = minOf(with(density) { maxLetterHeight.toPx() }, with(density) { maxWidth.toPx() } / unitWidth)
        // As letras ocupam de 23 a 112 da caixa de 122 do SVG; a tela recorta de 18 a 116, com a sombra.
        Canvas(Modifier.size(with(density) { (unitWidth * svgHeight).toDp() }, with(density) { (svgHeight * 98f / 122f).toDp() })) {
            drawPaperText(name, size.width / 2f, -svgHeight * 18f / 122f, svgHeight, svgHeight * .3f, colors)
        }
    }
}

/** Rolagem em que a identidade da capa some sob a barra e a da barra termina de aparecer. */
internal val ProfileMobileCollapseRange = 170.dp

@Composable
internal fun LevelBadge(modifier: Modifier, xp: XpDisplay = rememberXpDisplay()) {
    ProfileLevelBadge(modifier, xp)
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
internal fun CountChip(modifier: Modifier, icon: Int, label: String, onClick: () -> Unit = {}) {
    val colors = OlenaTheme.colors
    Row(
        modifier.clip(ButtonShape).background(if (colors.isDark) Color(0xFF262230) else Color(0xFFFBF2E2)).profileAction(onClick = onClick).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Image(painterResource(icon), null, Modifier.size(18.dp))
        Text(label, fontFamily = ManropeFamily, fontSize = 10.4.sp, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * "Praticando": o ícone de tópico (o mesmo da aba em Conquistas) da matéria com mais XP, ou com mais rodadas enquanto o
 * XP da conta não chega. Abre a tela Práticas.
 */
@Composable
internal fun PracticeChip(subject: PracticeSubject?, modifier: Modifier, opens: String = "Abrir Práticas", onClick: () -> Unit) {
    val colors = OlenaTheme.colors
    val description = subject?.let { "Praticando. Mais praticada: ${it.label}. $opens" } ?: "Praticando. $opens"
    Row(
        modifier.clip(ButtonShape).background(if (colors.isDark) Color(0xFF262230) else Color(0xFFFBF2E2))
            .profileAction(onClick = onClick).semantics(mergeDescendants = true) { contentDescription = description }.padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
    ) {
        Image(painterResource(subject?.topicIcon() ?: R.drawable.ic_nav_gamepad_roxo), null, Modifier.size(24.dp))
        Text("Praticando", fontFamily = ManropeFamily, fontSize = 10.4.sp, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SectionHeader(title: String, arrowSize: Dp, arrowEnd: Dp, total: Int? = null, owned: Int? = null, onClick: () -> Unit = {}) {
    val colors = OlenaTheme.colors
    val fontScale = LocalDensity.current.fontScale
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).profileAction(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically) {
            Text(title, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 18.4.sp, color = colors.text)
            Row(Modifier.semantics(mergeDescendants = true) {
                contentDescription = (owned?.let { "Adquiridas: $it. " } ?: "Quantidade adquirida indisponível. ") +
                    (total?.let { "Total do catálogo: $it" } ?: "Total do catálogo indisponível")
            }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (owned == null) Text("?", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = colors.muted)
                else ProfileCounterDigits(owned, fontScale)
                Text("/", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = colors.muted)
                if (total == null) Text("?", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = colors.muted)
                else ProfileCounterDigits(total, fontScale)
            }
        }
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            Image(painterResource(R.drawable.ic_paper_arrow), null, Modifier.padding(end = arrowEnd).size(arrowSize))
        }
    }
}

/** .paper-digits at .8rem: width.66em, height.98em and gap.025em, scaled with user text. */
@Composable
private fun ProfileCounterDigits(value: Int, fontScale: Float) {
    val dark = OlenaTheme.colors.isDark
    Row(horizontalArrangement = Arrangement.spacedBy(.32.dp * fontScale)) {
        value.toString().forEach { digit ->
            Image(painterResource(paperDigitRes(digit.digitToInt(), dark)), null,
                Modifier.size(8.448.dp * fontScale, 12.544.dp * fontScale))
        }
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
    labels: List<ProfileShareLabel> = emptyList(),
    statusInset: Dp = 0.dp,
) {
    val colors = OlenaTheme.colors
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth().heightIn(min = if (showIdentity) compactProfileHeaderMinHeight(density.fontScale) else 72.dp)
        .then(if (opaque && showIdentity) Modifier.paperPanel(
            colors.surface, colors.line, Color.Transparent, Color.Transparent, if (statusInset > 0.dp) Color.Transparent else colors.line,
            RoundedCornerShape(if (statusInset > 0.dp) 0.dp else 8.dp, if (statusInset > 0.dp) 0.dp else 20.dp, 8.dp, 14.dp), 8.dp, 0.dp, 4.dp,
        ) else Modifier).padding(top = statusInset)) {
        val profileWidth = maxWidth
        val endInset = if (profileWidth <= 899.dp) 8.dp else 16.dp
        if (showIdentity && progress > 0f) {
            Row(Modifier.padding(start = 56.dp, end = 64.dp, top = 10.dp)
                .graphicsLayer {
                    alpha = progress
                    translationY = with(density) { (8.dp * (1f - progress)).toPx() }
                }, verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OwnAvatarImage(look.avatarId, Modifier.size(40.dp).graphicsLayer { scaleX = 0.85f + 0.15f * progress; scaleY = scaleX })
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(info.name.ifBlank { stringResource(R.string.profile_title) }, fontFamily = ManropeFamily,
                        modifier = Modifier.height(with(density) { 19.sp.toDp() }).wrapContentHeight(unbounded = true),
                        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false),
                            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)),
                        fontWeight = FontWeight.Bold, fontSize = 14.4.sp, lineHeight = 19.sp, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (info.username.isNotBlank() || info.pronouns.isNotBlank()) {
                        Text(listOfNotNull(info.username.takeIf { it.isNotBlank() }?.let { "@$it" },
                            info.pronouns.takeIf { it.isNotBlank() }).joinToString("  "), fontFamily = ManropeFamily,
                            modifier = Modifier.height(with(density) { 14.sp.toDp() }).wrapContentHeight(unbounded = true),
                            style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false),
                                lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)),
                            fontWeight = FontWeight.SemiBold, fontSize = 10.4.sp, lineHeight = 14.sp, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    ProfileAccountLabels(labels, compact = true)
                }
            }
        }
        ProfileSettingsButton(onSettings,
            Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = endInset))
    }
}

/** Geometria derivada das regras finais de profile-view.css e profile-study-widgets.css. */
internal data class WideProfileGeometry(
    val coverHeight: Float, val artHeight: Float,
    val avatarLeft: Float, val avatarTop: Float, val avatarSize: Float,
    val nameLeft: Float, val nameTop: Float, val handleTop: Float,
    val bioLeft: Float, val bioTop: Float, val bioWidth: Float,
    val networksTop: Float, val networksRight: Float, val secondaryAlpha: Float,
)

internal fun wideProfileGeometry(width: Float, collapse: Float): WideProfileGeometry {
    val p = collapse.coerceIn(0f, 1f)
    val tablet = width <= 1050f
    val avatarEnd = if (width <= 899f) 62f else 24f
    val nameEnd = if (width <= 899f) 154f else 120f
    val compactHeight = if (tablet) 136f else 88f
    return WideProfileGeometry(
        coverHeight = 560f - (560f - compactHeight) * p,
        artHeight = 260f * (1f - p),
        avatarLeft = 32f + (avatarEnd - 32f) * p, avatarTop = 174f - 170f * p, avatarSize = 144f - 64f * p,
        nameLeft = 32f + (nameEnd - 32f) * p, nameTop = 328f - 314f * p, handleTop = 370f - 330f * p,
        bioLeft = if (tablet && p >= 1f) 24f else width * 0.42f,
        bioTop = 328f - (if (tablet) 220f else 310f) * p,
        bioWidth = (if (p >= 1f) (if (tablet) width - 340f else width * 0.58f - 340f)
            else width * (0.52f - 0.24f * p)).coerceAtLeast(0f),
        networksTop = 420f - (if (tablet) 344f else 402f) * p, networksRight = 32f + 48f * p,
        secondaryAlpha = (1f - minOf(1f, p * 5f)).coerceIn(0f, 1f),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WideProfileCover(
    look: ProfileLook, info: ProfileInfo, streaks: List<ProfileStreak>, collapse: Float,
    onAvatar: () -> Unit, onCover: () -> Unit, onEdit: () -> Unit,
    onFriends: () -> Unit, onQr: () -> Unit, onConnections: (ConnectionKind) -> Unit,
    statusInset: Dp = 0.dp,
) {
    val colors = OlenaTheme.colors
    val density = LocalDensity.current
    val reduced = LocalReduceMotion.current
    val shape = RoundedCornerShape(if (statusInset > 0.dp) 0.dp else 8.dp, if (statusInset > 0.dp) 0.dp else 28.dp, 8.dp, 24.dp)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val profileWidth = maxWidth
        val raw = wideProfileGeometry(profileWidth.value, collapse)
        val inset = statusInset.value
        val g = raw.copy(coverHeight = raw.coverHeight + inset, artHeight = raw.artHeight + inset,
            avatarTop = raw.avatarTop + inset, nameTop = raw.nameTop + inset, handleTop = raw.handleTop + inset,
            bioTop = raw.bioTop + inset, networksTop = raw.networksTop + inset)
        Box(Modifier.fillMaxWidth().height(g.coverHeight.dp)
            .paperPanel(colors.surface, colors.line, Color.Transparent, Color.Transparent, if (statusInset > 0.dp) Color.Transparent else colors.line,
                shape, 8.dp, 0.dp, 5.dp)) {
            Box(Modifier.fillMaxSize().clip(shape)) {
                if (g.artHeight > 0f) {
                    Image(painterResource(coverArt(look.coverId)), null, contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(g.artHeight.dp).graphicsLayer {
                            alpha = 1f - collapse
                            translationY = if (reduced) 0f else with(density) { (-24.dp * collapse).toPx() }
                        })
                    Box(Modifier.fillMaxWidth().height(g.artHeight.dp)
                        .graphicsLayer { alpha = 1f - collapse }.background(Color(0x10171224)))
                }
                Box(Modifier.offset(g.avatarLeft.dp, g.avatarTop.dp).size(g.avatarSize.dp).zIndex(1f)
                    .profileAction(enabled = collapse <= 0.2f, onClick = onAvatar)) {
                    OwnAvatarImage(look.avatarId, Modifier.fillMaxSize(), profileAvatarDescription(look.avatarId), AvatarFraming.Bust)
                }
                if (g.secondaryAlpha > 0f) {
                    ProfileStreakBubble(streaks, Modifier.offset((g.avatarLeft - 62f).dp, (g.avatarTop - 4f).dp)
                        .zIndex(2f).graphicsLayer { alpha = g.secondaryAlpha })
                    LevelBadge(Modifier.offset((g.avatarLeft + g.avatarSize - 39f).dp, (g.avatarTop + g.avatarSize - 37f).dp)
                        .zIndex(2f).graphicsLayer { alpha = g.secondaryAlpha })
                    Box(Modifier.offset(x = profileWidth - 64.dp, y = 196.dp).size(44.dp)
                        .graphicsLayer { alpha = g.secondaryAlpha }.profileAction(onClick = onCover)
                        .semantics { contentDescription = "Escolher o header do perfil" }, contentAlignment = Alignment.Center) {
                        Image(painterResource(R.drawable.art_icon_pen), null, Modifier.size(22.dp))
                    }
                }
                Row(Modifier.offset(g.nameLeft.dp, g.nameTop.dp).width(profileWidth * if (profileWidth <= 1050.dp) 0.65f else 0.34f),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(info.name.ifBlank { stringResource(R.string.profile_title) }, fontFamily = ManropeFamily,
                        fontWeight = FontWeight.Bold, fontSize = (28f - 12f * collapse).sp, color = colors.text,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (g.secondaryAlpha > 0f) {
                        Box(Modifier.size(44.dp).graphicsLayer { alpha = g.secondaryAlpha }.profileAction(onClick = onEdit)
                            .semantics { contentDescription = "Editar perfil" }, contentAlignment = Alignment.Center) {
                            Image(painterResource(R.drawable.art_icon_pen), null, Modifier.size(22.dp))
                        }
                    }
                }
                Text(listOfNotNull(info.username.takeIf { it.isNotBlank() }?.let { "@$it" },
                    info.pronouns.takeIf { it.isNotBlank() }).joinToString("  "), fontFamily = ManropeFamily,
                    fontSize = 12.8.sp, color = colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.offset(g.nameLeft.dp, g.handleTop.dp)
                        .width(profileWidth * if (profileWidth <= 1050.dp) 0.65f else 0.36f))
                if (g.secondaryAlpha > 0f) {
                    Column(Modifier.offset(32.dp, 395.dp).width(minOf(280.dp, profileWidth - 64.dp))
                        .graphicsLayer { alpha = g.secondaryAlpha }) {
                        val xp = rememberXpDisplay()
                        Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                            contentDescription = xp.description
                        }, verticalAlignment = Alignment.CenterVertically) {
                            Image(painterResource(R.drawable.ic_profile_xp_star), null, Modifier.size(18.dp))
                            Text(xp.levelLabel, fontFamily = ManropeFamily, fontSize = 10.4.sp, color = colors.text,
                                modifier = Modifier.padding(start = 4.dp).weight(1f))
                            Text(xp.xpLabel, fontFamily = ManropeFamily, fontSize = 10.4.sp, color = colors.text)
                        }
                        Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(9.dp)
                            .clip(RoundedCornerShape(2.dp, 6.dp, 2.dp, 4.dp)).background(colors.line).xpFill(xp))
                    }
                    Row(Modifier.offset(32.dp, 438.dp).graphicsLayer { alpha = g.secondaryAlpha },
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SiteButton(Modifier.size(150.dp, 44.dp), stringResource(R.string.profile_add_friend), onClick = onFriends) {
                            Row(Modifier.padding(start = 11.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Image(painterResource(R.drawable.ic_profile_friend), null, Modifier.size(24.dp))
                                Text(stringResource(R.string.profile_add_friend), fontFamily = ManropeFamily,
                                    fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = colors.text, maxLines = 1)
                            }
                        }
                        SiteButton(Modifier.size(44.dp), stringResource(R.string.profile_qr), Alignment.Center, onClick = onQr) {
                            Image(painterResource(if (colors.isDark) R.drawable.art_icon_qr_dark else R.drawable.art_icon_qr), null, Modifier.size(26.dp))
                        }
                    }
                    FlowRow(Modifier.offset(32.dp, (496f - 16f * collapse).dp).width(profileWidth - 64.dp)
                        .graphicsLayer { alpha = g.secondaryAlpha }, horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        CountChip(Modifier.size(114.dp, 44.dp), R.drawable.ic_profile_followers, connectionLabel(ConnectionKind.Followers)) { onConnections(ConnectionKind.Followers) }
                        CountChip(Modifier.size(104.dp, 44.dp), R.drawable.ic_profile_following, connectionLabel(ConnectionKind.Following)) { onConnections(ConnectionKind.Following) }
                    }
                }
            }
        }
    }
}
