package com.tunturo.app.ui.nav

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.tunturo.app.ui.routes.MainScreen
import com.tunturo.app.routing.offline.ZoneUpdateNotice
import com.tunturo.app.ui.settings.SETTINGS_TAB_ZONES
import com.tunturo.app.ui.settings.SettingsScreen
import com.tunturo.app.update.ReleaseInfo
import com.tunturo.app.update.UpdateCheck
import com.tunturo.app.update.UpdateFlow
import com.tunturo.app.update.UpdateManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/**
 * Les réglages s'affichent en superposition (Box), sans détruire MainScreen ni la carte.
 * Évite la réinitialisation de la MapView (zoom/flicker) et les transitions de NavHost.
 */
@Composable
fun AppRoot(autoCheckUpdates: Boolean) {
    var showSettings by rememberSaveable { mutableStateOf(false) }
    // La notification "zone a mettre a jour" touchee : les reglages s'ouvrent sur l'onglet Carte, sous le calcul d'itineraire,
    // ou sont les zones (cf. ZoneUpdateCheck).
    var requestedSettingsTab by rememberSaveable { mutableStateOf<Int?>(null) }
    val openZonesPending by ZoneUpdateNotice.openZonesPending.collectAsState()
    LaunchedEffect(openZonesPending) {
        if (openZonesPending && ZoneUpdateNotice.consumeOpenZones()) {
            requestedSettingsTab = SETTINGS_TAB_ZONES
            showSettings = true
        }
    }
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
        MainScreen(onSettings = { showSettings = true }, settingsOpen = showSettings)
        if (showSettings) {
            BackHandler { showSettings = false }
            SettingsScreen(
                onBack = { showSettings = false },
                requestedTab = requestedSettingsTab,
                onRequestedTabShown = { requestedSettingsTab = null },
            )
        }
    }

    // Verification au demarrage, une seule fois par lancement : la cle du remember ne depend de rien, donc
    // ni un aller-retour dans les reglages ni une rotation ne la relancent. Silencieuse par nature : ni
    // erreur reseau ni "aucune mise a jour" ne sont montrees ici, contrairement au bouton des reglages.
    var pending by remember { mutableStateOf<ReleaseInfo?>(null) }
    var done by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(autoCheckUpdates) {
        if (!autoCheckUpdates || done || !UpdateManager.isSupported) return@LaunchedEffect
        done = true
        (UpdateManager.check() as? UpdateCheck.Available)?.let { pending = it.release }
    }
    UpdateFlow(release = pending, onDone = { pending = null })
}
