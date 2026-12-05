package olenastudy.app.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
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
import kotlin.random.Random
import olenastudy.app.R
import olenastudy.app.domain.profile.AvatarCatalog
import olenastudy.app.domain.profile.AvatarComposition
import olenastudy.app.domain.profile.AvatarFraming
import olenastudy.app.domain.profile.AvatarLayer
import olenastudy.app.domain.profile.SkinFilter
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.components.AvatarArt
import olenastudy.app.ui.components.AvatarView
import olenastudy.app.ui.components.LocalOwnAvatar
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.components.paperPanel

/**
 * Avatar do próprio usuário: o montado por peças quando o app forneceu um, ou a arte de personagem de antes
 * (`legacyId`) quando não. As telas de outras pessoas continuam usando só a arte de antes.
 */
@Composable
fun OwnAvatarImage(
    legacyId: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    framing: AvatarFraming = AvatarFraming.Head,
) {
    val own = LocalOwnAvatar.current
    if (own != null) {
        AvatarView(own, modifier, framing, contentDescription)
    } else {
        Image(painterResource(avatarArt(legacyId)), contentDescription, modifier, contentScale = ContentScale.Fit)
    }
}

private val AvatarCardShape = RoundedCornerShape(topStart = 5.dp, topEnd = 13.dp, bottomEnd = 6.dp, bottomStart = 11.dp)
private val AvatarInk = Color(0xFF292432)
private val AvatarCreamLine = Color(0xFFD7CBB7)
private val AvatarCreamBase = Color(0xFFC8BAA4)

private enum class AvatarPart(@StringRes val label: Int) {
    Clothes(R.string.avatar_part_clothes),
    Skin(R.string.avatar_part_skin),
    Hair(R.string.avatar_part_hair),
    Eyes(R.string.avatar_part_eyes),
    Brows(R.string.avatar_part_brows),
    Nose(R.string.avatar_part_nose),
    Mouth(R.string.avatar_part_mouth),
    Accessory(R.string.avatar_part_accessory),
}

/** Uma opção na grade: `value` é o índice da peça, `thumb` a miniatura (ou nenhuma) e `swatch` a cor de um tom de pele. */
private data class AvatarOption(val value: Int, val name: String, val thumb: AvatarLayer?, val swatch: Color? = null, val tintThumb: Boolean = false)

private fun optionsFor(part: AvatarPart): List<AvatarOption> =
    when (part) {
        AvatarPart.Clothes -> AvatarCatalog.clothesNames.mapIndexed { i, n -> AvatarOption(i, n, AvatarLayer("roupa-opcao-$i")) }
        AvatarPart.Skin ->
            AvatarCatalog.skinDisplayOrder.map { i ->
                val tone = AvatarCatalog.skins[i]
                AvatarOption(i, tone.name, null, swatch = Color(tone.swatchHex.toInt()))
            }
        AvatarPart.Hair ->
            AvatarCatalog.hairNames.mapIndexed { i, n ->
                AvatarOption(i, n, if (i == AvatarCatalog.NO_HAIR) null else AvatarLayer("cabelo-completo-$i"))
            }
        AvatarPart.Eyes -> AvatarCatalog.eyesNames.mapIndexed { i, n -> AvatarOption(i, n, AvatarLayer("olhos-opcao-$i")) }
        AvatarPart.Brows -> AvatarCatalog.browsNames.mapIndexed { i, n -> AvatarOption(i, n, AvatarLayer("sobrancelhas-opcao-$i")) }
        AvatarPart.Nose -> AvatarCatalog.noseNames.mapIndexed { i, n -> AvatarOption(i, n, AvatarLayer("nariz-opcao-$i"), tintThumb = true) }
        AvatarPart.Mouth -> AvatarCatalog.mouthNames.mapIndexed { i, n -> AvatarOption(i, n, AvatarLayer("boca-opcao-$i")) }
        AvatarPart.Accessory ->
            AvatarCatalog.accessoryNames.mapIndexed { i, n -> AvatarOption(i, n, if (i == 0) null else AvatarLayer("acessorio-0")) }
    }

private fun AvatarComposition.valueOf(part: AvatarPart): Int =
    when (part) {
        AvatarPart.Clothes -> clothes
        AvatarPart.Skin -> skin
        AvatarPart.Hair -> hair
        AvatarPart.Eyes -> eyes
        AvatarPart.Brows -> brows
        AvatarPart.Nose -> nose
        AvatarPart.Mouth -> mouth
        AvatarPart.Accessory -> accessory
    }

private fun AvatarComposition.with(part: AvatarPart, value: Int): AvatarComposition =
    when (part) {
        AvatarPart.Clothes -> copy(clothes = value)
        AvatarPart.Skin -> copy(skin = value)
        AvatarPart.Hair -> copy(hair = value)
        AvatarPart.Eyes -> copy(eyes = value)
        AvatarPart.Brows -> copy(brows = value)
        AvatarPart.Nose -> copy(nose = value)
        AvatarPart.Mouth -> copy(mouth = value)
        AvatarPart.Accessory -> copy(accessory = value)
    }

/** Um avatar sorteado entre todas as peças válidas. */
internal fun randomAvatar(random: Random = Random): AvatarComposition =
    AvatarComposition(
        clothes = random.nextInt(AvatarCatalog.CLOTHES),
        skin = random.nextInt(AvatarCatalog.SKINS),
        hair = random.nextInt(AvatarCatalog.HAIRS),
        eyes = random.nextInt(AvatarCatalog.EYES),
        brows = random.nextInt(AvatarCatalog.BROWS),
        nose = random.nextInt(AvatarCatalog.NOSES),
        mouth = random.nextInt(AvatarCatalog.MOUTHS),
        accessory = random.nextInt(AvatarCatalog.ACCESSORIES),
    )

/**
 * Editor do avatar por peças: oito categorias, grade de miniaturas e os botões Aleatório e Padrão. O escolhido é
 * sempre amarelo, sem marca no texto, como no restante da personalização.
 */
@Composable
internal fun AvatarEditor(avatar: AvatarComposition, onChange: (AvatarComposition) -> Unit, initialPart: Int = 0) {
    var partName by rememberSaveable { mutableStateOf(AvatarPart.entries[initialPart.coerceIn(0, AvatarPart.entries.lastIndex)].name) }
    val part = AvatarPart.valueOf(partName)
    val options = optionsFor(part)
    val current = avatar.valueOf(part)
    BoxWithConstraints {
        val columns = (maxWidth.value / 98f).toInt().coerceIn(3, 6)
        Column(
            Modifier
                .fillMaxWidth()
                .paperPanel(
                    fill = Color(0xFFFFF9EF),
                    base = Color.Transparent,
                    facetLight = Color(0xFFEEE5D5),
                    facetDark = Color(0xFFEEE5D5),
                    border = AvatarCreamLine,
                    shape = RoundedCornerShape(topStart = 9.dp, topEnd = 22.dp, bottomEnd = 12.dp, bottomStart = 18.dp),
                    radius = 22.dp,
                    facet = 34.dp,
                    shift = 0.dp,
                )
                .padding(17.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.avatar_editor_title), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = AvatarInk)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AvatarPart.entries.forEach { p ->
                    TabButton(stringResource(p.label), p == part, Modifier.widthIn(min = 92.dp)) { partName = p.name }
                }
            }
            options.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max)) {
                    row.forEach { option ->
                        OptionTile(option, avatar, option.value == current, Modifier.weight(1f)) { onChange(avatar.with(part, option.value)) }
                    }
                    repeat(columns - row.size) { Box(Modifier.weight(1f)) }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PaperButton(stringResource(R.string.avatar_editor_random), { onChange(randomAvatar()) }, Modifier.weight(1f), PaperButtonStyle.Quiet)
                PaperButton(stringResource(R.string.avatar_editor_reset), { onChange(AvatarComposition.Default) }, Modifier.weight(1f), PaperButtonStyle.Quiet)
            }
        }
    }
}

@Composable
private fun OptionTile(option: AvatarOption, avatar: AvatarComposition, selected: Boolean, modifier: Modifier, onPick: () -> Unit) {
    val context = LocalContext.current
    Column(
        modifier
            .semantics { contentDescription = option.name; this.selected = selected }
            .paperPanel(
                fill = if (selected) Color(0xFFFACC15) else Color.White,
                base = AvatarCreamBase,
                facetLight = Color.Transparent,
                facetDark = Color.Transparent,
                border = if (selected) Color(0xFFC9BBA2) else AvatarCreamLine,
                shape = AvatarCardShape,
                radius = 13.dp,
                facet = 0.dp,
                shift = 3.dp,
            )
            .profileAction(role = Role.RadioButton, onClick = onPick)
            .padding(horizontal = 4.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
            val swatch = option.swatch
            val bitmap = option.thumb?.let { AvatarArt.load(context, it.path) }
            when {
                swatch != null -> Box(Modifier.size(44.dp).clip(CircleShape).background(swatch).border(2.dp, AvatarInk.copy(alpha = 0.25f), CircleShape))
                bitmap != null ->
                    Image(
                        bitmap, null, Modifier.size(64.dp), contentScale = ContentScale.Fit,
                        colorFilter = if (option.tintThumb) ColorFilter.colorMatrix(ColorMatrix(SkinFilter.matrixFor(AvatarCatalog.skins[avatar.skin]))) else null,
                    )
                else -> Text("×", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = AvatarInk)
            }
        }
        Text(option.name, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 11.52.sp, color = AvatarInk, textAlign = TextAlign.Center, maxLines = 2)
    }
}
