package com.tunturo.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tunturo.app.R

/** Les etiquettes de test d'une [SettingsPopup]. */
internal object SettingsPopupTags {
    const val Title = "settings_popup_title"
    const val Close = "settings_popup_close"
}

/**
 * Une fenetre de creation de carte, sur le modele de l'ecran « Telecharger une carte » : le fond bleute des
 * reglages, le titre en grand et la croix au coin pour fermer, les champs groupes dans des cartes blanches,
 * puis les boutons. La croix tient lieu d'Annuler : l'action reste seule en bouton plein.
 *
 * Sert a « Creer une carte hybride » et « Ajouter une carte en ligne ». A poser sous une palette des
 * reglages (cf. ProvideSettingsPalette).
 */
@Composable
internal fun SettingsPopup(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = settingsPalette
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            // Hauteur libre, bornee : la fenetre ne porte que quelques champs, et defile au-dela.
            modifier = modifier.fillMaxWidth(0.9f).widthIn(max = 440.dp).heightIn(max = 640.dp),
            shape = MaterialTheme.shapes.extraLarge, color = palette.screen,
        ) {
            Column(Modifier.fillMaxWidth()) {
                // La barre de titre de « Telecharger une carte » : la croix en haut, ou l'on cherche a fermer,
                // et le titre decale d'un demi-bouton pour que sa premiere ligne reste alignee sur elle.
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 6.dp, top = 8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(title, style = MaterialTheme.typography.titleLarge, color = palette.label,
                        modifier = Modifier.weight(1f).padding(top = 10.dp).testTag(SettingsPopupTags.Title))
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag(SettingsPopupTags.Close)) {
                        Icon(Icons.Filled.Close, stringResource(R.string.action_close), Modifier.size(22.dp),
                            tint = palette.subtle)
                    }
                }
                Column(
                    Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(start = 14.dp, end = 14.dp, top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content,
                )
                Row(
                    Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    content = actions,
                )
            }
        }
    }
}
