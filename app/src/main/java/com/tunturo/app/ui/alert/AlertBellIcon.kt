package com.tunturo.app.ui.alert

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.tunturo.app.ui.routes.MapChromeActive

/**
 * La cloche de l'alerte d'eloignement, la meme dans le tableau de bord et dans le menu de l'itineraire :
 * pleine et de la couleur des commandes en marche quand elle est allumee, en contour gris sinon. En alerte
 * ([alerting]), rouge, et elle sonne (cf. [ringing]).
 */
@Composable
fun AlertBellIcon(on: Boolean, description: String?, modifier: Modifier = Modifier, alerting: Boolean = false) {
    Icon(
        if (on) Icons.Filled.NotificationsActive else Icons.Outlined.NotificationsNone,
        description,
        modifier.ringing(alerting),
        tint = when {
            alerting -> MaterialTheme.colorScheme.error
            on -> MapChromeActive
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
    )
}
