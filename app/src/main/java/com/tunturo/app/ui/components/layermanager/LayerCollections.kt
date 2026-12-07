package com.tunturo.app.ui.components.layermanager

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import android.text.format.Formatter
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunturo.app.R
import com.tunturo.app.data.db.ProviderEntity
import java.io.File

/** Taille minimale d'une tuile de mosaique : le nombre de colonnes suit la largeur du panneau. */
internal val GridTileMinSize = 78.dp

/** La marge de part et d'autre de la mosaique des pages de cartes. */
internal val CatalogGridPaddingH = 10.dp

/**
 * Les colonnes de la mosaique des pages de cartes : autant que GridCells.Adaptive([minSize]) en donnerait a
 * la largeur finale du panneau ([finalAvailableWidth], en px, marges deduites), et non a sa largeur du
 * moment. Pendant que le panneau s'elargit, les tuiles grandissent sans que la mosaique change de nombre
 * de colonnes : passer d'une a deux colonnes juste apres le depart composait une douzaine de tuiles dans
 * la meme image, la plus lente du mouvement. Et les tuiles du debut sont celles composees d'avance, page
 * cachee (cf. shownPage). Sans largeur finale connue (0), elle se comporte comme Adaptive.
 */
internal class ColumnsAtFinalWidth(
    private val minSize: Dp,
    private val finalAvailableWidth: Density.() -> Int,
) : GridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val finalWidth = finalAvailableWidth().takeIf { it > 0 } ?: availableSize
        val count = adaptiveColumnCount(finalWidth, minSize.roundToPx(), spacing)
        return equalCellSizes(availableSize, count, spacing)
    }
}

/** Le nombre de colonnes de GridCells.Adaptive : autant de cellules d'au moins [minSize] que [width] en tient. */
internal fun adaptiveColumnCount(width: Int, minSize: Int, spacing: Int): Int =
    maxOf((width + spacing) / (minSize + spacing), 1)

/** [count] cellules egales dans [availableSize], le reste de la division reparti sur les premieres. */
internal fun equalCellSizes(availableSize: Int, count: Int, spacing: Int): List<Int> {
    val gridSize = (availableSize - spacing * (count - 1)).coerceAtLeast(0)
    val slotSize = gridSize / count
    val remaining = gridSize % count
    return List(count) { slotSize + if (it < remaining) 1 else 0 }
}

/** Cote fixe de la miniature d'une ligne de liste, le meme sur toutes les lignes. */
internal val ListThumbnailSize = 44.dp

/** L'arrondi de la miniature d'une ligne de liste (celui de [LayerThumbnail] par defaut). */
private val ListThumbnailCornerRadius = 8.dp

/** Ce que le gestionnaire sait des cartes pour les dessiner. */
internal class LayerDrawingContext(
    val providers: List<ProviderEntity>,
    val mbtilesDir: File,
    val currentBasemapId: String,
)

/** La taille du fichier d'une carte hors ligne, ou null si ce n'en est pas une ou s'il est introuvable. */
internal fun offlineSizeBytes(item: LayerItem, mbtilesDir: File): Long? =
    (item as? LayerItem.Provider)?.provider?.takeIf { it.type == "MBTILES" }
        ?.let { mbtilesFileOf(it, mbtilesDir) }?.takeIf { it.exists() }?.length()

/* ------------------------------------------------------------------------------------------------ */
/* Glisser-deposer de la page principale                                                            */
/* ------------------------------------------------------------------------------------------------ */

/**
 * Le reordonnancement au doigt : un appui long saisit la carte, elle suit le doigt en prenant la place de
 * celle qu'il survole, et l'ordre s'enregistre au lacher.
 *
 * L'ordre pendant le geste est tenu ici ; il revient a celui de la base des que celle-ci a change.
 */
private class ReorderState(initial: List<String>) {
    var order by mutableStateOf(initial)
    var draggedKey by mutableStateOf<String?>(null)
    /**
     * La derniere carte survolee. Le doigt va plus vite que la mise en page : juste apres un echange, la
     * carte saisie n'a pas encore pris sa nouvelle place a l'ecran, et le point sous le doigt designe encore
     * celle qu'on vient de lui faire ceder - la reechanger la remettrait ou elle etait. On n'echange donc
     * qu'en entrant sur une nouvelle carte.
     */
    private var lastHoveredKey: String? = null
    fun start(key: String) { draggedKey = key; lastHoveredKey = key }
    fun hover(key: String) {
        val dragged = draggedKey ?: return
        if (key == lastHoveredKey) return
        lastHoveredKey = key
        if (key == dragged) return
        order = order.moved(order.indexOf(dragged), order.indexOf(key))
    }
}

/**
 * Le geste de reordonnancement, pose sur la liste ou la grille entiere. Avant l'appui long, rien n'est
 * consomme : le defilement garde la main. Apres, tout l'est, y compris le lacher - le tap de la carte
 * saisie ne part donc pas quand on la repose sans l'avoir bougee.
 *
 * @param itemAt la cle de la carte sous un point de la liste, ou null.
 */
private fun Modifier.longPressReorder(
    itemAt: (Offset) -> String?, onStart: (String) -> Unit, onHover: (String) -> Unit, onEnd: () -> Unit,
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val longPress = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
        val startKey = itemAt(longPress.position) ?: return@awaitEachGesture
        onStart(startKey)
        longPress.consume()
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            change.consume()
            if (!change.pressed) break
            itemAt(change.position)?.let(onHover)
        }
        onEnd()
    }
}

private fun keyAt(position: Offset, items: List<Triple<Any, IntOffset, IntSize>>): String? =
    items.firstOrNull { (_, offset, size) ->
        position.x >= offset.x && position.x < offset.x + size.width &&
            position.y >= offset.y && position.y < offset.y + size.height
    }?.first as? String

private fun LazyListState.keyAt(position: Offset, width: Int): String? = keyAt(
    position, layoutInfo.visibleItemsInfo.map { Triple(it.key, IntOffset(0, it.offset), IntSize(width, it.size)) },
)

private fun LazyGridState.keyAt(position: Offset): String? =
    keyAt(position, layoutInfo.visibleItemsInfo.map { Triple(it.key, it.offset, it.size) })

/** La carte saisie se souleve un peu, le temps du geste. */
private fun Modifier.lifted(lifted: Boolean): Modifier =
    if (!lifted) this else graphicsLayer { scaleX = 1.06f; scaleY = 1.06f; alpha = 0.9f; shadowElevation = 12f }

/* ------------------------------------------------------------------------------------------------ */
/* Page principale                                                                                  */
/* ------------------------------------------------------------------------------------------------ */

/**
 * Les cartes activees, en mosaique ou en liste. Un tap rend la carte active ; un appui long la saisit pour
 * la ranger ailleurs. Ni interrupteur ni info-bulle ici : on choisit, on ne regle pas.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MainLayerCollection(
    items: List<LayerItem>, grid: Boolean, drawing: LayerDrawingContext,
    onSelect: (LayerItem) -> Unit, onReorder: (List<String>) -> Unit,
) {
    val keys = items.map { it.key }
    val reorder = remember(keys) { ReorderState(keys) }
    val byKey = items.associateBy { it.key }
    val ordered = reorder.order.mapNotNull { byKey[it] }
    val haptics = LocalHapticFeedback.current
    val currentOnReorder by rememberUpdatedState(onReorder)
    val start: (String) -> Unit = { key ->
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        reorder.start(key)
    }
    val end: () -> Unit = {
        val moved = reorder.order != keys
        reorder.draggedKey = null
        if (moved) currentOnReorder(reorder.order)
    }
    val dragging = reorder.draggedKey != null
    val placement = reorderPlacementSpec(dragging)

    if (grid) {
        val state = rememberLazyGridState()
        // Une seule colonne : la page principale, etroite, montre ses cartes en grand, l'une sous l'autre.
        LazyVerticalGrid(
            columns = GridCells.Fixed(1), state = state,
            userScrollEnabled = !dragging,
            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize().testTag("layer_main_grid")
                .longPressReorder({ state.keyAt(it) }, start, reorder::hover, end),
        ) {
            items(ordered, key = { it.key }) { item ->
                MainTile(item, drawing, Modifier.animateItem(placementSpec = placement).lifted(item.key == reorder.draggedKey)) { onSelect(item) }
            }
        }
    } else {
        val state = rememberLazyListState()
        var width by remember { mutableStateOf(0) }
        LazyColumn(
            state = state, userScrollEnabled = !dragging,
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.fillMaxSize().testTag("layer_main_list")
                .onSizeChanged { width = it.width }
                .longPressReorder({ state.keyAt(it, width) }, start, reorder::hover, end),
        ) {
            items(ordered, key = { it.key }) { item ->
                MainRow(item, drawing, Modifier.animateItem(placementSpec = placement).lifted(item.key == reorder.draggedKey)) { onSelect(item) }
            }
        }
    }
}

/**
 * Le glissement des cartes vers leur nouvelle place : seulement pendant qu'on en range une au doigt (le
 * ressort par defaut de animateItem). Le reste du temps, aucun : quand le panneau se resserre, les tuiles
 * changent de taille et de place a chaque image, et chacune, suivant sa place avec un ressort, restait en
 * retard - on voyait les tuiles du dessous rattraper l'espace laisse par celle du dessus.
 */
internal fun reorderPlacementSpec(dragging: Boolean): FiniteAnimationSpec<IntOffset>? =
    if (dragging) spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold)
    else null

/**
 * Le titre pose sur l'image : blanc, gras, en bas a gauche, sans fond. Un contour sombre et net le cerne,
 * comme les autres textes du panneau : une ombre seule se perdait dans les etiquettes des cartes claires.
 * Une ombre diffuse, portee par le contour, calme l'image autour.
 */
@Composable
internal fun OverlayTitle(name: String, modifier: Modifier = Modifier, fontSize: TextUnit = OverlayTitleFontSize) {
    val outlineWidthPx = with(LocalDensity.current) { (LayerPanelLegibility.OverlayTitleOutline * 2).toPx() }
    val style = MaterialTheme.typography.labelMedium.merge(
        TextStyle(color = Color.White, fontWeight = FontWeight.Bold, fontSize = fontSize, lineHeight = fontSize * OverlayTitleLineHeightRatio),
    )
    Box(modifier.fillMaxWidth().padding(start = 8.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)) {
        Text(
            name, maxLines = 2, overflow = TextOverflow.Ellipsis,
            style = style.copy(
                color = LayerPanelLegibility.OverlayTitleOutlineColor, shadow = overlayTitleShadow(),
                drawStyle = Stroke(width = outlineWidthPx, join = StrokeJoin.Round),
            ),
            modifier = Modifier.clearAndSetSemantics { },
        )
        Text(name, maxLines = 2, overflow = TextOverflow.Ellipsis, style = style)
    }
}

/**
 * La taille des titres poses sur les miniatures : « OpenStreetMap » tient sur une ligne dans une tuile de
 * mosaique, panneau a 70 % sur un ecran de 360 dp (deux colonnes de 112 dp).
 */
internal val OverlayTitleFontSize = 13.sp

/** Plus grande sur la page principale, dont l'unique colonne donne des tuiles de 160 dp. */
internal val MainOverlayTitleFontSize = 15.sp
private const val OverlayTitleLineHeightRatio = 1.15f

/**
 * Les hauteurs des lignes de liste. La marge de 10 dp est comprise dans la hauteur minimale, et non posee en
 * padding : un nom sur deux lignes peut s'y etendre sans agrandir la ligne.
 */
private val MainRowMinHeight = ListThumbnailSize + 10.dp
private val CatalogRowMinHeight = 58.dp

/** Le nom d'une carte en mode liste, sur deux lignes au plus, a l'interligne serre. */
@Composable
private fun RowName(name: String, modifier: Modifier = Modifier) {
    HaloText(name, style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 17.sp), maxLines = 2,
        overflow = TextOverflow.Ellipsis, modifier = modifier)
}

private val TileCornerRadius = 12.dp
private val TileShape = RoundedCornerShape(TileCornerRadius)

@Composable
private fun MainTile(item: LayerItem, drawing: LayerDrawingContext, modifier: Modifier, onSelect: () -> Unit) {
    val active = item.basemapId == drawing.currentBasemapId
    Box(
        modifier.aspectRatio(1f).thumbnailShadow(LocalLayerPanelLook.current.thumbnailShadow, TileCornerRadius).clip(TileShape)
            .clickable(role = Role.Button, onClick = onSelect)
            .semantics { if (active) selected = true }
            .testTag("layer_tile_${item.key}"),
    ) {
        LayerThumbnail(item, drawing.providers, drawing.mbtilesDir, Modifier.fillMaxSize(), cornerRadius = 0.dp, showKindBadge = true)
        OverlayTitle(item.name, Modifier.align(Alignment.BottomStart), MainOverlayTitleFontSize)
        // Le contour est dessine par-dessus l'image, sinon elle le recouvrirait.
        if (active) Box(Modifier.matchParentSize().border(3.dp, MaterialTheme.colorScheme.primary, TileShape))
    }
}

@Composable
private fun MainRow(item: LayerItem, drawing: LayerDrawingContext, modifier: Modifier, onSelect: () -> Unit) {
    val active = item.basemapId == drawing.currentBasemapId
    Row(
        modifier.fillMaxWidth().heightIn(min = MainRowMinHeight).clip(RoundedCornerShape(10.dp))
            .background(if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(role = Role.Button, onClick = onSelect)
            .semantics { if (active) selected = true }
            .padding(horizontal = 5.dp)
            .testTag("layer_row_${item.key}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LayerThumbnail(item, drawing.providers, drawing.mbtilesDir, size = ListThumbnailSize, showKindBadge = true,
            modifier = Modifier.thumbnailShadow(LocalLayerPanelLook.current.thumbnailShadow, ListThumbnailCornerRadius))
        RowName(item.name, Modifier.weight(1f))
    }
}

/* ------------------------------------------------------------------------------------------------ */
/* Pages de cartes                                                                                  */
/* ------------------------------------------------------------------------------------------------ */

/**
 * Les cartes d'une page de cartes, activees ou non. Un tap sur la carte l'active ou la desactive ; un tap
 * sur son titre (mosaique) ou sur sa miniature (liste) ouvre son info-bulle.
 */
@Composable
internal fun CatalogCollection(
    items: List<LayerItem>, grid: Boolean, drawing: LayerDrawingContext,
    onToggle: (LayerItem) -> Unit, onDetails: (LayerItem) -> Unit,
    header: (@Composable () -> Unit)? = null,
    columns: GridCells = GridCells.Adaptive(GridTileMinSize),
) {
    if (grid) {
        LazyVerticalGrid(
            columns = columns,
            contentPadding = PaddingValues(start = CatalogGridPaddingH, end = CatalogGridPaddingH, top = 4.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize().testTag("layer_catalog_grid"),
        ) {
            if (header != null) item(span = { GridItemSpan(maxLineSpan) }) { header() }
            items(items, key = { it.key }) { item ->
                CatalogTile(item, drawing, onToggle = { onToggle(item) }, onDetails = { onDetails(item) })
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.fillMaxSize().testTag("layer_catalog_list"),
        ) {
            if (header != null) item { header() }
            items(items, key = { it.key }) { item ->
                CatalogRow(item, drawing, onToggle = { onToggle(item) }, onDetails = { onDetails(item) })
            }
        }
    }
}

/** La pastille de l'etat : coche pleine pour une carte activee, rond blanc translucide sinon - jamais de grise. */
@Composable
private fun EnabledMark(enabled: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier.padding(4.dp).size(20.dp).clip(CircleShape)
            .then(
                if (enabled) Modifier.background(colors.primary)
                else Modifier.background(Color.White.copy(alpha = 0.35f)).border(2.dp, Color.White, CircleShape),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (enabled) Icon(Icons.Filled.Check, null, Modifier.size(14.dp), tint = colors.onPrimary)
    }
}

@Composable
private fun CatalogTile(item: LayerItem, drawing: LayerDrawingContext, onToggle: () -> Unit, onDetails: () -> Unit) {
    val state = stringResource(if (item.enabled) R.string.layer_state_enabled else R.string.layer_state_disabled)
    Box(
        Modifier.aspectRatio(1f).thumbnailShadow(LocalLayerPanelLook.current.thumbnailShadow, TileCornerRadius).clip(TileShape)
            .clickable(role = Role.Checkbox, onClick = onToggle)
            .semantics { stateDescription = state }
            .testTag("layer_tile_${item.key}"),
    ) {
        LayerThumbnail(item, drawing.providers, drawing.mbtilesDir, Modifier.fillMaxSize(), cornerRadius = 0.dp)
        EnabledMark(item.enabled, Modifier.align(Alignment.TopEnd))
        OverlayTitle(
            item.name,
            Modifier.align(Alignment.BottomStart)
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.layer_show_details), onClick = onDetails)
                .testTag("layer_title_${item.key}"),
        )
    }
}

@Composable
private fun CatalogRow(item: LayerItem, drawing: LayerDrawingContext, onToggle: () -> Unit, onDetails: () -> Unit) {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = CatalogRowMinHeight).clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Switch, onClick = onToggle)
            .padding(horizontal = 5.dp)
            .testTag("layer_row_${item.key}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LayerThumbnail(
            item, drawing.providers, drawing.mbtilesDir, size = ListThumbnailSize,
            modifier = Modifier.thumbnailShadow(LocalLayerPanelLook.current.thumbnailShadow, ListThumbnailCornerRadius)
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.layer_show_details),
                    onClick = onDetails).testTag("layer_thumbnail_button_${item.key}"),
        )
        Column(Modifier.weight(1f)) {
            RowName(item.name)
            // Une seule meta, et pour les seules cartes hors ligne : la place que prend le fichier.
            offlineSizeBytes(item, drawing.mbtilesDir)?.let { bytes ->
                HaloText(Formatter.formatShortFileSize(context, bytes), style = MaterialTheme.typography.bodySmall,
                    color = LocalLayerPanelPalette.current.inactiveContent, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Switch(checked = item.enabled, onCheckedChange = { onToggle() }, modifier = Modifier.testTag("layer_switch_${item.key}"))
    }
}
