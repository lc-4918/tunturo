package com.tunturo.app.ui.components.layermanager

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tunturo.app.R
import com.tunturo.app.data.db.ProviderEntity
import com.tunturo.app.map.StyleBuilder
import com.tunturo.app.map.offline.Bbox
import com.tunturo.app.map.offline.OfflineThumbnails
import com.tunturo.app.ui.components.MapController
import com.tunturo.app.ui.components.MapLibreView
import com.tunturo.app.ui.points.OverlayIconButton
import com.tunturo.app.ui.settings.BasemapPreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal const val ExpandedMapTag = "layer_expanded_map"

/**
 * Ce que montre la carte en grand : les fonds a dessiner (un fond seul, ou l'arriere-plan et le premier
 * plan d'un composite) et ou se poser.
 */
internal data class ExpandedMapPlan(
    val base: ProviderEntity,
    val overlay: ProviderEntity?,
    val overlayOpacity: Float,
    val dem: ProviderEntity?,
)

/**
 * Les fonds a dessiner pour une carte, comme la carte principale les dessinerait (cf. MainViewModel.buildStyle) ;
 * null pour ce qui ne se montre pas seul - le relief, ombrage sans fond.
 */
internal fun expandedMapPlan(item: LayerItem, providers: List<ProviderEntity>): ExpandedMapPlan? = when (item) {
    is LayerItem.Provider -> item.provider.takeIf { it.type != "DEM" }?.let { ExpandedMapPlan(it, null, 1f, null) }
    is LayerItem.Composite -> {
        val background = providers.firstOrNull { it.id == item.composite.backgroundProviderId }?.takeIf { it.type != "DEM" }
        val foreground = providers.firstOrNull { it.id == item.composite.foregroundProviderId }
        background?.let {
            ExpandedMapPlan(
                base = it,
                overlay = foreground?.takeIf { f -> f.type != "DEM" },
                overlayOpacity = item.composite.foregroundOpacity,
                dem = foreground?.takeIf { f -> f.type == "DEM" },
            )
        }
    }
}

/**
 * La carte en grand, ouverte par le bouton d'agrandissement de la miniature : la meme fenetre que celle de
 * la miniature de « Telecharger une carte le long de la trace » - une vraie carte, ou l'on zoome et se
 * deplace, presque plein ecran, fermee par sa croix. Elle se pose ou la miniature a ete prise : l'emprise
 * d'une carte hors ligne, l'endroit de l'apercu (son pays, ou Grenoble) pour une carte en ligne.
 */
@Composable
internal fun MapExpandedDialog(plan: ExpandedMapPlan, mbtilesDir: File, onDismiss: () -> Unit) {
    val style by produceState<StyleBuilder.Result?>(null, plan, mbtilesDir) {
        value = runCatching {
            StyleBuilder.build(
                plan.base, listOfNotNull(plan.overlay), plan.dem, mbtilesDir,
                overlayOpacities = plan.overlay?.let { mapOf(it.id to plan.overlayOpacity) } ?: emptyMap(),
            )
        }.getOrNull()
    }
    // L'emprise d'une carte hors ligne se lit dans son fichier, hors du fil de l'interface.
    val offlineBounds by produceState<Bbox?>(null, plan.base.id, mbtilesDir) {
        if (plan.base.type == "MBTILES") {
            value = withContext(Dispatchers.IO) { OfflineThumbnails.bounds(mbtilesFileOf(plan.base, mbtilesDir)) }
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxWidth(0.95f).fillMaxHeight(0.88f).clip(MaterialTheme.shapes.large)
                .background(MaterialTheme.colorScheme.surface).testTag(ExpandedMapTag),
            contentAlignment = Alignment.Center,
        ) {
            val current = style
            if (current == null) {
                CircularProgressIndicator()
            } else {
                val controller = remember { MapController() }
                var ready by remember { mutableIntStateOf(0) }
                LaunchedEffect(ready, offlineBounds) {
                    if (ready == 0) return@LaunchedEffect
                    val bounds = offlineBounds
                    if (bounds != null) {
                        // L'emprise de la carte hors ligne, dessinee ici seulement : la miniature n'en a plus.
                        controller.setFootprint(bounds)
                        controller.fitTo(bounds.west, bounds.south, bounds.east, bounds.north)
                    } else {
                        val (lat, lon) = BasemapPreview.spot(plan.base)
                        val zoom = BasemapPreview.PreviewZoom.coerceIn(plan.base.minZoom, plan.base.maxZoom.coerceAtLeast(plan.base.minZoom))
                        controller.moveTo(lat, lon, zoom.toDouble())
                    }
                }
                MapLibreView(
                    modifier = Modifier.fillMaxSize(), controller = controller,
                    styleJson = current.styleJson,
                    gesturesEnabled = true, destroyOnDispose = true,
                    onReady = { ready++ },
                )
            }
            OverlayIconButton(Icons.Filled.Close, R.string.action_close, onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp))
        }
    }
}
