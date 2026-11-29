package com.tunturo.app.ui.components.layermanager

import androidx.compose.runtime.setValue
import androidx.activity.compose.BackHandler
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Terrain
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.tunturo.app.R
import com.tunturo.app.data.db.CompositeEntity
import com.tunturo.app.data.db.ProviderEntity
import com.tunturo.app.ui.components.SheetCloseButton
import com.tunturo.app.ui.offline.basemapLabel
import com.tunturo.app.ui.offline.offlineDownloadAvailable
import java.io.File
import kotlin.math.roundToInt

/**
 * Ce que le gestionnaire de couches demande a l'ecran qui le porte. Les reglages se font ici et
 * s'enregistrent par la ; le panneau ne connait pas la base.
 */
internal class LayerManagerActions(
    val onSelect: (basemapId: String) -> Unit,
    val onReorder: (orderedKeys: List<String>) -> Unit,
    val onToggleRelief: () -> Unit,
    val onClose: () -> Unit,
    val onWidthChange: (Int) -> Unit,
    val onOpacityChange: (Int) -> Unit,
    val onGridChange: (mainPage: Boolean, grid: Boolean) -> Unit,
    val onSaveProvider: (ProviderEntity) -> Unit,
    val onDeleteProvider: (ProviderEntity) -> Unit,
    val onSaveComposite: (CompositeEntity) -> Unit,
    val onDeleteComposite: (CompositeEntity) -> Unit,
    val onImportMbtiles: () -> Unit,
    val onDownloadArea: () -> Unit,
)

/** Ce que le panneau affiche des reglages. */
internal data class LayerManagerSettings(
    val currentBasemapId: String,
    val widthPct: Int,
    val opacityPct: Int,
    val mainGrid: Boolean,
    val catalogGrid: Boolean,
    val reliefOn: Boolean,
)

/** Le curseur ouvert dans l'en-tete, s'il y en a un. */
private enum class HeaderSlider { OPACITY, WIDTH }

/** Les etiquettes de test du panneau. */
internal object LayerManagerTags {
    const val Panel = "layer_manager"
    const val Relief = "layer_header_relief"
    const val Add = "layer_header_add"
    const val Back = "layer_header_back"
    const val Opacity = "layer_header_opacity"
    const val Width = "layer_header_width"
    const val ViewToggle = "layer_header_view_toggle"
    const val SliderPopup = "layer_slider_popup"
    const val BottomBar = "layer_bottom_bar"
    fun tab(tab: CatalogTab) = "layer_tab_${tab.name.lowercase()}"
    fun tabLabel(tab: CatalogTab) = "layer_tab_label_${tab.name.lowercase()}"
    fun tabIndicator(tab: CatalogTab) = "layer_tab_indicator_${tab.name.lowercase()}"
    const val EmptyMessage = "layer_empty_message"
    fun scope(scope: OnlineScope) = "layer_scope_${scope.name.lowercase()}"
    const val ActionImport = "layer_action_import"
    const val ActionDownload = "layer_action_download"
    const val ActionCreate = "layer_action_create"
    fun actionLabel(tag: String) = "${tag}_label"
}

/**
 * Le gestionnaire de couches : le panneau lateral droit de la carte.
 *
 * - **Page principale** : les cartes activees, en mosaique ou en liste. Un tap rend une carte active ; un
 *   appui long la saisit pour la ranger. L'en-tete porte le relief, le « + » des pages de cartes, la
 *   bascule mosaique/liste et la croix.
 * - **Pages de cartes** : toutes les cartes, en ligne (Monde / Pays), hors ligne, composites - la barre du
 *   bas passe de l'une a l'autre. On y active ou desactive ce qui parait sur la page principale ; l'en-tete
 *   porte le retour, l'opacite et la largeur du panneau, et la bascule.
 *
 * Aucun texte dans l'en-tete : des icones, chacune decrite pour le lecteur d'ecran. Les couleurs et les
 * composants sont ceux du theme de l'application.
 */
@Composable
internal fun LayerManagerPanel(
    providers: List<ProviderEntity>,
    composites: List<CompositeEntity>,
    settings: LayerManagerSettings,
    mbtilesDir: File,
    actions: LayerManagerActions,
    /**
     * Le panneau est-il ouvert ? Il reste compose une fois ferme (cf. MainScreen) : a la fermeture, il
     * revient a sa page principale et ferme ce qu'il avait ouvert, comme s'il etait recree.
     */
    open: Boolean = true,
) {
    var catalogOpen by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(CatalogTab.ONLINE) }
    var scope by rememberSaveable { mutableStateOf(OnlineScope.WORLD) }
    var openSlider by remember { mutableStateOf<HeaderSlider?>(null) }
    // Les curseurs agissent en direct sur le panneau ; la valeur s'enregistre au lacher.
    var liveWidth by remember(settings.widthPct) { mutableIntStateOf(settings.widthPct.coerceIn(LayerPanelBounds.WidthPct)) }
    var liveOpacity by remember(settings.opacityPct) { mutableIntStateOf(settings.opacityPct.coerceIn(LayerPanelBounds.OpacityPct)) }
    var detailsKey by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<LayerItem?>(null) }
    var creatingComposite by remember { mutableStateOf(false) }
    var downloadRefused by remember { mutableStateOf(false) }

    LaunchedEffect(open) {
        if (!open) {
            catalogOpen = false
            tab = CatalogTab.ONLINE
            scope = OnlineScope.WORLD
            openSlider = null
            detailsKey = null
            editing = null
            creatingComposite = false
            downloadRefused = false
        }
    }

    BackHandler(enabled = open && catalogOpen) { catalogOpen = false; openSlider = null }

    val drawing = LayerDrawingContext(providers, mbtilesDir, settings.currentBasemapId)
    val grid = if (catalogOpen) settings.catalogGrid else settings.mainGrid

    // Surface (et non Box+background) : elle fournit la couleur de contenu du theme aux textes et icones.
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = liveOpacity / 100f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth(liveWidth / 100f).fillMaxHeight().testTag(LayerManagerTags.Panel),
    ) {
        // Sans le plancher tactile de 48 dp de Material : l'en-tete doit tenir a 40 % de la largeur.
        CompositionLocalProvider(
            LocalMinimumInteractiveComponentSize provides Dp.Unspecified,
            LocalTranslucentPanel provides translucentPanel(liveOpacity),
        ) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                if (catalogOpen) {
                    CatalogHeader(
                        grid = grid, openSlider = openSlider, width = liveWidth, opacity = liveOpacity,
                        onBack = { catalogOpen = false; openSlider = null },
                        onOpenSlider = { openSlider = it },
                        onWidth = { liveWidth = it }, onWidthDone = { actions.onWidthChange(liveWidth) },
                        onOpacity = { liveOpacity = it }, onOpacityDone = { actions.onOpacityChange(liveOpacity) },
                        onToggleGrid = { actions.onGridChange(false, !grid) },
                    )
                    CatalogActionRow(
                        tab = tab, scope = scope, onScope = { scope = it },
                        onImport = actions.onImportMbtiles,
                        onDownload = {
                            if (offlineDownloadAvailable(settings.currentBasemapId, providers)) actions.onDownloadArea()
                            else downloadRefused = true
                        },
                        onCreate = { creatingComposite = true },
                    )
                } else {
                    MainHeader(
                        grid = grid, reliefAvailable = reliefAvailable(providers), reliefOn = settings.reliefOn,
                        onToggleRelief = actions.onToggleRelief,
                        onOpenCatalog = { catalogOpen = true },
                        onToggleGrid = { actions.onGridChange(true, !grid) },
                        onClose = actions.onClose,
                    )
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (catalogOpen) {
                        val items = catalogItems(tab, scope, providers, composites)
                        val empty = when (tab) {
                            CatalogTab.OFFLINE -> R.string.layer_offline_empty
                            CatalogTab.COMPOSITES -> R.string.layer_composites_empty
                            CatalogTab.ONLINE -> null
                        }
                        if (items.isEmpty() && empty != null) {
                            // Panneau transparent, un halo detache le message de la carte, comme les boutons.
                            Text(stringResource(empty), style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(16.dp).halo(12.dp).padding(8.dp)
                                    .testTag(LayerManagerTags.EmptyMessage))
                        } else {
                            CatalogCollection(
                                items, grid, drawing,
                                onToggle = { toggle(it, actions) },
                                onDetails = { detailsKey = it.key },
                            )
                        }
                    } else {
                        MainLayerCollection(
                            mainPageItems(providers, composites), grid, drawing,
                            onSelect = { actions.onSelect(it.basemapId) },
                            onReorder = actions.onReorder,
                        )
                    }
                }
                if (catalogOpen) CatalogBottomBar(tab) { tab = it }
            }
        }
    }

    // L'info-bulle relit la carte a chaque composition : activee ou non, elle suit ce que la base dit.
    val details = detailsKey?.let { key -> allItems(providers, composites).firstOrNull { it.key == key } }
    if (detailsKey != null && details == null) detailsKey = null
    details?.let { item ->
        MapDetailsDialog(
            item, drawing,
            onEdit = { detailsKey = null; editing = item },
            onToggle = { toggle(item, actions) },
            onDelete = deleteActionOf(item, actions)?.let { delete -> { detailsKey = null; delete() } },
            onDismiss = { detailsKey = null },
        )
    }
    when (val item = editing) {
        is LayerItem.Provider -> ProviderEditorDialog(item.provider, mbtilesDir,
            onSave = actions.onSaveProvider, onDismiss = { editing = null })
        is LayerItem.Composite -> CompositeEditor(item.composite, providers,
            onSave = { actions.onSaveComposite(it); editing = null }, onDismiss = { editing = null })
        null -> Unit
    }
    if (creatingComposite) {
        CompositeEditor(null, providers,
            onSave = { actions.onSaveComposite(it); creatingComposite = false },
            onDismiss = { creatingComposite = false })
    }
    if (downloadRefused) {
        val name = basemapLabel(settings.currentBasemapId, providers, composites)
        AlertDialog(
            onDismissRequest = { downloadRefused = false },
            title = { Text(stringResource(R.string.offline_action_download)) },
            text = {
                Text(if (name.isBlank()) stringResource(R.string.offline_unavailable)
                    else stringResource(R.string.offline_unavailable_named, name))
            },
            confirmButton = { TextButton(onClick = { downloadRefused = false }) { Text(stringResource(R.string.action_ok)) } },
        )
    }
}

/** Le bouton du relief s'affiche si un fond de relief est active : sans lui, il n'y a rien a ombrer. */
internal fun reliefAvailable(providers: List<ProviderEntity>): Boolean = providers.any { it.enabled && it.type == "DEM" }

private fun allItems(providers: List<ProviderEntity>, composites: List<CompositeEntity>): List<LayerItem> =
    providers.map { LayerItem.Provider(it) } + composites.map { LayerItem.Composite(it) }

private fun toggle(item: LayerItem, actions: LayerManagerActions) = when (item) {
    is LayerItem.Provider -> actions.onSaveProvider(item.provider.copy(enabled = !item.provider.enabled))
    is LayerItem.Composite -> actions.onSaveComposite(item.composite.copy(enabled = !item.composite.enabled))
}

/** Ce qui se supprime : une carte hors ligne importee ou telechargee, un composite. */
private fun deleteActionOf(item: LayerItem, actions: LayerManagerActions): (() -> Unit)? = when (item) {
    is LayerItem.Provider -> item.provider.takeIf { it.type == "MBTILES" && !it.builtin }
        ?.let { provider -> { actions.onDeleteProvider(provider) } }
    is LayerItem.Composite -> { { actions.onDeleteComposite(item.composite) } }
}

/* ------------------------------------------------------------------------------------------------ */
/* En-tetes                                                                                         */
/* ------------------------------------------------------------------------------------------------ */

private val HeaderButtonSize = 36.dp
private val HeaderIconSize = 22.dp

@Composable
private fun HeaderRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(52.dp).padding(start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun HeaderIcon(icon: ImageVector, description: String, tag: String, active: Boolean = false, onClick: () -> Unit) {
    IconButton(
        onClick = onClick, modifier = Modifier.halo(CircleShapeRadius).size(HeaderButtonSize).testTag(tag),
        colors = when {
            active -> IconButtonDefaults.iconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                contentColor = MaterialTheme.colorScheme.primary,
            )
            else -> IconButtonDefaults.iconButtonColors()
        },
    ) {
        Icon(icon, description, Modifier.size(HeaderIconSize))
    }
}

/** L'icone de la bascule montre le mode vers lequel on bascule. */
@Composable
private fun ViewToggle(grid: Boolean, onToggle: () -> Unit) {
    if (grid) HeaderIcon(LayerManagerIcons.ThumbnailList, stringResource(R.string.layer_manager_show_list), LayerManagerTags.ViewToggle, onClick = onToggle)
    else HeaderIcon(Icons.Filled.GridView, stringResource(R.string.layer_manager_show_grid), LayerManagerTags.ViewToggle, onClick = onToggle)
}

@Composable
private fun MainHeader(
    grid: Boolean, reliefAvailable: Boolean, reliefOn: Boolean,
    onToggleRelief: () -> Unit, onOpenCatalog: () -> Unit, onToggleGrid: () -> Unit, onClose: () -> Unit,
) {
    HeaderRow {
        if (reliefAvailable) ReliefToggle(reliefOn, onToggleRelief)
        HeaderIcon(Icons.Filled.Add, stringResource(R.string.layer_manager_maps_available), LayerManagerTags.Add, onClick = onOpenCatalog)
        Spacer(Modifier.weight(1f))
        ViewToggle(grid, onToggleGrid)
        Spacer(Modifier.width(2.dp))
        SheetCloseButton(onClick = onClose)
    }
}

@Composable
private fun CatalogHeader(
    grid: Boolean, openSlider: HeaderSlider?, width: Int, opacity: Int,
    onBack: () -> Unit, onOpenSlider: (HeaderSlider?) -> Unit,
    onWidth: (Int) -> Unit, onWidthDone: () -> Unit,
    onOpacity: (Int) -> Unit, onOpacityDone: () -> Unit,
    onToggleGrid: () -> Unit,
) {
    HeaderRow {
        HeaderIcon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back), LayerManagerTags.Back, onClick = onBack)
        Spacer(Modifier.weight(1f))
        SliderButton(
            icon = Icons.Filled.Opacity, description = stringResource(R.string.settings_label_panel_opacity),
            tag = LayerManagerTags.Opacity, open = openSlider == HeaderSlider.OPACITY,
            onOpen = { onOpenSlider(HeaderSlider.OPACITY) }, onDismiss = { onOpenSlider(null) },
            value = opacity, range = LayerPanelBounds.OpacityPct, onValue = onOpacity, onDone = onOpacityDone,
        )
        SliderButton(
            icon = LayerManagerIcons.PanelWidth, description = stringResource(R.string.settings_label_panel_width),
            tag = LayerManagerTags.Width, open = openSlider == HeaderSlider.WIDTH,
            onOpen = { onOpenSlider(HeaderSlider.WIDTH) }, onDismiss = { onOpenSlider(null) },
            value = width, range = LayerPanelBounds.WidthPct, onValue = onWidth, onDone = onWidthDone,
        )
        ViewToggle(grid, onToggleGrid)
    }
}

/**
 * Le relief, en icone seule : allume, la montagne prend la couleur d'accent sur une pastille teintee ;
 * eteint, elle reste au trait, sans fond. Un interrupteur pour le lecteur d'ecran.
 */
@Composable
private fun ReliefToggle(on: Boolean, onToggle: () -> Unit) {
    IconToggleButton(
        checked = on, onCheckedChange = { onToggle() },
        modifier = Modifier.halo(CircleShapeRadius).size(HeaderButtonSize).testTag(LayerManagerTags.Relief),
        colors = IconButtonDefaults.iconToggleButtonColors(
            contentColor = LocalContentColor.current,
            checkedContentColor = MaterialTheme.colorScheme.primary,
            checkedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
        ),
    ) {
        Icon(if (on) Icons.Filled.Terrain else Icons.Outlined.Terrain,
            stringResource(R.string.content_desc_relief_toggle), Modifier.size(HeaderIconSize))
    }
}

/** Pose une info-bulle sous son bouton, centree sur lui et retenue dans la fenetre. */
private class BelowAnchorPosition(private val gapPx: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize,
    ): IntOffset {
        val centered = anchorBounds.center.x - popupContentSize.width / 2
        val x = centered.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        return IntOffset(x, anchorBounds.bottom + gapPx)
    }
}

/**
 * Un bouton-curseur de l'en-tete : l'icone seule, sans fond ; au tap, une info-bulle horizontale sous elle,
 * le curseur et sa valeur. Un tap ailleurs la ferme.
 */
@Composable
private fun SliderButton(
    icon: ImageVector, description: String, tag: String, open: Boolean,
    onOpen: () -> Unit, onDismiss: () -> Unit,
    value: Int, range: IntRange, onValue: (Int) -> Unit, onDone: () -> Unit,
) {
    Box {
        HeaderIcon(icon, description, tag, active = open, onClick = { if (open) onDismiss() else onOpen() })
        if (open) {
            val gapPx = with(LocalDensity.current) { 4.dp.roundToPx() }
            Popup(
                popupPositionProvider = remember(gapPx) { BelowAnchorPosition(gapPx) },
                onDismissRequest = onDismiss,
                properties = PopupProperties(focusable = true),
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 3.dp, shadowElevation = 6.dp,
                    modifier = Modifier.testTag(LayerManagerTags.SliderPopup),
                ) {
                    Row(
                        Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(icon, null, Modifier.size(20.dp))
                        Slider(
                            value = value.toFloat(),
                            onValueChange = { onValue(it.roundToInt().coerceIn(range)) },
                            valueRange = range.first.toFloat()..range.last.toFloat(),
                            onValueChangeFinished = onDone,
                            modifier = Modifier.width(150.dp).testTag("${tag}_slider"),
                        )
                        Text("$value %", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                            modifier = Modifier.widthIn(min = 44.dp).testTag("${tag}_value"))
                    }
                }
            }
        }
    }
}

/* ------------------------------------------------------------------------------------------------ */
/* Rangee d'actions et barre inferieure des pages de cartes                                         */
/* ------------------------------------------------------------------------------------------------ */

private class ActionSpec(val icon: Painter, val label: String, val tag: String, val tonal: Boolean, val onClick: () -> Unit)

/**
 * Sous l'en-tete : les puces Monde / Pays des cartes en ligne, les gestes Importer et Telecharger des cartes
 * hors ligne, la creation d'un composite. Les libelles tombent quand ils ne tiennent plus : l'icone reste,
 * decrite pour le lecteur d'ecran.
 */
@Composable
private fun CatalogActionRow(
    tab: CatalogTab, scope: OnlineScope, onScope: (OnlineScope) -> Unit,
    onImport: () -> Unit, onDownload: () -> Unit, onCreate: () -> Unit,
) {
    val actions = when (tab) {
        CatalogTab.ONLINE -> emptyList()
        CatalogTab.OFFLINE -> listOf(
            ActionSpec(rememberVectorPainter(Icons.Filled.FileUpload), stringResource(R.string.action_import), LayerManagerTags.ActionImport, false, onImport),
            ActionSpec(rememberVectorPainter(Icons.Outlined.CloudDownload), stringResource(R.string.offline_action_download), LayerManagerTags.ActionDownload, false, onDownload),
        )
        CatalogTab.COMPOSITES -> listOf(
            ActionSpec(rememberVectorPainter(Icons.Filled.Add), stringResource(R.string.layer_action_create_composite), LayerManagerTags.ActionCreate, true, onCreate),
        )
    }
    BoxWithConstraints(Modifier.fillMaxWidth().height(44.dp).padding(start = 10.dp, end = 6.dp)) {
        val measurer = rememberTextMeasurer()
        val style = MaterialTheme.typography.labelLarge
        val density = LocalDensity.current
        val showLabels = with(density) {
            buttonsFitInRow(
                availablePx = constraints.maxWidth,
                labelWidthsPx = actions.map { measurer.measure(it.label, style).size.width },
                fixedPx = (18 + 6 + 24).dp.roundToPx(), gapPx = 4.dp.roundToPx(),
            )
        }
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (tab == CatalogTab.ONLINE) {
                OnlineScope.entries.forEach { option ->
                    FilterChip(
                        selected = scope == option, onClick = { onScope(option) },
                        label = { Text(stringResource(if (option == OnlineScope.WORLD) R.string.layer_scope_world else R.string.layer_scope_country), maxLines = 1) },
                        // Panneau transparent : un halo, pour que la puce se detache de la carte.
                        modifier = Modifier.halo(8.dp).testTag(LayerManagerTags.scope(option)),
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            actions.forEach { ActionButton(it, showLabels) }
        }
    }
}

@Composable
private fun ActionButton(action: ActionSpec, showLabel: Boolean) {
    if (showLabel) {
        val content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
            Icon(action.icon, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(action.label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag(LayerManagerTags.actionLabel(action.tag)))
        }
        val padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        val modifier = Modifier.halo(20.dp).testTag(action.tag)
        if (action.tonal) FilledTonalButton(onClick = action.onClick, contentPadding = padding, modifier = modifier, content = content)
        else TextButton(onClick = action.onClick, contentPadding = padding, modifier = modifier, content = content)
    } else {
        if (action.tonal) {
            FilledTonalIconButton(onClick = action.onClick, modifier = Modifier.halo(CircleShapeRadius).size(HeaderButtonSize).testTag(action.tag)) {
                Icon(action.icon, action.label, Modifier.size(20.dp))
            }
        } else {
            IconButton(
                onClick = action.onClick, modifier = Modifier.halo(CircleShapeRadius).size(HeaderButtonSize).testTag(action.tag),
                colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.primary),
            ) {
                Icon(action.icon, action.label, Modifier.size(20.dp))
            }
        }
    }
}

/** Hauteur fixe de la barre du bas, libelles ou non. */
private val BottomBarHeight = 56.dp

/**
 * La barre du bas des pages de cartes : En ligne, Hors ligne, Composites. Hauteur fixe ; les libelles,
 * sur une seule ligne, s'affichent des que les trois tiennent dans la largeur reelle du panneau - sinon
 * les icones restent seules.
 */
@Composable
private fun CatalogBottomBar(selected: CatalogTab, onSelect: (CatalogTab) -> Unit) {
    val labels = CatalogTab.entries.associateWith {
        stringResource(when (it) {
            CatalogTab.ONLINE -> R.string.layer_tab_online
            CatalogTab.OFFLINE -> R.string.layer_tab_offline
            CatalogTab.COMPOSITES -> R.string.layer_tab_composite
        })
    }
    val icons: Map<CatalogTab, Painter> = mapOf(
        CatalogTab.ONLINE to rememberVectorPainter(Icons.Outlined.Public),
        CatalogTab.OFFLINE to rememberVectorPainter(Icons.Outlined.DownloadForOffline),
        // L'icone des couches empilees, celle des lignes de cartes composites.
        CatalogTab.COMPOSITES to painterResource(R.drawable.ic_settings_layers),
    )
    // Ni fond ni filet propres : la barre fait partie du panneau, a sa couleur et a son opacite.
    Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(BottomBarHeight).testTag(LayerManagerTags.BottomBar)) {
            val measurer = rememberTextMeasurer()
            val style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
            val showLabels = with(LocalDensity.current) {
                labelsFitInEqualSlots(constraints.maxWidth, labels.values.map { measurer.measure(it, style).size.width },
                    (BottomItemPaddingH * 2).roundToPx())
            }
            Row(Modifier.fillMaxSize()) {
                CatalogTab.entries.forEach { tab ->
                    BottomBarItem(
                        icon = icons.getValue(tab), label = labels.getValue(tab), showLabel = showLabels,
                        selected = tab == selected, onClick = { onSelect(tab) },
                        modifier = Modifier.weight(1f).testTag(LayerManagerTags.tab(tab)),
                        labelTag = LayerManagerTags.tabLabel(tab),
                        indicatorTag = LayerManagerTags.tabIndicator(tab),
                    )
                }
            }
        }
    }
}

/** L'attenuation des elements inactifs de la barre du bas. */
internal const val InactiveBottomItemAlpha = 0.55f

/** La petite marge laissee de part et d'autre d'un libelle de la barre du bas, pour juger s'il tient. */
private val BottomItemPaddingH = 4.dp

/**
 * Un element de la barre du bas : ni fond inactif, ni fond actif. Seule la couleur dit l'element actif :
 * son icone, et son libelle s'il est affiche, prennent la couleur d'accent du theme.
 */
@Composable
private fun BottomBarItem(
    icon: Painter, label: String, showLabel: Boolean, selected: Boolean, onClick: () -> Unit,
    modifier: Modifier, labelTag: String, indicatorTag: String,
) {
    val colors = MaterialTheme.colorScheme
    // L'accent du theme et la couleur du texte sont proches (deux verts sombres en theme clair) : l'actif
    // prend l'accent, les autres une teinte attenuee, pour que la difference se voie.
    val content = if (selected) colors.primary else colors.onSurfaceVariant.copy(alpha = InactiveBottomItemAlpha)
    Box(
        modifier.fillMaxHeight().selectable(selected = selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.halo(12.dp).padding(horizontal = BottomItemPaddingH, vertical = 4.dp).testTag(indicatorTag),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, if (showLabel) null else label, Modifier.size(22.dp), tint = content)
            if (showLabel) {
                Text(
                    label, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = content,
                    modifier = Modifier.padding(top = 2.dp).testTag(labelTag),
                )
            }
        }
    }
}

/**
 * Le panneau est-il assez transparent pour que la carte gene la lecture ? Sous 65 % d'opacite, les
 * boutons de l'en-tete, de la rangee sous lui (Monde / Pays, gestes), de la barre du bas et le message
 * d'une page vide portent un halo (cf. [halo]) ; a partir de 65 %, le panneau suffit a les porter.
 */
internal const val LowOpacityThresholdPct = 65

internal fun translucentPanel(opacityPct: Int): Boolean = opacityPct < LowOpacityThresholdPct

/** Le rayon qui fait d'un halo un disque, quelle que soit la taille du bouton. */
private val CircleShapeRadius = 1000.dp

/**
 * Le halo d'un bouton, quand le panneau est transparent : une lueur a la couleur de la surface du theme,
 * dense au coeur et qui s'eteint au-dela des bords, sur laquelle l'icone et le libelle se detachent de la
 * carte. Rien quand le panneau est assez opaque.
 *
 * @param cornerRadius l'arrondi de la forme du bouton ([CircleShapeRadius] pour un rond).
 */
@Composable
private fun Modifier.halo(cornerRadius: Dp): Modifier {
    if (!LocalTranslucentPanel.current) return this
    val color = MaterialTheme.colorScheme.surface
    return drawBehind {
        val spread = 7.dp.toPx()
        val radius = cornerRadius.toPx().coerceAtMost(minOf(size.width, size.height) / 2f)
        val steps = 7
        // Des contours de plus en plus larges et de plus en plus pales : un degrade sans flou a calculer.
        for (step in steps downTo 1) {
            val grow = spread * step / steps
            drawRoundRect(
                color = color.copy(alpha = 0.13f),
                topLeft = Offset(-grow, -grow),
                size = Size(size.width + 2 * grow, size.height + 2 * grow),
                cornerRadius = CornerRadius(radius + grow),
            )
        }
        drawRoundRect(color = color.copy(alpha = 0.55f), cornerRadius = CornerRadius(radius))
    }
}

/** Vrai quand le panneau est transparent (cf. [translucentPanel]) : les boutons s'y adaptent. */
internal val LocalTranslucentPanel = compositionLocalOf { false }

