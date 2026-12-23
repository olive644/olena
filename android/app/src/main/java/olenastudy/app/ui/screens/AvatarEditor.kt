package olenastudy.app.ui.screens

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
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
import olenastudy.app.R
import olenastudy.app.domain.profile.AvatarCatalog
import olenastudy.app.domain.profile.AvatarComposition
import olenastudy.app.domain.profile.AvatarFraming
import olenastudy.app.domain.profile.AvatarLayer
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.components.AvatarArt
import olenastudy.app.ui.components.AvatarView
import olenastudy.app.ui.components.LocalOwnAvatar
import olenastudy.app.ui.components.paperPanel

/**
 * Avatar do próprio usuário: o montado por peças que o app forneceu ou, sem ele (telas isoladas e testes), o avatar
 * padrão. Os personagens de antes saíram do app; `legacyId` fica só para não mudar quem chama e não muda o desenho.
 */
@Composable
fun OwnAvatarImage(
    @Suppress("UNUSED_PARAMETER") legacyId: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    framing: AvatarFraming = AvatarFraming.Head,
) {
    AvatarView(LocalOwnAvatar.current ?: AvatarComposition.Default, modifier, framing, contentDescription)
}

/**
 * Avatar de uma pessoa em listas e visitas: o avatar montado do próprio usuário quando o @ é o da conta conectada,
 * e para as outras pessoas um avatar novo sorteado pelo @ ([AvatarCatalog.forPerson]).
 */
@Composable
fun PersonAvatar(
    username: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    framing: AvatarFraming = AvatarFraming.Head,
) {
    val ownUsername = ownAccountUsername()
    val ownAvatar = LocalOwnAvatar.current
    val avatar = remember(username, ownUsername, ownAvatar) { personAvatarFor(username, ownUsername, ownAvatar) }
    AvatarView(avatar, modifier, framing, contentDescription)
}

/** Escolha de [PersonAvatar]: o próprio avatar só quando o @ é exatamente o da conta conectada. */
internal fun personAvatarFor(username: String, ownUsername: String?, ownAvatar: AvatarComposition?): AvatarComposition =
    if (ownAvatar != null && ownUsername != null && username == ownUsername) ownAvatar else AvatarCatalog.forPerson(username)


private val AvatarCardShape = RoundedCornerShape(topStart = 5.dp, topEnd = 13.dp, bottomEnd = 6.dp, bottomStart = 11.dp)
private val AvatarInk = Color(0xFF292432)
private val AvatarCreamLine = Color(0xFFD7CBB7)
private val AvatarCreamBase = Color(0xFFC8BAA4)

/**
 * Categorias da tela de personalização, só com ícone (o nome fica no texto acessível), como as abas de um editor de
 * avatar de jogo. As cinco primeiras mudam o avatar montado; Header e Fundo mudam o perfil.
 */
internal enum class CustomizerCategory(@StringRes val label: Int, @DrawableRes val icon: Int, val avatarPart: Boolean) {
    Skin(R.string.avatar_part_skin, R.drawable.ic_avatar_cat_skin, true),
    Hair(R.string.avatar_part_hair, R.drawable.ic_avatar_cat_hair, true),
    Expression(R.string.avatar_part_expression, R.drawable.ic_avatar_cat_expression, true),
    Clothes(R.string.avatar_part_clothes, R.drawable.ic_avatar_cat_clothes, true),
    Accessory(R.string.avatar_part_accessory, R.drawable.ic_avatar_cat_accessory, true),
    Cover(R.string.profile_tab_headers, R.drawable.ic_avatar_cat_cover, false),
}

/** Uma opção na grade: `value` é o índice da peça, `thumb` a miniatura (ou nenhuma) e `swatch` a cor de um tom de pele. */
/** [icon] substitui a miniatura por um desenho próprio, nítido, quando a peça é pequena demais (a estrela do acessório). */
private data class AvatarOption(val value: Int, val name: String, val thumb: AvatarLayer?, val swatch: Color? = null,
    val face: AvatarComposition? = null, @DrawableRes val icon: Int? = null)

private fun optionsFor(category: CustomizerCategory, avatar: AvatarComposition): List<AvatarOption> =
    when (category) {
        CustomizerCategory.Clothes ->
            AvatarCatalog.clothesDisplayOrder.map { i -> AvatarOption(i, AvatarCatalog.clothesNames[i], AvatarLayer("roupa-opcao-$i")) }
        CustomizerCategory.Skin ->
            AvatarCatalog.skinDisplayOrder.map { i ->
                val tone = AvatarCatalog.skins[i]
                AvatarOption(i, tone.name, null, swatch = Color(tone.swatchHex.toInt()))
            }
        CustomizerCategory.Hair ->
            AvatarCatalog.hairDisplayOrder.map { i ->
                AvatarOption(i, AvatarCatalog.hairNames[i], if (i == AvatarCatalog.NO_HAIR) null else AvatarLayer("cabelo-completo-$i"))
            }
        // A miniatura de cada expressão é o próprio rosto do usuário com ela, para ver o conjunto antes de escolher.
        CustomizerCategory.Expression -> AvatarCatalog.expressions.mapIndexed { i, e -> AvatarOption(i, e.name, null, face = e.applyTo(avatar).copy(accessory = 0)) }
        CustomizerCategory.Accessory ->
            AvatarCatalog.availableAccessories.map { i ->
                val name = AvatarCatalog.accessoryNames[i]
                when (i) {
                    0 -> AvatarOption(i, name, null)
                    // A peça da estrela é pequena e borrada ampliada: a miniatura usa a estrela de papel desenhada em vetor.
                    1 -> AvatarOption(i, name, null, icon = R.drawable.ic_avatar_accessory_star)
                    // Bigodes e óculos são finos demais sozinhos: a miniatura é o rosto da pessoa com a peça.
                    else -> AvatarOption(i, name, null, face = avatar.copy(accessory = i))
                }
            }
        CustomizerCategory.Cover -> emptyList()
    }

private fun AvatarComposition.valueOf(category: CustomizerCategory): Int =
    when (category) {
        CustomizerCategory.Clothes -> clothes
        CustomizerCategory.Skin -> skin
        CustomizerCategory.Hair -> hair
        CustomizerCategory.Expression -> AvatarCatalog.expressionIndex(this)
        CustomizerCategory.Accessory -> accessory
        CustomizerCategory.Cover -> -1
    }

private fun AvatarComposition.with(category: CustomizerCategory, value: Int): AvatarComposition =
    when (category) {
        CustomizerCategory.Clothes -> copy(clothes = value)
        CustomizerCategory.Skin -> copy(skin = value)
        CustomizerCategory.Hair -> copy(hair = value)
        CustomizerCategory.Expression -> AvatarCatalog.expressions[value].applyTo(this)
        CustomizerCategory.Accessory -> copy(accessory = value)
        CustomizerCategory.Cover -> this
    }


/** Grade de uma categoria do avatar. O escolhido é sempre amarelo, sem marca no texto. */
@Composable
internal fun AvatarEditor(avatar: AvatarComposition, onChange: (AvatarComposition) -> Unit, category: CustomizerCategory) {
    val options = optionsFor(category, avatar)
    val current = avatar.valueOf(category)
    BoxWithConstraints {
        val columns = (maxWidth.value / 98f).toInt().coerceIn(3, 6)
        Column(Modifier.fillMaxWidth().testTag("avatar-options-${category.name}"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            options.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max)) {
                    row.forEach { option ->
                        OptionTile(option, avatar, option.value == current, Modifier.weight(1f)) { onChange(avatar.with(category, option.value)) }
                    }
                    repeat(columns - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun OptionTile(option: AvatarOption, avatar: AvatarComposition, selected: Boolean, modifier: Modifier, onPick: () -> Unit) {
    val context = LocalContext.current
    Column(
        modifier
            .fillMaxHeight()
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
            val face = option.face
            val bitmap = option.thumb?.let { AvatarArt.load(context, it.path) }
            val icon = option.icon
            when {
                swatch != null -> Box(Modifier.size(44.dp).clip(CircleShape).background(swatch).border(2.dp, AvatarInk.copy(alpha = 0.25f), CircleShape))
                face != null -> AvatarView(face, Modifier.size(64.dp), AvatarFraming.Head, blinks = false)
                icon != null -> Image(painterResource(icon), null, Modifier.size(48.dp))
                bitmap != null -> Image(bitmap, null, Modifier.size(64.dp), contentScale = ContentScale.Fit)
                else -> Text("×", fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = AvatarInk)
            }
        }
        Text(option.name, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 11.52.sp, color = AvatarInk, textAlign = TextAlign.Center, maxLines = 2)
    }
}
