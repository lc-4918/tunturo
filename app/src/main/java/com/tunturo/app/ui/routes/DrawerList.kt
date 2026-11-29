package com.tunturo.app.ui.routes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunturo.app.R
import com.tunturo.app.data.db.LayerEntity
import com.tunturo.app.ui.components.CompactOutlinedTextField
import com.tunturo.app.ui.theme.Spacing
import com.tunturo.app.ui.theme.brandedText
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/*
 * L'en-tete, la recherche, la liste et la barre d'actions du menu lateral (maquette validee le 2026-11-29,
 * en-tete "C" : les gestes en bas, sous le pouce).
 */

/** Hauteur du champ de recherche et des boutons de la barre du bas. */
internal val DrawerControlHeight = 42.dp

/** Arrondi du champ de recherche et des boutons carres de la barre du bas. */
private val DrawerControlShape = RoundedCornerShape(14.dp)

/**
 * L'en-tete, sur une seule ligne : le logo et "Tunturo" a gauche, la loupe et la croix a droite. Les
 * gestes de la bibliotheque sont descendus dans la barre du bas (cf. [DrawerActionBar]).
 */
@Composable
internal fun DrawerHeader(searchOpen: Boolean, onSearch: () -> Unit, onClose: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().height(56.dp).padding(start = Spacing.l, end = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(painterResource(R.drawable.ic_tunturo_logo), null, Modifier.size(30.dp), tint = scheme.primary)
        Text(
            brandedText(stringResource(R.string.drawer_default_title)),
            fontSize = 22.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        HeaderIconButton(
            Icons.Filled.Search, stringResource(R.string.search_placeholder),
            tint = if (searchOpen) scheme.primary else scheme.onSurfaceVariant,
            testTag = "drawer_search", onClick = onSearch,
        )
        // Croix sans fond : elle ferme le menu, son libelle le dit pour TalkBack.
        HeaderIconButton(Icons.Filled.Close, stringResource(R.string.action_close_menu), testTag = "drawer_close",
            onClick = onClose)
    }
}

/** Un bouton rond de l'en-tete, icone seule, sans fond : 48 dp de cible, l'onde du toucher en cercle. */
@Composable
private fun HeaderIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector, label: String,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant, testTag: String, onClick: () -> Unit,
) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label }.testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(DrawerIconSize), tint = tint)
    }
}

/**
 * Le champ de recherche, sous l'en-tete : contour, loupe a gauche, croix a droite.
 *
 * La croix est toujours la : elle referme le champ ET efface la saisie - garder la recherche filtrerait la
 * liste sans que rien a l'ecran ne dise pourquoi elle est incomplete.
 */
@Composable
internal fun DrawerSearchField(query: String, focus: FocusRequester, onQuery: (String) -> Unit, onClose: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val closeLabel = stringResource(R.string.action_close_search)
    CompactOutlinedTextField(
        value = query, onValueChange = onQuery, singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(start = Spacing.l, end = Spacing.l, bottom = Spacing.s)
            .height(DrawerControlHeight).focusRequester(focus).testTag("drawer_search_field"),
        textStyle = MaterialTheme.typography.bodyMedium,
        shape = DrawerControlShape,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = scheme.outlineVariant, focusedBorderColor = scheme.primary,
            unfocusedContainerColor = Color.Transparent, focusedContainerColor = Color.Transparent,
        ),
        placeholder = {
            Text(stringResource(R.string.search_placeholder), style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant, maxLines = 1)
        },
        leadingIcon = { Icon(Icons.Filled.Search, null, Modifier.size(20.dp), tint = scheme.onSurfaceVariant) },
        trailingIcon = {
            Box(
                Modifier.size(36.dp).clip(CircleShape).clickable(onClickLabel = closeLabel, onClick = onClose)
                    .semantics { contentDescription = closeLabel }.testTag("drawer_search_close"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Close, null, Modifier.size(20.dp), tint = scheme.onSurfaceVariant)
            }
        },
    )
}

/**
 * La barre d'actions, fixe en bas du menu : "Importer" en aplat sur toute la largeur restante, puis deux
 * boutons carres a contour, "Nouveau dossier" et "Parametres" (l'engrenage a 8 dents de la maquette).
 *
 * Elle est posee SOUS la liste et non par-dessus : la derniere ligne ne peut donc pas passer derriere elle.
 * Son ombre, vers le haut, la detache de la liste qui defile.
 */
@Composable
internal fun DrawerActionBar(onImport: () -> Unit, onNewFolder: () -> Unit, onSettings: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(color = scheme.surfaceContainerLow, shadowElevation = 8.dp) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = onImport,
                modifier = Modifier.weight(1f).height(DrawerControlHeight).testTag("drawer_import"),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp, pressedElevation = 1.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
            ) {
                Icon(painterResource(R.drawable.ic_settings_import), null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.action_import), fontWeight = FontWeight.Bold, maxLines = 1)
            }
            BarSquareButton(rememberIconPainter(Icons.Outlined.CreateNewFolder), stringResource(R.string.label_new_folder),
                "drawer_new_folder", onNewFolder)
            BarSquareButton(painterResource(R.drawable.ic_settings_gear), stringResource(R.string.settings_title),
                "drawer_settings", onSettings)
        }
    }
}

@Composable
private fun rememberIconPainter(icon: androidx.compose.ui.graphics.vector.ImageVector): Painter =
    androidx.compose.ui.graphics.vector.rememberVectorPainter(icon)

/** Bouton carre a contour de la barre du bas : 42 dp au dessin, 48 dp de cible. */
@Composable
private fun BarSquareButton(icon: Painter, label: String, testTag: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.minimumInteractiveComponentSize().size(DrawerControlHeight)
            .clip(DrawerControlShape)
            .border(1.5.dp, scheme.outlineVariant, DrawerControlShape)
            .clickable(onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label }
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(DrawerIconSize), tint = scheme.onSurface)
    }
}

/** Le glisser-deposer en cours dans la liste du menu. */
@Stable
internal class DrawerDragState {
    /** La ligne qu'on deplace ; null hors glisser-deposer. */
    var draggedItem by mutableStateOf<DrawerItem?>(null)
        private set

    /** Hauteur du doigt dans la liste. */
    var pointerY by mutableFloatStateOf(0f)

    /** Ecart entre le haut de la ligne prise et le doigt, garde pendant tout le geste. */
    var grabOffsetY by mutableFloatStateOf(0f)
        private set

    /** Le dossier deplace, montre replie pendant le geste (cf. DrawerTree.flatten). */
    val draggedFolderId: Long? get() = (draggedItem as? DrawerItem.Folder)?.folder?.id

    fun start(item: DrawerItem, pointer: Float, itemTop: Float) {
        draggedItem = item
        pointerY = pointer
        grabOffsetY = pointer - itemTop
    }

    fun clear() { draggedItem = null }
}

/** La cible de depose du moment : la ligne survolee et la zone visee. */
internal data class DropHover(val target: DrawerItem, val zone: HoverZone)

internal fun DrawerItem.kind(): String = if (this is DrawerItem.Folder) DrawerItem.KIND_FOLDER else DrawerItem.KIND_LAYER

internal fun DrawerItem.elementId(): Long = when (this) {
    is DrawerItem.Folder -> folder.id
    is DrawerItem.Layer -> layer.id
    is DrawerItem.Importing -> -1L
}

private fun HoverZone.toDropPosition(): DropPosition = when (this) {
    HoverZone.BEFORE -> DropPosition.BEFORE
    HoverZone.INTO -> DropPosition.INTO
    HoverZone.AFTER -> DropPosition.AFTER
}

/** Les rappels des lignes de la liste, regroupes : la liste les passe a chaque ligne. */
internal class DrawerListCallbacks(
    val onToggleFolder: (Long) -> Unit,
    val onExpandFolder: (Long) -> Unit,
    val onFolderVisible: (Long, Boolean) -> Unit,
    val onLayerVisible: (LayerEntity, Boolean) -> Unit,
    val onZoomLayer: (LayerEntity) -> Unit,
    val onLayerColor: (LayerEntity) -> Unit,
    val onMove: (String, Long) -> Unit,
    val onDrop: suspend (kind: String, id: Long, targetKind: String, targetId: Long, position: DropPosition) -> Unit,
)

/**
 * La liste du menu : l'arbre a plat, ou les resultats d'une recherche.
 *
 * Une LazyColumn : elle ne compose que les lignes a l'ecran, a cle stable - un interrupteur bascule et
 * seule sa ligne se recompose, quelle que soit la taille de la bibliotheque.
 *
 * Le glisser-deposer est porte par la liste (cf. longPressDrag) : la ligne prise reste a sa place, palie,
 * et sa copie suit le doigt au-dessus de la liste - la ligne d'origine peut sortir de l'ecran pendant le
 * defilement automatique, la copie non. Pas de glisser-deposer pendant une recherche : la liste a plat ne
 * dit plus ou l'on poserait.
 */
@Composable
internal fun DrawerLibraryList(
    tree: DrawerTree,
    items: List<DrawerItem>,
    searchQuery: String,
    imperial: Boolean,
    listState: LazyListState,
    dragState: DrawerDragState,
    callbacks: DrawerListCallbacks,
    folderMenu: @Composable (DrawerItem.Folder) -> Unit,
    layerMenu: @Composable (LayerEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val searching = searchQuery.isNotEmpty()
    val itemsByKey = remember(items) { items.associateBy { it.key } }
    val currentItems by rememberUpdatedState(itemsByKey)
    val currentTree by rememberUpdatedState(tree)
    var listHeight by remember { mutableIntStateOf(0) }

    // La ligne et la zone survolees, relues a chaque mouvement du doigt comme a chaque pas de defilement.
    val hover by remember {
        derivedStateOf {
            val dragged = dragState.draggedItem ?: return@derivedStateOf null
            val pointer = dragState.pointerY
            val info = listState.layoutInfo.visibleItemsInfo
                .firstOrNull { pointer >= it.offset && pointer < it.offset + it.size } ?: return@derivedStateOf null
            val target = currentItems[info.key] ?: return@derivedStateOf null
            val zone = DrawerTree.dropZone((pointer - info.offset) / info.size.toFloat(), target)
                ?: return@derivedStateOf null
            if (currentTree.canDrop(dragged.kind(), dragged.elementId(), target, zone)) DropHover(target, zone) else null
        }
    }

    // Defilement automatique pres des bords, tant qu'une ligne est tenue : plus le doigt s'approche du
    // bord, plus la liste defile vite.
    val dragging = dragState.draggedItem != null
    LaunchedEffect(dragging) {
        if (!dragging) return@LaunchedEffect
        val edge = with(density) { 56.dp.toPx() }
        val maxStep = with(density) { 12.dp.toPx() }
        while (isActive && dragState.draggedItem != null) {
            val pointer = dragState.pointerY
            val step = when {
                pointer < edge -> -maxStep * (1f - (pointer / edge).coerceIn(0f, 1f))
                pointer > listHeight - edge -> maxStep * (1f - ((listHeight - pointer) / edge).coerceIn(0f, 1f))
                else -> 0f
            }
            if (step != 0f) listState.scrollBy(step)
            withFrameNanos { }
        }
    }

    Box(modifier.onSizeChanged { listHeight = it.height }) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = 2.dp, bottom = Spacing.m),
            modifier = Modifier.matchParentSize().testTag("drawer_list").longPressDrag(
                enabled = !searching,
                onStart = start@{ position ->
                    val info = listState.layoutInfo.visibleItemsInfo
                        .firstOrNull { position.y >= it.offset && position.y < it.offset + it.size } ?: return@start false
                    val item = currentItems[info.key]
                    if (item == null || item is DrawerItem.Importing) return@start false
                    strongHaptic(context)
                    dragState.start(item, position.y, info.offset.toFloat())
                    true
                },
                onDrag = { position -> dragState.pointerY = position.y },
                onEnd = {
                    val dragged = dragState.draggedItem
                    val target = hover
                    if (dragged == null || target == null) {
                        dragState.clear()
                    } else {
                        // La copie reste sous le doigt jusqu'a ce que l'ecriture soit faite : sans quoi la
                        // ligne reviendrait un instant a sa place d'origine avant de sauter a la nouvelle.
                        scope.launch {
                            callbacks.onDrop(dragged.kind(), dragged.elementId(), target.target.kind(),
                                target.target.elementId(), target.zone.toDropPosition())
                            if (target.zone == HoverZone.INTO) callbacks.onExpandFolder(target.target.elementId())
                            dragState.clear()
                        }
                    }
                },
            ),
        ) {
            if (searching) {
                if (items.isEmpty()) {
                    item(key = "search_empty") {
                        Text(
                            stringResource(R.string.search_no_result), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 30.dp),
                        )
                    }
                } else {
                    item(key = "search_count") {
                        Text(
                            pluralStringResource(R.plurals.search_result_count, items.size, items.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.xs),
                        )
                    }
                }
            }
            items(items, key = { it.key }, contentType = { it::class }) { item ->
                val currentHover = hover
                val look = rowLook(item.key, dragState.draggedItem?.key, currentHover?.target?.key, currentHover?.zone)
                DrawerItemRow(item, look, imperial, callbacks, folderMenu, layerMenu)
            }
        }

        // La copie de la ligne tenue, qui suit le doigt, soulevee par une ombre.
        dragState.draggedItem?.let { dragged ->
            val rowHeight = with(density) { (DrawerRowHeight + 2.dp).toPx() }
            val top = (dragState.pointerY - dragState.grabOffsetY)
                .coerceIn(0f, (listHeight - rowHeight).coerceAtLeast(0f))
            Box(
                Modifier.offset { IntOffset(0, top.roundToInt()) }.fillMaxWidth()
                    .padding(start = DrawerRowPadH + DrawerIndent * dragged.depth, end = DrawerRowPadH, top = 1.dp)
                    .shadow(8.dp, DrawerRowShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow, DrawerRowShape),
            ) {
                DrawerItemRow(dragged, RowLook.NORMAL, imperial, LiftedCallbacks,
                    folderMenu = { RowMenuButton(onClick = null) }, layerMenu = { RowMenuButton(onClick = null) },
                    lifted = true)
            }
        }
    }
}

/** Rappels inertes de la copie soulevee : elle se montre, elle ne se touche pas. */
private val LiftedCallbacks = DrawerListCallbacks(
    onToggleFolder = {}, onExpandFolder = {}, onFolderVisible = { _, _ -> }, onLayerVisible = { _, _ -> },
    onZoomLayer = {}, onLayerColor = {}, onMove = { _, _ -> }, onDrop = { _, _, _, _, _ -> },
)

/** Une ligne de la liste, selon ce qu'elle porte. */
@Composable
private fun DrawerItemRow(
    item: DrawerItem,
    look: RowLook,
    imperial: Boolean,
    callbacks: DrawerListCallbacks,
    folderMenu: @Composable (DrawerItem.Folder) -> Unit,
    layerMenu: @Composable (LayerEntity) -> Unit,
    lifted: Boolean = false,
) {
    when (item) {
        is DrawerItem.Folder -> FolderRow(
            item = item, look = look, lifted = lifted,
            onToggleExpanded = { callbacks.onToggleFolder(item.folder.id) },
            onVisibleChange = { callbacks.onFolderVisible(item.folder.id, it) },
            onAccessibleMove = { callbacks.onMove(DrawerItem.KIND_FOLDER, item.folder.id) },
            menu = { folderMenu(item) },
        )
        is DrawerItem.Layer -> LayerRow(
            item = item, look = look, lifted = lifted, imperial = imperial,
            onZoom = { callbacks.onZoomLayer(item.layer) },
            onVisibleChange = { callbacks.onLayerVisible(item.layer, it) },
            onColor = { callbacks.onLayerColor(item.layer) },
            onAccessibleMove = { callbacks.onMove(DrawerItem.KIND_LAYER, item.layer.id) },
            menu = { layerMenu(item.layer) },
        )
        is DrawerItem.Importing -> ImportSpinnerRow(item.depth, item.elevation)
    }
}
