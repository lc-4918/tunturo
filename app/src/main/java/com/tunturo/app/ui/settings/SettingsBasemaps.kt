package com.tunturo.app.ui.settings

import com.tunturo.app.ui.components.DeleteIconButton
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import com.tunturo.app.ui.theme.smallButtonBackground
import com.tunturo.app.ui.theme.smallButtonContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlipToBack
import androidx.compose.material.icons.filled.FlipToFront
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.platform.testTag
import com.tunturo.app.R
import com.tunturo.app.data.db.CompositeEntity
import com.tunturo.app.data.db.CompositeSortOrder
import com.tunturo.app.data.db.DefaultDemOpacityPct
import com.tunturo.app.data.db.ProviderEntity
import com.tunturo.app.map.basemapFlagModel
import com.tunturo.app.map.flagCodeFor
import com.tunturo.app.map.offline.OfflineThumbnails
import java.io.File

/**
 * Les editeurs des cartes, partages avec le gestionnaire de couches : celui d'un fond (en ligne ou hors
 * ligne) et celui d'un composite. Les cartes ne se gerent plus dans les reglages ; leurs editeurs restent
 * ici, avec les champs et la palette des reglages dont ils sont faits.
 */

/**
 * La confirmation d'un import de liste de cartes (restauration d'une sauvegarde « Cartes ») : elle dit
 * combien de fonds vont etre ajoutes ou remplaces avant de rien toucher.
 */
@Composable
internal fun ProvidersImportDialog(vm: SettingsViewModel) {
    val pendingImport by vm.pendingProvidersImport.collectAsState()
    pendingImport?.let { pending ->
        AlertDialog(
            onDismissRequest = { vm.cancelImportProviders() },
            title = { Text(stringResource(R.string.dialog_import_providers_title)) },
            text = { Text(stringResource(R.string.dialog_import_providers_text, pending.size)) },
            confirmButton = { TextButton(onClick = { vm.confirmImportProviders() }) { Text(stringResource(R.string.action_import)) } },
            dismissButton = { TextButton(onClick = { vm.cancelImportProviders() }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable internal fun CompositeEditorDialog(
    existing: CompositeEntity?, providers: List<ProviderEntity>,
    onSave: (CompositeEntity) -> Unit, onDismiss: () -> Unit,
) {
    // Le relief peut être utilisé en overlay (premier plan, ex. superposé à une carte pays) mais jamais
    // comme arrière-plan (tuiles DEM brutes illisibles seules, cf. StyleBuilder).
    val bgSelectable = providers.filter { it.type != "DEM" }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var opacityPct by remember { mutableIntStateOf(((existing?.foregroundOpacity ?: 0.5f) * 100).toInt()) }
    var fgId by remember { mutableStateOf(existing?.foregroundProviderId ?: providers.firstOrNull()?.id ?: "") }
    var bgId by remember { mutableStateOf(existing?.backgroundProviderId ?: bgSelectable.firstOrNull()?.id ?: "") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // Meme fond et memes cartes que l'ecran des reglages (cf. la popup des fournisseurs).
        Surface(
            // Hauteur libre, bornee a ce que l'ecran offre : la popup ne porte que quatre champs, lui
            // en reserver 80 % laissait un grand vide sous le dernier.
            modifier = Modifier.fillMaxWidth(0.86f).heightIn(max = 620.dp),
            shape = MaterialTheme.shapes.extraLarge, color = settingsPalette.screen,
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp).verticalScroll(rememberScrollState())) {
                Text(stringResource(if (existing == null) R.string.dialog_composite_title
                    else R.string.dialog_composite_edit_title), style = MaterialTheme.typography.titleLarge,
                    color = settingsPalette.label)
                Spacer(Modifier.height(10.dp))
                SettingsCard {
                    FieldRow(stringResource(R.string.field_composite_name)) {
                        SettingsTextField(name, "") { name = it }
                    }
                    RowDivider()
                    SliderRow(
                        stringResource(R.string.settings_label_opacity), "$opacityPct %",
                        fractionOf(opacityPct, 0, 100),
                        { opacityPct = valueOf(it, 0, 100) },
                    )
                    RowDivider()
                    // Les deux couches suivent les deux premiers reglages, dans la meme carte et sous la
                    // meme legende : ce sont quatre champs d'un meme objet, non deux paires a rapprocher.
                    FieldRow(stringResource(R.string.label_foreground_layer), Icons.Filled.FlipToFront) {
                        LayerSelect(providers, fgId) { fgId = it }
                    }
                    RowDivider()
                    FieldRow(stringResource(R.string.label_background_layer), Icons.Filled.FlipToBack) {
                        LayerSelect(bgSelectable, bgId) { bgId = it }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = {
                        if (name.isNotBlank() && fgId.isNotBlank() && bgId.isNotBlank()) {
                            onSave(CompositeEntity(
                                id = existing?.id ?: 0, name = name,
                                backgroundProviderId = bgId, foregroundProviderId = fgId,
                                foregroundOpacity = opacityPct / 100f, enabled = existing?.enabled ?: true,
                                sortOrder = existing?.sortOrder ?: CompositeSortOrder, folderId = existing?.folderId,
                            ))
                        }
                    }) { Text(stringResource(R.string.action_save)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
/** Choix d'une couche : le cadre de champ de l'ecran, et le menu des fonds sous lui. */
@Composable private fun LayerSelect(items: List<ProviderEntity>, current: String, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val name = items.firstOrNull { it.id == current }?.name ?: current
    Box {
        Row(
            fieldBoxModifier().clickable { open = true }.padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(name, style = MaterialTheme.typography.bodyMedium, color = settingsPalette.label, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Icon(Icons.Filled.KeyboardArrowDown, null, Modifier.size(16.dp), tint = settingsPalette.subtle)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            items.forEach { p -> DropdownMenuItem(text = { ProviderOptionLabel(p) }, onClick = { onSelect(p.id); open = false }) }
        }
    }
}

/** Libellé d'un fond dans un select : drapeau pour un fond national détecté + nom de la couche. */
@Composable private fun ProviderOptionLabel(p: ProviderEntity) {
    val code = flagCodeFor(p)
    if (code != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(model = basemapFlagModel(code), contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.size(18.dp).clip(RoundedCornerShape(2.dp)))
            Spacer(Modifier.width(8.dp))
            Text(p.name)
        }
    } else {
        Text(p.name)
    }
}

/** Miniature titrée (SPEC section 6), affichée en lecture seule côte à côte dans l'éditeur d'un MBTILES, avec
 *  un bouton d'agrandissement qui ouvre l'image en grand (~80 % de l'écran). */
@Composable private fun ThumbColumn(title: String, file: File, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    val model = "file://${file.absolutePath}"
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = settingsPalette.subtle)
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth()) {
            AsyncImage(
                model = model, contentDescription = title, contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraSmall),
            )
            ThumbOverlayButton(Icons.Filled.Fullscreen, stringResource(R.string.offline_thumb_expand),
                Modifier.align(Alignment.TopEnd).padding(4.dp)) { expanded = true }
        }
    }
    if (expanded) {
        Dialog(onDismissRequest = { expanded = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxWidth(0.9f).fillMaxHeight(0.8f)) {
                Surface(Modifier.fillMaxSize(), shape = MaterialTheme.shapes.small, color = settingsPalette.card) {
                    AsyncImage(
                        model = model, contentDescription = title, contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(8.dp),
                    )
                }
                ThumbOverlayButton(Icons.Filled.FullscreenExit, stringResource(R.string.action_close),
                    Modifier.align(Alignment.TopEnd).padding(8.dp)) { expanded = false }
            }
        }
    }
}

/** Bouton d'icône noire sur fond opaque à 30 %, superposé au coin d'une miniature. */
@Composable private fun ThumbOverlayButton(icon: ImageVector, desc: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = modifier.size(28.dp).background(smallButtonBackground(translucent = true), MaterialTheme.shapes.extraSmall),
    ) {
        Icon(icon, desc, tint = smallButtonContent(), modifier = Modifier.size(18.dp))
    }
}

/**
 * L'editeur d'un fond, dans sa bulle : un en-tete - le retour et le nom de la carte -, puis l'URL, la cle
 * d'API et la plage de zoom. "Enregistrer" n'apparait qu'une fois un champ change ; revenir sans
 * enregistrer annule.
 */
@Composable internal fun BasemapEditor(
    p: ProviderEntity, onBack: () -> Unit, onSave: (ProviderEntity) -> Unit, mbtilesDirPath: String?,
    /** La suppression de la carte, apres confirmation ; null quand elle ne se supprime pas d'ici. */
    onDelete: (() -> Unit)? = null,
) {
    var confirmDelete by remember(p.id) { mutableStateOf(false) }
    var name by remember(p.id) { mutableStateOf(p.name) }
    var url by remember(p.id) { mutableStateOf(p.urlTemplate) }
    var key by remember(p.id) { mutableStateOf(p.apiKey ?: "") }
    var zoom by remember(p.id) { mutableStateOf(p.minZoom.toFloat()..p.maxZoom.toFloat()) }
    val isMbtiles = p.type == "MBTILES"
    Column(Modifier.fillMaxWidth().testTag("basemap_bubble_editor")) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("basemap_bubble_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
            }
            Text(p.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
            with(ColumnScopeMarker) {
                if (isMbtiles) {
                    // Un MBTILES n'a ni URL ni cle : son fichier est fixe. Seul son nom se change.
                    FieldRow(stringResource(R.string.settings_field_name)) { SettingsTextField(name, "") { name = it } }
                } else {
                    FieldRow(stringResource(R.string.settings_field_url)) { SettingsTextField(url, "") { url = it } }
                    FieldRow(stringResource(R.string.settings_field_api_key)) { SettingsTextField(key, "") { key = it } }
                    // Plage de zoom servie par le fond, au curseur double dans une bulle qu'ouvre la fourchette :
                    // les niveaux vont de 0 a 22 et se choisissent l'un par rapport a l'autre. Meme libelle que
                    // l'ecran de telechargement.
                    RangeBubbleValueRow(
                        label = stringResource(R.string.offline_config_zoom_label),
                        value = "${zoom.start.toInt()} - ${zoom.endInclusive.toInt()}",
                        range = zoom, bounds = 0f..22f, steps = 21,
                        onRange = { zoom = it }, tag = "basemap_editor_zoom",
                    )
                }
                // Force de l'ombrage, propre au relief : enregistree apres un court repos du doigt, chaque
                // valeur reconstruisant le style de la carte.
                if (p.type == "DEM") {
                    var opacity by remember(p.id, p.opacityPct) { mutableFloatStateOf(p.opacityPct.toFloat()) }
                    SliderRow(
                        stringResource(R.string.settings_label_opacity), "${opacity.toInt()} %",
                        fraction = opacity / 100f, onFraction = { opacity = it * 100f },
                    )
                    LaunchedEffect(opacity) {
                        kotlinx.coroutines.delay(200)
                        if (opacity.toInt() != p.opacityPct) onSave(p.copy(opacityPct = opacity.toInt()))
                    }
                    if (p.opacityPct != DefaultDemOpacityPct) {
                        CardAction(stringResource(R.string.action_reset_defaults)) {
                            onSave(p.copy(opacityPct = DefaultDemOpacityPct))
                        }
                    }
                }
                if (isMbtiles) MbtilesDetails(p, mbtilesDirPath)
            }
            val minZoom = zoom.start.toInt()
            val maxZoom = zoom.endInclusive.toInt()
            val dirty = name != p.name || url != p.urlTemplate ||
                key != (p.apiKey ?: "") || minZoom != p.minZoom || maxZoom != p.maxZoom
            if (dirty) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        onSave(p.copy(name = name, urlTemplate = url, apiKey = key.ifBlank { null },
                            minZoom = minZoom, maxZoom = maxZoom))
                    },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) { Text(stringResource(R.string.action_save)) }
            }
            // Supprimer a gauche, Retour a droite - le meme geste que la fleche de l'en-tete.
            Row(
                Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onDelete != null) {
                    DeleteIconButton(stringResource(R.string.action_delete), onClick = { confirmDelete = true },
                        modifier = Modifier.testTag("basemap_editor_delete"))
                }
                Spacer(Modifier.weight(1f))
                OutlinedButton(onClick = onBack, modifier = Modifier.testTag("basemap_editor_back")) {
                    Text(stringResource(R.string.action_back))
                }
            }
        }
    }
    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.layer_delete_map_title)) },
            text = { Text(stringResource(R.string.layer_delete_map_text, p.name)) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() },
                    modifier = Modifier.testTag("basemap_editor_delete_confirm")) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

/** Ce qu'un MBTILES dit de lui en lecture seule : ses niveaux, son fichier, ses miniatures. */
@Composable private fun MbtilesDetails(p: ProviderEntity, mbtilesDirPath: String?) {
    // Plage de zoom reellement contenue dans le fichier (fixee au telechargement ou a l'import).
    Text(
        stringResource(R.string.settings_field_zoom_levels, p.minZoom, p.maxZoom),
        style = MaterialTheme.typography.bodyMedium, color = settingsPalette.subtle,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 2.dp),
    )
    // Chemin reel du fichier (urlTemplate ne porte que le nom, resolu via le dossier mbtiles).
    val fullPath = when {
        p.urlTemplate.startsWith("mbtiles://") -> p.urlTemplate.removePrefix("mbtiles://")
        mbtilesDirPath != null -> "$mbtilesDirPath/${p.urlTemplate}"
        else -> p.urlTemplate
    }
    Text(
        stringResource(R.string.settings_field_mbtiles_location, fullPath),
        style = MaterialTheme.typography.bodySmall, color = settingsPalette.subtle,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
    )
    // Miniatures generees a la fin du telechargement (SPEC section 6), affichees si presentes.
    val ctx = LocalContext.current
    val (locationFile, detailFile) = remember(p.id) { OfflineThumbnails.files(ctx, p.urlTemplate) }
    if (locationFile.exists() || detailFile.exists()) {
        Spacer(Modifier.height(8.dp))
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (locationFile.exists()) {
                ThumbColumn(stringResource(R.string.offline_thumb_location_title), locationFile, Modifier.fillMaxWidth(0.6f))
            }
            if (detailFile.exists()) {
                ThumbColumn(stringResource(R.string.offline_thumb_detail_title), detailFile, Modifier.fillMaxWidth())
            }
        }
    }
}
