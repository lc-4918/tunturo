package com.tunturo.app.ui.routes

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import com.tunturo.app.data.db.LayerEntity
import com.tunturo.app.location.TrackWatch
import com.tunturo.app.ui.components.EMPHASIS_FOLLOWED
import com.tunturo.app.ui.components.EMPHASIS_SELECTED
import com.tunturo.app.ui.components.FollowShine
import com.tunturo.app.ui.components.MapController
import com.tunturo.app.ui.components.RenderLayer
import com.tunturo.app.ui.components.SlopeLines
import com.tunturo.app.ui.components.TrackEmphasis
import com.tunturo.app.ui.profile.SlopeRamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Couleur d'une trace suivie dont la couche n'est plus dans la bibliotheque. */
private const val FollowedFallbackColor = "#1F6FB2"

/**
 * Les traces mises au premier plan sur la carte (cf. TrackEmphasis) : la trace selectionnee - profil
 * ouvert, statistiques de voies, ou un de ses marqueurs touche - et la trace suivie, dont la brillance
 * court le long du lisere dans le sens ou on la parcourt.
 *
 * La brillance avance au rythme des images de l'ecran : elle s'arrete d'elle-meme quand l'application
 * passe en arriere-plan ou l'ecran s'eteint, et reste figee quand les animations du systeme sont coupees
 * (reglage d'accessibilite).
 */
@Composable
fun TrackEmphasisEffect(
    controller: MapController,
    selectedLayerId: Long?,
    followed: TrackWatch.Followed?,
    direction: Int,
    layers: List<LayerEntity>,
    renderLayers: List<RenderLayer>,
    styleTick: Int,
    /** Le parcours de l'itineraire porte le reflet de la trace suivie (cf. MapController.setRouteFollowed). */
    routeShownAsFollowed: Boolean = false,
) {
    val followedKey = followed?.let { "ly${it.layerId}" }
    val selectedKey = TrackEmphasis.selectedKey(selectedLayerId?.let { "ly$it" }, followedKey)
    val shown = renderLayers.map { it.key }.toSet()

    LaunchedEffect(selectedKey, shown, styleTick) {
        controller.setEmphasizedTrack(EMPHASIS_SELECTED, selectedKey?.takeIf { it in shown })
    }

    // La trace suivie, depuis sa couche si la carte l'affiche, sinon depuis ses propres echantillons.
    val followedLayer = followed?.let { f -> layers.firstOrNull { it.id == f.layerId } }
    LaunchedEffect(followed, followedKey in shown, followedLayer?.color, followedLayer?.slopeColored, styleTick) {
        val f = followed
        if (f == null) { controller.setEmphasizedTrack(EMPHASIS_FOLLOWED, null); return@LaunchedEffect }
        val color = followedLayer?.color ?: FollowedFallbackColor
        if (followedKey in shown) {
            controller.setEmphasizedTrack(EMPHASIS_FOLLOWED, followedKey, fallbackColor = color, shine = true)
            return@LaunchedEffect
        }
        val geoJson = withContext(Dispatchers.Default) {
            val classTenths = if (followedLayer?.slopeColored == true) SlopeRamp.DefaultClassTenths else null
            val features = SlopeLines.features(f.samples, classTenths, color)
            """{"type":"FeatureCollection","features":[$features]}"""
        }
        controller.setEmphasizedTrack(EMPHASIS_FOLLOWED, null, geoJson, color, shine = true)
    }

    val context = LocalContext.current
    val animationsEnabled = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    val forward by rememberUpdatedState(direction >= 0)
    val shining = followed != null || routeShownAsFollowed
    LaunchedEffect(shining, animationsEnabled) {
        if (!shining) return@LaunchedEffect
        if (!animationsEnabled) { controller.setFollowShinePhase(0, forward); return@LaunchedEffect }
        val startNanos = withFrameNanos { it }
        while (true) {
            val elapsedMs = (withFrameNanos { it } - startNanos) / 1_000_000
            // Sans effet tant que le motif ne change pas : la carte ne se redessine qu'au pas de FollowShine.
            controller.setFollowShinePhase(FollowShine.phaseAt(elapsedMs), forward)
        }
    }
}
