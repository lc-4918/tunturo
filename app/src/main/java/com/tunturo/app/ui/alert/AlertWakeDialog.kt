package com.tunturo.app.ui.alert

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.tunturo.app.R
import com.tunturo.app.location.AlertWakeScreen
import com.tunturo.app.ui.theme.brandedText

/**
 * "Pour que l'ecran s'allume, il faut l'autoriser." Ouverte quand on allume le son, depuis les reglages ou
 * depuis le menu de l'itineraire.
 *
 * Le son reste allume quoi qu'on reponde : l'autorisation ne conditionne pas la sonnerie mais le seul
 * reveil de l'ecran, et refuser doit laisser une alerte qui sonne plutot qu'un reglage annule dans le
 * dos de qui vient de l'allumer (cf. AlertWakeScreen).
 */
@Composable
fun AlertWakeDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_off_track_wake_title)) },
        text = { Text(brandedText(stringResource(R.string.settings_off_track_wake_text))) },
        confirmButton = {
            TextButton(onClick = { onDismiss(); AlertWakeScreen.openSettings(context) }) {
                Text(stringResource(R.string.settings_off_track_wake_open))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.update_action_later)) }
        },
    )
}
