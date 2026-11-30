package com.tunturo.app.ui.routes

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import com.tunturo.app.data.FolderExpansionPrefs
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import com.tunturo.app.domain.model.RoutingProfile
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CenterFocusWeak
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import com.tunturo.app.R
import com.tunturo.app.data.db.FolderEntity
import com.tunturo.app.data.db.LayerEntity
import com.tunturo.app.data.db.SettingsEntity
import com.tunturo.app.domain.geo.Format
import com.tunturo.app.ui.components.ColorPickerDialog
import com.tunturo.app.ui.components.CompactOutlinedTextField
import com.tunturo.app.routing.GpxWriter
import com.tunturo.app.ui.settings.ProvideSettingsPalette
import com.tunturo.app.ui.settings.settingsPalette
import com.tunturo.app.ui.settings.ColumnScopeMarker
import com.tunturo.app.ui.settings.SettingsCard
import com.tunturo.app.ui.settings.SetRow
import com.tunturo.app.ui.settings.RowDivider
import com.tunturo.app.ui.settings.ValueText
import com.tunturo.app.ui.theme.Spacing
import com.tunturo.app.ui.theme.TunturoIcons
import com.tunturo.app.ui.theme.isDarkTheme
import com.tunturo.app.domain.model.LayerWays
import com.tunturo.app.routing.TraceMatch
import com.tunturo.app.ui.planner.DetailsRubrics
import com.tunturo.app.ui.planner.ElevationRubric
import com.tunturo.app.domain.model.ComputedTrack
import com.tunturo.app.ui.planner.PlannerViewer

/**
 * Le menu lateral : son contenu (DrawerContent), ses menus, ses fenetres de statistiques et ses boites.
 *
 * Refait le 2026-11-29 d'apres la maquette validee : l'arbre mis a plat est dans DrawerTree, ses lignes
 * dans DrawerRows, l'en-tete, la liste et la barre du bas dans DrawerList.
 */

/** Vibration plus marquée que le retour haptique système par défaut, pour le démarrage d'un drag. */
internal fun strongHaptic(context: Context) {
    val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION") context.getSystemService(Vibrator::class.java)
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        vibrator?.vibrate(VibrationEffect.createOneShot(50, 200))
    } else {
        @Suppress("DEPRECATION") vibrator?.vibrate(50)
    }
}

internal fun applyMove(vm: MainViewModel, kind: String, id: Long, target: Long?) {
    when (kind) { "folder" -> vm.moveFolder(id, target); "layer" -> vm.moveLayer(id, target) }
}

/**
 * Dossiers dont un import est en cours, et ceux dont l'import en est au calcul de l'altimetrie.
 *
 * Un porteur plutot que deux ensembles traverses cote a cote : l'arborescence les passe de dossier en
 * dossier sur toute sa profondeur, et le second aurait suivi le premier a chaque appel.
 */
class ImportSpinners(private val importing: Set<Long?>, private val elevating: Set<Long?>) {
    /** Null quand ce dossier n'attend rien ; sinon, vrai si ce qu'il attend est l'altimetrie. */
    fun state(folderId: Long?): Boolean? =
        if (folderId !in importing) null else folderId in elevating
}

/**
 * La discipline dont une couche porte l'icone : la sienne, sinon la discipline par defaut des reglages
 * ([defaultProfile]) - une couche importee avant que l'import ne la demande n'en a pas. Null pour une
 * couche de points seuls : sans trace, pas de discipline, elle garde son repere.
 */
internal fun layerDiscipline(layer: LayerEntity, defaultProfile: RoutingProfile): RoutingProfile? = when {
    !layer.hasLine -> null
    layer.routingProfile == null -> defaultProfile
    else -> RoutingProfile.of(layer.routingProfile)
}

/** La discipline par defaut des reglages, lue par les lignes de couche sans traverser tout l'arbre. */
internal val LocalDefaultDiscipline = staticCompositionLocalOf { RoutingProfile.HYBRID_BIKE }

/**
 * Ce que porte un dossier, en chiffres.
 *
 * Reprend la grammaire des reglages - carte blanche, une ligne par valeur, l'accent sur la valeur et non
 * sur son libelle : c'est le meme genre d'objet, une liste de couples nom/valeur qu'on parcourt de l'oeil.
 *
 * La duree ne s'affiche QUE si toutes les traces du dossier sont horodatees (cf. [FolderStats]) : un total
 * partiel serait plus petit que le temps reellement passe, sans que rien ne le dise.
 */
@Composable
internal fun FolderStatsDialog(
    folder: FolderEntity,
    folders: List<FolderEntity>,
    layers: List<LayerEntity>,
    imperial: Boolean,
    dark: Boolean,
    onDismiss: () -> Unit,
) {
    val stats = remember(folder, folders, layers) { folderStats(folder.id, folders, layers) }
    ProvideSettingsPalette(dark = dark) {
        val p = settingsPalette
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = p.screen,
            title = { Text(folder.name, color = p.label, maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
            text = {
                SettingsCard {
                    SetRow(stringResource(R.string.stats_layers)) { ValueText("${stats.layers}") }
                    RowDivider()
                    SetRow(stringResource(R.string.stats_tracks)) { ValueText("${stats.tracks}") }
                    if (stats.markers > 0) {
                        RowDivider()
                        SetRow(stringResource(R.string.stats_marker_layers)) { ValueText("${stats.markers}") }
                    }
                    // Les mesures n'ont de sens que s'il y a des traces : un dossier de marqueurs
                    // afficherait sinon trois zeros, qui se lisent comme une mesure ratee.
                    if (stats.tracks > 0) {
                        RowDivider()
                        SetRow(stringResource(R.string.chip_distance)) {
                            ValueText(Format.distance(stats.distance, imperial))
                        }
                        RowDivider()
                        SetRow(stringResource(R.string.info_name_ascent)) {
                            ValueText(Format.elevation(stats.ascent, imperial))
                        }
                        RowDivider()
                        SetRow(stringResource(R.string.info_name_descent)) {
                            ValueText(Format.elevation(stats.descent, imperial))
                        }
                        stats.movingTime?.let {
                            RowDivider()
                            SetRow(stringResource(R.string.info_name_duration)) { ValueText(Format.duration(it)) }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close), color = p.accent) }
            },
        )
    }
}

/**
 * Les chiffres d'une trace : sa longueur, ses deniveles, sa duree si le fichier porte des heures, et le
 * jour ou on l'a parcourue.
 *
 * Meme grammaire que celle d'un dossier (cf. [FolderStatsDialog]). La longueur et les deniveles viennent de
 * la ligne en base ; la DATE, elle, n'y est pas - la couche ne retient que l'instant de son import, qui ne
 * dit rien de la sortie. Elle se lit sur le premier point horodate de la trace, a l'ouverture de la
 * fenetre : un fichier a relire, le temps d'un tour de roue.
 *
 * Une trace sans horodatage - dessinee, ou calculee par le planificateur - le dit, plutot que de montrer
 * la date d'import comme si c'etait celle du parcours.
 *
 * Sous les chiffres, les rubriques "Surfaces" et "Types de voies", rendues comme les "Details" d'un
 * itineraire calcule (cf. DetailsRubrics). Une trace importee ne dit pas sur quelles voies elle passe : il
 * faut la recaler sur le reseau (cf. TraceMatch), ce qui se fait a la premiere ouverture et se garde avec
 * la couche. Un appui sur une rubrique ferme la fenetre et ouvre son VIEWER sur la carte ([onOpenViewer]).
 */
@Composable
internal fun LayerStatsDialog(
    layer: LayerEntity,
    imperial: Boolean,
    dark: Boolean,
    loadStart: suspend (LayerEntity) -> Long?,
    loadWays: suspend (LayerEntity) -> LayerWays?,
    analyzeWays: suspend (LayerEntity) -> TraceMatch.LayerOutcome,
    /** Le profil de chaque ligne de la couche (cf. MainViewModel.layerProfiles). */
    loadProfiles: suspend (LayerEntity) -> List<ComputedTrack>,
    settings: SettingsEntity,
    /** Un VIEWER a ouvrir : les voies si on les a, le VIEWER, et la categorie ou le point du profil a designer. */
    onOpenViewer: (LayerWays?, PlannerViewer, Any?) -> Unit,
    onDismiss: () -> Unit,
) {
    // Trois etats : en lecture, lue (une date), lue sans rien trouver.
    var lu by remember(layer.id) { mutableStateOf(false) }
    var debut by remember(layer.id) { mutableStateOf<Long?>(null) }
    LaunchedEffect(layer.id) {
        debut = if (layer.hasTime) runCatching { loadStart(layer) }.getOrNull() else null
        lu = true
    }
    // Les voies : lues du disque, sinon retrouvees. [essai] relance le recalage apres un echec.
    var voies by remember(layer.id) { mutableStateOf<WaysLoad>(WaysLoad.Loading) }
    var essai by remember(layer.id) { mutableIntStateOf(0) }
    LaunchedEffect(layer.id, essai) {
        if (essai == 0) {
            val gardees = runCatching { loadWays(layer) }.getOrNull()
            if (gardees != null) { voies = WaysLoad.Done(gardees); return@LaunchedEffect }
        }
        voies = WaysLoad.Analyzing
        voies = when (val issue = runCatching { analyzeWays(layer) }.getOrNull()) {
            is TraceMatch.LayerOutcome.Done -> WaysLoad.Done(issue.ways)
            TraceMatch.LayerOutcome.NoMatch -> WaysLoad.NoMatch
            TraceMatch.LayerOutcome.Unreachable, null -> WaysLoad.Unreachable
        }
    }
    // Le profil de la ligne la plus longue, pour la rubrique "Elevation" : sans altitudes, pas de rubrique.
    var profil by remember(layer.id) { mutableStateOf<ComputedTrack?>(null) }
    LaunchedEffect(layer.id) {
        profil = runCatching { profileTrackOf(loadProfiles(layer)) }.getOrNull()
            ?.takeIf { it.hasZ && it.samples.size >= 2 }
    }
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    ProvideSettingsPalette(dark = dark) {
        val p = settingsPalette
        /*
         * Une fenetre dessinee ici et non un AlertDialog : celui-ci reserve sous son contenu une bande de
         * boutons haute de pres de 80 dp, pour le seul "Fermer". Les voies ont besoin de cette hauteur.
         */
        @OptIn(ExperimentalMaterial3Api::class)
        BasicAlertDialog(onDismissRequest = onDismiss) {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = p.screen) {
                Column(Modifier.padding(start = Spacing.xl, end = Spacing.xl, top = Spacing.xl, bottom = Spacing.xs)) {
                    Text(layer.name, style = MaterialTheme.typography.headlineSmall, color = p.label, maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = Spacing.l))
                    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).testTag("layer_stats")) {
                        SettingsCard {
                            SetRow(stringResource(R.string.chip_distance)) {
                                ValueText(Format.distance(layer.distance, imperial))
                            }
                            RowDivider()
                            // Les deux deniveles sur une ligne, sous leurs noms courts : ils se lisent ensemble.
                            StatPair(
                                stringResource(R.string.chip_ascent), Format.elevation(layer.ascent, imperial),
                                stringResource(R.string.chip_descent), Format.elevation(layer.descent, imperial),
                            )
                            RowDivider()
                            val d = debut
                            val date: @Composable () -> Unit = {
                                when {
                                    !lu -> androidx.compose.material3.CircularProgressIndicator(
                                        Modifier.size(14.dp), strokeWidth = 2.dp)
                                    // Le mois abrege : la date partage sa ligne avec la duree.
                                    d != null -> ValueText(
                                        java.time.Instant.ofEpochMilli(d).atZone(java.time.ZoneId.systemDefault())
                                            .format(java.time.format.DateTimeFormatter
                                                .ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).withLocale(locale)))
                                    else -> ValueText(stringResource(R.string.stats_date_unknown))
                                }
                            }
                            // La duree, seulement si le fichier porte des heures : sans elles, il n'y a rien a
                            // mesurer, et une case vide se lirait comme une sortie de zero minute. Elle
                            // partage alors sa ligne avec la date.
                            val duree = layer.movingTime?.takeIf { layer.hasTime }
                            if (duree != null) {
                                StatPair(stringResource(R.string.chip_duration), { ValueText(Format.duration(duree)) },
                                    stringResource(R.string.stats_date), date)
                            } else {
                                SetRow(stringResource(R.string.stats_date)) { date() }
                            }
                        }
                        LayerWaysSection(voies, imperial, onRetry = { essai++ }, onOpenViewer = onOpenViewer,
                            elevation = profil?.let { t ->
                                {
                                    ElevationRubric(
                                        track = t, settings = settings, slope = layer.slopeColored,
                                        lineColor = runCatching { Color(layer.color.toColorInt()) }
                                            .getOrDefault(MaterialTheme.colorScheme.primary),
                                        onOpen = { x ->
                                            onOpenViewer((voies as? WaysLoad.Done)?.ways, PlannerViewer.PROFILE, x)
                                        },
                                    )
                                }
                            })
                    }
                    TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                        Text(stringResource(R.string.action_close), color = p.accent)
                    }
                }
            }
        }
    }
}

/**
 * Deux mesures sur une ligne de carte, separees d'un filet vertical : chacune son libelle court a gauche,
 * sa valeur a droite. La valeur ne se coupe jamais ; c'est le libelle qui cede, s'il le faut.
 */
@Composable
private fun ColumnScopeMarker.StatPair(
    leftLabel: String, left: @Composable () -> Unit, rightLabel: String, right: @Composable () -> Unit,
) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        StatCell(leftLabel, Modifier.weight(1f), left)
        Box(Modifier.fillMaxHeight().width(1.dp).background(settingsPalette.divider))
        StatCell(rightLabel, Modifier.weight(1f), right)
    }
}

@Composable
private fun ColumnScopeMarker.StatPair(leftLabel: String, left: String, rightLabel: String, right: String) =
    StatPair(leftLabel, { ValueText(left) }, rightLabel, { ValueText(right) })

@Composable
private fun StatCell(label: String, modifier: Modifier, value: @Composable () -> Unit) {
    Row(
        modifier.defaultMinSize(minHeight = 52.dp).padding(horizontal = Spacing.l, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = settingsPalette.label, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        value()
    }
}

/** Ou en sont les voies d'une couche dans la fenetre des statistiques. */
sealed interface WaysLoad {
    data object Loading : WaysLoad
    data object Analyzing : WaysLoad
    data class Done(val ways: LayerWays) : WaysLoad
    data object NoMatch : WaysLoad
    data object Unreachable : WaysLoad
}

/**
 * Les surfaces et les types de voies d'une couche, sous ses chiffres : les rubriques d'un itineraire, sur
 * une carte a part. Pendant le recalage, un indicateur et ce qu'il fait ; en cas d'echec, pourquoi - et de
 * quoi reessayer quand c'est le reseau.
 */
@Composable
private fun LayerWaysSection(
    load: WaysLoad,
    imperial: Boolean,
    onRetry: () -> Unit,
    onOpenViewer: (LayerWays?, PlannerViewer, Any?) -> Unit,
    /** La rubrique "Elevation", au-dessus des voies ; null quand la trace n'a pas d'altitudes. */
    elevation: (@Composable () -> Unit)? = null,
) {
    val p = settingsPalette
    Spacer(Modifier.height(Spacing.m))
    SettingsCard {
        Column(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m).testTag("layer_ways")) {
            if (elevation != null) CompositionLocalProvider(LocalContentColor provides p.label) {
                elevation()
                Spacer(Modifier.height(Spacing.s))
            }
            when (load) {
                WaysLoad.Loading -> Unit
                WaysLoad.Analyzing -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.m),
                ) {
                    androidx.compose.material3.CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(stringResource(R.string.stats_ways_analyzing), color = p.subtle,
                        style = MaterialTheme.typography.bodyMedium)
                }
                WaysLoad.NoMatch -> Text(stringResource(R.string.stats_ways_no_match), color = p.subtle,
                    style = MaterialTheme.typography.bodyMedium)
                WaysLoad.Unreachable -> Column {
                    Text(stringResource(R.string.stats_ways_unreachable), color = p.subtle,
                        style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = onRetry, modifier = Modifier.testTag("layer_ways_retry")) {
                        Text(stringResource(R.string.planner_retry), color = p.accent)
                    }
                }
                is WaysLoad.Done -> CompositionLocalProvider(LocalContentColor provides p.label) {
                    val w = load.ways
                    DetailsRubrics(w.all, imperial, onOpen = { v, initial -> onOpenViewer(w, v, initial) })
                    // Ce que le recalage n'a pas pu dire, dit plutot que fondu dans les parts.
                    if (w.offNetworkMeters >= 50.0) {
                        Text(stringResource(R.string.stats_ways_off_network, Format.shortDistance(w.offNetworkMeters, imperial)),
                            style = MaterialTheme.typography.bodySmall, color = p.subtle,
                            modifier = Modifier.padding(top = Spacing.s))
                    }
                    if (!w.osmTags) {
                        Text(stringResource(R.string.stats_ways_coarse), style = MaterialTheme.typography.bodySmall,
                            color = p.subtle, modifier = Modifier.padding(top = Spacing.xs))
                    }
                }
            }
        }
    }
}

/** 3 points : menu contextuel (appui simple). */
@Composable
internal fun RowMenu(
    onRename: () -> Unit, onMove: (() -> Unit)?, onNewSub: (() -> Unit)?, onDelete: () -> Unit, onZoom: () -> Unit,
    // Propre au dossier, et seulement s'il porte des couches : une couche a deja sa pastille de couleur
    // dans sa ligne, et un dossier vide n'a rien a colorer - l'entree disparait plutot que de ne rien faire.
    onColor: (() -> Unit)? = null,
    layer: LayerEntity? = null, layerActions: LayerActions? = null,
    // Le total de ce que le dossier contient, sous-dossiers compris. Pour une couche, ses propres chiffres
    // passent par [layerActions].
    onStats: (() -> Unit)? = null,
    // Propre au dossier, et seulement s'il porte au moins une couche : un dossier vide n'a rien a exporter.
    onExportLayers: (() -> Unit)? = null,
    // Propres au dossier, et seulement s'il porte au moins une couche : tout montrer ou tout cacher d'un
    // coup, la ou l'interrupteur ne fait que basculer.
    onShowAll: (() -> Unit)? = null,
    onHideAll: (() -> Unit)? = null,
    buttonTestTag: String? = null,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        RowMenuButton(onClick = { open = true }, testTag = buttonTestTag)
        // Ancre au bouton, en pop-up, et pas plus etroit que 200 dp : les libelles ne se coupent pas.
        DropdownMenu(
            expanded = open, onDismissRequest = { open = false },
            modifier = Modifier.widthIn(min = 200.dp),
            shape = MaterialTheme.shapes.medium, containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            // Un dossier cadre TOUTES ses couches, pas une : le libelle le dit au pluriel.
            MenuEntry(Icons.Outlined.CenterFocusWeak,
                stringResource(if (onNewSub != null) R.string.action_zoom_to_layers else R.string.action_zoom_to_layer)) {
                open = false; onZoom()
            }
            if (onShowAll != null) {
                MenuEntry(Icons.Outlined.Visibility, stringResource(R.string.action_show_all)) { open = false; onShowAll() }
            }
            if (onHideAll != null) {
                MenuEntry(Icons.Outlined.VisibilityOff, stringResource(R.string.action_hide_all)) { open = false; onHideAll() }
            }
            if (onStats != null) {
                MenuEntry(Icons.Outlined.BarChart, stringResource(R.string.action_folder_stats)) { open = false; onStats() }
            }
            if (onExportLayers != null) {
                MenuEntry(Icons.Outlined.FileUpload, stringResource(R.string.action_export_folder_layers),
                    modifier = Modifier.testTag("menu_export_layers")) { open = false; onExportLayers() }
            }
            // Une couche de marqueurs n'a ni longueur ni denivele : l'entree n'y apparait pas, plutot que
            // d'ouvrir une fenetre de zeros.
            if (layer != null && layerActions != null && layer.hasLine) {
                MenuEntry(Icons.Outlined.BarChart, stringResource(R.string.action_folder_stats)) {
                    open = false; layerActions.onStats(layer)
                }
                // La carte le long de la trace, pour le hors-ligne : ici, sur la trace elle-meme, plutot que
                // dans un parcours qui demandait d'abord ce qu'on telecharge, puis quelle trace.
                layerActions.onDownloadMap?.let { telecharger ->
                    MenuEntry(Icons.Outlined.CloudDownload, stringResource(R.string.action_download_map)) {
                        open = false; telecharger(layer)
                    }
                }
                // Le meme couloir, pour la montre Garmin : le telephone le sert, la montre le recoit.
                layerActions.onSendToWatch?.let { sendToWatch ->
                    MenuEntry(Icons.Outlined.Watch, stringResource(R.string.action_send_to_watch),
                        modifier = Modifier.testTag("menu_send_to_watch")) {
                        open = false; sendToWatch(layer)
                    }
                }
                // Colorier le trait selon la pente, puis lui rendre sa couleur : une entree qui dit ce
                // qu'elle fera, selon l'etat. Sans altitude, pas de pente, et pas d'entree.
                if (layer.hasZ) {
                    MenuEntry(
                        Icons.Outlined.Landscape,
                        stringResource(if (layer.slopeColored) R.string.action_restore_color else R.string.action_color_by_slope),
                        modifier = Modifier.testTag("menu_slope_colored"),
                    ) { open = false; layerActions.onSlopeColored(layer, !layer.slopeColored) }
                }
            }
            if (onColor != null) {
                MenuEntry(Icons.Outlined.Palette, stringResource(R.string.action_color_layers)) { open = false; onColor() }
            }
            MenuEntry(Icons.Outlined.Edit, stringResource(R.string.action_rename)) { open = false; onRename() }
            if (onMove != null) {
                MenuEntry(Icons.AutoMirrored.Outlined.DriveFileMove, stringResource(R.string.action_move)) { open = false; onMove() }
            }
            if (onNewSub != null) {
                MenuEntry(Icons.Outlined.CreateNewFolder, stringResource(R.string.action_new_subfolder)) {
                    open = false; onNewSub()
                }
            }
            // Les SORTIES d'une couche seulement. Les retouches, elles, ont quitte ce menu pour la barre
            // d'outils de la carte : elles agissent sur un segment, parfois sur deux, et designer un
            // segment se fait du doigt sur la carte - pas dans le menu d'une ligne d'arborescence.
            if (layer != null && layerActions != null) {
                MenuEntry(Icons.Outlined.FileUpload, stringResource(R.string.action_export_layer)) {
                    open = false; layerActions.onExport(layer)
                }
                MenuEntry(Icons.Outlined.Share, stringResource(R.string.action_share)) {
                    open = false; layerActions.onShare(layer)
                }
            }
            // Le seul geste qui detruit : a part, sous un filet, et en rouge.
            HorizontalDivider(Modifier.padding(horizontal = 6.dp, vertical = Spacing.xs),
                color = MaterialTheme.colorScheme.outlineVariant)
            MenuEntry(TunturoIcons.Trash, stringResource(R.string.action_delete),
                color = MaterialTheme.colorScheme.error) { open = false; onDelete() }
        }
    }
}

/** Une entree de menu : son icone, son libelle, et la meme couleur pour les deux. */
@Composable
internal fun MenuEntry(
    icon: ImageVector, text: String, modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface, onClick: () -> Unit,
) {
    val iconColor = if (color == MaterialTheme.colorScheme.onSurface) MaterialTheme.colorScheme.onSurfaceVariant else color
    DropdownMenuItem(
        text = { Text(text, style = MaterialTheme.typography.bodyMedium) },
        leadingIcon = { Icon(icon, null, Modifier.size(20.dp)) },
        onClick = onClick,
        colors = MenuDefaults.itemColors(textColor = color, leadingIconColor = iconColor),
        modifier = modifier,
    )
}

/**
 * Ce qu'on peut faire d'une couche depuis son menu, au-dela de ce qu'un dossier sait faire aussi.
 *
 * Un porteur plutot que cinq lambdas passees de main en main : l'arborescence les traverse sur toute sa
 * profondeur, et chacune aurait suivi les autres a chaque appel. Toutes visent la couche entiere, d'ou le
 * parametre commun - la ligne qui les declenche sait laquelle, pas ce qu'il faut en faire.
 */
class LayerActions(
    val onExport: (LayerEntity) -> Unit,
    val onShare: (LayerEntity) -> Unit,
    val onStats: (LayerEntity) -> Unit = {},
    /** Telecharger la carte le long de la trace ; null si le fond affiche ne s'y prete pas. */
    val onDownloadMap: ((LayerEntity) -> Unit)? = null,
    /** Envoyer le couloir de la trace a la montre Garmin ; null pour ne pas proposer l'entree. */
    val onSendToWatch: ((LayerEntity) -> Unit)? = null,
    /** Colorier le trait selon la pente (vrai), ou lui rendre la couleur de la couche (faux). */
    val onSlopeColored: (LayerEntity, Boolean) -> Unit = { _, _ -> },
    /** Exporter les traces d'un dossier, sous-dossiers compris, en archive ZIP. */
    val onExportFolder: (FolderEntity) -> Unit = {},
)

/** Les couches que porte un dossier, sous-dossiers compris : ce sur quoi portent ses actions (oeil,
 *  couleur, cadrage). Cote base, cf. MainViewModel.descendantFolderIds. */
internal fun layersUnder(folderId: Long, folders: List<FolderEntity>, layers: List<LayerEntity>): List<LayerEntity> {
    val ids = HashSet<Long>(); val stack = ArrayDeque<Long>(); stack.add(folderId)
    while (stack.isNotEmpty()) { val f = stack.removeLast(); if (ids.add(f)) folders.filter { it.parentId == f }.forEach { stack.add(it.id) } }
    return layers.filter { it.folderId in ids }
}

internal fun folderBbox(folderId: Long, folders: List<FolderEntity>, layers: List<LayerEntity>): DoubleArray? {
    val ls = layersUnder(folderId, folders, layers)
    val w = ls.map { it.west }.filter { it != 0.0 }.minOrNull() ?: return null
    val s = ls.map { it.south }.filter { it != 0.0 }.minOrNull() ?: return null
    val e = ls.map { it.east }.filter { it != 0.0 }.maxOrNull() ?: return null
    val n = ls.map { it.north }.filter { it != 0.0 }.maxOrNull() ?: return null
    return doubleArrayOf(w, s, e, n)
}

@Composable
internal fun DrawerContent(
    folders: List<FolderEntity>, layers: List<LayerEntity>, settings: SettingsEntity,
    vm: MainViewModel,
    // Le tiroir reste COMPOSE une fois referme : sans ce drapeau, son contenu n'a aucun moyen de savoir
    // qu'il a disparu de l'ecran, et garde l'etat dans lequel on l'a laisse.
    open: Boolean,
    onSettings: () -> Unit, onClose: () -> Unit, onImport: () -> Unit,
    /** "Telecharger la carte" le long d'une trace, depuis son menu ; null quand le fond affiche ne se
     *  telecharge pas (cf. offlineDownloadAvailable) - l'entree n'apparait pas. */
    onDownloadMap: ((LayerEntity) -> Unit)?,
    onZoom: (String, Long) -> Unit,
    // Un geste du tiroir n'a rien produit : l'ecran le dit. Un rappel etroit plutot que le porteur des
    // boites, dont le tiroir n'a aucune raison de lire le reste (cf. MainDialogState.failure).
    onFailure: (Int) -> Unit,
    /** Une rubrique touchee dans les statistiques d'une couche - elevation ou voies : son VIEWER, sur la carte. */
    onWaysViewer: (LayerEntity, LayerWays?, PlannerViewer, Any?) -> Unit = { _, _, _, _ -> },
    /** "Envoyer a la montre" depuis le menu d'une trace. */
    onSendToWatch: ((LayerEntity) -> Unit)? = null,
) {
    var renameTarget by remember { mutableStateOf<Pair<String, Long>?>(null) }
    var renameValue by remember { mutableStateOf("") }
    var moveTarget by remember { mutableStateOf<Pair<String, Long>?>(null) }

    val openRename: (String, Long, String) -> Unit = { k, id, n -> renameTarget = k to id; renameValue = n }
    val openMove: (String, Long) -> Unit = { k, id -> moveTarget = k to id }

    var newFolderDialog by remember { mutableStateOf(false) }
    var newFolderParent by remember { mutableStateOf<Long?>(null) }
    var newFolderName by remember { mutableStateOf("") }
    val defaultFolderName = stringResource(R.string.label_new_folder)
    val openNewFolder: (Long?) -> Unit = { parentId -> newFolderParent = parentId; newFolderName = ""; newFolderDialog = true }

    // Dossiers avec un import en cours (null = racine) : spinner ; et confirmation de suppression de dossier.
    val importing by vm.importing.collectAsState()
    val elevating by vm.elevating.collectAsState()
    val importingIds = ImportSpinners(importing.keys, elevating.keys)
    var deleteFolderTarget by remember { mutableStateOf<FolderEntity?>(null) }
    var statsTarget by remember { mutableStateOf<FolderEntity?>(null) }

    // ---------- sorties d'une couche : enregistrer un GPX, ou l'envoyer ailleurs ----------
    // Le selecteur de fichier est UNIQUE et vit ici, non dans chaque ligne de l'arborescence : une couche
    // par ligne en ouvrirait autant, pour un geste qui ne concerne jamais qu'une couche a la fois. La
    // couche visee attend donc son tour dans un etat, que le retour du selecteur relit.
    val drawerCtx = LocalContext.current
    var gpxPending by remember { mutableStateOf<ByteArray?>(null) }
    val gpxExporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val bytes = gpxPending
        gpxPending = null
        // Renoncer au selecteur n'est pas un echec ; ne rien ecrire en est un, et il se dit.
        if (uri == null) return@rememberLauncherForActivityResult
        val ecrit = bytes != null && runCatching {
            drawerCtx.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } != null
        }.getOrDefault(false)
        if (!ecrit) onFailure(R.string.error_file_not_written)
    }
    // L'export se fait en DEUX temps : on choisit d'abord le format, on nomme le fichier ensuite. Les deux
    // formats ne portent pas la meme chose (cf. ExportFormatDialog), et ce choix ne se devine pas depuis le
    // selecteur de fichier du systeme, qui ne montre qu'un nom et un dossier.
    // Hors mode expert, le format ne se demande pas : GPX, celui que tout lecteur de trace sait ouvrir.
    var exportTarget by remember { mutableStateOf<LayerEntity?>(null) }
    val exportLayer: (LayerEntity, Boolean) -> Unit = { layer, geoJson ->
        val extension = if (geoJson) "geojson" else "gpx"
        val ready: (ByteArray) -> Unit = { bytes ->
            gpxPending = bytes
            gpxExporter.launch(GpxWriter.fileName(layer.name, extension))
        }
        if (geoJson) vm.layerGeoJson(layer, ready) else vm.layerGpx(layer, ready)
    }
    val onExportLayer: (LayerEntity) -> Unit = { layer ->
        if (settings.expertMode) exportTarget = layer else exportLayer(layer, false)
    }
    // Les traces d'un dossier : une archive ZIP, ecrite directement dans le fichier choisi plutot que
    // montee en memoire. Meme logique de format que pour une couche.
    var folderZipPending by remember { mutableStateOf<Pair<FolderEntity, Boolean>?>(null) }
    var folderExportTarget by remember { mutableStateOf<FolderEntity?>(null) }
    val folderZipExporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val pending = folderZipPending
        folderZipPending = null
        if (uri == null || pending == null) return@rememberLauncherForActivityResult
        val out = runCatching { drawerCtx.contentResolver.openOutputStream(uri) }.getOrNull()
        if (out == null) { onFailure(R.string.error_file_not_written); return@rememberLauncherForActivityResult }
        vm.exportFolderZip(pending.first, pending.second, out) { ok -> if (!ok) onFailure(R.string.error_file_not_written) }
    }
    val exportFolder: (FolderEntity, Boolean) -> Unit = { folder, geoJson ->
        folderZipPending = folder to geoJson
        folderZipExporter.launch(GpxWriter.fileName(folder.name, "zip"))
    }
    val onExportFolder: (FolderEntity) -> Unit = { folder ->
        if (settings.expertMode) folderExportTarget = folder else exportFolder(folder, false)
    }
    val shareLabel = stringResource(R.string.action_share)
    val onShareLayer: (LayerEntity) -> Unit = { layer ->
        vm.shareLayerGpx(layer) { uri ->
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "application/gpx+xml"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, layer.name)
                // Le droit de lecture est accorde a l'application QUI RECOIT, et pour cette URI seulement :
                // sans ce drapeau, elle obtient une adresse qu'elle n'a pas le droit d'ouvrir.
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            // Aucune application capable de recevoir un GPX : le selecteur ne s'ouvre pas, et sans ce
            // message le partage serait un bouton qui ne fait rien.
            runCatching { drawerCtx.startActivity(Intent.createChooser(send, shareLabel)) }
                .onFailure { onFailure(R.string.error_no_app_share) }
        }
    }
    var layerStatsTarget by remember { mutableStateOf<LayerEntity?>(null) }
    val layerActions = LayerActions(onExport = onExportLayer, onShare = onShareLayer, onExportFolder = onExportFolder,
        onStats = { layerStatsTarget = it }, onDownloadMap = onDownloadMap, onSendToWatch = onSendToWatch,
        onSlopeColored = { l, on -> vm.setLayerSlopeColored(l, on) })
    var searchQuery by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    val searchFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    // Refermer le champ efface la recherche : la garder filtrerait la liste sans que rien a l'ecran ne dise
    // pourquoi elle est incomplete.
    val closeSearch: () -> Unit = { searchOpen = false; searchQuery = ""; focusManager.clearFocus() }
    // Tiroir referme : la recherche se referme avec lui. On rouvre le menu pour consulter l'arborescence,
    // pas pour retrouver un filtre pose la fois d'avant.
    LaunchedEffect(open) { if (!open && searchOpen) closeSearch() }

    // L'etat d'ouverture des dossiers : lu une fois des preferences, ecrit a chaque bascule.
    val appContext = drawerCtx.applicationContext
    var collapsedFolders by remember { mutableStateOf(FolderExpansionPrefs.collapsedFolderIds(appContext)) }
    val setExpanded: (Long, Boolean) -> Unit = { folderId, expanded ->
        collapsedFolders = if (expanded) collapsedFolders - folderId else collapsedFolders + folderId
        FolderExpansionPrefs.setExpanded(appContext, folderId, expanded)
    }
    var colorTarget by remember { mutableStateOf<LayerEntity?>(null) }
    var folderColorTarget by remember { mutableStateOf<FolderEntity?>(null) }
    var deleteLayerTarget by remember { mutableStateOf<LayerEntity?>(null) }

    val dragState = remember { DrawerDragState() }
    val listState = rememberLazyListState()
    val tree = remember(folders, layers) { DrawerTree(folders, layers) }
    val query = searchQuery.trim()
    val draggedFolderId = dragState.draggedFolderId
    val items = remember(tree, collapsedFolders, importing, elevating, query, draggedFolderId) {
        if (query.isNotEmpty()) tree.search(query)
        else tree.flatten(
            isExpanded = { it !in collapsedFolders },
            importState = importingIds::state,
            collapsedFolderId = draggedFolderId,
        )
    }
    val currentOnZoom by rememberUpdatedState(onZoom)
    val callbacks = remember(vm) {
        DrawerListCallbacks(
            onToggleFolder = { folderId -> setExpanded(folderId, folderId in collapsedFolders) },
            onExpandFolder = { folderId -> if (folderId in collapsedFolders) setExpanded(folderId, true) },
            onFolderVisible = { folderId, visible -> vm.setFolderVisible(folderId, visible) },
            onLayerVisible = { layer, visible -> vm.setLayerVisible(layer, visible) },
            // Toucher un itineraire cadre la carte dessus, sans le selectionner (decision de Luc, 2026-11-29).
            onZoomLayer = { layer ->
                focusManager.clearFocus()
                currentOnZoom(DrawerItem.KIND_LAYER, layer.id)
            },
            onLayerColor = { colorTarget = it },
            onMove = { kind, id -> moveTarget = kind to id },
            onDrop = { kind, id, targetKind, targetId, position -> vm.reorderDrop(kind, id, targetKind, targetId, position) },
        )
    }
    val folderMenu: @Composable (DrawerItem.Folder) -> Unit = { item ->
        val folder = item.folder
        val hasLayers = item.layerCount > 0
        RowMenu(
            onRename = { openRename(DrawerItem.KIND_FOLDER, folder.id, folder.name) },
            onMove = { openMove(DrawerItem.KIND_FOLDER, folder.id) },
            onNewSub = { openNewFolder(folder.id) },
            onDelete = { deleteFolderTarget = folder },
            onZoom = { onZoom(DrawerItem.KIND_FOLDER, folder.id) },
            onColor = if (hasLayers) ({ folderColorTarget = folder }) else null,
            onStats = { statsTarget = folder },
            onExportLayers = if (hasLayers) ({ layerActions.onExportFolder(folder) }) else null,
            onShowAll = if (hasLayers) ({ vm.setFolderVisible(folder.id, true) }) else null,
            onHideAll = if (hasLayers) ({ vm.setFolderVisible(folder.id, false) }) else null,
            buttonTestTag = "folder_menu_${folder.id}",
        )
    }
    // "Deplacer vers..." est de retour dans le menu d'un itineraire : c'est la seule facon de le ranger
    // sans glisser-deposer, que TalkBack ne permet pas (decision de Luc, 2026-11-29). Pas d'entree de
    // couleur : elle se change en touchant le symbole de la ligne.
    val layerMenu: @Composable (LayerEntity) -> Unit = { layer ->
        RowMenu(
            onRename = { openRename(DrawerItem.KIND_LAYER, layer.id, layer.name) },
            onMove = { openMove(DrawerItem.KIND_LAYER, layer.id) },
            onNewSub = null,
            onDelete = { deleteLayerTarget = layer },
            onZoom = { onZoom(DrawerItem.KIND_LAYER, layer.id) },
            layer = layer, layerActions = layerActions,
            buttonTestTag = "layer_menu_${layer.id}",
        )
    }

    CompositionLocalProvider(
        LocalDefaultDiscipline provides RoutingProfile.of(settings.routingProfile),
        LocalDrawerTrackInfos provides settings.drawerTrackInfos,
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            DrawerHeader(
                searchOpen = searchOpen,
                onSearch = { if (searchOpen) closeSearch() else searchOpen = true },
                onClose = onClose,
            )
            // Recherche : elle remplace l'arbre par la liste a plat de ce qu'elle trouve, plutot que de
            // deplier les dossiers autour des resultats. Un itineraire trouve est un itineraire qu'on veut
            // voir MAINTENANT - c'est pour ne pas avoir a parcourir son rangement qu'on a tape son nom.
            if (searchOpen) {
                // Le focus est pris A L'OUVERTURE, et la seule : demande a chaque recomposition, le champ
                // reprendrait le clavier des qu'on le lache.
                LaunchedEffect(Unit) { runCatching { searchFocus.requestFocus() } }
                DrawerSearchField(searchQuery, searchFocus, onQuery = { searchQuery = it }, onClose = closeSearch)
            }
            /*
             * Un toucher dans la liste rend le focus au tiroir, donc referme le clavier.
             *
             * Sur la passe INITIALE et sans consommer l'evenement : la ligne touchee le recoit ensuite
             * normalement. Un simple clickable englobant, lui, aurait vole les appuis des lignes.
             */
            DrawerLibraryList(
                tree = tree, items = items, searchQuery = query,
                imperial = settings.units == "imperial", listState = listState, dragState = dragState,
                callbacks = callbacks, folderMenu = folderMenu, layerMenu = layerMenu,
                modifier = Modifier.weight(1f).fillMaxWidth()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.type == PointerEventType.Press) focusManager.clearFocus()
                            }
                        }
                    },
            )
            DrawerActionBar(onImport = onImport, onNewFolder = { openNewFolder(null) }, onSettings = onSettings)
        }
    }

    colorTarget?.let { layer ->
        ColorPickerDialog(layer.color, onPick = { vm.setLayerColor(layer, it); colorTarget = null },
            onDismiss = { colorTarget = null })
    }

    // Coche posee sur la couleur commune aux couches du dossier, s'il y en a une : autrement elles sont de
    // plusieurs couleurs, et en designer une comme "celle du dossier" serait faux.
    folderColorTarget?.let { folder ->
        val contents = layersUnder(folder.id, folders, layers)
        ColorPickerDialog(
            current = contents.map { it.color }.distinct().singleOrNull() ?: "",
            onPick = { vm.setFolderColor(folder.id, it); folderColorTarget = null },
            onDismiss = { folderColorTarget = null },
        )
    }

    deleteLayerTarget?.let { layer ->
        AlertDialog(
            onDismissRequest = { deleteLayerTarget = null },
            title = { Text(stringResource(R.string.dialog_delete_layer_title)) },
            text = { Text(stringResource(R.string.dialog_delete_layer_text, layer.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteLayer(layer)
                        deleteLayerTarget = null
                    },
                    modifier = Modifier.testTag("delete_layer_confirm"),
                ) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleteLayerTarget = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }

    exportTarget?.let { layer ->
        ExportFormatDialog(
            dark = isDarkTheme(settings.theme),
            onDismiss = { exportTarget = null },
            onPick = { geoJson -> exportTarget = null; exportLayer(layer, geoJson) },
        )
    }

    folderExportTarget?.let { folder ->
        ExportFormatDialog(
            dark = isDarkTheme(settings.theme),
            title = R.string.action_export_folder_layers,
            onDismiss = { folderExportTarget = null },
            onPick = { geoJson -> folderExportTarget = null; exportFolder(folder, geoJson) },
        )
    }

    layerStatsTarget?.let { l ->
        LayerStatsDialog(
            layer = l, imperial = settings.units == "imperial", dark = isDarkTheme(settings.theme),
            loadStart = { vm.trackStartTime(it) },
            loadWays = { vm.layerWays(it) },
            analyzeWays = { vm.analyzeLayerWays(it) },
            loadProfiles = { vm.layerProfiles(it) },
            settings = settings,
            onOpenViewer = { w, v, initial -> layerStatsTarget = null; onWaysViewer(l, w, v, initial) },
            onDismiss = { layerStatsTarget = null },
        )
    }

    statsTarget?.let { f ->
        FolderStatsDialog(
            folder = f, folders = folders, layers = layers,
            imperial = settings.units == "imperial", dark = isDarkTheme(settings.theme),
            onDismiss = { statsTarget = null },
        )
    }

    deleteFolderTarget?.let { f ->
        AlertDialog(
            onDismissRequest = { deleteFolderTarget = null },
            title = { Text(stringResource(R.string.dialog_delete_folder_title)) },
            text = { Text(stringResource(R.string.dialog_delete_folder_text)) },
            // "Oui" (confirmButton, à droite) supprime aussi le contenu ; "Non" (à gauche) le remonte au parent.
            confirmButton = { TextButton(onClick = { vm.deleteFolder(f, deleteContents = true); deleteFolderTarget = null }) { Text(stringResource(R.string.action_yes)) } },
            dismissButton = { TextButton(onClick = { vm.deleteFolder(f, deleteContents = false); deleteFolderTarget = null }) { Text(stringResource(R.string.action_no)) } },
        )
    }

    if (newFolderDialog) {
        val focus = remember { FocusRequester() }
        AlertDialog(
            onDismissRequest = { newFolderDialog = false },
            title = { Text(stringResource(R.string.label_new_folder)) },
            text = {
                CompactOutlinedTextField(newFolderName, { newFolderName = it }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus))
                // Le focus se demande DANS la boite, une fois son champ compose : demande depuis l'ecran,
                // il partait avant que la fenetre de la boite n'existe, et le FocusRequester sans noeud
                // levait - l'application se fermait. Sous garde malgre tout : un focus refuse ne coute
                // que le clavier, qu'un toucher sur le champ fait venir.
                LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
            },
            confirmButton = {
                TextButton(onClick = {
                    val n = newFolderName.ifBlank { defaultFolderName }
                    newFolderDialog = false
                    vm.createFolder(n, newFolderParent)
                }) { Text(stringResource(R.string.action_create)) }
            },
            dismissButton = { TextButton(onClick = { newFolderDialog = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }

    renameTarget?.let { (kind, id) ->
        RenameDialog(
            value = renameValue, onValue = { renameValue = it },
            onConfirm = {
                when (kind) { "folder" -> vm.renameFolder(id, renameValue); "layer" -> vm.renameLayer(id, renameValue) }
                renameTarget = null
            },
            onDismiss = { renameTarget = null },
        )
    }
    moveTarget?.let { (kind, id) ->
        AlertDialog(
            onDismissRequest = { moveTarget = null },
            title = { Text(stringResource(R.string.dialog_move_to_title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    TextButton(onClick = { applyMove(vm, kind, id, null); moveTarget = null }) { Text(stringResource(R.string.label_root)) }
                    tree.moveDestinations(kind, id).forEach { f -> TextButton(onClick = { applyMove(vm, kind, id, f.id); moveTarget = null }) { Text(f.name) } }
                }
            },
            confirmButton = {}, dismissButton = { TextButton(onClick = { moveTarget = null }) { Text(stringResource(R.string.action_close)) } },
        )
    }
}

/**
 * Renommer un dossier ou une couche : le champ a le focus des l'ouverture - on vient pour taper, et le
 * clavier sort d'emblee -, et il prend toute la largeur de la fenetre, quelle que soit la longueur du nom.
 * Il s'adaptait a son contenu : un nom court donnait un champ etroit, ou l'on visait mal.
 */
@Composable
internal fun RenameDialog(
    value: String,
    onValue: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.action_rename)) },
        text = {
            CompactOutlinedTextField(value, onValue, singleLine = true,
                modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("rename_field"))
            // DANS la fenetre, et non a cote : elle compose son contenu dans sa propre fenetre, apres
            // l'appelant ; demande de l'exterieur, le focus visait un champ pas encore pose, et levait.
            LaunchedEffect(Unit) { focus.requestFocus() }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.action_ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
