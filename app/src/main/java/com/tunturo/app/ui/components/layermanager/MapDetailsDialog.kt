package com.tunturo.app.ui.components.layermanager

import android.text.format.Formatter
import com.tunturo.app.ui.points.OverlayInset
import com.tunturo.app.ui.points.OverlayIconButton
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import com.tunturo.app.ui.components.DeleteIconButton
import com.tunturo.app.ui.theme.secondaryButtonBorder
import com.tunturo.app.ui.theme.secondaryButtonColors
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tunturo.app.R
import com.tunturo.app.data.db.CompositeEntity
import com.tunturo.app.data.db.ProviderEntity
import com.tunturo.app.ui.settings.BasemapEditor
import com.tunturo.app.ui.settings.CompositeEditorDialog
import com.tunturo.app.ui.settings.ProvideSettingsPalette
import java.io.File

internal const val ExpandButtonTag = "layer_details_expand"

/** Cote de la miniature de l'info-bulle : plus grande que celle des reglages, qui faisait 64 dp. */
internal val DetailsThumbnailSize = 132.dp

/** La phrase qui decrit une carte dans son info-bulle. */
@Composable
internal fun descriptionText(description: MapDescription): String = when (description) {
    MapDescription.OnlineWorld -> stringResource(R.string.map_desc_online_world)
    MapDescription.OnlineCountry -> stringResource(R.string.map_desc_online_country)
    MapDescription.OnlineTransparent -> stringResource(R.string.map_desc_online_transparent)
    is MapDescription.Offline -> description.sizeBytes
        ?.let { stringResource(R.string.map_desc_offline, Formatter.formatShortFileSize(LocalContext.current, it)) }
        ?: stringResource(R.string.map_desc_offline_no_size)
    is MapDescription.Composite ->
        pluralStringResource(R.plurals.map_desc_composite, description.layerCount, description.layerCount)
}

/**
 * L'info-bulle d'une carte, sur les pages de cartes : sa miniature, son nom, ce qu'elle est, et les
 * boutons Editer et Activer / Desactiver. Une carte qui se supprime (importee, telechargee, composite) y
 * garde son bouton Supprimer, comme dans les reglages d'ou elle vient.
 */
@Composable
internal fun MapDetailsDialog(
    item: LayerItem, drawing: LayerDrawingContext,
    onEdit: () -> Unit, onToggle: () -> Unit, onDelete: (() -> Unit)?, onDismiss: () -> Unit,
) {
    val expandPlan = remember(item, drawing.providers) { expandedMapPlan(item, drawing.providers) }
    var expanded by remember { mutableStateOf(false) }
    if (expanded && expandPlan != null) {
        MapExpandedDialog(expandPlan, drawing.mbtilesDir, onDismiss = { expanded = false })
    }
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            modifier = Modifier.widthIn(max = 360.dp).testTag("layer_details"),
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        LayerThumbnail(item, drawing.providers, drawing.mbtilesDir, size = DetailsThumbnailSize, cornerRadius = 16.dp)
                        // Dans l'angle haut droit de la miniature, le meme bouton a la meme place que sur l'apercu
                        // de « Telecharger une carte » (choix de Luc, 2026-12-10) : il ouvre la carte en grand.
                        if (expandPlan != null) {
                            OverlayIconButton(Icons.Filled.Fullscreen, R.string.offline_thumb_expand,
                                onClick = { expanded = true },
                                modifier = Modifier.align(Alignment.TopEnd).padding(OverlayInset).testTag(ExpandButtonTag))
                        }
                    }
                    Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 3,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                }
                Text(
                    descriptionText(describe(item, offlineSizeBytes(item, drawing.mbtilesDir))),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // Sur une ligne, ecartes : la poubelle seule a gauche (celle de « Terminer l'enregistrement »,
                // cf. DeleteIconButton), puis Editer en contour vert a cote de l'action pleine. La poubelle
                // n'etant plus qu'une icone, les trois tiennent meme en allemand.
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onDelete != null) {
                        DeleteIconButton(stringResource(R.string.action_delete), onClick = onDelete,
                            modifier = Modifier.testTag("layer_details_delete"))
                    }
                    OutlinedButton(onClick = onEdit, colors = secondaryButtonColors(), border = secondaryButtonBorder(),
                        modifier = Modifier.testTag("layer_details_edit")) {
                        Text(stringResource(R.string.action_edit))
                    }
                    Button(onClick = onToggle, modifier = Modifier.testTag("layer_details_toggle")) {
                        Text(stringResource(if (item.enabled) R.string.action_deactivate else R.string.action_activate))
                    }
                }
            }
        }
    }
}

/**
 * L'editeur d'un fond, repris des reglages tel quel (nom, URL, cle, niveaux, opacite du relief, fichier
 * d'une carte hors ligne), dans une boite.
 */
@Composable
internal fun ProviderEditorDialog(
    provider: ProviderEntity, mbtilesDir: File, onSave: (ProviderEntity) -> Unit, onDismiss: () -> Unit,
    /** La suppression, offerte pour une carte en ligne (cf. LayerManagerPanel) ; null sinon. */
    onDelete: (() -> Unit)? = null,
) {
    // Largeur fixee, et non tiree du contenu : l'editeur des reglages remplit la largeur qu'on lui donne,
    // et une boite qui se regle sur lui ne trouve jamais sa taille (mise en page sans fin).
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Card(
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            modifier = Modifier.fillMaxWidth(0.9f).widthIn(max = 420.dp).testTag("layer_provider_editor"),
        ) {
            WithSettingsPalette {
                BasemapEditor(
                    provider, onBack = onDismiss,
                    onSave = { onSave(it); onDismiss() },
                    mbtilesDirPath = mbtilesDir.absolutePath,
                    onDelete = onDelete?.let { delete -> { delete(); onDismiss() } },
                )
            }
        }
    }
}

/** La creation ou l'edition d'un composite, la boite des reglages. */
@Composable
internal fun CompositeEditor(
    existing: CompositeEntity?, providers: List<ProviderEntity>,
    onSave: (CompositeEntity) -> Unit, onDismiss: () -> Unit,
) {
    WithSettingsPalette { CompositeEditorDialog(existing, providers, onSave = onSave, onDismiss = onDismiss) }
}

/** Les editeurs viennent des reglages et prennent leur palette, tiree du theme en cours. */
@Composable
internal fun WithSettingsPalette(content: @Composable () -> Unit) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    ProvideSettingsPalette(dark, content)
}
