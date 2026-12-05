package olenastudy.app.ui.screens

import androidx.activity.compose.BackHandler

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt
import olenastudy.app.R
import olenastudy.app.data.arcana.ArcanaCard
import olenastudy.app.data.arcana.ArcanaCatalog
import olenastudy.app.data.arcana.ArcanaCategory
import olenastudy.app.data.arcana.ArcanaCollection
import olenastudy.app.data.arcana.ArcanaFavorites
import olenastudy.app.data.arcana.ArcanaLayout
import olenastudy.app.data.arcana.FavoriteChange
import olenastudy.app.sound.Cue
import olenastudy.app.sound.rememberCuePlayer
import olenastudy.app.ui.LocalHighlightSelections
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.paperPanel

private val DialogShape = RoundedCornerShape(topStart = 5.dp, topEnd = 24.dp, bottomEnd = 6.dp, bottomStart = 18.dp)
private val TabShape = RoundedCornerShape(topStart = 5.dp, topEnd = 13.dp, bottomEnd = 6.dp, bottomStart = 11.dp)
private val TabYellow = Color(0xFFFACC15)
private val TabYellowShade = Color(0xFFB28B0B)

private fun ArcanaCategory.icon(): Int =
    when (this) {
        ArcanaCategory.All -> R.drawable.art_arcana_cat_all
        ArcanaCategory.Major -> R.drawable.art_arcana_cat_major
        ArcanaCategory.Minor -> R.drawable.art_arcana_cat_minor
        ArcanaCategory.Wands -> R.drawable.art_arcana_cat_wands
        ArcanaCategory.Cups -> R.drawable.art_arcana_cat_cups
        ArcanaCategory.Swords -> R.drawable.art_arcana_cat_swords
        ArcanaCategory.Pentacles -> R.drawable.art_arcana_cat_pentacles
    }

private fun ArcanaCategory.label(): Int =
    when (this) {
        ArcanaCategory.All -> R.string.arcana_tab_all
        ArcanaCategory.Major -> R.string.arcana_tab_major
        ArcanaCategory.Minor -> R.string.arcana_tab_minor
        ArcanaCategory.Wands -> R.string.arcana_tab_wands
        ArcanaCategory.Cups -> R.string.arcana_tab_cups
        ArcanaCategory.Swords -> R.string.arcana_tab_swords
        ArcanaCategory.Pentacles -> R.string.arcana_tab_pentacles
    }

/**
 * Galeria de Arcano em diálogo de tela cheia, aberta pela seta do título "Arcano" no Perfil.
 *
 * [collection] é o contrato de dados reais (cartas obtidas e favoritas). O padrão é [ArcanaCollection.Empty]: sem
 * fonte real todas as cartas ficam "Ainda não obtida" e a interface nunca concede nada. [onFavoritesChange] só deve
 * ser passado quando houver onde salvar as favoritas; sem ele os botões de destacar nem aparecem. [initialSelected]
 * abre direto a inspeção dessa carta (a vitrine do Perfil usa isso). [ownerName] é o nome que sai no PNG de compartilhar
 * (vazio omite a linha, como o site sem nome).
 */
@Composable
fun ArcanaScreen(
    onDismiss: () -> Unit,
    collection: ArcanaCollection = ArcanaCollection.Empty,
    onFavoritesChange: ((List<String>) -> Unit)? = null,
    initialSelected: String? = null,
    ownerName: String = "",
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = true)) {
        ArcanaContent(onDismiss, collection = collection, onFavoritesChange = onFavoritesChange, initialSelected = initialSelected, ownerName = ownerName)
    }
}

/**
 * Conteúdo da galeria sem o `Dialog` (para testes de imagem). Como no site, o cabeçalho com o título e os
 * destaques do perfil fica fixo e o restante (abas, ajuda e a grade de 78 cartas) rola por baixo dele. Tocar numa
 * carta abre a inspeção (giro de 360°, data de obtenção e interpretação); a seta volta para a coleção.
 */
@Composable
fun ArcanaContent(
    onDismiss: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
    collection: ArcanaCollection = ArcanaCollection.Empty,
    onFavoritesChange: ((List<String>) -> Unit)? = null,
    initialSelected: String? = null,
    ownerName: String = "",
) {
    val colors = OlenaTheme.colors
    val dark = colors.isDark
    val context = LocalContext.current
    val all = remember { ArcanaCatalog.load(context) }
    val cues = rememberCuePlayer()
    // Fichas que já fizeram a entrada: rolar a lista de volta não repete a animação (`arcana-enter` roda uma vez).
    val entered = remember { mutableSetOf<String>() }
    val drag = remember { HighlightDragState() }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var categoryKey by rememberSaveable { mutableStateOf(ArcanaCategory.All.key) }
    var selectedId by rememberSaveable { mutableStateOf(initialSelected) }
    var sharing by rememberSaveable { mutableStateOf(false) }
    var notice by rememberSaveable { mutableStateOf<String?>(null) }
    val category = ArcanaCategory.entries.first { it.key == categoryKey }
    val selected = all.firstOrNull { it.id == selectedId }
    val owned = collection.earned.keys
    val serverFavorites = collection.favorites(all.map { it.id })
    // Otimista: a mudança aparece na hora e o servidor confirma depois (se não chegar em 15 s, volta ao que o servidor tem).
    var optimistic by remember { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(serverFavorites) { optimistic = null }
    LaunchedEffect(optimistic) { if (optimistic != null) { kotlinx.coroutines.delay(15_000); optimistic = null } }
    val favorites = optimistic ?: serverFavorites
    val commit = onFavoritesChange?.let { raw -> { ids: List<String> -> optimistic = ids; raw(ids) } }
    val line = if (dark) Color(0xFF35313E) else Color(0xFFE6DDC9)
    val cream = if (dark) Color(0xFF262230) else Color(0xFFFBF2E2)
    val limitText = stringResource(R.string.arcana_favorite_limit)
    val alreadyText = stringResource(R.string.arcana_favorite_already)
    val lockedText = stringResource(R.string.arcana_favorite_locked)
    LaunchedEffect(selectedId, cues.ready) {
        if (selected != null && cues.ready) cues.play(Cue.CardReveal)
    }
    BackHandler(enabled = selected != null) { selectedId = null; sharing = false; notice = null }

    fun toggle(id: String) {
        val save = commit ?: return
        when (val result = ArcanaFavorites.toggle(favorites, id, owned)) {
            is FavoriteChange.Updated -> {
                notice = null
                save(result.favorites)
                cues.play(Cue.AchievementPlace)
            }
            FavoriteChange.NotOwned -> notice = lockedText
            FavoriteChange.TooMany -> notice = limitText
        }
    }

    // Remover e reordenar só existem quando há onde salvar as favoritas.
    val removeFavorite: ((String) -> Unit)? = commit?.let { save ->
        { id: String ->
            save(ArcanaFavorites.remove(favorites, id))
            cues.play(Cue.AchievementPlace)
        }
    }
    val moveFavorite: ((String, Int) -> Unit)? = commit?.let { save ->
        { id: String, to: Int ->
            val change = ArcanaFavorites.place(favorites, id, to, owned)
            if (change is FavoriteChange.Updated) {
                save(change.favorites)
                cues.play(Cue.AchievementPlace)
            }
        }
    }

    // Soltar uma carta (ou um espaço) no destino: coloca num espaço (trocando o que lá estava se os três estão cheios)
    // ou remove. Só existe com onde salvar as favoritas e só cartas obtidas entram.
    fun dropOnHighlights(id: String, destination: Int?) {
        val save = commit ?: return
        when (destination) {
            null -> Unit
            HighlightDrop.REMOVE -> {
                save(ArcanaFavorites.remove(favorites, id))
                cues.play(Cue.AchievementPlace)
            }
            else -> {
                val change = ArcanaFavorites.place(favorites, id, destination, owned)
                if (change is FavoriteChange.Updated) {
                    save(change.favorites)
                    cues.play(Cue.AchievementPlace)
                    drag.land(destination)
                }
            }
        }
    }
    val onDrop: ((String, Int?) -> Unit)? = if (onFavoritesChange != null) ::dropOnHighlights else null

    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { rootOrigin = it.positionInWindow() }) {
        val grid = ArcanaLayout.grid(maxWidth.value.toInt())
        Box(
            Modifier
                .fillMaxSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 19.dp, vertical = 16.dp),
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .paperPanel(
                        fill = colors.surface,
                        base = cream,
                        facetLight = Color.Transparent,
                        facetDark = Color.Transparent,
                        border = line,
                        shape = DialogShape,
                        radius = 24.dp,
                        facet = 0.dp,
                        shift = 9.dp,
                    ),
            ) {
                Column(Modifier.fillMaxWidth().background(colors.surface).padding(start = 17.dp, end = 17.dp, top = 9.dp, bottom = 8.dp)) {
                    Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            selected?.name ?: stringResource(R.string.profile_arcana),
                            fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 18.4.sp, lineHeight = 26.sp, color = colors.text,
                            maxLines = 1, modifier = Modifier.weight(1f),
                        )
                        Box(
                            Modifier
                                .size(44.dp)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onDismiss)
                                .semantics { contentDescription = "Fechar" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(painterResource(R.drawable.art_close), null, Modifier.size(28.dp))
                        }
                    }
                    if (selected == null) {
                        Highlights(
                            all = all,
                            favorites = favorites,
                            cream = cream,
                            line = line,
                            onInspect = {
                                selectedId = it
                            },
                            onRemove = removeFavorite,
                            onMove = moveFavorite,
                            drag = drag,
                            onDrop = onDrop,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
                if (selected != null) {
                    Column(
                        Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 17.dp, end = 17.dp, top = 18.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            val back = stringResource(R.string.arcana_back_collection)
                            Box(Modifier.size(44.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button) {
                                selectedId = null; sharing = false; notice = null
                            }.semantics { contentDescription = back }, contentAlignment = Alignment.Center) {
                                // `<PaperArrow back />` do site: a seta de papel amarela virada para a esquerda.
                                Image(painterResource(R.drawable.ic_paper_arrow), null, Modifier.size(22.dp).rotate(180f))
                            }
                            Box(Modifier.weight(1f))
                            FavoriteBar(
                                owned = collection.owns(selected.id),
                                favorite = selected.id in favorites,
                                enabled = onFavoritesChange != null,
                                onToggle = { toggle(selected.id) },
                            )
                            ShareButton(owned = collection.owns(selected.id), onClick = { sharing = true })
                        }
                        notice?.let { Text(it, fontFamily = ManropeFamily, fontSize = 12.sp, color = colors.muted) }
                        ArcanaInspection(selected, collection.owns(selected.id), collection.earnedAtMs(selected.id))
                    }
                    if (sharing) {
                        val fileName = ShareImages.arcanaFileName(selected.id)
                        ShareImageDialog(
                            title = stringResource(R.string.profile_arcana),
                            previewDescription = stringResource(R.string.arcana_share_preview),
                            preparingText = stringResource(R.string.arcana_share_preparing),
                            backLabel = stringResource(R.string.arcana_share_back),
                            fileName = fileName,
                            onBack = { sharing = false },
                            render = { ShareImages.arcana(context, selected, loadArcanaArt(context, selected, full = true), ownerName, collection.earnedAtMs(selected.id)) },
                        )
                    }
                } else {
                    val visible = ArcanaCatalog.filter(all, category)
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).padding(horizontal = 17.dp),
                        verticalArrangement = Arrangement.spacedBy(grid.rowGapDp.dp),
                    ) {
                        item { Tabs(category, line, cream, Modifier.padding(top = 18.dp)) { categoryKey = it.key } }
                        item {
                            Text(
                                stringResource(R.string.arcana_help),
                                fontFamily = ManropeFamily, fontSize = 12.48.sp, lineHeight = 18.72.sp, letterSpacing = (-0.4).sp, color = colors.muted,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                        if (collection.ownedCount == 0) {
                            item {
                                Text(
                                    stringResource(R.string.arcana_no_collection),
                                    fontFamily = ManropeFamily, fontSize = 12.sp, lineHeight = 18.sp, color = colors.muted,
                                )
                            }
                        }
                        notice?.let { message -> item { Text(message, fontFamily = ManropeFamily, fontSize = 12.sp, color = colors.muted) } }
                        items(ArcanaLayout.rows(visible, grid.columns), key = { row -> row.first().id }) { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(grid.columnGapDp.dp), modifier = Modifier.fillMaxWidth()) {
                                row.forEach { card ->
                                    CardTile(
                                        card = card,
                                        owned = collection.owns(card.id),
                                        favorite = card.id in favorites,
                                        showFavorite = onFavoritesChange != null,
                                        wide = grid.columns > 3,
                                        entered = entered,
                                        drag = drag,
                                        // Soltar num espaço uma carta que já está nos destaques avisa, em vez de só reordenar em silêncio.
                                        onDrop = onDrop?.let { base ->
                                            { id: String, destination: Int? ->
                                                if (id in favorites && destination != null && destination != HighlightDrop.REMOVE) {
                                                    android.widget.Toast.makeText(context, alreadyText, android.widget.Toast.LENGTH_SHORT).show()
                                                } else {
                                                    base(id, destination)
                                                }
                                            }
                                        },
                                        tileMaxWidth = grid.tileMaxWidthDp,
                                        onInspect = {
                                            selectedId = card.id
                                        },
                                        onFavorite = { toggle(card.id) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(grid.columns - row.size) { Box(Modifier.weight(1f)) }
                            }
                        }
                        item { Box(Modifier.height(24.dp)) }
                    }
                }
            }
        }
        drag.ghostId?.let { id -> all.firstOrNull { it.id == id } }?.let { ghostCard ->
            val art = rememberArcanaArt(ghostCard, full = false)
            val density = LocalDensity.current
            val width = 76.dp
            val height = width * 598f / 348f
            val halfW = with(density) { width.toPx() } / 2f
            val halfH = with(density) { height.toPx() } / 2f
            // O fantasma acompanha o dedo, inclinado 4 graus, como o do site (76 px).
            Box(
                Modifier
                    .offset { IntOffset((drag.ghostAt.x - rootOrigin.x - halfW).roundToInt(), (drag.ghostAt.y - rootOrigin.y - halfH).roundToInt()) }
                    .size(width, height)
                    .rotate(-4f),
            ) { ArcanaCardView(ghostCard, art, Modifier.fillMaxSize(), thumbnail = true, describe = false) }
        }
    }
}

/** Botão de estrela da inspeção: destaca ou remove a carta. Desligado (com aviso) quando a carta não é da pessoa. */
@Composable
private fun FavoriteBar(owned: Boolean, favorite: Boolean, enabled: Boolean, onToggle: () -> Unit) {
    val colors = OlenaTheme.colors
    val label = stringResource(if (favorite) R.string.arcana_favorite_remove else R.string.arcana_favorite_add)
    run {
        Box(
            Modifier
                .size(44.dp)
                .alpha(if (owned) 1f else .4f)
                .clickable(enabled = owned && enabled, interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onToggle)
                .semantics {
                    contentDescription = label
                    this.selected = favorite
                },
            contentAlignment = Alignment.Center,
        ) {
            CollectionFavoriteStar(favorite, Modifier.size(28.dp).graphicsLayer { scaleX = if (favorite) 1.1f else 1f; scaleY = scaleX })
        }
    }
}

/** Painel "Destaques do perfil": canto superior esquerdo e inferior direito cortados, base 4 dp abaixo. */
@Composable
private fun Highlights(
    all: List<ArcanaCard>,
    favorites: List<String>,
    cream: Color,
    line: Color,
    onInspect: (String) -> Unit,
    onRemove: ((String) -> Unit)?,
    onMove: ((String, Int) -> Unit)?,
    drag: HighlightDragState,
    onDrop: ((String, Int?) -> Unit)?,
    modifier: Modifier,
) {
    val colors = OlenaTheme.colors
    val highlights = LocalHighlightSelections.current
    Column(
        modifier
            .fillMaxWidth()
            .drawBehind {
                val c = 16.dp.toPx()
                val base = 4.dp.toPx()
                fun poly(dy: Float) = Path().apply {
                    moveTo(c, dy); lineTo(size.width, dy); lineTo(size.width, size.height - c + dy)
                    lineTo(size.width - c, size.height + dy); lineTo(0f, size.height + dy); lineTo(0f, c + dy); close()
                }
                drawPath(poly(base), line)
                drawPath(poly(0f), cream)
            }
            .padding(start = 6.dp, end = 6.dp, top = 12.dp, bottom = 16.dp),
    ) {
        Text(stringResource(R.string.profile_highlights), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 22.sp, color = colors.text)
        ArcanaHighlightSlots(all, favorites, onInspect, onRemove, onMove, Modifier.padding(top = 8.dp), drag = drag, onDrop = onDrop)
        // Alvo de remoção: só aparece ao arrastar uma carta que já está nos destaques.
        val dragged = drag.ghostId
        if (dragged != null && dragged in favorites) {
            val over = drag.target == HighlightDrop.REMOVE
            Text(
                stringResource(R.string.arcana_remove_target),
                fontFamily = ManropeFamily, fontWeight = if (over) FontWeight.ExtraBold else FontWeight.Medium, fontSize = 12.sp, color = colors.text,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .then(if (over && highlights) Modifier.background(Color(0x33FACC15)) else Modifier)
                    .padding(12.dp)
                    .removeTarget(drag),
            )
        }
    }
}

@Composable
private fun Tabs(selected: ArcanaCategory, line: Color, cream: Color, modifier: Modifier, onSelect: (ArcanaCategory) -> Unit) {
    val colors = OlenaTheme.colors
    val highlights = true // Como `.arcana-category-tabs button[aria-pressed="true"]` do site: a aba escolhida é sempre amarela.
    // `display: flex; flex-wrap: wrap; gap: 6px` no celular: quebra pela largura (4 + 3 em 360 dp), não de 5 em 5.
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    androidx.compose.foundation.layout.FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        run {
            run {
                ArcanaCategory.entries.forEach { c ->
                    val on = c == selected
                    val label = stringResource(c.label())
                    // Com "Destacar seleções" desligado, a aba escolhida não ganha fundo amarelo: só a arte fica
                    // inteira e as outras esmaecem, uma indicação discreta no próprio conteúdo.
                    val yellow = on && highlights
                    Box(
                        Modifier
                            .size(56.dp)
                            .semantics {
                                this.selected = on
                                contentDescription = label
                            }
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Tab) { onSelect(c) }
                            .paperPanel(
                                fill = if (yellow) TabYellow else colors.surface,
                                base = if (yellow) TabYellowShade else line,
                                facetLight = if (yellow) Color.Transparent else cream,
                                facetDark = if (yellow) Color.Transparent else line,
                                border = Color.Transparent,
                                shape = TabShape,
                                radius = 13.dp,
                                facet = 9.5.dp,
                                shift = 4.dp,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(painterResource(c.icon()), null, Modifier.size(width = 32.dp, height = 34.dp).alpha(if (on || highlights) 1f else .55f))
                    }
                }
            }
        }
    }
}

/**
 * Carta da galeria: miniatura (até 150 dp), nome, selo de raridade e, quando ainda não é da pessoa, "Ainda não obtida"
 * com a carta esmaecida (opacidade 0,45 e saturação 0,3). Quando é, a estrela de destaque (se houver onde salvar) e o
 * arrasto da própria carta com toque longo.
 */
@Composable
private fun CardTile(
    card: ArcanaCard,
    owned: Boolean,
    favorite: Boolean,
    showFavorite: Boolean,
    wide: Boolean,
    entered: MutableSet<String>,
    drag: HighlightDragState,
    onDrop: ((String, Int?) -> Unit)?,
    tileMaxWidth: Int,
    onInspect: () -> Unit,
    onFavorite: () -> Unit,
    modifier: Modifier,
) {
    val colors = OlenaTheme.colors
    val art = rememberArcanaArt(card, full = false)
    val inspect = stringResource(R.string.arcana_inspect_card, card.name)
    val notOwned = stringResource(R.string.arcana_not_owned)
    Column(
        modifier.enterOnce(card.id, entered, Entrance.ARCANA_MS, Easings.EaseOut, Entrance::arcana),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier
                .widthIn(max = tileMaxWidth.dp)
                .fillMaxWidth()
                // A carta obtida também arrasta pelo corpo (segurar e arrastar, para não competir com a rolagem);
                // a estrela embaixo continua arrastando na hora.
                .then(
                    if (owned && showFavorite && onDrop != null) {
                        Modifier.dragToHighlight(drag, card.id, enabled = true, allowRemove = favorite, longPress = true) { onDrop(card.id, it) }
                    } else {
                        Modifier
                    },
                )
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onInspect)
                .semantics { contentDescription = if (owned) inspect else "$inspect. $notOwned" }
                .padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ArcanaCardView(card, art, Modifier.fillMaxWidth(), thumbnail = true, muted = !owned, describe = false)
            Text(
                card.name,
                fontFamily = ManropeFamily, fontWeight = FontWeight.Medium, fontSize = if (wide) 12.8.sp else 11.52.sp, lineHeight = 15.sp,
                color = colors.text, textAlign = TextAlign.Center,
            )
        }
        Image(painterResource(arcanaRarityIcon(card.rarity)), card.rarityLabel, Modifier.padding(top = 4.dp).size(width = arcanaRarityWidth(card.rarity), height = 24.dp))
        if (owned) {
            if (showFavorite) {
                val label = stringResource(if (favorite) R.string.arcana_favorite_remove else R.string.arcana_favorite_add)
                Box(
                    Modifier
                        .size(44.dp)
                        // No celular a carta só arrasta pela estrela (e o resto rola a lista), como no site.
                        .then(
                            if (onDrop != null) {
                                Modifier.dragToHighlight(drag, card.id, enabled = true, allowRemove = favorite, longPress = false) { onDrop(card.id, it) }
                            } else {
                                Modifier
                            },
                        )
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onFavorite)
                        .semantics {
                            contentDescription = label
                            this.selected = favorite
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    CollectionFavoriteStar(favorite, Modifier.size(28.dp))
                }
            }
        } else {
            Text(notOwned, fontFamily = ManropeFamily, fontSize = 11.2.sp, lineHeight = 15.sp, color = colors.muted, textAlign = TextAlign.Center)
        }
    }
}

/** Botão de compartilhar a carta. Sem a carta obtida fica desligado e a descrição diz "Ainda não obtida", como no site. */
@Composable
private fun ShareButton(owned: Boolean, onClick: () -> Unit) {
    val colors = OlenaTheme.colors
    val label = stringResource(if (owned) R.string.arcana_share else R.string.arcana_share_locked)
    Box(
        Modifier
            .size(44.dp)
            .alpha(if (owned) 1f else .4f)
            .clickable(enabled = owned, interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(if (colors.isDark) R.drawable.art_friends_share_dark else R.drawable.art_friends_share_light), null, Modifier.size(26.dp))
    }
}
