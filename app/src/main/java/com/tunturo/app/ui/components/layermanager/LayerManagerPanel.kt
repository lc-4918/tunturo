package com.tunturo.app.ui.components.layermanager

import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import kotlin.math.roundToInt
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import kotlinx.coroutines.delay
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Terrain
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.Icon
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunturo.app.R
import com.tunturo.app.data.db.CompositeEntity
import com.tunturo.app.data.db.ProviderEntity
import com.tunturo.app.ui.offline.basemapLabel
import com.tunturo.app.ui.offline.offlineDownloadAvailable
import java.io.File

/**
 * Ce que le gestionnaire de couches demande a l'ecran qui le porte. Ce qui se regle ici s'enregistre par la ;
 * le panneau ne connait pas la base.
 */
internal class LayerManagerActions(
    val onSelect: (basemapId: String) -> Unit,
    val onReorder: (orderedKeys: List<String>) -> Unit,
    val onToggleRelief: () -> Unit,
    val onClose: () -> Unit,
    val onGridChange: (mainPage: Boolean, grid: Boolean) -> Unit,
    val onSaveProvider: (ProviderEntity) -> Unit,
    val onDeleteProvider: (ProviderEntity) -> Unit,
    val onSaveComposite: (CompositeEntity) -> Unit,
    val onDeleteComposite: (CompositeEntity) -> Unit,
    val onImportMbtiles: () -> Unit,
    val onDownloadArea: () -> Unit,
)

/**
 * Ce que le panneau affiche des reglages. Ses largeurs (page principale, pages de cartes) et son opacite se
 * reglent dans l'onglet Parcours des reglages, plus dans son en-tete.
 */
internal data class LayerManagerSettings(
    val currentBasemapId: String,
    val mainWidthPct: Int,
    val catalogWidthPct: Int,
    val opacityPct: Int,
    val mainGrid: Boolean,
    val catalogGrid: Boolean,
    val reliefOn: Boolean,
)

/** Les etiquettes de test du panneau. */
internal object LayerManagerTags {
    const val Panel = "layer_manager"
    const val Relief = "layer_header_relief"
    const val Add = "layer_header_add"
    const val Back = "layer_header_back"
    const val Close = "layer_header_close"
    const val ViewToggle = "layer_header_view_toggle"
    /** La page composee mais cachee (cf. shownPage) : ce qu'elle contient n'est pas a l'ecran. */
    const val HiddenPage = "layer_hidden_page"
    const val BottomBar = "layer_bottom_bar"
    fun tab(tab: CatalogTab) = "layer_tab_${tab.name.lowercase()}"
    fun tabLabel(tab: CatalogTab) = "layer_tab_label_${tab.name.lowercase()}"
    /** Le fond de l'onglet actif de la barre du bas. */
    const val ActiveTabFill = "layer_tab_active_fill"
    fun tabIndicator(tab: CatalogTab) = "layer_tab_indicator_${tab.name.lowercase()}"
    const val EmptyMessage = "layer_empty_message"
    /** Les cartes d'action d'une page vide, sous son message. */
    const val EmptyImport = "layer_empty_import"
    const val EmptyDownload = "layer_empty_download"
    const val EmptyCreate = "layer_empty_create"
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
 * - **Page principale** : les cartes activees, en mosaique d'une seule colonne ou en liste. Un tap rend une
 *   carte active ; un appui long la saisit pour la ranger. L'en-tete porte le relief, le « + » des pages de
 *   cartes, la bascule mosaique/liste et la croix.
 * - **Pages de cartes** : toutes les cartes, en ligne (Monde / Pays), hors ligne, composites - la barre du
 *   bas passe de l'une a l'autre. On y active ou desactive ce qui parait sur la page principale ; l'en-tete
 *   porte le retour et la bascule.
 *
 * Chaque page a sa largeur (cf. [layerPanelWidthPct]) : le panneau s'elargit en passant aux pages de cartes
 * et se resserre au retour, du mouvement de son ouverture (cf. [LayerPanelMotion]).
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
    /**
     * Ferme, le panneau garde sa page (onglet, defilement) au lieu de revenir a sa page principale : le
     * temps du telechargement d'une zone lance depuis ses cartes hors ligne, dont il doit sembler n'avoir
     * jamais bouge au retour.
     */
    keepPageWhileClosed: Boolean = false,
) {
    var catalogOpen by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(CatalogTab.ONLINE) }
    var scope by rememberSaveable { mutableStateOf(OnlineScope.WORLD) }
    val opacity = settings.opacityPct.coerceIn(LayerPanelBounds.OpacityPct)
    var detailsKey by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<LayerItem?>(null) }
    var creatingComposite by remember { mutableStateOf(false) }
    var creatingOnlineMap by remember { mutableStateOf(false) }
    var downloadRefused by remember { mutableStateOf(false) }

    LaunchedEffect(open, keepPageWhileClosed) {
        if (!open && !keepPageWhileClosed) {
            catalogOpen = false
            tab = CatalogTab.ONLINE
            scope = OnlineScope.WORLD
            detailsKey = null
            editing = null
            creatingComposite = false
            creatingOnlineMap = false
            downloadRefused = false
        }
    }

    BackHandler(enabled = open && catalogOpen) { catalogOpen = false }

    /*
     * La largeur suit la page montree en 256 ms, et le contenu se remet en page a chaque image : la
     * mosaique passe d'une colonne a deux en s'elargissant, comme sous l'ancien curseur. Cette largeur n'est
     * lue qu'a la mise en page (cf. le layout du Surface) : l'animation ne recompose pas le panneau.
     */
    val targetWidthPct = layerPanelWidthPct(catalogOpen, settings.mainWidthPct, settings.catalogWidthPct)
    val shownFraction = remember { Animatable(targetWidthPct / 100f) }
    LaunchedEffect(targetWidthPct, open) {
        if (open) {
            shownFraction.animateTo(targetWidthPct / 100f,
                tween(LayerPanelMotion.SLIDE_DURATION_MS, easing = FastOutSlowInEasing))
        } else {
            // A la fermeture, le panneau revient a sa page principale : il sort de l'ecran a sa largeur du
            // moment et ne prend celle de la page principale qu'une fois sorti - se resserrer en glissant
            // ferait sauter son bord gauche.
            delay(LayerPanelMotion.SLIDE_DURATION_MS.toLong())
            shownFraction.snapTo(targetWidthPct / 100f)
        }
    }
    /*
     * Les cartes des pages de cartes sont composees d'avance, cachees sous la page principale, des que le
     * panneau a fini de s'ouvrir : au « + », leurs miniatures sont deja la et le mouvement part aussitot. Les
     * composer dans l'image de l'appui retardait le debut du mouvement ; les composer a l'ouverture du
     * panneau en saccaderait le glissement.
     */
    var catalogComposed by remember { mutableStateOf(false) }
    LaunchedEffect(open) {
        if (open && !catalogComposed) {
            delay(LayerPanelMotion.SLIDE_DURATION_MS.toLong())
            catalogComposed = true
        }
    }

    // Les contraintes de chaque page figees pendant qu'elle est cachee (cf. shownPage).
    val catalogPageConstraints = remember { HiddenPageConstraints { shownFraction.isRunning } }
    val mainPageConstraints = remember { HiddenPageConstraints { shownFraction.isRunning } }

    // Memorises : a l'appui sur « + », seul catalogOpen change, et les deux pages, deja composees, n'ont
    // alors rien a recomposer (une nouvelle liste ou un nouveau contexte les recomposerait en entier).
    val drawing = remember(providers, mbtilesDir, settings.currentBasemapId) {
        LayerDrawingContext(providers, mbtilesDir, settings.currentBasemapId)
    }
    val mainItems = remember(providers, composites) { mainPageItems(providers, composites) }
    val catalogPageItems = remember(tab, scope, providers, composites) { catalogItems(tab, scope, providers, composites) }
    // La largeur de l'ecran, relevee a la mise en page du panneau : la mosaique des pages de cartes en tire
    // son nombre de colonnes a la largeur finale (cf. ColumnsAtFinalWidth).
    val screenWidthPx = remember { IntArray(1) }
    val catalogWidthPct = settings.catalogWidthPct
    val catalogColumns = remember(catalogWidthPct) {
        ColumnsAtFinalWidth(GridTileMinSize) {
            screenWidthPx[0] * catalogWidthPct / 100 - (CatalogGridPaddingH * 2).roundToPx()
        }
    }

    val palette = layerPanelPalette()
    // Surface (et non Box+background) : elle fournit la couleur de contenu aux textes et icones. L'opacite
    // ne touche que le fond, jamais le contenu.
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = opacity / 100f),
        contentColor = palette.content,
        modifier = Modifier
            .layout { measurable, constraints ->
                screenWidthPx[0] = constraints.maxWidth
                val width = (constraints.maxWidth * shownFraction.value).roundToInt()
                val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                layout(width, placeable.height) { placeable.place(0, 0) }
            }
            .fillMaxHeight().testTag(LayerManagerTags.Panel),
    ) {
        // Sans le plancher tactile de 48 dp de Material : l'en-tete doit tenir a 40 % de la largeur.
        CompositionLocalProvider(
            LocalMinimumInteractiveComponentSize provides Dp.Unspecified,
            LocalLayerPanelLook provides layerPanelLook(opacity),
            LocalLayerPanelPalette provides palette,
        ) {
            /*
             * Chaque page porte son en-tete et sa barre du bas, et les deux sont composees ensemble (cf.
             * catalogComposed) : celle qu'on ne montre pas n'est pas posee (cf. [shownPage]). Au « + », rien
             * ne se compose : l'appui ne fait que changer la page posee, et le mouvement part aussitot.
             */
            Box(Modifier.fillMaxSize().statusBarsPadding()) {
                if (catalogComposed || catalogOpen) {
                    Column(Modifier.fillMaxSize().shownPage(catalogOpen, catalogPageConstraints)) {
                        CatalogHeader(
                            grid = settings.catalogGrid,
                            onBack = { catalogOpen = false },
                            onToggleGrid = { actions.onGridChange(false, !settings.catalogGrid) },
                        )
                        val downloadArea = {
                            if (offlineDownloadAvailable(settings.currentBasemapId, providers)) actions.onDownloadArea()
                            else downloadRefused = true
                        }
                        val createComposite = { creatingComposite = true }
                        CatalogActionRow(
                            tab = tab, scope = scope, onScope = { scope = it },
                            onImport = actions.onImportMbtiles,
                            onDownload = downloadArea,
                            onCreate = createComposite,
                            onAddOnlineMap = { creatingOnlineMap = true },
                        )
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            if (catalogPageItems.isEmpty() && tab != CatalogTab.ONLINE) {
                                EmptyCatalogPage(tab, onImport = actions.onImportMbtiles, onDownload = downloadArea,
                                    onCreate = createComposite)
                            } else {
                                CatalogCollection(
                                    catalogPageItems, settings.catalogGrid, drawing,
                                    onToggle = { toggle(it, actions) },
                                    onDetails = { detailsKey = it.key },
                                    columns = catalogColumns,
                                )
                            }
                        }
                        CatalogBottomBar(tab) { tab = it }
                    }
                }
                Column(Modifier.fillMaxSize().shownPage(!catalogOpen, mainPageConstraints)) {
                    MainHeader(
                        grid = settings.mainGrid, reliefAvailable = reliefAvailable(providers), reliefOn = settings.reliefOn,
                        onToggleRelief = actions.onToggleRelief,
                        onOpenCatalog = { catalogOpen = true },
                        onToggleGrid = { actions.onGridChange(true, !settings.mainGrid) },
                        onClose = actions.onClose,
                    )
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        MainLayerCollection(
                            mainItems, settings.mainGrid, drawing,
                            onSelect = { actions.onSelect(it.basemapId) },
                            onReorder = actions.onReorder,
                        )
                    }
                }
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

/**
 * Une des deux pages du panneau, montree ou cachee sans etre retiree de la composition.
 *
 * Cachee, elle est mesuree et posee - ses cartes se composent, leurs miniatures se chargent, elle se dessine
 * - mais rognee a rien : invisible, ni touchable (le toucher ne traverse pas un calque rogne), ni lue par le
 * lecteur d'ecran. Posee, elle reste a jour : Compose remet a plus tard ce qui change dans un noeud qu'il ne
 * pose pas, et ce retard tombait dans l'image de l'appui sur « + » (la page des cartes entiere a remettre
 * en page et a dessiner).
 *
 * Pendant le mouvement du panneau, elle garde ses contraintes ([frozen]) : Compose saute sa mesure au lieu
 * de remettre en page, a chaque image, une page que personne ne voit.
 */
internal fun Modifier.shownPage(shown: Boolean, frozen: HiddenPageConstraints): Modifier =
    then(if (shown) frozen.shownModifier else frozen.hiddenModifier)

/**
 * Les contraintes figees d'une page cachee (cf. [shownPage]) ; null tant qu'elle est montree. Elles ne
 * tiennent que pendant le mouvement du panneau ([widthAnimating]) : au repos, la page cachee suit la largeur
 * du panneau, celle d'ou elle partira quand on la montrera. Figee a la largeur des pages de cartes au retour
 * a la page principale, la page des cartes etait toute a remettre en page a l'appui suivant sur « + ». Les deux
 * modificateurs sont crees une fois pour toutes : recrees a chaque composition, ils remettraient la page en
 * page alors meme que ses contraintes n'ont pas change.
 */
internal class HiddenPageConstraints(private val widthAnimating: () -> Boolean) {
    var value: Constraints? = null

    val shownModifier: Modifier = Modifier.layout { measurable, constraints ->
        value = null
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

    val hiddenModifier: Modifier = Modifier.clearAndSetSemantics { testTag = LayerManagerTags.HiddenPage }
        .graphicsLayer { clip = true; shape = NothingShape }
        .layout { measurable, constraints ->
            // Lu a la mise en page : la fin du mouvement remet la page cachee a la largeur du panneau.
            val frozenConstraints = if (widthAnimating()) value?.takeIf { it.maxHeight == constraints.maxHeight } else null
            val pageConstraints = frozenConstraints ?: constraints
            value = pageConstraints
            val placeable = measurable.measure(pageConstraints)
            layout(constraints.constrainWidth(placeable.width), constraints.constrainHeight(placeable.height)) {
                placeable.place(0, 0)
            }
        }
}

/** Une forme vide : un calque rogne a cette forme ne montre rien et ne recoit aucun toucher. */
private object NothingShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rectangle(Rect.Zero)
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
private fun HeaderIcon(icon: ImageVector, description: String, tag: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(HeaderButtonSize).testTag(tag)) {
        HaloIcon(rememberVectorPainter(icon), description, Modifier.size(HeaderIconSize))
    }
}

/**
 * Une page de cartes vide (hors ligne ou hybrides) : une ligne qui le dit, puis une carte par action de la
 * page, celles de son en-tete en plus grand. Hors ligne : importer un fichier MBTiles, telecharger une zone.
 * Hybrides : en creer une.
 */
@Composable
private fun EmptyCatalogPage(tab: CatalogTab, onImport: () -> Unit, onDownload: () -> Unit, onCreate: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val message = if (tab == CatalogTab.OFFLINE) R.string.layer_offline_none else R.string.layer_composites_none
        HaloText(stringResource(message), style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 4.dp).padding(bottom = 2.dp).testTag(LayerManagerTags.EmptyMessage))
        if (tab == CatalogTab.OFFLINE) {
            EmptyActionCard(Icons.Outlined.FileUpload, stringResource(R.string.layer_empty_import), LayerManagerTags.EmptyImport, onImport)
            EmptyActionCard(Icons.Filled.Add, stringResource(R.string.layer_empty_download), LayerManagerTags.EmptyDownload, onDownload)
        } else {
            EmptyActionCard(Icons.Filled.Add, stringResource(R.string.layer_action_create_composite), LayerManagerTags.EmptyCreate, onCreate)
        }
    }
}

/** Le fond des cartes d'action d'une page vide : un voile de la couleur du texte, discret sur le panneau. */
private const val EmptyActionCardFillAlpha = 0.06f
private val EmptyActionIconSize = 32.dp

/**
 * Une carte d'action : l'icone a gauche, centree sur la hauteur de la carte, le texte a droite sur une ou
 * plusieurs lignes. Toute la carte repond a l'appui.
 */
@Composable
private fun EmptyActionCard(icon: ImageVector, text: String, tag: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(LocalLayerPanelPalette.current.content.copy(alpha = EmptyActionCardFillAlpha), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 12.dp, vertical = 14.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HaloIcon(rememberVectorPainter(icon), null, Modifier.size(EmptyActionIconSize))
        Spacer(Modifier.width(12.dp))
        HaloText(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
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
private fun CatalogHeader(grid: Boolean, onBack: () -> Unit, onToggleGrid: () -> Unit) {
    HeaderRow {
        HeaderIcon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back), LayerManagerTags.Back, onClick = onBack)
        Spacer(Modifier.weight(1f))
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

/* ------------------------------------------------------------------------------------------------ */
/* Rangee d'actions et barre inferieure des pages de cartes                                         */
/* ------------------------------------------------------------------------------------------------ */

/**
 * Sous l'en-tete : les puces Monde / Pays des cartes en ligne, le bouton Importer des cartes hors ligne, et,
 * tout a droite sur chaque page, un « + » : nouvelle carte en ligne, telechargement d'une zone, nouveau
 * composite.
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
                // "Importer" : une icone seule, comme le « + » qui la suit ; son nom reste lu par la lecture d'ecran.
                HeaderIcon(Icons.Outlined.FileUpload, stringResource(R.string.action_import), LayerManagerTags.ActionImport,
                    onClick = onImport)
                // Le « + » de chaque page, tout a droite : ici, le telechargement d'une zone.
                HeaderIcon(Icons.Filled.Add, stringResource(R.string.offline_action_download), LayerManagerTags.ActionDownload, onClick = onDownload)
            }
            CatalogTab.COMPOSITES -> {
                Spacer(Modifier.weight(1f))
                HeaderIcon(Icons.Filled.Add, stringResource(R.string.layer_action_create_composite), LayerManagerTags.ActionCreate,
                    onClick = onCreate)
            }
        }
    }
}

private val ChipShape = RoundedCornerShape(12.dp)

/**
 * Une puce du panneau (Monde, Pays) : un fond opaque qui suit exactement son contour arrondi, une
 * bordure fine, sans halo exterieur. La puce choisie prend le fond de l'onglet actif de la barre du bas
 * (cf. [LayerPanelPalette.activeFill]), son libelle n'a pas de halo ; les graisses sont celles de la barre.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LayerChip(label: String, selected: Boolean, role: Role, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalLayerPanelPalette.current
    val style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp,
        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold)
    CompositionLocalProvider(LocalRippleConfiguration provides layerPanelRipple(palette)) {
        Box(
            modifier.clip(ChipShape)
                .background(if (selected) palette.activeFill else palette.chipFill, ChipShape)
                .border(ChipBorderWidth, palette.chipBorder, ChipShape)
                .selectable(selected = selected, role = role, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Text(label, style = style, color = palette.onActive, maxLines = 1)
            else HaloText(label, style = style, color = palette.content, maxLines = 1)
        }
    }
}

/** Le contour d'une puce : le trait fin des boutons secondaires de l'application (cf. secondaryButtonBorder). */
internal val ChipBorderWidth = 1.dp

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
 * Un element de la barre du bas. L'actif prend un fond, celui de la puce Monde ou Pays retenue, sur toute sa
 * case : exactement l'etendue de l'onde qu'un appui y dessine, de la meme couleur. Sur ce fond, icone et
 * libelle se lisent sans halo ; les autres, sans fond, gardent leur halo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BottomBarItem(
    icon: Painter, label: String, showLabel: Boolean, selected: Boolean, onClick: () -> Unit,
    modifier: Modifier, labelTag: String, indicatorTag: String,
) {
    val palette = LocalLayerPanelPalette.current
    val content = if (selected) palette.onActive else palette.inactiveContent
    val look = LocalLayerPanelLook.current
    val textHalo = if (selected) 0.dp else look.textHalo
    val iconHalo = if (selected) 0.dp else look.iconHalo
    CompositionLocalProvider(LocalRippleConfiguration provides layerPanelRipple(palette)) {
        Box(
            modifier.fillMaxHeight().selectable(selected = selected, role = Role.Tab, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            // Le fond epouse la case, comme l'onde dessinee par-dessus a l'appui.
            if (selected) Box(Modifier.matchParentSize().background(palette.activeFill).testTag(LayerManagerTags.ActiveTabFill))
            Column(
                Modifier.padding(horizontal = BottomItemPaddingH, vertical = 4.dp).testTag(indicatorTag),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                HaloIcon(icon, if (showLabel) null else label, Modifier.size(24.dp), tint = content, haloRadius = iconHalo)
                if (showLabel) {
                    HaloText(
                        label, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = content, haloRadius = textHalo,
                        modifier = Modifier.padding(top = 2.dp).testTag(labelTag),
                    )
                }
            }
        }
    }
}
