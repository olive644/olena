package olenastudy.app.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import olenastudy.app.R
import olenastudy.app.domain.profile.Cosmetic
import olenastudy.app.domain.profile.ProfileAvatars
import olenastudy.app.ui.components.LocalOwnAvatarSetter
import olenastudy.app.ui.components.LocalOwnAvatar
import olenastudy.app.domain.profile.AvatarComposition
import androidx.compose.runtime.CompositionLocalProvider
import olenastudy.app.domain.profile.ProfileCosmetics
import olenastudy.app.domain.profile.ProfileCosmetics.Kind
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.components.paperPanel

/** Arte de cada avatar do site, pelo id guardado. */
@DrawableRes
fun avatarArt(id: String): Int =
    when (id) {
        "poliana" -> R.drawable.art_avatar_poliana
        "oliver" -> R.drawable.art_avatar_oliver
        "andreyna" -> R.drawable.art_avatar_andreyna
        "jairo" -> R.drawable.art_avatar_jairo
        "alice" -> R.drawable.art_avatar_alice
        "soso" -> R.drawable.art_avatar_soso
        "nicolas" -> R.drawable.art_avatar_nicolas
        "guilherme" -> R.drawable.art_avatar_guilherme
        "erick" -> R.drawable.art_avatar_erick
        "miau" -> R.drawable.art_avatar_miau
        "luizao" -> R.drawable.art_avatar_luizao
        "anonha" -> R.drawable.art_avatar_anonha
        "moguel" -> R.drawable.art_avatar_moguel
        "leo" -> R.drawable.art_avatar_leo
        "teco" -> R.drawable.art_avatar_teco
        else -> R.drawable.art_avatar_helena
    }

@Composable
private fun drawableByName(name: String): Int {
    val context = LocalContext.current
    return context.resources.getIdentifier(name, "drawable", context.packageName)
}

/** Arte da capa (header) do perfil. A "Noite da Olena" é o vetor do site, as outras vêm do site em PNG. */
@Composable
fun coverArt(id: String): Int = if (id == "helena") R.drawable.ic_profile_cover else drawableByName("art_cover_$id").takeIf { it != 0 } ?: R.drawable.ic_profile_cover

/** Arte da moldura sobre o avatar. `none` não tem arte. */
@Composable
fun frameArt(id: String): Int? = if (id == "none") null else drawableByName("art_frame_$id").takeIf { it != 0 }

private val DialogShape = RoundedCornerShape(topStart = 22.dp, topEnd = 38.dp, bottomEnd = 24.dp, bottomStart = 30.dp)
private val CardShape = RoundedCornerShape(topStart = 5.dp, topEnd = 13.dp, bottomEnd = 6.dp, bottomStart = 11.dp)
private val Ink = Color(0xFF292432)
private val CreamLine = Color(0xFFD7CBB7)
private val CreamBase = Color(0xFFC8BAA4)

private enum class Tab(val label: Int) {
    Avatar(R.string.profile_tab_avatars),
    Frame(R.string.profile_tab_frames),
    Cover(R.string.profile_tab_headers),
    Background(R.string.profile_tab_background),
}

/** "Personalize seu perfil": pré-visualização, quatro abas e a grade de opções, com as medidas do site. */
@Composable
fun ProfileAvatarDialog(current: ProfileLook, onDismiss: () -> Unit, onSave: (ProfileLook) -> Unit, earned: Set<String> = emptySet(), startOnCovers: Boolean = false) {
    var look by rememberSaveable(stateSaver = LookSaver) { mutableStateOf(current) }
    // O avatar montado por peças fica só neste aparelho. Sem ele fornecido (testes), o seletor antigo continua.
    val ownAvatar = LocalOwnAvatar.current
    val saveOwnAvatar = LocalOwnAvatarSetter.current
    var avatarText by rememberSaveable { mutableStateOf((ownAvatar ?: AvatarComposition.Default).encode()) }
    val avatar = AvatarComposition.decodeOrDefault(avatarText)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ProfileCustomizerContent(
            look, { look = it }, onDismiss,
            { if (ownAvatar != null) saveOwnAvatar(avatar); onSave(look) },
            earned, startOnCovers,
            avatar = if (ownAvatar != null) avatar else null,
            onAvatarChange = { avatarText = it.encode() },
        )
    }
}

@Composable
internal fun ProfileCustomizerContent(
    look: ProfileLook, onLookChange: (ProfileLook) -> Unit, onDismiss: () -> Unit, onSave: () -> Unit,
    earned: Set<String> = emptySet(), startOnCovers: Boolean = false,
    scroll: ScrollState = rememberScrollState(),
    avatar: AvatarComposition? = null, onAvatarChange: (AvatarComposition) -> Unit = {},
) {
    // Prévia e grades mostram o avatar que está sendo montado, não o já salvo.
    CompositionLocalProvider(LocalOwnAvatar provides (avatar ?: LocalOwnAvatar.current)) {
        ProfileCustomizerBody(look, onLookChange, onDismiss, onSave, earned, startOnCovers, scroll, avatar, onAvatarChange)
    }
}

@Composable
private fun ProfileCustomizerBody(
    look: ProfileLook, onLookChange: (ProfileLook) -> Unit, onDismiss: () -> Unit, onSave: () -> Unit,
    earned: Set<String>, startOnCovers: Boolean,
    scroll: ScrollState,
    avatar: AvatarComposition?, onAvatarChange: (AvatarComposition) -> Unit,
) {
    var tabName by rememberSaveable { mutableStateOf(if (startOnCovers) Tab.Cover.name else Tab.Avatar.name) }
    val tab = Tab.valueOf(tabName)
    BoxWithConstraints {
        Column(
            Modifier
                .padding(horizontal = 19.dp)
                .widthIn(max = 760.dp).fillMaxWidth().height(minOf(760.dp, maxHeight * 0.92f))
                .clip(DialogShape)
                .background(Dlg.bg)
                .padding(horizontal = 17.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.profile_customize_title), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = OlenaTheme.colors.text, modifier = Modifier.weight(1f))
                Box(Modifier.size(44.dp).profileAction(onClick = onDismiss).semantics { contentDescription = "Fechar" }, contentAlignment = Alignment.Center) {
                    Image(painterResource(R.drawable.art_close), null, Modifier.size(28.dp))
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Dlg.line))
            ProfileCosmeticPreview(look, LocalConfiguration.current.screenWidthDp <= 600)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Tab.entries.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { t -> TabButton(stringResource(t.label), t == tab, Modifier.weight(1f)) { tabName = t.name } }
                    }
                }
            }
            Column(Modifier.weight(1f).fillMaxWidth().testTag("profile-cosmetic-options").verticalScroll(scroll)) {
                when (tab) {
                    Tab.Avatar -> if (avatar != null) AvatarEditor(avatar, onAvatarChange) else AvatarPicker(look.avatarId) { onLookChange(look.copy(avatarId = it)) }
                    Tab.Frame -> OptionGrid(Kind.Frame, ProfileCosmetics.frames, look, earned) { onLookChange(look.copy(frameId = it)) }
                    Tab.Cover -> OptionGrid(Kind.Cover, ProfileCosmetics.covers, look, earned) { onLookChange(look.copy(coverId = it)) }
                    Tab.Background -> OptionGrid(Kind.Background, ProfileCosmetics.backgrounds, look, earned) { onLookChange(look.copy(backgroundId = it)) }
                }
            }
            Row(Modifier.fillMaxWidth().testTag("profile-cosmetic-footer").background(Dlg.bg).padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                PaperButton(stringResource(R.string.agenda_cancel), onDismiss, Modifier.weight(1f), PaperButtonStyle.Quiet)
                PaperButton(stringResource(R.string.profile_use_character), onSave, Modifier.weight(1.4f))
            }
        }
    }
}

@Composable
internal fun TabButton(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    // Como o site: a aba escolhida é sempre amarela (aria-pressed), sem marca no texto.
    val highlight = selected
    Box(
        modifier
            .heightIn(min = 44.dp)
            .semantics { this.selected = selected }
            .paperPanel(
                fill = if (highlight) Color(0xFFFACC15) else Dlg.secondary,
                base = if (highlight) Color(0xFFB88C13) else Dlg.line,
                facetLight = if (highlight) Color(0xFFFFE066) else Dlg.secondaryFacet,
                facetDark = Color.Transparent,
                border = if (highlight) Color(0xFFE4BD35) else Dlg.line,
                shape = CardShape,
                radius = 13.dp,
                facet = 14.dp,
                shift = 4.dp,
            )
            .profileAction(role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = if (highlight) Color(0xFF17151C) else OlenaTheme.colors.text)
    }
}

/** Medidas finais de profile-customization.css: desktop 154/100/94; mobile 96/64/64. */
@Composable
internal fun ProfileCosmeticPreview(look: ProfileLook, mobile: Boolean) {
    val coverHeight = if (mobile) 64.dp else 100.dp
    val avatarSize = if (mobile) 64.dp else 94.dp
    Box(Modifier.fillMaxWidth().height(if (mobile) 96.dp else 154.dp)
        .clip(RoundedCornerShape(4.dp, 20.dp, 4.dp, 12.dp))
        .background(OlenaTheme.colors.surface).profileBackground(look.backgroundId, topDp = coverHeight.value)) {
        Image(painterResource(coverArt(look.coverId)), null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(coverHeight))
        Box(Modifier.align(Alignment.TopCenter).padding(top = if (mobile) 24.dp else 48.dp).size(avatarSize)) {
            OwnAvatarImage(look.avatarId, Modifier.fillMaxSize(), profileAvatarDescription(look.avatarId))
            frameArt(look.frameId)?.let {
                Image(painterResource(it), null, Modifier.align(Alignment.Center).requiredSize(avatarSize * 1.24f),
                    contentScale = ContentScale.Fit)
            }
        }
    }
}

/** Seção creme "Quem está estudando?" com os avatares oficiais em colunas adaptadas à largura. */
@Composable
private fun AvatarPicker(selectedId: String, onPick: (String) -> Unit) {
    val highlights = true
    BoxWithConstraints {
        val columns = (maxWidth.value / 98f).toInt().coerceIn(3, 7)
        Column(
            Modifier
                .fillMaxWidth()
                .paperPanel(
                    fill = Color(0xFFFFF9EF),
                    base = Color.Transparent,
                    facetLight = Color(0xFFEEE5D5),
                    facetDark = Color(0xFFEEE5D5),
                    border = CreamLine,
                    shape = RoundedCornerShape(topStart = 9.dp, topEnd = 22.dp, bottomEnd = 12.dp, bottomStart = 18.dp),
                    radius = 22.dp,
                    facet = 34.dp,
                    shift = 0.dp,
                )
                .padding(17.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.profile_who_studies), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Ink)
            ProfileAvatars.all.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { avatar ->
                        val selected = avatar.id == selectedId
                        Column(
                            Modifier
                                .weight(1f)
                                .semantics { contentDescription = avatar.name; this.selected = selected }
                                .paperPanel(
                                    fill = if (selected && highlights) Color(0xFFFACC15) else Color.White,
                                    base = CreamBase,
                                    facetLight = Color.Transparent,
                                    facetDark = Color.Transparent,
                                    border = if (selected && highlights) Color(0xFFC9BBA2) else CreamLine,
                                    shape = CardShape,
                                    radius = 13.dp,
                                    facet = 0.dp,
                                    shift = 3.dp,
                                )
                                .profileAction(role = Role.RadioButton) { onPick(avatar.id) }
                                .padding(horizontal = 4.dp, vertical = 9.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Image(painterResource(avatarArt(avatar.id)), null, Modifier.size(64.dp))
                            Text(avatar.name, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 11.52.sp, color = Ink, textAlign = TextAlign.Center, maxLines = 2)
                        }
                    }
                    repeat(columns - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Molduras, headers e fundos: cartões brancos de 2 colunas com a arte, o nome e, se travado, a dica. */
@Composable
private fun OptionGrid(kind: Kind, items: List<Cosmetic>, look: ProfileLook, earned: Set<String>, onPick: (String) -> Unit) {
    // Como o site: o escolhido é sempre amarelo com base dourada e o visto de papel depois do nome.
    val highlights = true
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ProfileCosmetics.topics.forEach { topic ->
            val topicItems = items.filter { ProfileCosmetics.topic(it.id) == topic }
            if (topicItems.isEmpty()) return@forEach
            // h3 do tópico: barra de 3 dp roxa à esquerda, recuo de 12 dp e 15 sp, com 8 dp acima.
            Text(
                topic, fontFamily = ManropeFamily, fontSize = 15.sp, color = OlenaTheme.colors.text,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    .drawBehind { drawRect(Color(0xFF8033FF), size = androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height)) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
            topicItems.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Max)) {
                row.forEach { item ->
                    val unlocked = ProfileCosmetics.unlocked(kind, item.id, earned)
                    val selected =
                        when (kind) {
                            Kind.Frame -> look.frameId == item.id
                            Kind.Cover -> look.coverId == item.id
                            Kind.Background -> look.backgroundId == item.id
                        }
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics { contentDescription = item.name; this.selected = selected }
                            .paperPanel(
                                fill = if (selected && highlights) Color(0xFFFACC15) else Dlg.secondary,
                                base = if (selected && highlights) Color(0xFFB88C13) else Dlg.line,
                                facetLight = Color.Transparent,
                                facetDark = Color.Transparent,
                                border = if (selected && highlights) Color(0xFFB88C13) else Dlg.line,
                                shape = CardShape,
                                radius = 13.dp,
                                facet = 0.dp,
                                shift = if (selected && highlights) 4.dp else 3.dp,
                            )
                            .profileAction(enabled = unlocked, role = Role.RadioButton) { onPick(item.id) }
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(Modifier.fillMaxWidth().height(if (kind == Kind.Frame) 86.dp else 70.dp), contentAlignment = Alignment.Center) {
                            when (kind) {
                                Kind.Cover -> Image(painterResource(coverArt(item.id)), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(3.dp, 10.dp, 3.dp, 10.dp)))
                                Kind.Frame -> {
                                    OwnAvatarImage(look.avatarId, Modifier.size(70.dp))
                                    frameArt(item.id)?.let { Image(painterResource(it), null, Modifier.requiredSize(86.8.dp)) }
                                }
                                Kind.Background -> BackgroundSwatch(item.id)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)) {
                            Text(
                                item.name,
                                fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = if (selected && highlights) Color(0xFF17151C) else OlenaTheme.colors.text, textAlign = TextAlign.Center, maxLines = 2,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (selected) StCheck()
                        }
                        if (!unlocked) {
                            Text(ProfileCosmetics.lockedHint(kind, item.id), fontFamily = ManropeFamily, fontSize = 10.sp, color = OlenaTheme.colors.muted, textAlign = TextAlign.Center)
                        }
                    }
                }
                repeat(3 - row.size) { Box(Modifier.weight(1f)) }
            }
            }
        }
    }
}

/** Amostra de fundo: a arte do site quando existe; "Papel original", "Céu de papel" e "Caderno geométrico" são cores. */
@Composable
internal fun BackgroundSwatch(id: String) {
    val shape = RoundedCornerShape(4.dp, 12.dp, 4.dp, 12.dp)
    Box(Modifier.fillMaxWidth().height(65.dp).clip(shape).background(OlenaTheme.colors.surface).profileBackground(id, repeatPattern = true).paperPanel(Color.Transparent, Color.Transparent, Color.Transparent, Color.Transparent, CreamLine, shape, 8.dp, 0.dp, 0.dp))
}

private val LookSaver =
    androidx.compose.runtime.saveable.listSaver<ProfileLook, String>(
        save = { listOf(it.avatarId, it.frameId, it.coverId, it.backgroundId) },
        restore = { ProfileLook(it[0], it[1], it[2], it[3]) },
    )

internal fun profileAvatarDescription(id: String): String =
    "Avatar de " + (ProfileAvatars.all.firstOrNull { it.id == id }
        ?: ProfileAvatars.all.first { it.id == ProfileAvatars.DEFAULT_ID }).name
