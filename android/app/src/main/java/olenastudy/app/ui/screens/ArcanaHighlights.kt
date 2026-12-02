package olenastudy.app.ui.screens

import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import olenastudy.app.R
import olenastudy.app.data.arcana.ArcanaCard
import olenastudy.app.data.arcana.ArcanaCatalog
import olenastudy.app.data.arcana.ArcanaCollection
import olenastudy.app.data.arcana.ArcanaFavorites
import olenastudy.app.data.arcana.FavoriteChange
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme

/**
 * Os três destaques do Arcano (a vitrine do Perfil e o painel "Destaques do perfil" da galeria), reutilizáveis.
 *
 * Mostra as favoritas efetivas de [collection] (sem coleção real, os três espaços ficam vazios, como "Favorita"),
 * com a carta desenhada pelo mesmo [ArcanaCardView] da galeria. [onInspect] recebe o id da carta tocada. Remover e
 * mover só ficam disponíveis (como ações de acessibilidade) quando [onFavoritesChange] existe, ou seja, quando há onde
 * salvar. [onChooseEmpty] torna cada espaço vazio um botão (por exemplo, abrir a galeria), como a vitrine do Perfil sempre
 * fez. Nunca concede nem simula posse.
 */
@Composable
fun ArcanaHighlightsRow(
    collection: ArcanaCollection,
    onInspect: (String) -> Unit,
    modifier: Modifier = Modifier,
    onFavoritesChange: ((List<String>) -> Unit)? = null,
    onChooseEmpty: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val all = remember { ArcanaCatalog.load(context) }
    val favorites = collection.favorites(all.map { it.id })
    val owned = collection.earned.keys
    val remove: ((String) -> Unit)? = onFavoritesChange?.let { save -> { id: String -> save(ArcanaFavorites.remove(favorites, id)) } }
    val move: ((String, Int) -> Unit)? = onFavoritesChange?.let { save ->
        { id: String, to: Int ->
            val change = ArcanaFavorites.place(favorites, id, to, owned)
            if (change is FavoriteChange.Updated) save(change.favorites)
        }
    }
    ArcanaHighlightSlots(all, favorites, onInspect, remove, move, modifier, onChooseEmpty, editor = false)
}

/** Os três espaços, já com as favoritas resolvidas. [onRemove] e [onMove] nulos desligam essas ações. */
@Composable
internal fun ArcanaHighlightSlots(
    all: List<ArcanaCard>,
    favorites: List<String>,
    onInspect: (String) -> Unit,
    onRemove: ((String) -> Unit)?,
    onMove: ((String, Int) -> Unit)?,
    modifier: Modifier = Modifier,
    onChooseEmpty: (() -> Unit)? = null,
    drag: HighlightDragState? = null,
    onDrop: ((String, Int?) -> Unit)? = null,
    editor: Boolean = true,
) {
    val colors = OlenaTheme.colors
    val dark = colors.isDark
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp > 600
    val rowWidth = if (editor) maxWidth else minOf(maxWidth, 700.dp)
    val gap = if (editor) 11.7.dp else (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp * .03f).coerceIn(8.dp, 24.dp)
    val thumbWidth = if (editor) 70.dp else minOf(if (!wide) 110.dp else 150.dp, (rowWidth - gap * 2) / 3 - 8.dp)
    Row(Modifier.widthIn(max = rowWidth).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
        repeat(ArcanaFavorites.MAX) { index ->
            val card = favorites.getOrNull(index)?.let { id -> all.firstOrNull { it.id == id } }
            // O espaço sob o dedo sobe 5 dp, como o alvo de destaque do site.
            val targeted = drag?.target == index
            val targetAmount by androidx.compose.animation.core.animateFloatAsState(if (targeted) 1f else 0f, androidx.compose.animation.core.tween(180), label = "slot-target")
            val targetText = stringResource(R.string.arcana_slot_target)
            Box(Modifier.weight(1f)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .then(if (editor) Modifier.heightIn(min = 154.3.dp) else Modifier)
                    // A área do destino é medida antes do deslocamento, para não oscilar quando o espaço sobe.
                    .then(if (drag != null) Modifier.dropSlot(drag, index) else Modifier)
                    // `.arcana-feature-slot.is-target`: fundo #facc1533, base de 3 dp #facc15 e translateY(-5px), com transição de 180 ms.
                    .offset(y = androidx.compose.animation.core.animateDpAsState(if (targeted) (-5).dp else 0.dp, androidx.compose.animation.core.tween(180), label = "slot-lift").value)
                    .drawBehind {
                        if (targetAmount > 0f) {
                            drawRect(Color(0xFFFACC15).copy(alpha = 0.2f * targetAmount))
                            drawRect(Color(0xFFFACC15).copy(alpha = targetAmount), Offset(0f, size.height - 3.dp.toPx()), androidx.compose.ui.geometry.Size(size.width, 3.dp.toPx()))
                        }
                    }
                    .testTag("arcana-slot-$index")
                    .semantics { if (targeted) stateDescription = targetText },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (card == null) {
                    val label = stringResource(R.string.arcana_choose_favorite)
                    Image(
                        painterResource(if (dark) R.drawable.art_arcana_slot_dark else R.drawable.art_arcana_slot), null,
                        Modifier
                            .padding(top = 4.dp)
                            .size(width = thumbWidth, height = thumbWidth / ARCANA_CARD_ASPECT)
                            .then(
                                if (onChooseEmpty != null) {
                                    Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onChooseEmpty)
                                } else {
                                    Modifier
                                },
                            )
                            .semantics { contentDescription = label },
                    )
                    Text(
                        stringResource(R.string.arcana_favorite),
                        fontFamily = ManropeFamily, fontWeight = FontWeight.Medium, fontSize = if (!editor && wide) 12.8.sp else 11.52.sp, lineHeight = 15.sp, color = colors.text,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                } else {
                    val inspect = stringResource(R.string.arcana_inspect_card, card.name)
                    val removeLabel = stringResource(R.string.arcana_favorite_remove)
                    val left = stringResource(R.string.arcana_move_left)
                    val right = stringResource(R.string.arcana_move_right)
                    val art = rememberArcanaArt(card, full = false)
                    ArcanaCardView(
                        card, art,
                        Modifier
                            .padding(top = 4.dp)
                            .widthIn(max = thumbWidth)
                            .then(
                                if (drag != null && onDrop != null) {
                                    Modifier.dragToHighlight(drag, card.id, enabled = true, allowRemove = true, longPress = false) { onDrop(card.id, it) }
                                } else {
                                    Modifier
                                },
                            )
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button) { onInspect(card.id) }
                            .semantics {
                                contentDescription = inspect
                                val actions = mutableListOf<CustomAccessibilityAction>()
                                if (onMove != null && index > 0) actions += CustomAccessibilityAction(left) { onMove(card.id, index - 1); true }
                                if (onMove != null && index < ArcanaFavorites.MAX - 1) actions += CustomAccessibilityAction(right) { onMove(card.id, index + 1); true }
                                if (onRemove != null) actions += CustomAccessibilityAction(removeLabel) { onRemove(card.id); true }
                                customActions = actions
                            },
                        thumbnail = true,
                        describe = false,
                    )
                    Text(
                        card.name, fontFamily = ManropeFamily, fontWeight = FontWeight.Medium, fontSize = 11.52.sp, lineHeight = 15.sp, color = colors.text,
                        textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            // Como `open && id` no site: o X só existe com a galeria aberta (drag != null), nunca nos destaques do Perfil.
            if (card != null && onRemove != null && drag != null) {
                // `.arcana-feature-remove` do site: botão 44x44 no canto superior direito do espaço, ícone 18x18.
                val removeLabel = stringResource(R.string.arcana_favorite_remove)
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(44.dp)
                        .testTag("arcana-slot-remove-$index")
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button) { onRemove(card.id) }
                        .semantics { contentDescription = removeLabel },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(painterResource(R.drawable.art_close), null, Modifier.size(18.dp))
                }
            }
            }
        }
    }
    }
}
