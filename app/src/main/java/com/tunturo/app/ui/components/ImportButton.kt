package com.tunturo.app.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tunturo.app.R

/** La hauteur du bouton "Importer", celle des boutons de la barre du bas du menu lateral. */
internal val ImportButtonHeight = 42.dp

/**
 * Le bouton "Importer" : une pilule pleine a la couleur d'accent, l'icone d'import et le libelle en gras.
 * Celui de la barre du bas du menu lateral (la bibliotheque).
 */
@Composable
internal fun ImportButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        modifier = modifier.height(ImportButtonHeight),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp, pressedElevation = 1.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        Icon(painterResource(R.drawable.ic_settings_import), null, Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.action_import), fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
