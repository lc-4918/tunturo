package com.tunturo.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tunturo.app.R

/** Les etiquettes de test de la boite de sauvegarde. */
internal object BackupContentTags {
    const val Dialog = "backup_content_dialog"
    const val System = "backup_content_system"
    const val Maps = "backup_content_maps"
    const val Confirm = "backup_content_confirm"
}

/**
 * « Que voulez-vous inclure dans la sauvegarde ? » : deux sections l'une sous l'autre, Systeme puis
 * Cartes, chacune sa case a gauche et ce qu'elle enregistre a droite. Les deux sont cochees a l'ouverture ;
 * Enregistrer ne s'active que si l'une l'est.
 */
@Composable
internal fun BackupContentDialog(onConfirm: (BackupContent) -> Unit, onDismiss: () -> Unit) {
    var system by rememberSaveable { mutableStateOf(true) }
    var maps by rememberSaveable { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(BackupContentTags.Dialog),
        title = { Text(stringResource(R.string.backup_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BackupSection(
                    title = stringResource(R.string.settings_tab_general),
                    description = stringResource(R.string.backup_section_system_desc),
                    checked = system, onChecked = { system = it }, tag = BackupContentTags.System,
                )
                BackupSection(
                    title = stringResource(R.string.backup_section_maps),
                    description = stringResource(R.string.backup_section_maps_desc),
                    checked = maps, onChecked = { maps = it }, tag = BackupContentTags.Maps,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(BackupContent(system = system, maps = maps)) },
                enabled = system || maps,
                modifier = Modifier.testTag(BackupContentTags.Confirm),
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Une section : la case a gauche, le titre et la description a droite ; toute la section se touche. */
@Composable
private fun BackupSection(title: String, description: String, checked: Boolean, onChecked: (Boolean) -> Unit, tag: String) {
    Row(
        Modifier.fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChecked)
            .testTag(tag),
        verticalAlignment = Alignment.Top,
    ) {
        // La case suit la section entiere (toggleable) : elle ne prend pas le toucher elle-meme.
        Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.padding(top = 2.dp, end = 12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
