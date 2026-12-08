package com.tunturo.app.ui.settings

import com.tunturo.app.data.db.BasemapControlMode
import com.tunturo.app.domain.geo.ResumeMode
import com.tunturo.app.map.offline.TileMath
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.testTag
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.RestartAlt
import android.app.Activity
import android.content.Intent
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import coil3.compose.AsyncImage
import com.tunturo.app.R
import com.tunturo.app.data.LocalePrefs
import com.tunturo.app.data.db.SettingsEntity
import com.tunturo.app.domain.model.MapButtonStyle
import com.tunturo.app.data.repo.StoragePaths
import com.tunturo.app.map.flagAssetModel
import com.tunturo.app.ui.components.CompactOutlinedTextField
import com.tunturo.app.domain.model.PlannerHistory
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.collectAsState
import androidx.compose.material3.Icon
import com.tunturo.app.data.db.MinMapButtonSizeDp
import com.tunturo.app.data.db.MaxMapButtonSizeDp
import com.tunturo.app.ui.theme.TunturoIcons

/**
 * L'onglet Systeme : langue, theme, sauvegarde et restauration, a propos.
 *
 * Changer de langue relance l'application (cf. restartApp) : la locale se pose dans attachBaseContext,
 * bien avant qu'un ecran ne soit compose.
 */

@Composable internal fun SystemTab(
    cur: SettingsEntity, vm: SettingsViewModel,
    onPickImportDir: () -> Unit, onPickMbtilesFolder: () -> Unit,
    onPickBrouterFolder: () -> Unit = {},
    onBackup: () -> Unit, onRestore: () -> Unit,
) {
    val ctx = LocalContext.current
    var confirmReset by remember { mutableStateOf(false) }

    /*
     * Affichage : tout ce qui decide de ce que l'ecran montre, dans une seule carte - l'ecran allume, la
     * barre d'etat, le theme, la langue, les unites (expert) et l'aspect des boutons de la carte (expert).
     */
    GroupTitle(stringResource(R.string.settings_section_display), first = true)
    var currentLang by remember { mutableStateOf(LocalePrefs.get(ctx)) }
    SettingsCard {
        // Garder l'ecran allume : le drapeau n'est pose que pendant le suivi (cf. KeepScreenOnEffect).
        SwitchLine(
            stringResource(R.string.settings_sw_keep_screen_on), cur.keepScreenOn,
            info = stringResource(R.string.settings_sw_keep_screen_on_sub),
        ) { vm.save(cur.copy(keepScreenOn = it)) }
        RowDivider()
        // La carte se voit-elle derriere la barre de statut : la meme question que l'ecran garde allume,
        // dessinee par le systeme plutot que par l'application.
        SwitchLine(
            stringResource(R.string.settings_status_bar_transparent), cur.statusBarTransparent,
            info = stringResource(R.string.settings_sw_status_bar_sub),
        ) { vm.save(cur.copy(statusBarTransparent = it)) }
        RowDivider()
        PickRow(
            stringResource(R.string.settings_label_theme), cur.theme,
            listOf("system", "light", "dark"),
            optionLabel = {
                stringResource(when (it) {
                    "light" -> R.string.theme_light
                    "dark" -> R.string.theme_dark
                    else -> R.string.theme_system
                })
            },
        ) { vm.save(cur.copy(theme = it)) }
        RowDivider()
        PickRow(
            stringResource(R.string.settings_label_language), currentLang,
            LocalePrefs.SELECTABLE, optionLabel = { LocalePrefs.nativeName(it) },
        ) { code ->
            currentLang = code
            LocalePrefs.set(ctx, code)
            (ctx as? Activity)?.recreate()
        }
        // Les unites et les boutons de carte : mode expert seulement - le metrique et la taille par defaut
        // conviennent a qui ne les cherche pas.
        if (cur.expertMode) {
            RowDivider()
            PickRow(
                stringResource(R.string.settings_label_units), cur.units, listOf("meters", "imperial"),
                optionLabel = { stringResource(if (it == "imperial") R.string.unit_imperial else R.string.unit_metric) },
            ) { vm.save(cur.copy(units = it)) }
            RowDivider()
            MapButtonsRow(cur, vm)
        }
    }

    /*
     * Interaction : comment on ouvre le menu lateral et le gestionnaire de cartes - une ligne a select
     * chacun, en miroir -, la vibration a la selection, et en mode expert la tolerance du tap, repliee.
     */
    GroupTitle(stringResource(R.string.settings_group_interaction))
    SettingsCard {
        PickRow(
            stringResource(R.string.settings_label_side_menu_access), cur.sideMenuMode,
            listOf("burger", "swipe", "both"),
            optionLabel = {
                stringResource(when (it) {
                    "swipe" -> R.string.side_menu_swipe
                    "both" -> R.string.side_menu_both
                    else -> R.string.basemap_control_mode_button
                })
            },
        ) { vm.save(cur.copy(sideMenuMode = it)) }
        RowDivider()
        // Le gestionnaire de cartes s'ouvre comme le menu lateral, en miroir : bouton, glissement depuis le
        // bord droit, ou les deux (cf. BasemapControlMode).
        PickRow(
            stringResource(R.string.settings_label_basemap_access), cur.basemapControlMode,
            listOf(BasemapControlMode.BUTTON, BasemapControlMode.SWIPE, BasemapControlMode.BOTH),
            optionLabel = {
                stringResource(when (it) {
                    BasemapControlMode.SWIPE -> R.string.side_menu_swipe
                    BasemapControlMode.BOTH -> R.string.side_menu_both
                    else -> R.string.basemap_control_mode_button
                })
            },
        ) { vm.save(cur.copy(basemapControlMode = it)) }
        RowDivider()
        SwitchLine(
            stringResource(R.string.settings_selection_vibration), cur.selectionVibration,
        ) { vm.save(cur.copy(selectionVibration = it)) }
        // Deux tolerances : les marqueurs sont interroges avant les traces et l'emportent, une valeur large
        // sur eux rend une trace qui passe a cote difficile a atteindre.
        if (cur.expertMode) {
            RowDivider()
            AccordionLine(stringResource(R.string.settings_section_tap_tolerance)) {
                SliderRow(
                    stringResource(R.string.settings_label_waypoints), "${cur.tapToleranceDp} dp",
                    fractionOf(cur.tapToleranceDp, 4, 40), steps = 35,
                    onFraction = { vm.save(cur.copy(tapToleranceDp = valueOf(it, 4, 40))) },
                )
                RowDivider()
                SliderRow(
                    stringResource(R.string.settings_label_tracks), "${cur.lineTapToleranceDp} dp",
                    fractionOf(cur.lineTapToleranceDp, 4, 40), steps = 35,
                    onFraction = { vm.save(cur.copy(lineTapToleranceDp = valueOf(it, 4, 40))) },
                )
                CardAction(stringResource(R.string.action_reset_defaults)) {
                    vm.save(cur.copy(tapToleranceDp = 10, lineTapToleranceDp = 16))
                }
            }
        }
    }

    /*
     * Bibliotheque : ce que montrent les lignes du menu lateral. Les statistiques sous le nom de chaque
     * trace, un interrupteur par info, comme la ligne de titre du profil ; distance et D+ par defaut.
     */
    GroupTitle(stringResource(R.string.settings_group_library))
    SettingsCard {
        AccordionLine(stringResource(R.string.settings_section_drawer_track_stats)) {
            InfoSwitchRows(
                listOf(
                    "dist" to stringResource(R.string.info_name_distance),
                    "asc" to stringResource(R.string.info_name_ascent),
                    "desc" to stringResource(R.string.info_name_descent),
                    "dur" to stringResource(R.string.info_name_duration),
                    "min" to stringResource(R.string.info_name_alt_min),
                    "max" to stringResource(R.string.info_name_alt_max),
                ),
                cur.drawerTrackInfos,
            ) { vm.save(cur.copy(drawerTrackInfos = it)) }
        }
    }

    /*
     * L'enregistrement de trace : ce que fait l'appui sur le bouton en pause. Un reglage et non plus une
     * question a chaque reprise - on reprend dix fois dans une sortie, et la reponse est toujours la meme.
     */
    // Mode expert seulement : la reprise dans le meme segment convient a qui ne la cherche pas.
    if (cur.expertMode) {
    GroupTitle(stringResource(R.string.settings_group_recording))
    SettingsCard {
        // Allume par defaut : la reprise continue le meme segment. Eteint, elle en ouvre un nouveau.
        SwitchLine(
            stringResource(R.string.recording_resume_same_segment),
            ResumeMode.of(cur.recordingResumeMode) == ResumeMode.SAME_SEGMENT,
            info = stringResource(R.string.settings_recording_resume_info),
        ) { on ->
            vm.save(cur.copy(recordingResumeMode = (if (on) ResumeMode.SAME_SEGMENT else ResumeMode.NEW_SEGMENT).key))
        }
    }
    }

    /*
     * Stockage : le cache, les dossiers et la sauvegarde, une ligne a accordeon chacun. Ce sont des gestes
     * d'entretien, qu'on vient faire de loin en loin : replies, ils laissent voir d'un coup ce que le
     * groupe sait faire.
     */
    GroupTitle(stringResource(R.string.settings_group_storage))
    SettingsCard {
        AccordionLine(stringResource(R.string.settings_section_cache)) { CacheRows(cur, vm) }
        // Dossiers et sauvegarde : mode expert seulement. Les emplacements par defaut conviennent a qui ne
        // les a jamais regardes, et sauvegarder ou restaurer reste un geste d'entretien.
        if (cur.expertMode) {
            RowDivider()
            AccordionLine(stringResource(R.string.settings_section_folders)) {
                FolderRows(cur, vm, onPickImportDir, onPickMbtilesFolder, onPickBrouterFolder)
            }
            RowDivider()
            // La contrepartie du "aucun compte, aucune synchronisation" : sans elle, un telephone change
            // emporte tout.
            AccordionLine(stringResource(R.string.settings_section_backup)) {
                // Meme sens de fleche que partout ailleurs : la montante charge dans l'application
                // (restaurer), la descendante en sort un fichier (enregistrer).
                SetRow(stringResource(R.string.settings_backup_create)) {
                    InlineButton(stringResource(R.string.action_save), Icons.Filled.FileDownload, onBackup)
                }
                RowDivider()
                SetRow(stringResource(R.string.settings_backup_restore), info = stringResource(R.string.settings_backup_hint)) {
                    InlineButton(stringResource(R.string.action_restore), Icons.Filled.FileUpload, onRestore)
                }
            }
        }
    }

    // Les mises a jour, un groupe a elles : c'est l'application qui se renouvelle, rien d'autre.
    GroupTitle(stringResource(R.string.settings_label_updates))
    SettingsCard { UpdatesRow(cur, vm) }

    /*
     * Reinitialiser, hors de tout groupe : une carte seule au bas de l'onglet. Elle ne touche pas a un
     * groupe mais a TOUS les reglages, des trois onglets - la ranger sous un titre l'aurait fait lire comme
     * le defaire de ce groupe-la.
     */
    Spacer(Modifier.height(26.dp))
    SettingsCard {
        CardOutlinedButton(stringResource(R.string.action_reset_all_settings), Icons.Filled.RestartAlt) {
            confirmReset = true
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.action_reset_all_settings)) },
            text = { Text(stringResource(R.string.dialog_reset_all_settings_text)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.resetAllSettings()
                    confirmReset = false
                    (ctx as? Activity)?.recreate()
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

/**
 * "Boutons de la carte" : une seule ligne pour leur taille, leur opacite et leur aspect, a la maniere de la
 * ligne "Symbole" de l'onglet Carte - les valeurs au bout, chacune ouvrant son curseur ou son menu. L'opacite
 * disparait en relief, qui ne la suit pas.
 */
@Composable private fun ColumnScopeMarker.MapButtonsRow(cur: SettingsEntity, vm: SettingsViewModel) {
    var sizeBubble by remember { mutableStateOf(false) }
    var opacityBubble by remember { mutableStateOf(false) }
    val style = MapButtonStyle.of(cur.mapButtonStyle)
    SetRow(stringResource(R.string.settings_section_map_buttons)) {
        Box {
            Box(Modifier.clip(MaterialTheme.shapes.small).clickable { sizeBubble = true }
                .padding(horizontal = 4.dp, vertical = 6.dp).testTag("map_buttons_size")) {
                ValueText("${cur.mapButtonSizeDp} dp")
            }
            if (sizeBubble) {
                // Le curseur ne va pas au-dela du bouton Material plein : plus grand, il ne depasserait pas
                // sa zone tactile, il deborderait dessus.
                ValueBubble(
                    label = stringResource(R.string.settings_label_map_button_size),
                    value = "${cur.mapButtonSizeDp} dp",
                    fraction = fractionOf(cur.mapButtonSizeDp, MinMapButtonSizeDp, MaxMapButtonSizeDp),
                    steps = MaxMapButtonSizeDp - MinMapButtonSizeDp - 1,
                    onFraction = { vm.save(cur.copy(mapButtonSizeDp = valueOf(it, MinMapButtonSizeDp, MaxMapButtonSizeDp))) },
                    onDismiss = { sizeBubble = false },
                    tag = "map_buttons_size_bubble",
                )
            }
        }
        // L'opacite ne vaut que pour l'aplat : le relief est toujours dessine plein (cf. rememberMapChrome).
        if (opacityAdjustable(style)) Box {
            Box(Modifier.clip(MaterialTheme.shapes.small).clickable { opacityBubble = true }
                .padding(horizontal = 4.dp, vertical = 6.dp).testTag("map_buttons_opacity")) {
                ValueText("${cur.controlButtonsOpacityPct} %")
            }
            if (opacityBubble) {
                ValueBubble(
                    label = stringResource(R.string.settings_label_buttons_bg_opacity),
                    value = "${cur.controlButtonsOpacityPct} %",
                    fraction = fractionOf(cur.controlButtonsOpacityPct, 0, 100),
                    steps = 0,
                    onFraction = { vm.save(cur.copy(controlButtonsOpacityPct = valueOf(it, 0, 100))) },
                    onDismiss = { opacityBubble = false },
                    tag = "map_buttons_opacity_bubble",
                )
            }
        }
        // L'aspect, au bout de la ligne : l'aplat de toujours ou le relief uniforme (cf. MapButtonStyle).
        var styleMenu by remember { mutableStateOf(false) }
        Box(Modifier.clip(MaterialTheme.shapes.small).clickable { styleMenu = true }
            .padding(horizontal = 4.dp, vertical = 6.dp).testTag("map_buttons_style")) {
            PickValue(mapButtonStyleLabel(style), styleMenu, { styleMenu = false }) {
                MapButtonStyle.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(mapButtonStyleLabel(option)) },
                        onClick = { styleMenu = false; vm.save(cur.copy(mapButtonStyle = option.key)) },
                    )
                }
            }
        }
    }
}

/** Le curseur d'opacite des boutons ne vaut que pour l'aplat : le relief est toujours dessine plein. */
internal fun opacityAdjustable(style: MapButtonStyle): Boolean = style == MapButtonStyle.FLAT

@Composable private fun mapButtonStyleLabel(style: MapButtonStyle): String = stringResource(
    when (style) {
        MapButtonStyle.FLAT -> R.string.map_button_style_flat
        MapButtonStyle.RELIEF -> R.string.map_button_style_relief
    },
)

/**
 * Le cache : ce que l'application a retenu toute seule, et de quoi le retirer.
 *
 * Meme gabarit pour les trois lignes - un compte en sous-titre, une corbeille, eteinte quand il n'y a
 * rien - et la meme raison : ce qui s'inscrit sans qu'on le demande doit pouvoir se retirer sans
 * reinitialiser tous les reglages. Sans confirmation : huit lieux se reconstituent en une promenade, et un
 * cache se remplit tout seul des qu'on rouvre la carte.
 */
@Composable private fun ColumnScopeMarker.CacheRows(cur: SettingsEntity, vm: SettingsViewModel) {
    val poiEnCache by vm.poiCached.collectAsState()
    val poiEmportes by vm.poiPinned.collectAsState()
    val lieux = PlannerHistory.of(cur.plannerHistory).places
    // Le poids du cache de carte se lit sur le disque, a l'ouverture et apres chaque effacement : la
    // bibliotheque ne le publie pas (cf. AmbientCache).
    val mapCache by vm.mapCacheBytes.collectAsState()
    LaunchedEffect(Unit) { vm.refreshMapCache() }
    SetRow(
        stringResource(R.string.settings_clear_poi_cache),
        sub = if (poiEnCache == 0) stringResource(R.string.settings_poi_cache_empty)
        else stringResource(R.string.settings_poi_cache_count, poiEnCache),
        onClick = if (poiEnCache == 0) null else ({ vm.clearPoiCache() }),
        role = Role.Button,
        info = stringResource(R.string.settings_poi_cache_hint),
    ) {
        Icon(TunturoIcons.Trash, null, tint = if (poiEnCache == 0) settingsPalette.subtle else settingsPalette.accent)
    }
    // Ce que le bouton ne touche pas, dit seulement quand il y a quelque chose a ne pas toucher.
    if (poiEmportes > 0) Hint(stringResource(R.string.settings_poi_cache_pinned, poiEmportes))
    RowDivider()
    SetRow(
        stringResource(R.string.settings_clear_planner_history),
        sub = if (lieux.isEmpty()) stringResource(R.string.settings_planner_history_empty)
        else stringResource(R.string.settings_planner_history_count, lieux.size),
        onClick = if (lieux.isEmpty()) null else ({ vm.save(cur.copy(plannerHistory = "")) }),
        role = Role.Button,
        info = stringResource(R.string.settings_planner_history_hint),
    ) {
        Icon(TunturoIcons.Trash, null, tint = if (lieux.isEmpty()) settingsPalette.subtle else settingsPalette.accent)
    }
    RowDivider()
    SetRow(
        stringResource(R.string.settings_clear_map_cache),
        sub = if (mapCache <= 0L) stringResource(R.string.settings_map_cache_empty) else TileMath.formatSize(mapCache),
        onClick = if (mapCache <= 0L) null else ({ vm.clearMapCache() }),
        role = Role.Button,
        info = stringResource(R.string.settings_map_cache_hint),
    ) {
        Icon(TunturoIcons.Trash, null, tint = if (mapCache <= 0L) settingsPalette.subtle else settingsPalette.accent)
    }
}

/** Les dossiers : celui des imports, celui des cartes hors ligne, celui des donnees d'itineraire. */
@Composable private fun ColumnScopeMarker.FolderRows(
    cur: SettingsEntity, vm: SettingsViewModel,
    onPickImportDir: () -> Unit, onPickMbtilesFolder: () -> Unit, onPickBrouterFolder: () -> Unit,
) {
    SetRow(
        stringResource(R.string.settings_section_import_folder),
        sub = if (cur.importDir.isBlank()) stringResource(R.string.settings_default_system)
            else (cur.importDir.toUri().lastPathSegment ?: stringResource(R.string.settings_default_system)),
    ) {
        InlineButton(stringResource(R.string.action_browse), Icons.Filled.Folder, onPickImportDir)
    }
    RowDivider()
    SetRow(
        stringResource(R.string.settings_section_mbtiles_folder),
        sub = if (cur.mbtilesDir.isBlank()) stringResource(R.string.settings_app_folder_default)
            else StoragePaths.displayName(cur.mbtilesDir),
    ) {
        InlineButton(stringResource(R.string.action_browse), Icons.Filled.Folder, onPickMbtilesFolder)
    }
    RowDivider()
    // Les donnees du calcul d'itineraire hors ligne : jusqu'a un gigaoctet par pays, qu'on peut vouloir
    // ranger sur une carte SD. Changer de dossier y deplace ce qui est deja telecharge.
    val brouterDir by vm.brouterDir.collectAsState()
    SetRow(
        stringResource(R.string.settings_section_brouter_folder),
        sub = if (brouterDir.isBlank()) stringResource(R.string.settings_app_folder_default)
            else StoragePaths.displayName(brouterDir),
    ) {
        InlineButton(stringResource(R.string.action_browse), Icons.Filled.Folder, onPickBrouterFolder)
    }
}

/* --------------- Helpers (taille compacte : cf. bug 1.5) --------------- */

@OptIn(ExperimentalMaterial3Api::class)
/** Déclencheur du select construit à la main (Box + Row), plutôt que via les slots leadingIcon/trailingIcon
 *  de [CompactOutlinedTextField] : ces slots imposent un plancher de hauteur (zone tactile M3, ~48dp) non
 *  contournable de l'intérieur, ce qui gonflait le champ par rapport aux autres inputs compacts (bug 1.6).
 *  Le fond/bord réutilise [OutlinedTextFieldDefaults.Container] pour rester visuellement identique. */
@Composable internal fun LanguagePicker(current: String, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
        Box(Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth().clip(OutlinedTextFieldDefaults.shape)) {
            OutlinedTextFieldDefaults.Container(
                enabled = true, isError = false, interactionSource = interactionSource,
                modifier = Modifier.matchParentSize(),
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LanguageFlag(current)
                Spacer(Modifier.width(8.dp))
                Text(LocalePrefs.nativeName(current), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                ExposedDropdownMenuDefaults.TrailingIcon(open, modifier = Modifier.requiredSize(CompactIconSize))
            }
        }
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            LocalePrefs.SELECTABLE.forEach { code ->
                DropdownMenuItem(
                    leadingIcon = { LanguageFlag(code) },
                    text = { Text(LocalePrefs.nativeName(code)) },
                    // Fermer avant de déclencher le changement de langue (qui recrée l'Activity) : évite
                    // tout flash du menu encore ouvert pendant la recréation (cf. bug 1.6).
                    onClick = { open = false; onSelect(code) },
                )
            }
        }
    }
}

@Composable private fun LanguageFlag(code: String) {
    val flag = LocalePrefs.flagCode(code) ?: return
    AsyncImage(model = flagAssetModel(flag), contentDescription = null, contentScale = ContentScale.Crop,
        modifier = Modifier.size(20.dp).clip(RoundedCornerShape(2.dp)))
}

/**
 * Relance l'application depuis zero.
 *
 * Seul geste de l'application qui tue son propre processus, et il n'a qu'un seul appelant : apres une
 * restauration, la base sur le disque n'est plus celle que Room a ouverte. Rouvrir proprement supposerait
 * de reconstruire tout ce qui en depend - flux, caches, ecrans - alors qu'un redemarrage le fait sans
 * risque d'en oublier un. L'ecran suivant est celui du demarrage normal, avec les donnees restaurees.
 */
internal fun restartApp(ctx: android.content.Context) {
    val intent = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)
        ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    if (intent != null) ctx.startActivity(intent)
    Runtime.getRuntime().exit(0)
}
