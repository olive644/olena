package olenastudy.app.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.systemBarsPadding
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
import androidx.compose.ui.graphics.graphicsLayer
import olenastudy.app.sound.rememberCuePlayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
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
import olenastudy.app.domain.profile.AvatarFraming
import androidx.compose.runtime.CompositionLocalProvider
import olenastudy.app.domain.profile.ProfileCosmetics
import olenastudy.app.domain.profile.ProfileCosmetics.Kind
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.components.paperPanel

@Composable
private fun drawableByName(name: String): Int {
    val context = LocalContext.current
    return context.resources.getIdentifier(name, "drawable", context.packageName)
}

/** Arte da capa (header) do perfil. A "Noite da Olena" é o vetor do site, as outras vêm do site em PNG. */
@Composable
fun coverArt(id: String): Int = if (id == "helena") R.drawable.ic_profile_cover else drawableByName("art_cover_$id").takeIf { it != 0 } ?: R.drawable.ic_profile_cover

private val CardShape = RoundedCornerShape(topStart = 5.dp, topEnd = 13.dp, bottomEnd = 6.dp, bottomStart = 11.dp)
private val CreamLine = Color(0xFFD7CBB7)

/**
 * "Personalize seu perfil" em tela cheia, não mais num quadro sobre o Perfil: prévia grande, uma linha de categorias só
 * com ícones (Pele, Cabelo, Expressões, Roupas, Acessórios, Header e Fundo) e a grade da categoria escolhida.
 */
@Composable
fun ProfileAvatarDialog(current: ProfileLook, onDismiss: () -> Unit, onSave: (ProfileLook) -> Unit, earned: Set<String> = emptySet(), startOnCovers: Boolean = false) {
    var look by rememberSaveable(stateSaver = LookSaver) { mutableStateOf(current) }
    // O avatar montado por peças fica só neste aparelho. Sem ele fornecido (testes), só Header e Fundo aparecem.
    val ownAvatar = LocalOwnAvatar.current
    val saveOwnAvatar = LocalOwnAvatarSetter.current
    var avatarText by rememberSaveable { mutableStateOf((ownAvatar ?: AvatarComposition.Default).encode()) }
    val avatar = AvatarComposition.decodeOrDefault(avatarText)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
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
    val categories = CustomizerCategory.entries.filter { avatar != null || !it.avatarPart }
    val cues = rememberCuePlayer()
    // Cada troca toca o som do que mudou; escolher o que já está escolhido não toca nada.
    val changeAvatar: (AvatarComposition) -> Unit = { next ->
        avatar?.let { customizerChange(it, next) }?.let { cues.play(it.cue) }
        onAvatarChange(next)
    }
    val changeCover: (String) -> Unit = { id ->
        if (id != look.coverId) cues.play(CustomizerChange.Sparkle.cue)
        onLookChange(look.copy(coverId = id))
    }
    var categoryName by rememberSaveable { mutableStateOf(if (startOnCovers) CustomizerCategory.Cover.name else categories.first().name) }
    // Uma categoria salva que não existe mais (as abas antigas) volta para a primeira.
    val category = categories.firstOrNull { it.name == categoryName } ?: categories.first()
    Box(Modifier.fillMaxSize().background(OlenaTheme.colors.page).systemBarsPadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 760.dp).fillMaxSize().testTag("profile-customizer-screen")) {
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).profileAction(onClick = onDismiss).semantics { contentDescription = "Fechar" }, contentAlignment = Alignment.Center) {
                    Image(painterResource(R.drawable.art_close), null, Modifier.size(28.dp))
                }
                Text(stringResource(R.string.profile_customize_title), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp,
                    color = OlenaTheme.colors.text, textAlign = TextAlign.Center, modifier = Modifier.weight(1f).semantics { heading() })
                Box(Modifier.size(44.dp))
            }
            CompositionLocalProvider(olenastudy.app.ui.components.LocalAvatarActs provides (category == CustomizerCategory.Expression)) { CustomizerStage(look, avatar) }
            Row(
                Modifier.fillMaxWidth().background(Dlg.bg).padding(horizontal = 10.dp, vertical = 10.dp).testTag("profile-customizer-categories"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                categories.forEach { c -> CategoryTab(c, c == category, Modifier.weight(1f)) { categoryName = c.name } }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Dlg.line))
            Column(Modifier.weight(1f).fillMaxWidth().testTag("profile-cosmetic-options").verticalScroll(scroll).padding(16.dp)) {
                when {
                    category.avatarPart && avatar != null -> AvatarEditor(avatar, changeAvatar, category)
                    else -> OptionGrid(Kind.Cover, ProfileCosmetics.covers, look, earned, changeCover)
                }
            }
            Row(Modifier.fillMaxWidth().testTag("profile-cosmetic-footer").background(OlenaTheme.colors.page).padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                PaperButton(stringResource(R.string.agenda_cancel), onDismiss, Modifier.weight(1f), PaperButtonStyle.Quiet)
                PaperButton(stringResource(R.string.profile_use_character), onSave, Modifier.weight(1.4f))
            }
        }
    }
}

/**
 * Prévia grande: header escolhido e personagem em busto terminando na borda da capa. A cada troca o personagem dá um
 * pulinho, estrelas de papel saem dele e o header novo surge por cima do antigo (sem nada disso com Reduzir movimento).
 */
@Composable
private fun CustomizerStage(look: ProfileLook, avatar: AvatarComposition?) {
    val coverHeight = 168.dp
    val bustHeight = 150.dp
    val reduceMotion = olenastudy.app.ui.LocalReduceMotion.current
    val motion = rememberCustomizerMotion(avatar to look.coverId, reduceMotion)
    Box(Modifier.fillMaxWidth().height(coverHeight + 28.dp).background(OlenaTheme.colors.surface).testTag("profile-customizer-stage")) {
        androidx.compose.animation.Crossfade(look.coverId, label = "header", animationSpec = androidx.compose.animation.core.tween(if (reduceMotion) 0 else 320)) { coverId ->
            Image(painterResource(coverArt(coverId)), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(coverHeight))
        }
        Box(
            Modifier.align(Alignment.TopCenter).padding(top = coverHeight - bustHeight).size(bustHeight * 296f / 382f, bustHeight)
                .graphicsLayer {
                    scaleX = motion.bounce.value; scaleY = motion.bounce.value
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                },
        ) {
            OwnAvatarImage(look.avatarId, Modifier.fillMaxSize(), profileAvatarDescription(look.avatarId), AvatarFraming.Bust)
        }
        SparkleBurst(motion.burst.value, Modifier.align(Alignment.TopCenter).size(260.dp, coverHeight).testTag("profile-customizer-sparkles"))
    }
}

/** Uma categoria: só o ícone recortado; o nome vai no texto acessível. A escolhida é amarela, como as abas do site. */
@Composable
private fun CategoryTab(category: CustomizerCategory, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val label = stringResource(category.label)
    Box(
        modifier
            .height(52.dp)
            .semantics { contentDescription = label; this.selected = selected }
            .paperPanel(
                fill = if (selected) Color(0xFFFACC15) else Dlg.secondary,
                base = if (selected) Color(0xFFB88C13) else Dlg.line,
                facetLight = if (selected) Color(0xFFFFE066) else Dlg.secondaryFacet,
                facetDark = Color.Transparent,
                border = if (selected) Color(0xFFE4BD35) else Dlg.line,
                shape = CardShape,
                radius = 13.dp,
                facet = 14.dp,
                shift = if (selected) 4.dp else 3.dp,
            )
            .profileAction(role = Role.Tab, onClick = onClick)
            .testTag("customizer-category-${category.name}"),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(category.icon), null, Modifier.size(32.dp))
    }
}

/** Medidas finais de profile-customization.css: desktop 154/100/94; mobile 96/64/64. */
@Composable
internal fun ProfileCosmeticPreview(look: ProfileLook, mobile: Boolean) {
    val coverHeight = if (mobile) 64.dp else 100.dp
    val avatarSize = if (mobile) 64.dp else 94.dp
    Box(Modifier.fillMaxWidth().height(if (mobile) 96.dp else 154.dp)
        .clip(RoundedCornerShape(4.dp, 20.dp, 4.dp, 12.dp))
        .background(OlenaTheme.colors.surface)) {
        Image(painterResource(coverArt(look.coverId)), null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(coverHeight))
        Box(Modifier.align(Alignment.TopCenter).padding(top = if (mobile) 24.dp else 48.dp).size(avatarSize)) {
            OwnAvatarImage(look.avatarId, Modifier.fillMaxSize(), profileAvatarDescription(look.avatarId), AvatarFraming.Bust)
        }
    }
}

/** Headers e fundos: cartões brancos de 2 colunas com a arte, o nome e, se travado, a dica. */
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
                        Box(Modifier.fillMaxWidth().height(70.dp), contentAlignment = Alignment.Center) {
                            when (kind) {
                                Kind.Cover -> Image(painterResource(coverArt(item.id)), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(3.dp, 10.dp, 3.dp, 10.dp)))
                                // Molduras saíram do app; o tipo segue no modelo só para ler contas antigas.
                                Kind.Frame -> Unit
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


private val LookSaver =
    androidx.compose.runtime.saveable.listSaver<ProfileLook, String>(
        save = { listOf(it.avatarId, it.frameId, it.coverId, it.backgroundId) },
        restore = { ProfileLook(it[0], it[1], it[2], it[3]) },
    )

/** Texto acessível do avatar do próprio usuário: o avatar é montado por peças, sem nome de personagem. */
internal fun profileAvatarDescription(@Suppress("UNUSED_PARAMETER") id: String): String = "Seu avatar"
