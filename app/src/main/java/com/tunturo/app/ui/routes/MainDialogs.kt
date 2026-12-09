package com.tunturo.app.ui.routes

import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.foundation.clickable
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tunturo.app.R
import com.tunturo.app.data.db.FolderEntity
import com.tunturo.app.data.db.LayerEntity
import com.tunturo.app.domain.model.PointFeature
import com.tunturo.app.domain.model.RoutingProfile
import com.tunturo.app.ui.settings.FieldRow
import com.tunturo.app.ui.settings.PickRow
import com.tunturo.app.ui.settings.RoutingProfilePicker
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import com.tunturo.app.domain.model.SchemaItem
import com.tunturo.app.routing.GpxWriter
import com.tunturo.app.ui.alert.OffTrackAlertState
import com.tunturo.app.ui.edit.TrackEditState
import com.tunturo.app.ui.location.LocationControls
import com.tunturo.app.ui.planner.RoutePlannerState
import com.tunturo.app.ui.planner.defaultRouteName
import com.tunturo.app.ui.points.PropertyEditor
import com.tunturo.app.ui.components.CompactOutlinedTextField
import com.tunturo.app.ui.settings.ProvideSettingsPalette
import com.tunturo.app.ui.settings.settingsPalette
import com.tunturo.app.ui.settings.SettingsCard
import com.tunturo.app.ui.settings.SetRow
import com.tunturo.app.ui.settings.RowDivider
import com.tunturo.app.ui.settings.Hint
import com.tunturo.app.ui.settings.RowIcon
import com.tunturo.app.ui.settings.ChoiceBlock
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.pluralStringResource

/**
 * Les boites de dialogue de l'ecran principal.
 *
 * Aucune ne lit l'etat de l'ecran : chacune recoit ce qu'elle affiche et rend ce qu'on en a fait. C'est ce
 * qui permet de les sortir de `MainScreen`, ou elles occupaient trois cents lignes a la file, chacune
 * refermee sur un `var` de la composition qu'elle etait seule a lire.
 *
 * Celles qui gardent une saisie le font chez elles - le nom d'un dossier, celui d'une couche : la boite
 * s'ouvre, on tape, on valide, et rien de tout cela ne survit a sa fermeture. C'est bien un etat local, et
 * il l'est desormais pour de bon.
 *
 * Deux exceptions restent dehors, et pour la meme raison : `PropertyEditor` et `TrackChooserDialog` sont
 * des composants a part entiere, avec leur propre fichier - ils ne sont pas des boites de cet ecran-ci.
 */

/**
 * Choix du format d'export : ce que chacun garde, et ce qu'il perd.
 *
 * Un sous-menu de plus dans la ligne de la couche aurait suffi a lancer l'export, mais pas a CHOISIR : les
 * deux formats ne portent pas la meme chose, et l'ecart ne se devine ni du nom du format ni du selecteur de
 * fichier du systeme, qui ne montre qu'un nom et un dossier. D'ou une etape a part, ou chaque format dit ce
 * qu'il vaut.
 *
 * Meme grammaire que les reglages - carte, ligne, texte d'aide dessous : c'est le meme genre d'objet, un
 * choix explique.
 */
@Composable
internal fun ExportFormatDialog(
    dark: Boolean, onDismiss: () -> Unit, onPick: (geoJson: Boolean) -> Unit,
    @androidx.annotation.StringRes title: Int = R.string.action_export_layer,
) {
    ProvideSettingsPalette(dark = dark) {
        val p = settingsPalette
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = p.screen,
            title = { Text(stringResource(title), color = p.label) },
            text = {
                SettingsCard {
                    ChoiceBlock(stringResource(R.string.export_format_gpx),
                        stringResource(R.string.export_format_gpx_hint)) { onPick(false) }
                    RowDivider()
                    ChoiceBlock(stringResource(R.string.export_format_geojson),
                        stringResource(R.string.export_format_geojson_hint)) { onPick(true) }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), color = p.accent) }
            },
        )
    }
}

/**
 * Une ligne du choix de dossier de "Importer des itineraires" : la racine, un dossier existant, un dossier
 * a creer dont le nom est deja saisi, ou l'entree qui en saisit un.
 */
internal sealed interface ImportFolderOption {
    data object Root : ImportFolderOption
    data class Existing(val id: Long) : ImportFolderOption
    /** Un dossier nomme mais pas encore cree : il ne le sera qu'a l'import (cf. [ImportTrackDialog]). */
    data class Pending(val name: String) : ImportFolderOption
    data object New : ImportFolderOption
}

/**
 * Les dossiers proposes a l'import : la racine d'abord, puis chaque dossier, le dossier a creer s'il y en a
 * un, et "Nouveau dossier" en bout.
 */
internal fun importFolderOptions(folders: List<FolderEntity>, pending: ImportFolderOption.Pending? = null): List<ImportFolderOption> =
    listOf(ImportFolderOption.Root) + folders.map { ImportFolderOption.Existing(it.id) } +
        listOfNotNull(pending) + ImportFolderOption.New

/** Vert de la coche "fichiers charges", lisible sur la carte claire comme sur la sombre. */
private val ImportLoadedGreenLight = Color(0xFF2E7D32)
private val ImportLoadedGreenDark = Color(0xFF81C784)

/**
 * "Importer des itineraires" : le dossier d'accueil, la discipline (choisie comme a la fin d'un
 * enregistrement, cf. RecordingFinishDialog), puis les fichiers. Le dossier part de la racine, la
 * discipline de celle des reglages. Choisir les fichiers n'importe rien : dossier et discipline restent
 * modifiables, et c'est "Importer", en bas a droite, qui lance l'import.
 *
 * A cote de "Selectionner des fichiers", l'etat de la selection : une coche verte et le nombre de fichiers
 * charges, ou une croix rouge si l'un d'eux n'est pas d'un format lisible - "Importer" reste alors grise.
 *
 * "Nouveau dossier" ouvre la saisie d'un nom PAR-DESSUS la fenetre, mais le dossier n'est cree qu'a
 * l'import : renoncer ne laisse pas derriere soi un dossier vide.
 *
 * [onDismiss] n'est pas qu'une fermeture : renoncer, c'est renoncer a l'import, et les fichiers qu'une autre
 * application nous a confies doivent etre relaches - sans quoi ils repartiraient au prochain import, celui
 * d'autre chose.
 */
@Composable
internal fun ImportTrackDialog(
    dark: Boolean,
    folders: List<FolderEntity>,
    defaultProfile: RoutingProfile,
    /** Les fichiers charges, ou null. */
    selection: ImportSelection?,
    onPickFiles: () -> Unit,
    /** Cree un dossier a la racine et rend son identifiant. */
    onCreateFolder: (name: String, onCreated: (Long) -> Unit) -> Unit,
    onImport: (folderId: Long?, profile: RoutingProfile) -> Unit,
    onDismiss: () -> Unit,
) {
    var folder by remember { mutableStateOf<ImportFolderOption>(ImportFolderOption.Root) }
    var profile by remember { mutableStateOf(defaultProfile) }
    var newFolderDialog by remember { mutableStateOf(false) }
    val pendingFolder = folder as? ImportFolderOption.Pending
    val options = remember(folders, pendingFolder) { importFolderOptions(folders, pendingFolder) }
    val rootName = stringResource(R.string.label_root)
    val newFolderName = stringResource(R.string.label_new_folder)
    ProvideSettingsPalette(dark = dark) {
        val palette = settingsPalette
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = palette.screen,
            title = {
                Text(stringResource(R.string.dialog_import_track_title), color = palette.label,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    SettingsCard {
                        PickRow(
                            stringResource(R.string.recording_finish_folder), folder, options,
                            optionLabel = { option ->
                                when (option) {
                                    ImportFolderOption.Root -> rootName
                                    ImportFolderOption.New -> newFolderName
                                    is ImportFolderOption.Pending -> option.name
                                    is ImportFolderOption.Existing ->
                                        folders.firstOrNull { it.id == option.id }?.name.orEmpty()
                                }
                            },
                        ) { picked -> if (picked == ImportFolderOption.New) newFolderDialog = true else folder = picked }
                    }
                    Spacer(Modifier.height(12.dp))
                    SettingsCard {
                        FieldRow(stringResource(R.string.recording_finish_discipline)) {
                            RoutingProfilePicker(profile) { profile = it }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = onPickFiles,
                            border = BorderStroke(1.dp, palette.accent),
                            // Marges resserrees : le compte "3 fichiers charges" doit tenir sur deux lignes a cote.
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("import_track_pick"),
                        ) {
                            Text(stringResource(R.string.action_select_files), color = palette.accent)
                        }
                        if (selection != null) {
                            Spacer(Modifier.width(8.dp))
                            ImportSelectionStatus(selection, dark, Modifier.weight(1f))
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val chosen = folder
                        if (chosen is ImportFolderOption.Pending) onCreateFolder(chosen.name) { id -> onImport(id, profile) }
                        else onImport((chosen as? ImportFolderOption.Existing)?.id, profile)
                    },
                    enabled = selection?.valid == true,
                    modifier = Modifier.testTag("import_track_confirm"),
                ) { Text(stringResource(R.string.action_import)) }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), color = palette.accent) }
            },
        )
    }
    if (newFolderDialog) {
        NewFolderDialog(
            fallbackName = newFolderName,
            onCreate = { name ->
                newFolderDialog = false
                folder = ImportFolderOption.Pending(name)
            },
            onDismiss = { newFolderDialog = false },
        )
    }
}

/** L'etat de la selection : coche blanche sur rond vert et "N fichiers charges", ou croix sur rond rouge. */
@Composable
private fun ImportSelectionStatus(selection: ImportSelection, dark: Boolean, modifier: Modifier) {
    val color = if (!selection.valid) MaterialTheme.colorScheme.error
        else if (dark) ImportLoadedGreenDark else ImportLoadedGreenLight
    val text = if (selection.valid) pluralStringResource(R.plurals.import_files_loaded, selection.uris.size, selection.uris.size)
        else stringResource(R.string.import_file_invalid)
    Row(modifier.testTag("import_track_status"), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(20.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
            Icon(if (selection.valid) Icons.Filled.Check else Icons.Filled.Close, null,
                tint = Color.White, modifier = Modifier.size(14.dp))
        }
        Spacer(Modifier.width(4.dp))
        Text(text, color = color, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
    }
}

/**
 * Saisie du nom d'un dossier depuis "Importer des itineraires" : il y devient le dossier retenu, cree a
 * l'import.
 *
 * Le nom vit ici et nulle part ailleurs : la boite s'ouvre toujours sur un champ vide, et [fallbackName]
 * ("Nouveau dossier") tient lieu de nom si l'on valide sans rien taper.
 */
@Composable
internal fun NewFolderDialog(fallbackName: String, onCreate: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.label_new_folder)) },
        text = {
            CompactOutlinedTextField(name, { name = it }, singleLine = true,
                modifier = Modifier.fillMaxWidth().focusRequester(focus))
            // Le focus se demande DANS la boite, une fois son champ compose : demande depuis l'ecran, il
            // partait avant que la fenetre de la boite n'existe, et le FocusRequester sans noeud levait.
            LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
        },
        confirmButton = {
            TextButton(onClick = { onCreate(name.ifBlank { fallbackName }) }) {
                Text(stringResource(R.string.action_create))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/**
 * Import du parcours calcule en couche : son nom, puis son dossier d'accueil.
 *
 * Dans cet ordre parce que le nom est obligatoire et le dossier facultatif. Le choix de dossier ne
 * s'affiche que s'il y en a : sans dossier, la couche va forcement a la racine, et l'offrir serait une
 * question sans reponse possible.
 */
@Composable
internal fun RouteImportDialog(
    defaultName: String,
    folders: List<FolderEntity>,
    onImport: (name: String, folderId: Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    var layerName by remember { mutableStateOf(defaultName) }
    val focus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.planner_import_layer)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                CompactOutlinedTextField(
                    value = layerName, onValueChange = { layerName = it }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    label = { Text(stringResource(R.string.planner_layer_name)) },
                )
                // Dans la boite, une fois le champ compose (cf. NewFolderDialog).
                LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
                if (folders.isNotEmpty()) {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text(stringResource(R.string.dialog_import_into_title),
                        style = MaterialTheme.typography.bodyMedium)
                    // Chaque destination occupe toute la largeur : c'est la ligne qu'on vise, pas le mot.
                    TextButton(onClick = { onImport(layerName, null) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.label_root), modifier = Modifier.fillMaxWidth())
                    }
                    folders.forEach { f ->
                        TextButton(onClick = { onImport(layerName, f.id) }, modifier = Modifier.fillMaxWidth()) {
                            Text(f.name, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        },
        // Sans dossier, rien ne reste a choisir : le bouton de validation suffit a conclure. Avec des
        // dossiers, c'est le tap sur l'un d'eux qui conclut, et ce bouton disparait.
        confirmButton = {
            if (folders.isEmpty()) {
                TextButton(onClick = { onImport(layerName, null) }, enabled = layerName.isNotBlank()) {
                    Text(stringResource(R.string.action_ok))
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/**
 * Ce qu'un lot d'import a refuse, en une seule fois.
 *
 * Un lot peut contenir les deux sortes de refus - fichier illisible, fichier sans geometrie - et chacune a
 * sa phrase, accordee en nombre.
 */
@Composable
internal fun ImportReportDialog(failures: List<MainViewModel.ImportFailure>, onDismiss: () -> Unit) {
    val res = LocalContext.current.resources
    val invalid = failures.filter { it.error == MainViewModel.ImportError.INVALID }.map { it.fileName }
    val empty = failures.filter { it.error == MainViewModel.ImportError.EMPTY }.map { it.fileName }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_import_result_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (invalid.isNotEmpty()) {
                    Text(res.getQuantityString(R.plurals.import_invalid_files, invalid.size, invalid.joinToString(", ")))
                }
                if (empty.isNotEmpty()) {
                    Text(res.getQuantityString(R.plurals.import_empty_files, empty.size, empty.joinToString(", ")))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_ok)) } },
    )
}

/**
 * Inverser une trace efface ses horodatages (cf. TrackEdit.reverse).
 *
 * Demande AVANT, et seulement quand la trace en porte : une confirmation pour rien s'apprend a ignorer.
 */
@Composable
internal fun ReverseConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reverse_confirm_title)) },
        text = { Text(stringResource(R.string.reverse_confirm)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.action_ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Ce que la retouche a refuse, ou ce sur quoi elle s'est repliee. */
@Composable
internal fun EditMessageDialog(message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_ok)) } },
    )
}

/**
 * Le planificateur refuse au-dela de 25 etapes.
 *
 * Un tap sur "ajouter l'etape" doit le dire, sans quoi il reste sans effet et l'on croit l'infobulle cassee.
 */
@Composable
internal fun PlannerFullDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(stringResource(R.string.poi_planner_full)) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_ok)) } },
    )
}

/**
 * Un geste demande n'a rien produit : le fichier n'a pas pu s'ecrire, rien ne sait recevoir ce qu'on
 * partage, rien ne sait ouvrir ce lien.
 *
 * Une seule boite pour les trois : ce qu'il y a a dire tient dans une phrase, et trois boites qui se
 * ressemblent au mot pres ne diraient rien de plus.
 */
@Composable
internal fun MapFailureDialog(message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_ok)) } },
    )
}

/**
 * Itineraire demande sans Internet et sans zone telechargee : on dit ou en telecharger une.
 */
@Composable
internal fun NoRouteDataDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_no_route_data_title)) },
        text = { Text(stringResource(R.string.dialog_no_route_data_text)) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_ok)) } },
    )
}

/**
 * Recherche demandee sans acces a Internet, alors que le service vise en exige un.
 *
 * Cf. ServiceUrl.needsInternet : une instance auto-hebergee sur le reseau local n'est pas concernee.
 */
@Composable
internal fun NoConnectionDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_no_connection_title)) },
        text = { Text(stringResource(R.string.dialog_no_connection_text)) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_ok)) } },
    )
}

/**
 * Cloche tapee capteur eteint : l'alerte n'a rien a surveiller tant qu'aucune position n'arrive.
 *
 * [onEnable] emprunte exactement le chemin du bouton GPS - permission, puis reglages du systeme si le
 * capteur est coupe, puis demarrage. Le choix de la trace attend la fin de ce parcours, qui passe par des
 * ecrans hors de l'application.
 */
@Composable
internal fun AlertNeedsGpsDialog(onEnable: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_location_off_title)) },
        text = { Text(stringResource(R.string.alert_needs_gps_text)) },
        confirmButton = { TextButton(onClick = onEnable) { Text(stringResource(R.string.action_enable)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Suivi demande alors que la localisation est eteinte dans le telephone : [onEnable] ouvre les reglages. */
@Composable
internal fun LocationDisabledDialog(onEnable: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_gps_disabled_title)) },
        text = { Text(stringResource(R.string.dialog_gps_disabled_text)) },
        confirmButton = { TextButton(onClick = onEnable) { Text(stringResource(R.string.action_enable)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/**
 * Tout ce que l'ecran de carte pose PAR-DESSUS lui : treize boites, rendues d'un seul endroit.
 *
 * **Ce que la reunion change.** Elles etaient declarees a la file au bas de `MainScreen`, chacune sur son
 * `if`, et l'on ne pouvait pas savoir combien il y en avait sans les compter. Surtout, chacune tenait a un
 * `var` de la composition, ce qui obligeait la moitie de l'ecran a connaitre l'existence de la boite qu'un
 * seul de ses boutons ouvre. Les drapeaux sont depuis passes dans le porteur de leur sujet - la
 * confirmation d'inversion dans [TrackEditState], le refus du planificateur dans [RoutePlannerState], le
 * rapport d'import dans [ImportFlow] -, et ce qu'il en reste tient dans [MainDialogState].
 *
 * **L'ordre n'est pas indifferent.** Deux boites peuvent etre demandees en meme temps - un import qui se
 * termine mal pendant qu'un parcours attend son nom -, et c'est la derniere posee qui est au-dessus. Elles
 * gardent donc l'ordre qu'elles avaient : du chemin d'import vers les annonces de l'ecran.
 *
 * Aucune ne lit l'etat de l'ecran : chacune recoit ce qu'elle affiche et rend ce qu'on en a fait.
 */
@Composable
internal fun MainDialogs(
    folders: List<FolderEntity>,
    importFlow: ImportFlow,
    /** Theme sombre, pour les boites aux couleurs des reglages (cf. ImportTrackDialog). */
    dark: Boolean,
    /** La discipline par defaut des reglages, proposee a l'import. */
    defaultProfile: RoutingProfile,
    dialogs: MainDialogState,
    edit: TrackEditState,
    alert: OffTrackAlertState,
    planner: RoutePlannerState,
    location: LocationControls,
    vm: MainViewModel,
    selectedFeature: PointFeature?,
    schema: List<SchemaItem>,
    currentPositionLabel: String,
    onPickImage: (((String) -> Unit)) -> Unit,
    routeGpx: (String) -> ByteArray?,
    onPlannedRouteSaved: (layerId: Long, bounds: DoubleArray) -> Unit,
) {
    // dossier, discipline et fichiers, puis l'import
    if (importFlow.destinationDialog) {
        ImportTrackDialog(
            dark = dark,
            folders = folders,
            defaultProfile = defaultProfile,
            onCreateFolder = { name, onCreated -> vm.createFolder(name, null, onCreated) },
            selection = importFlow.selection,
            onPickFiles = { importFlow.pickFiles() },
            onImport = { folderId, profile -> importFlow.confirm(folderId, profile) },
            // Renoncer, c'est renoncer a l'import : les fichiers qu'une autre application nous a confies
            // sont relaches, sans quoi ils repartiraient au prochain import, celui d'autre chose.
            onDismiss = { importFlow.cancel() },
        )
    }

    if (importFlow.report.isNotEmpty()) {
        ImportReportDialog(failures = importFlow.report, onDismiss = { importFlow.report = emptyList() })
    }

    edit.reverseConfirm?.let { layer ->
        ReverseConfirmDialog(
            onConfirm = { vm.reverseLayer(layer); edit.reverseConfirm = null },
            onDismiss = { edit.reverseConfirm = null },
        )
    }
    edit.message?.let { message ->
        EditMessageDialog(message = message, onDismiss = { edit.message = null })
    }

    if (planner.importDialog) {
        RouteImportDialog(
            defaultName = defaultRouteName(planner.targets, currentPositionLabel),
            folders = folders,
            onImport = { name, folderId ->
                // Le parcours range devient une trace de la bibliotheque : le calcul se ferme, et c'est elle
                // qui prend sa place a l'ecran, selectionnee et cadree, son profil ouvert.
                routeGpx(name)?.let { gpx ->
                    vm.savePlannedRoute(gpx, GpxWriter.fileName(name), folderId, planner.profile.key, onPlannedRouteSaved)
                    planner.close()
                }
                planner.importDialog = false
            },
            onDismiss = { planner.importDialog = false },
        )
    }

    if (planner.full) {
        PlannerFullDialog(onDismiss = { planner.full = false })
    }

    if (dialogs.editingFeature) {
        // Même dérivation que l'infobulle : un vm.selectedFeature() ici ne serait pas observé par Compose.
        if (selectedFeature != null) PropertyEditor(
            feature = selectedFeature, schema = schema,
            onSave = { vm.saveFeature(it); dialogs.editingFeature = false },
            onCancel = { dialogs.editingFeature = false },
            onDelete = { vm.deleteFeature(selectedFeature); dialogs.editingFeature = false },
            onPickImage = { onImported -> onPickImage(onImported) },
        )
    }

    if (dialogs.noConnection) {
        NoConnectionDialog(onDismiss = { dialogs.noConnection = false })
    }

    if (dialogs.noRouteData) {
        NoRouteDataDialog(onDismiss = { dialogs.noRouteData = false })
    }

    dialogs.failureText?.let { texte ->
        MapFailureDialog(texte, onDismiss = { dialogs.failureText = null })
    }

    dialogs.failure?.let { message ->
        MapFailureDialog(stringResource(message), onDismiss = { dialogs.failure = null })
    }

    if (alert.needsGpsDialog) {
        AlertNeedsGpsDialog(
            // Droit aux reglages du systeme : cette boite ne parait que la localisation du telephone
            // eteinte. Au retour, le capteur relu allume le suivi mis en attente (cf. awaitGps).
            onEnable = { alert.awaitGps(); location.openLocationSettings() },
            onDismiss = { alert.dismissNeedsGps() },
        )
    }

    if (location.showDisabledDialog) {
        LocationDisabledDialog(
            onEnable = { location.showDisabledDialog = false; location.openLocationSettings() },
            onDismiss = { location.showDisabledDialog = false },
        )
    }
}
