package olenastudy.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.ui.graphics.drawscope.withTransform

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import olenastudy.app.R
import olenastudy.app.data.achievements.AchievementCollection
import olenastudy.app.data.achievements.AchievementEntry
import olenastudy.app.data.achievements.AchievementFamilies
import olenastudy.app.data.achievements.AchievementFavorites
import olenastudy.app.data.achievements.AchievementLayout
import olenastudy.app.data.achievements.AchievementTotals
import olenastudy.app.data.arcana.ArcanaDates
import olenastudy.app.sound.Cue
import olenastudy.app.sound.rememberCuePlayer
import olenastudy.app.ui.LocalHighlightSelections
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.paperDigitRes
import olenastudy.app.ui.components.paperPanel
import olenastudy.app.ui.components.GlyphColors
import olenastudy.app.ui.components.drawPaperDigit

private val SlotShape = RoundedCornerShape(topStart = 5.dp, topEnd = 13.dp, bottomEnd = 6.dp, bottomStart = 11.dp)
private val YellowTab = Color(0xFFFACC15)

private enum class AchievementTab(val key: String, val icon: Int, val label: Int) {
    Math("math", R.drawable.art_conq_tab_mathematics, R.string.achievements_tab_math),
    English("english", R.drawable.art_conq_tab_english, R.string.achievements_tab_english),
    General("general", R.drawable.art_conq_tab_general, R.string.achievements_tab_general),
    Chess("chess", R.drawable.chess_n_gold, R.string.achievements_tab_chess),
}

/** Nome da conquista com o nível: material nas gerais ("· Bronze") e a meta nas demais, como `title()` do site. */
internal fun achievementTitle(entry: AchievementEntry): String =
    if (entry.tab == "general") entry.name + (entry.material?.let { " · $it" } ?: "") else entry.name + " " + entry.target

/**
 * Galeria de Conquistas: título de papel, destaques do perfil, três abas e a grade do site, com a inspeção de cada
 * conquista (arte, estado, data, descrição, progresso e as etapas da família).
 *
 * [collection] é o contrato de dados reais (obtidas, progresso e favoritas). O padrão é [AchievementCollection.Empty]:
 * sem fonte real tudo fica "Bloqueada" com progresso zero e a interface nunca concede nada. [onFavoritesChange] só deve
 * ser passado quando houver onde salvar; sem ele os botões de destacar nem aparecem. [initialSelected] abre direto a
 * inspeção dessa conquista (a vitrine do Perfil usa isso). [ownerName] é o nome que sai no card de compartilhar (vazio
 * omite a linha, como o site sem nome).
 */
@Composable
fun AchievementsScreen(
    onDismiss: () -> Unit,
    collection: AchievementCollection = AchievementCollection.Empty,
    onFavoritesChange: ((List<String>) -> Unit)? = null,
    initialSelected: String? = null,
    ownerName: String = "",
) {
    // A janela respeita as barras do sistema também nos Samsung com navegação por gestos.
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = true)) {
        AchievementsContent(onDismiss, collection = collection, onFavoritesChange = onFavoritesChange, initialSelected = initialSelected, ownerName = ownerName)
    }
}

/** Conteúdo da galeria sem a janela, para o Paparazzi. */
@Composable
fun AchievementsContent(
    onDismiss: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
    collection: AchievementCollection = AchievementCollection.Empty,
    onFavoritesChange: ((List<String>) -> Unit)? = null,
    initialSelected: String? = null,
    ownerName: String = "",
) {
    val colors = OlenaTheme.colors
    val dark = colors.isDark
    val context = LocalContext.current
    val catalog = remember { AchievementTotals.load(context)?.achievements ?: emptyList() }
    val cues = rememberCuePlayer()
    // Fichas que já fizeram a revelação: rolar a lista de volta não a repete.
    val revealed = remember { mutableSetOf<String>() }
    val drag = remember { HighlightDragState() }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var lastCueId by remember { mutableStateOf("") }
    var tabKey by rememberSaveable { mutableStateOf(initialSelected?.let { id -> catalog.firstOrNull { it.id == id }?.tab } ?: AchievementTab.Math.key) }
    var selectedId by rememberSaveable { mutableStateOf(initialSelected) }
    var sharing by rememberSaveable { mutableStateOf(false) }
    var notice by rememberSaveable { mutableStateOf<String?>(null) }
    val tab = AchievementTab.entries.first { it.key == tabKey }
    val selected = catalog.firstOrNull { it.id == selectedId }
    val earned = collection.earnedIds
    val favorites = collection.favorites(catalog)
    val line = if (dark) Color(0xFF35313E) else Color(0xFFE6DDC9)
    val tooMany = stringResource(R.string.achievements_too_many)
    val back = stringResource(R.string.achievements_back)
    val close = stringResource(R.string.achievements_close_inspection)

    fun closeInspection() {
        if (initialSelected != null) onDismiss() else {
            selectedId = null
            sharing = false
            notice = null
        }
    }
    BackHandler(enabled = selected != null, onBack = ::closeInspection)

    // Como `cue()` do site: abrir uma conquista JÁ OBTIDA toca a nota da raridade, uma vez por conquista.
    fun choose(id: String) {
        selectedId = id
        val entry = catalog.firstOrNull { it.id == id } ?: return
        if (!cues.ready || !collection.owns(id) || lastCueId == id) return
        lastCueId = id
        cues.play(
            when (entry.rarity) {
                "rare" -> Cue.AchievementRare
                "uncommon" -> Cue.AchievementUncommon
                else -> Cue.AchievementCommon
            },
        )
    }

    LaunchedEffect(selectedId, cues.ready, selectedId in earned) {
        if (cues.ready) selected?.let { choose(it.id) }
    }

    // Salvar destaques toca o som de colocar (`achievementPlace`), qualquer que seja a origem da mudança.
    val saveFavorites: ((List<String>) -> Unit)? = onFavoritesChange?.let { save ->
        { list: List<String> ->
            save(list)
            cues.play(Cue.AchievementPlace)
        }
    }

    // Soltar uma conquista num espaço: coloca ali (troca a que estava se os três estão cheios), como
    // `placeAchievementFavorite` do site. Só conquistas obtidas entram e só com onde salvar.
    fun dropOnHighlights(id: String, destination: Int?) {
        val save = saveFavorites ?: return
        if (destination == null || destination < 0) return
        save(AchievementFavorites.place(favorites, id, destination, earned))
        drag.land(destination)
    }
    val onDrop: ((String, Int?) -> Unit)? = if (onFavoritesChange != null) ::dropOnHighlights else null

    fun toggle(id: String) {
        val save = saveFavorites ?: return
        when (val result = AchievementFavorites.toggle(favorites, id, earned)) {
            is AchievementFavorites.Change.Updated -> {
                notice = null
                save(result.favorites)
            }
            AchievementFavorites.Change.NotEarned -> Unit
            AchievementFavorites.Change.TooMany -> notice = tooMany
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(if (selected == null) colors.surface else Color(0xDD17151C))
            .statusBarsPadding().navigationBarsPadding().onGloballyPositioned { rootOrigin = it.positionInWindow() },
        contentAlignment = Alignment.Center,
    ) {
        val grid = AchievementLayout.grid(maxWidth.value.toInt())
        val inspectionArtSize = minOf(270.dp, maxWidth * .65f)
        val panel = if (selected == null) Modifier.fillMaxSize().padding(horizontal = 14.dp) else
            // O <dialog> web conserva o max-width nativo: viewport - 2em - 6px.
            Modifier.padding(horizontal = 19.dp, vertical = 16.dp).widthIn(max = 560.dp).fillMaxWidth()
                .heightIn(max = (maxHeight - 32.dp).coerceAtLeast(0.dp))
                .paperPanel(fill = colors.surface, base = line, facetLight = if (dark) Color(0xFF262230) else Color(0xFFFBF2E2), facetDark = if (dark) Color(0xFF262230) else Color(0xFFFBF2E2), border = line, shape = RoundedCornerShape(0.dp), radius = 0.dp, facet = 16.dp, shift = 6.dp)
                .padding(1.dp) // CSS border-box: a borda reduz a largura útil dos chips.
                .padding(if (maxWidth <= 650.dp) 16.dp else 24.dp)
        Column(panel) {
            if (selected == null) {
                Row(Modifier.fillMaxWidth().height(96.dp).padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painterResource(if (dark) R.drawable.art_conq_title_dark else R.drawable.art_conq_title),
                        stringResource(R.string.profile_achievements), Modifier.size(width = 148.dp, height = 32.dp),
                    )
                Box(Modifier.weight(1f))
                Box(
                    Modifier.size(48.dp)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onDismiss)
                        .semantics { contentDescription = close },
                    contentAlignment = Alignment.Center,
                ) { Image(painterResource(R.drawable.art_close), null, Modifier.size(32.dp)) }
                }
            }
            if (selected != null) {
                AchievementInspection(
                    entry = selected,
                    catalog = catalog,
                    collection = collection,
                    favorite = selected.id in favorites,
                    canFavorite = onFavoritesChange != null,
                    notice = notice,
                    onToggleFavorite = { toggle(selected.id) },
                    onShare = { sharing = true },
                    onClose = ::closeInspection,
                    artSize = inspectionArtSize,
                    onSelect = { choose(it.id) },
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (sharing && collection.owns(selected.id)) {
                    ShareImageDialog(
                        title = stringResource(R.string.profile_achievements),
                        previewDescription = stringResource(R.string.achievements_share_preview),
                        preparingText = stringResource(R.string.achievements_share_preparing),
                        backLabel = stringResource(R.string.achievements_share_back),
                        fileName = ShareImages.achievementFileName(selected.id),
                        onBack = { sharing = false },
                        render = { ShareImages.achievement(context, selected, loadAchievementArt(context, selected, full = true), ownerName, collection.earnedAtMs(selected.id)) },
                    )
                }
            } else {
                val visible = AchievementFamilies.visible(catalog, earned, tab.key)
                LazyColumn(state = listState, modifier = Modifier.weight(1f)) {
                    item {
                        AchievementHighlightsPanel(
                            catalog = catalog,
                            favorites = favorites,
                            earned = earned,
                            line = line,
                            onInspect = { choose(it) },
                            onFavoritesChange = saveFavorites,
                            drag = drag,
                            onDrop = onDrop,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                    item { Tabs(tab, line, Modifier.padding(top = 22.dp)) { tabKey = it.key } }
                    item { Box(Modifier.padding(top = 12.dp).fillMaxWidth().height(2.dp).background(line)) }
                    if (collection.earned.isEmpty()) {
                        item {
                            Text(
                                stringResource(R.string.achievements_no_collection),
                                fontFamily = ManropeFamily, fontSize = 12.sp, lineHeight = 18.sp, color = colors.muted,
                                modifier = Modifier.padding(top = 16.dp),
                            )
                        }
                    }
                    notice?.let { message -> item { Text(message, fontFamily = ManropeFamily, fontSize = 12.sp, color = colors.muted, modifier = Modifier.padding(top = 8.dp)) } }
                    item { Box(Modifier.height(24.dp)) }
                    items(visible.chunked(grid.columns), key = { row -> row.first().id }) { row ->
                        Row(
                            Modifier.fillMaxWidth().padding(bottom = grid.rowGapDp.dp),
                            horizontalArrangement = Arrangement.spacedBy(grid.columnGapDp.dp),
                        ) {
                            row.forEach { entry ->
                                AchievementTileView(
                                    entry = entry,
                                    owned = collection.owns(entry.id),
                                    counter = collection.counter(entry),
                                    artMax = grid.artMaxDp.dp,
                                    wide = grid.columns > 3,
                                    revealed = revealed,
                                    drag = drag,
                                    onDrop = onDrop,
                                    onInspect = { choose(entry.id) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            repeat(grid.columns - row.size) { Box(Modifier.weight(1f)) }
                        }
                    }
                    item { Box(Modifier.height(40.dp)) }
                }
            }
        }
        if (selected == null && (listState.canScrollForward || listState.canScrollBackward)) {
            // Indicador persistente como o scrollbar da galeria web; a lista mantém seu próprio gesto.
            Canvas(Modifier.matchParentSize()) {
                val info = listState.layoutInfo
                val total = info.totalItemsCount.coerceAtLeast(1)
                val first = info.visibleItemsInfo.firstOrNull()
                val partial = if (first == null || first.size == 0) 0f else
                    (-first.offset.toFloat() / first.size).coerceIn(0f, 1f)
                val fraction = (info.visibleItemsInfo.size.toFloat() / total).coerceIn(.04f, 1f)
                val thumb = size.height * fraction
                val top = ((listState.firstVisibleItemIndex + partial) / total * size.height)
                    .coerceIn(0f, (size.height - thumb).coerceAtLeast(0f))
                val width = 4.dp.toPx()
                drawRect(colors.muted.copy(alpha = .12f), Offset(size.width - width, 0f), androidx.compose.ui.geometry.Size(width, size.height))
                drawRect(colors.muted.copy(alpha = .5f), Offset(size.width - width, top), androidx.compose.ui.geometry.Size(width, thumb))
            }
        }
        drag.ghostId?.let { id -> catalog.firstOrNull { it.id == id } }?.let { ghost ->
            val art = rememberAchievementArt(ghost, full = false)
            val density = LocalDensity.current
            val side = 112.dp
            val half = with(density) { side.toPx() } / 2f
            // O fantasma acompanha o dedo, inclinado 9 graus e 10 % maior, como o do site (112 px).
            Box(
                Modifier
                    .offset { IntOffset((drag.ghostAt.x - rootOrigin.x - half).roundToInt(), (drag.ghostAt.y - rootOrigin.y - half).roundToInt()) }
                    .size(side)
                    .rotate(-9f)
                    .scale(1.1f),
            ) { AchievementArtView(ghost, art, Modifier.fillMaxSize()) }
        }
    }
}

/**
 * Os três destaques de conquistas, reutilizáveis (a vitrine do Perfil e o painel da galeria). Mostra as favoritas
 * efetivas de [collection]; sem coleção real os três espaços ficam vazios (com o "+"). Remover e mover só existem como
 * ações de acessibilidade quando [onFavoritesChange] existe. [onChooseEmpty] torna cada espaço vazio um botão (por
 * exemplo, abrir a galeria), como a vitrine do Perfil sempre fez. Nunca concede nem simula conquistas.
 */
@Composable
fun AchievementHighlightsRow(
    collection: AchievementCollection,
    onInspect: (String) -> Unit,
    modifier: Modifier = Modifier,
    onFavoritesChange: ((List<String>) -> Unit)? = null,
    onChooseEmpty: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val catalog = remember { AchievementTotals.load(context)?.achievements ?: emptyList() }
    val colors = OlenaTheme.colors
    val favorites = collection.favorites(catalog)
    // Vitrine: tiles de arte e nome. Os slots de 80/64 dp pertencem somente ao editor da galeria.
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val compact = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp <= 650
        val artMax = if (compact) 116.dp else 140.dp
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(AchievementFavorites.MAX) { index ->
                val entry = favorites.getOrNull(index)?.let { id -> catalog.firstOrNull { it.id == id } }
                val label = if (entry == null) stringResource(R.string.achievements_empty_slot, index + 1) else achievementTitle(entry)
                val remove = stringResource(R.string.achievements_favorite_remove)
                Column(
                    Modifier.weight(1f).padding(vertical = 8.dp)
                        .then(if (entry != null || onChooseEmpty != null) Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button) {
                            if (entry != null) onInspect(entry.id) else onChooseEmpty?.invoke()
                        } else Modifier)
                        .semantics(mergeDescendants = true) {
                            contentDescription = label
                            if (entry != null && onFavoritesChange != null) customActions = listOf(CustomAccessibilityAction(remove) {
                                onFavoritesChange(AchievementFavorites.remove(favorites, entry.id)); true
                            })
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (entry != null) {
                        AchievementArtView(entry, rememberAchievementArt(entry, full = false), Modifier.widthIn(max = artMax).fillMaxWidth())
                        Text(entry.name, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = if (compact) 12.sp else 13.6.sp,
                            lineHeight = if (compact) 15.6.sp else 17.7.sp, color = colors.text, textAlign = TextAlign.Center)
                    } else {
                        Box(Modifier.fillMaxWidth().heightIn(min = 110.dp).background(if (colors.isDark) Color(0xFF262230) else Color(0xFFFBF2E2), SlotShape), contentAlignment = Alignment.Center) {
                            Image(painterResource(if (colors.isDark) R.drawable.art_profile_plus_dark else R.drawable.art_profile_plus), null, Modifier.size(32.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AchievementHighlightsPanel(
    catalog: List<AchievementEntry>,
    favorites: List<String>,
    earned: Set<String>,
    line: Color,
    onInspect: (String) -> Unit,
    onFavoritesChange: ((List<String>) -> Unit)?,
    drag: HighlightDragState,
    onDrop: ((String, Int?) -> Unit)?,
    modifier: Modifier,
) {
    val colors = OlenaTheme.colors
    val dark = colors.isDark
    Column(
        modifier
            .fillMaxWidth()
            .paperPanel(
                fill = if (dark) Color(0xFF262230) else Color(0xFFFBF2E2),
                base = Color.Transparent,
                facetLight = line,
                facetDark = line,
                border = Color.Transparent,
                shape = RoundedCornerShape(0.dp),
                radius = 0.dp,
                facet = 24.dp,
                shift = 0.dp,
            )
            .padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(stringResource(R.string.profile_highlights), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = colors.text)
        // Na galeria tocar numa conquista destacada a REMOVE dos destaques (como o site); o arrasto reordena ou troca.
        AchievementHighlightSlots(catalog, favorites, earned, onInspect, onFavoritesChange, Modifier, tapRemoves = true, drag = drag, onDrop = onDrop)
    }
}

@Composable
private fun AchievementHighlightSlots(
    catalog: List<AchievementEntry>,
    favorites: List<String>,
    earned: Set<String>,
    onInspect: (String) -> Unit,
    onFavoritesChange: ((List<String>) -> Unit)?,
    modifier: Modifier,
    onChooseEmpty: (() -> Unit)? = null,
    tapRemoves: Boolean = false,
    drag: HighlightDragState? = null,
    onDrop: ((String, Int?) -> Unit)? = null,
) {
    val colors = OlenaTheme.colors
    val dark = colors.isDark
    val highlights = LocalHighlightSelections.current
    val line = if (dark) Color(0xFF35313E) else Color(0xFFE6DDC9)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(AchievementFavorites.MAX) { index ->
            val entry = favorites.getOrNull(index)?.let { id -> catalog.firstOrNull { it.id == id } }
            val slotLabel = if (entry != null) stringResource(R.string.achievements_remove_feature, achievementTitle(entry)) else stringResource(R.string.achievements_empty_slot, index + 1)
            val left = stringResource(R.string.achievements_move_left)
            val right = stringResource(R.string.achievements_move_right)
            val remove = stringResource(R.string.achievements_favorite_remove)
            // O espaço sob o dedo sobe 4 dp e cresce 2,5 %, como `data-drop-target` do site (a barra amarela só com realce).
            val targeted = drag?.target == index
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 80.dp)
                    // A área do destino é medida antes do deslocamento, para não oscilar quando o espaço sobe.
                    .then(if (drag != null) Modifier.dropSlot(drag, index) else Modifier)
                    .offset(y = if (targeted) (-4).dp else 0.dp)
                    .scale(if (targeted) 1.025f else 1f)
                    .paperPanel(
                        fill = if (dark) Color(0xFF201D26) else Color.White,
                        base = line,
                        facetLight = Color.Transparent,
                        facetDark = if (dark) Color(0xFF262230) else Color(0xFFEEE5D5),
                        border = line,
                        shape = SlotShape,
                        radius = 13.dp,
                        facet = 22.dp,
                        shift = 3.dp,
                    )
                    .then(
                        if (entry != null) {
                            Modifier
                                .then(
                                    if (drag != null && onDrop != null && onFavoritesChange != null) {
                                        Modifier.dragToHighlight(drag, entry.id, enabled = true, allowRemove = false, longPress = false) { onDrop(entry.id, it) }
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button) {
                                    if (tapRemoves && onFavoritesChange != null) onFavoritesChange(AchievementFavorites.remove(favorites, entry.id)) else onInspect(entry.id)
                                }
                                .semantics {
                                    contentDescription = slotLabel
                                    val actions = mutableListOf<CustomAccessibilityAction>()
                                    if (onFavoritesChange != null) {
                                        if (index > 0) actions += CustomAccessibilityAction(left) { onFavoritesChange(AchievementFavorites.place(favorites, entry.id, index - 1, earned)); true }
                                        if (index < AchievementFavorites.MAX - 1) actions += CustomAccessibilityAction(right) { onFavoritesChange(AchievementFavorites.place(favorites, entry.id, index + 1, earned)); true }
                                        actions += CustomAccessibilityAction(remove) { onFavoritesChange(AchievementFavorites.remove(favorites, entry.id)); true }
                                    }
                                    customActions = actions
                                }
                        } else {
                            (if (onChooseEmpty != null) Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onChooseEmpty) else Modifier)
                                .semantics { contentDescription = slotLabel }
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (entry != null) {
                    val art = rememberAchievementArt(entry, full = false)
                    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AchievementArtView(entry, art, Modifier.widthIn(max = 64.dp).fillMaxWidth())
                        Text(entry.name, fontFamily = ManropeFamily, fontSize = 11.2.sp,
                            lineHeight = 15.4.sp, color = colors.text, textAlign = TextAlign.Center)
                    }
                    if (onFavoritesChange != null) {
                        // O X tem alvo próprio; o arrasto do slot não é a ação de remover.
                        Box(
                            Modifier.align(Alignment.TopEnd).size(44.dp)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button) {
                                    onFavoritesChange(AchievementFavorites.remove(favorites, entry.id))
                                }
                                .semantics { contentDescription = "$remove: ${achievementTitle(entry)}" },
                            contentAlignment = Alignment.TopEnd,
                        ) {
                            Image(painterResource(R.drawable.art_close), null, Modifier.padding(3.dp).size(18.dp))
                        }
                    }
                } else {
                    Image(painterResource(if (dark) R.drawable.art_profile_plus_dark else R.drawable.art_profile_plus), null, Modifier.size(width = 26.dp, height = 30.dp))
                }
                // Pouso: faíscas que crescem e giram por 700 ms no espaço onde a conquista caiu.
                drag?.landed?.let { (slot, tick) -> if (slot == index) DropBurst(tick, Modifier.matchParentSize()) }
                if (targeted && highlights) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(5.dp).background(YellowTab))
            }
        }
    }
}

@Composable
private fun Tabs(selected: AchievementTab, line: Color, modifier: Modifier, onSelect: (AchievementTab) -> Unit) {
    val tabsLabel = stringResource(R.string.achievements_tabs_label)
    Row(modifier.semantics { contentDescription = tabsLabel }, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        AchievementTab.entries.forEach { t ->
            val on = t == selected
            val label = stringResource(t.label)
            Column(
                Modifier
                    .size(width = 64.dp, height = 65.dp)
                    .semantics {
                        this.selected = on
                        contentDescription = label
                    }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Tab) { onSelect(t) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // aria-selected mantém a barra amarela mesmo sem realce extra de acessibilidade.
                Image(painterResource(t.icon), null, Modifier.padding(top = 6.dp).size(48.dp))
                Box(
                    Modifier.padding(top = 4.dp).size(width = 64.dp, height = 4.dp).clip(RoundedCornerShape(2.dp))
                        .background(if (on) YellowTab else Color.Transparent),
                )
            }
        }
    }
}

@Composable
private fun rarityColor(rarity: String?): Color {
    val dark = OlenaTheme.colors.isDark
    return when (rarity) {
        "uncommon" -> if (dark) Color(0xFFC4A4FF) else Color(0xFF6B2BC5)
        "rare" -> if (dark) Color(0xFFFFE38A) else Color(0xFF805600)
        else -> if (dark) Color(0xFF80DFE4) else Color(0xFF136B75)
    }
}

@Composable
private fun rarityName(rarity: String?): String =
    stringResource(
        when (rarity) {
            "uncommon" -> R.string.achievements_rarity_uncommon
            "rare" -> R.string.achievements_rarity_rare
            else -> R.string.achievements_rarity_common
        },
    )

/** Cartão da galeria: arte (cinza e esmaecida se bloqueada), nome, raridade ou material, ilha e o contador "n / meta". */
@Composable
private fun AchievementTileView(
    entry: AchievementEntry,
    owned: Boolean,
    counter: Int,
    artMax: Dp,
    wide: Boolean,
    revealed: MutableSet<String>,
    drag: HighlightDragState,
    onDrop: ((String, Int?) -> Unit)?,
    onInspect: () -> Unit,
    modifier: Modifier,
) {
    val colors = OlenaTheme.colors
    val dark = colors.isDark
    val art = rememberAchievementArt(entry, full = false)
    val state = stringResource(if (owned) R.string.achievements_status_earned else R.string.achievements_status_locked)
    val description = achievementTitle(entry) + ". " + state
    Column(
        modifier
            .enterOnce(entry.id, revealed, Entrance.ACHIEVEMENT_MS, Easings.Reveal, Entrance::achievement)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onInspect)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AchievementArtView(
            entry, art,
            Modifier
                .widthIn(max = artMax)
                .fillMaxWidth()
                // Só a placa arrasta, e segurando um instante, para a lista continuar rolando (no site a placa tem `touch-action: none`).
                .then(
                    if (owned && onDrop != null) {
                        Modifier.dragToHighlight(drag, entry.id, enabled = true, allowRemove = false, longPress = true) { onDrop(entry.id, it) }
                    } else {
                        Modifier
                    },
                ),
            locked = !owned,
        )
        Text(
            entry.name,
            fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = if (wide) 13.6.sp else 12.sp, lineHeight = if (wide) 17.7.sp else 15.6.sp,
            color = colors.text, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 150.dp).heightIn(min = 31.dp),
        )
        Text(
            entry.material ?: rarityName(entry.rarity),
            fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 12.8.sp, color = rarityColor(entry.rarity),
        )
        entry.courseTitle?.let {
            Text(it, fontFamily = ManropeFamily, fontSize = 11.2.sp, color = colors.muted, textAlign = TextAlign.Center)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            counter.toString().forEach { Image(painterResource(paperDigitRes(it - '0', dark)), null, Modifier.size(width = 8.dp, height = 13.dp)) }
            Text(" / ", fontFamily = ManropeFamily, fontSize = 11.2.sp, color = colors.muted)
            entry.target.toString().forEach { Image(painterResource(paperDigitRes(it - '0', dark)), null, Modifier.size(width = 8.dp, height = 13.dp)) }
        }
    }
}

/**
 * Inspeção de uma conquista, como o `achievement-inspection` do site: a arte grande, "Raridade · Conquistada/Bloqueada",
 * a data (se obtida), o nome, a ilha, o texto "Para conquistar:" ou "Você conquistou este objetivo:", a descrição, o
 * progresso real (se houver e ainda não obtida) e as etapas da família, cada uma com o nível.
 */
@Composable
private fun AchievementInspection(
    entry: AchievementEntry,
    catalog: List<AchievementEntry>,
    collection: AchievementCollection,
    favorite: Boolean,
    canFavorite: Boolean,
    notice: String?,
    onToggleFavorite: () -> Unit,
    onShare: () -> Unit,
    onClose: () -> Unit,
    artSize: Dp,
    onSelect: (AchievementEntry) -> Unit,
    modifier: Modifier,
) {
    val colors = OlenaTheme.colors
    val dark = colors.isDark
    val owned = collection.owns(entry.id)
    val art = rememberAchievementArt(entry, full = true)
    val previewArt = rememberAchievementArt(entry, full = false)
    val tiers = AchievementFamilies.tiers(catalog, entry)
    val progress = collection.progress[entry.id]
    val earnedAt = collection.earnedAtMs(entry.id)
    val line = if (dark) Color(0xFF35313E) else Color(0xFFE6DDC9)
    val favoriteLabel = stringResource(if (favorite) R.string.achievements_favorite_remove else R.string.achievements_favorite_add)
    Column(
        modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        // Ferramentas fora da área rolável: não desaparecem ao abrir ou mudar de etapa.
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("achievement-inspection-tools"), verticalAlignment = Alignment.CenterVertically) {
            val closeLabel = stringResource(R.string.achievements_close_inspection)
            Box(
                Modifier.size(48.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onClose)
                    .semantics { contentDescription = closeLabel },
                contentAlignment = Alignment.Center,
            ) { Image(painterResource(R.drawable.art_close), null, Modifier.size(32.dp)) }
            Box(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (canFavorite) Box(
                    Modifier.size(48.dp).alpha(if (owned) 1f else .4f)
                        .clickable(enabled = owned, interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onToggleFavorite)
                        .semantics {
                            contentDescription = favoriteLabel
                            this.selected = favorite
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    CollectionFavoriteStar(favorite, Modifier.size(28.dp))
                }
                if (owned) {
                    val shareLabel = stringResource(R.string.achievements_share)
                    Box(
                        Modifier.size(48.dp)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onShare)
                            .semantics { contentDescription = shareLabel },
                        contentAlignment = Alignment.Center,
                    ) { Image(painterResource(if (dark) R.drawable.art_friends_share_dark else R.drawable.art_friends_share_light), null, Modifier.size(32.dp)) }
                }
            }
        }
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(bottom = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(0.dp)) {
            // Troca de etapa (achievement-tier-in): a placa entra de lado, o brilho amarelo cresce e o texto sobe.
            val reduce = LocalReduceMotion.current
            var lastTarget by remember { mutableIntStateOf(entry.target) }
            val fromDp = if (entry.target < lastTarget) -TierMotion.FROM_DP else TierMotion.FROM_DP
            val artProgress = remember(entry.id) { Animatable(if (reduce) 1f else 0f) }
            val glowProgress = remember(entry.id) { Animatable(if (reduce) 1f else 0f) }
            val textProgress = remember(entry.id) { Animatable(if (reduce) 1f else 0f) }
            LaunchedEffect(entry.id) {
                lastTarget = entry.target
                if (!reduce) {
                    launch { artProgress.animateTo(1f, tween(TierMotion.ART_MS, easing = LinearEasing)) }
                    launch { glowProgress.animateTo(1f, tween(TierMotion.GLOW_MS, easing = Easings.EaseOut)) }
                    launch { textProgress.animateTo(1f, tween(TierMotion.TEXT_MS, delayMillis = TierMotion.TEXT_DELAY_MS, easing = Easings.EaseOut)) }
                }
            }
            Box(Modifier.padding(vertical = 12.dp).size(artSize)) {
                if (!reduce) {
                    val glow = TierMotion.glow(glowProgress.value)
                    Canvas(Modifier.matchParentSize()) {
                        val inset = size.width * .08f
                        val side = size.width - inset * 2f
                        val radius = side * 1.4142f / 2f * .68f
                        val center = Offset(size.width / 2f, size.height / 2f)
                        withTransform({ scale(glow.scale, glow.scale, center) }) {
                            drawCircle(Brush.radialGradient(listOf(Color(0x66FACC15), Color.Transparent), center = center, radius = radius), radius = radius, center = center, alpha = glow.alpha)
                        }
                    }
                }
                AchievementArtView(entry, art, Modifier.fillMaxWidth().motion(TierMotion.art(artProgress.value, fromDp)), locked = !owned, previewArt = previewArt)
                if (owned) {
                    val rank = when (entry.rarity) { "rare" -> 3; "uncommon" -> 2; else -> 0 }
                    CardGlints(rank = rank, key = entry.id, modifier = Modifier.matchParentSize())
                }
            }
            Row(Modifier.motion(TierMotion.text(textProgress.value)), verticalAlignment = Alignment.CenterVertically) {
                Text(rarityName(entry.rarity), fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 13.6.sp, color = rarityColor(entry.rarity))
                Text(" · " + stringResource(if (owned) R.string.achievements_status_earned else R.string.achievements_status_locked), fontFamily = ManropeFamily, fontSize = 13.6.sp, color = colors.muted)
            }
            if (owned) {
                if (earnedAt == null) {
                    Text(stringResource(R.string.achievements_date_missing), fontFamily = ManropeFamily, fontSize = 13.sp, color = colors.muted)
                } else {
                    val date = remember(earnedAt) { ArcanaDates.numeric(earnedAt) }
                    Row(Modifier.padding(top = 10.dp).background(if (dark) Color(0xFF262230) else Color(0xFFFBF2E2), CutCornerShape(topStart = 10.dp, bottomEnd = 8.dp)).padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        val numberColors = GlyphColors(colors.text, colors.muted, line, colors.text)
                        date.split('/').forEachIndexed { index, part ->
                            if (index > 0) Text("/", fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, color = colors.text)
                            Row(horizontalArrangement = Arrangement.spacedBy(.6.dp)) {
                                part.forEach { ch -> Canvas(Modifier.size(width = 15.84.dp, height = 23.52.dp)) {
                                    drawPaperDigit(ch, 0f, 0f, size.height, numberColors)
                                } }
                            }
                        }
                    }
                }
            }
            Text(achievementTitle(entry), modifier = Modifier.padding(vertical = 12.dp), fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 20.8.sp, color = colors.text, textAlign = TextAlign.Center)
            entry.courseTitle?.let { Text(it, fontFamily = ManropeFamily, fontSize = 13.sp, color = colors.muted, textAlign = TextAlign.Center) }
            Text(
                stringResource(if (owned) R.string.achievements_you_earned else R.string.achievements_to_earn),
                fontFamily = ManropeFamily, fontSize = 16.sp, color = colors.text, textAlign = TextAlign.Center,
            )
            Text(
                entry.description.replace("{0}", entry.target.toString()),
                modifier = Modifier.padding(vertical = 10.dp), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 24.sp, color = colors.text, textAlign = TextAlign.Center,
            )
            if (!owned && progress != null) {
                val label = stringResource(R.string.achievements_progress)
                Box(
                    Modifier.widthIn(max = 280.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(if (dark) Color(0xFF35313E) else Color(0xFFE6DDC9))
                        .semantics { contentDescription = "$label $progress/${entry.target}" },
                ) {
                    Box(Modifier.fillMaxWidth((progress.toFloat() / entry.target).coerceIn(0f, 1f)).height(8.dp).background(YellowTab))
                }
                Text("$progress/${entry.target}", fontFamily = ManropeFamily, fontSize = 12.sp, color = colors.muted)
            }
            notice?.let { Text(it, fontFamily = ManropeFamily, fontSize = 12.sp, color = colors.muted, textAlign = TextAlign.Center) }
            val tiersLabel = stringResource(R.string.achievements_tiers)
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                Modifier.fillMaxWidth().padding(top = 10.dp).semantics { contentDescription = tiersLabel },
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                tiers.forEach { tier ->
                    val on = tier.id == entry.id
                    val got = collection.owns(tier.id)
                    val label = stringResource(R.string.achievements_step, tier.material ?: tier.target.toString())
                    // A etapa selecionada mantém o amarelo, como o CSS original, mesmo sem realce extra.
                    // Apenas etapas obtidas não selecionadas levam o traço verde-azulado.
                    val fill = if (on) YellowTab else if (dark) Color(0xFF262230) else Color(0xFFFBF2E2)
                    Column(
                        Modifier
                            .heightIn(min = 44.dp)
                            .testTag("achievement-tier-${tier.id}")
                            .offset(y = if (on) (-2).dp else 0.dp)
                            .paperPanel(fill = fill, base = if (on) Color(0xFFC99A00) else line, facetLight = Color(0x22FFFFFF), facetDark = Color(0x10292432), border = if (on) Color(0xFFB89015) else line, shape = RoundedCornerShape(topStart = 5.dp, topEnd = 13.dp, bottomEnd = 6.dp, bottomStart = 11.dp), radius = 13.dp, facet = 9.dp, shift = 3.dp)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button) { onSelect(tier) }
                            .semantics {
                                contentDescription = label
                                this.selected = on
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        if (tier.material != null) {
                            Text(tier.material, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = if (on) Color(0xFF292432) else colors.text, maxLines = 1)
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(.35.dp), verticalAlignment = Alignment.CenterVertically) {
                                tier.target.toString().forEach { Image(painterResource(paperDigitRes(it - '0', dark && !on)), null, Modifier.size(width = 9.24.dp, height = 13.72.dp)) }
                            }
                        }
                        Box(Modifier.padding(top = 3.dp).size(width = 20.dp, height = 3.dp).background(if (got && !on) Color(0xFF138A91) else Color.Transparent))
                    }
                }
            }
        }
    }
}
