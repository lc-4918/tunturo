package com.tunturo.app.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tunturo.app.ui.theme.TunturoIcons

/**
 * Le bouton de suppression : la poubelle de l'application, rouge, sans aplat - celle de "Reinitialiser" du
 * calcul d'itineraire, retenue comme modele (choix de Luc, 2026-11-29). Partout ou un bouton supprime ce
 * qu'on regarde : un enregistrement qu'on ne range pas, une carte.
 */
@Composable
fun DeleteIconButton(contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(TunturoIcons.Trash, contentDescription, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.error)
    }
}
