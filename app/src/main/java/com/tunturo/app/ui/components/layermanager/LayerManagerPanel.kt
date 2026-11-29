package com.tunturo.app.ui.components.layermanager

import androidx.compose.runtime.setValue
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Terrain
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.tunturo.app.R
import com.tunturo.app.data.db.CompositeEntity
import com.tunturo.app.data.db.ProviderEntity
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
    const val Close = "layer_header_close"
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
    const val ActionAddOnline = "layer_action_add_online"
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
    var creatingOnlineMap by remember { mutableStateOf(false) }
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
            creatingOnlineMap = false
            downloadRefused = false
        }
    }

    BackHandler(enabled = open && catalogOpen) { catalogOpen = false; openSlider = null }

    val drawing = LayerDrawingContext(providers, mbtilesDir, settings.currentBasemapId)
    val grid = if (catalogOpen) settings.catalogGrid else settings.mainGrid

    val palette = layerPanelPalette()
    // Surface (et non Box+background) : elle fournit la couleur de contenu aux textes et icones. L'opacite
    // ne touche que le fond, jamais le contenu.
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = liveOpacity / 100f),
        contentColor = palette.content,
        modifier = Modifier.fillMaxWidth(liveWidth / 100f).fillMaxHeight().testTag(LayerManagerTags.Panel),
    ) {
        // Sans le plancher tactile de 48 dp de Material : l'en-tete doit tenir a 40 % de la largeur.
        CompositionLocalProvider(
            LocalMinimumInteractiveComponentSize provides Dp.Unspecified,
            LocalLayerPanelLook provides layerPanelLook(liveOpacity),
            LocalLayerPanelPalette provides palette,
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
                        onAddOnlineMap = { creatingOnlineMap = true },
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
                            HaloText(stringResource(empty), style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp)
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
            onSave = actions.onSaveProvider, onDismiss = { editing = null },
            onDelete = item.provider.takeIf { isOnlineMap(it) }?.let { provider -> { actions.onDeleteProvider(provider) } })
        is LayerItem.Composite -> CompositeEditor(item.composite, providers,
            onSave = { actions.onSaveComposite(it); editing = null }, onDismiss = { editing = null })
        null -> Unit
    }
    if (creatingOnlineMap) {
        NewOnlineMapDialog(providers, initialCountry = scope == OnlineScope.COUNTRY,
            onSave = actions.onSaveProvider, onDismiss = { creatingOnlineMap = false })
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
/** Une carte en ligne : ni un fichier hors ligne, ni le relief. Elle se supprime depuis son editeur. */
internal fun isOnlineMap(provider: ProviderEntity): Boolean = provider.type != "MBTILES" && provider.type != "DEM"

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
        onClick = onClick, modifier = Modifier.size(HeaderButtonSize).testTag(tag),
        colors = when {
            active -> IconButtonDefaults.iconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                contentColor = MaterialTheme.colorScheme.primary,
            )
            else -> IconButtonDefaults.iconButtonColors()
        },
    ) {
        HaloIcon(rememberVectorPainter(icon), description, Modifier.size(HeaderIconSize))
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
        // La croix, comme celle du menu lateral et les autres icones de l'en-tete : sans fond, au trait de 22 dp.
        HeaderIcon(Icons.Filled.Close, stringResource(R.string.action_close), LayerManagerTags.Close, onClick = onClose)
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
            title = stringResource(R.string.layer_slider_title_opacity),
            tag = LayerManagerTags.Opacity, open = openSlider == HeaderSlider.OPACITY,
            onOpen = { onOpenSlider(HeaderSlider.OPACITY) }, onDismiss = { onOpenSlider(null) },
            value = opacity, range = LayerPanelBounds.OpacityPct, onValue = onOpacity, onDone = onOpacityDone,
        )
        SliderButton(
            icon = LayerManagerIcons.PanelWidth, description = stringResource(R.string.settings_label_panel_width),
            title = stringResource(R.string.settings_label_panel_width),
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
        modifier = Modifier.size(HeaderButtonSize).testTag(LayerManagerTags.Relief),
        colors = IconButtonDefaults.iconToggleButtonColors(
            contentColor = LocalContentColor.current,
            checkedContentColor = MaterialTheme.colorScheme.primary,
            checkedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
        ),
    ) {
        HaloIcon(rememberVectorPainter(if (on) Icons.Filled.Terrain else Icons.Outlined.Terrain),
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
 * Un bouton-curseur de l'en-tete : l'icone seule, sans fond ; au tap, une info-bulle sous elle : une premiere
 * ligne avec l'icone et [title], puis le curseur et sa valeur. Un tap ailleurs la ferme.
 */
@Composable
private fun SliderButton(
    icon: ImageVector, description: String, title: String, tag: String, open: Boolean,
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
                    Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("${tag}_title"),
                    ) {
                        Icon(icon, null, Modifier.size(20.dp))
                        Text(title, style = MaterialTheme.typography.titleSmall)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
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
}

/* ------------------------------------------------------------------------------------------------ */
/* Rangee d'actions et barre inferieure des pages de cartes                                         */
/* ------------------------------------------------------------------------------------------------ */

/**
 * Sous l'en-tete : les puces Monde / Pays des cartes en ligne, les icones Importer et Telecharger (a droite)
 * des cartes hors ligne, la puce Creer (a gauche) des composites.
 */
@Composable
private fun CatalogActionRow(
    tab: CatalogTab, scope: OnlineScope, onScope: (OnlineScope) -> Unit,
    onImport: () -> Unit, onDownload: () -> Unit, onCreate: () -> Unit, onAddOnlineMap: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().height(48.dp).padding(start = 10.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when (tab) {
            CatalogTab.ONLINE -> {
                OnlineScope.entries.forEach { option ->
                    LayerChip(
                        label = stringResource(if (option == OnlineScope.WORLD) R.string.layer_scope_world else R.string.layer_scope_country),
                        selected = scope == option, role = Role.Tab, onClick = { onScope(option) },
                        modifier = Modifier.testTag(LayerManagerTags.scope(option)),
                    )
                }
                // Tout a droite : la creation d'une carte en ligne, sur la page Monde comme sur la page Pays.
                Spacer(Modifier.weight(1f))
                HeaderIcon(Icons.Filled.Add, stringResource(R.string.layer_add_online_map), LayerManagerTags.ActionAddOnline,
                    onClick = onAddOnlineMap)
            }
            CatalogTab.OFFLINE -> {
                Spacer(Modifier.weight(1f))
                HeaderIcon(Icons.Filled.FileUpload, stringResource(R.string.action_import), LayerManagerTags.ActionImport, onClick = onImport)
                HeaderIcon(Icons.Outlined.CloudDownload, stringResource(R.string.offline_action_download), LayerManagerTags.ActionDownload, onClick = onDownload)
            }
            CatalogTab.COMPOSITES -> LayerChip(
                label = stringResource(R.string.action_create), selected = false, role = Role.Button, onClick = onCreate,
                modifier = Modifier.testTag(LayerManagerTags.ActionCreate),
            )
        }
    }
}

private val ChipShape = RoundedCornerShape(12.dp)

/**
 * Une puce du panneau (Monde, Pays, Creer) : un fond opaque qui suit exactement son contour arrondi, une
 * bordure, sans halo exterieur. La puce choisie prend un fond vert clair, et son libelle n'a pas de halo.
 */
@Composable
private fun LayerChip(label: String, selected: Boolean, role: Role, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalLayerPanelPalette.current
    val style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold)
    Box(
        modifier.clip(ChipShape)
            .background(if (selected) palette.chipSelectedFill else palette.chipFill, ChipShape)
            .border(2.dp, palette.chipBorder, ChipShape)
            .selectable(selected = selected, role = role, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Text(label, style = style, color = palette.content, maxLines = 1)
        else HaloText(label, style = style, color = palette.content, maxLines = 1)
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
            val style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold)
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

/** La petite marge laissee de part et d'autre d'un libelle de la barre du bas, pour juger s'il tient. */
private val BottomItemPaddingH = 4.dp

/**
 * Un element de la barre du bas : ni fond inactif, ni fond actif. L'actif est plus fonce et en gras ; icone
 * et libelle portent un halo.
 */
@Composable
private fun BottomBarItem(
    icon: Painter, label: String, showLabel: Boolean, selected: Boolean, onClick: () -> Unit,
    modifier: Modifier, labelTag: String, indicatorTag: String,
) {
    val palette = LocalLayerPanelPalette.current
    val content = if (selected) palette.content else palette.inactiveContent
    Box(
        modifier.fillMaxHeight().selectable(selected = selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(horizontal = BottomItemPaddingH, vertical = 4.dp).testTag(indicatorTag),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HaloIcon(icon, if (showLabel) null else label, Modifier.size(24.dp), tint = content)
            if (showLabel) {
                HaloText(
                    label, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                    color = content,
                    modifier = Modifier.padding(top = 2.dp).testTag(labelTag),
                )
            }
        }
    }
}
