package com.tunturo.app.ui.recording

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.tunturo.app.domain.geo.RecordingPhase
import com.tunturo.app.ui.routes.HaloPulseMs
import com.tunturo.app.ui.routes.MapChrome
import com.tunturo.app.ui.routes.ReliefCornerFraction
import com.tunturo.app.ui.routes.ReliefFaceInset
import com.tunturo.app.ui.routes.centeredSquare
import com.tunturo.app.ui.routes.drawShadowedCircle
import com.tunturo.app.ui.routes.haloAlpha
import com.tunturo.app.ui.routes.haloProgress
import com.tunturo.app.ui.routes.haloSpreadFraction
import com.tunturo.app.ui.routes.rememberAnimationsEnabled
import com.tunturo.app.ui.routes.roundedSquarePath

/*
 * La sphere rouge du bouton d'enregistrement, d'apres la maquette bouton_enregistrement.html : degrade
 * radial, reflet speculaire, ombre portee - du vrai relief -, et une onde rouge qui pulse autour tant que
 * les positions s'enregistrent.
 *
 * Le rouge est ecrit en dur, comme celui de la cloche en alerte (cf. OffTrackAlertColor) : c'est une
 * couleur d'ETAT, celle de tout magnetophone, et non une couleur du theme.
 */

/** Le rouge de la sphere : reflet, teinte, ombre du bas. */
private val GemLight = Color(0xFFFF9D92)
private val GemRed = Color(0xFFE53935)
private val GemDark = Color(0xFF9B1515)

/** L'ombre portee de la sphere (0 3px 7px, rouge tres sombre a 55 %). */
private val GemShadow = Color(0xFF6E0A0A).copy(alpha = 0.55f)

/** Diametre de la sphere, en part du cote du bouton (36 % dans la maquette). */
internal const val GemDiameterFraction = 0.36f

/**
 * L'onde ne pulse QUE pendant l'enregistrement : en pause, la sphere seule dit qu'un parcours attend sans
 * rien recevoir, et les animations coupees la figent (cf. rememberAnimationsEnabled).
 */
internal fun recordHaloShown(phase: RecordingPhase, animationsEnabled: Boolean): Boolean =
    animationsEnabled && phase == RecordingPhase.RECORDING

/**
 * La sphere, dessinee dans un carre de la taille du bouton (cf. MapChrome.buttonSize) : c'est a lui qu'elle
 * et son onde se mesurent. En relief, l'onde est clippee a la face, comme dans la maquette ; a plat, elle
 * s'etale librement sur la carte.
 */
@Composable
internal fun RecordGem(phase: RecordingPhase, chrome: MapChrome, modifier: Modifier = Modifier) {
    val pulse = rememberHalo(recordHaloShown(phase, rememberAnimationsEnabled()))
    val raised = chrome.raised
    Canvas(modifier.size(chrome.buttonSize)) {
        val (topLeft, side) = centeredSquare(size.minDimension)
        val progress = pulse?.let { haloProgress(it.value) }
        if (raised) {
            val inset = ReliefFaceInset.toPx()
            val face = roundedSquarePath(
                topLeft + Offset(inset, inset), side - 2 * inset,
                (side * ReliefCornerFraction - inset).coerceAtLeast(0f),
            )
            clipPath(face) { drawHalo(side, progress) }
        } else {
            drawHalo(side, progress)
        }
        drawSphere(side * GemDiameterFraction)
    }
}

/** La progression lineaire de l'onde (0 -> 1, en boucle), ou null quand elle ne pulse pas. */
@Composable
private fun rememberHalo(shown: Boolean): State<Float>? {
    if (!shown) return null
    return rememberInfiniteTransition(label = "record_halo").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(HaloPulseMs, easing = LinearEasing), RepeatMode.Restart),
        label = "record_halo_progress",
    )
}

/** L'onde : un anneau plein qui s'etale autour de la sphere en s'effacant. */
private fun DrawScope.drawHalo(side: Float, progress: Float?) {
    if (progress == null) return
    val radius = side * GemDiameterFraction / 2 + side * haloSpreadFraction(progress)
    drawCircle(GemRed.copy(alpha = haloAlpha(progress)), radius, center)
}

/** La sphere de diametre [diameter], centree : ombre portee, degrade radial, ombre interne, reflet. */
private fun DrawScope.drawSphere(diameter: Float) {
    val radius = diameter / 2
    val topLeft = center - Offset(radius, radius)
    drawShadowedCircle(center, radius, GemRed, GemShadow, dy = 3.dp.toPx(), blur = 3.5.dp.toPx())
    // radial-gradient(circle at 35% 30%) : jusqu'au coin le plus lointain, soit 0,955 diametre.
    drawCircle(
        Brush.radialGradient(
            0f to GemLight, 0.45f to GemRed, 1f to GemDark,
            center = topLeft + Offset(diameter * 0.35f, diameter * 0.30f),
            radius = diameter * 0.955f,
        ),
        radius, center,
    )
    // L'ombre interne du bas (inset 0 -2px 3px, noir 25 %).
    drawCircle(
        Brush.verticalGradient(
            0.7f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.25f),
            startY = topLeft.y, endY = topLeft.y + diameter,
        ),
        radius, center,
    )
    // Le reflet speculaire : une ellipse blanche, en haut a gauche, inclinee de -30 degres.
    val glintSize = Size(diameter * 0.36f, diameter * 0.22f)
    val glintTopLeft = topLeft + Offset(diameter * 0.20f, diameter * 0.14f)
    rotate(-30f, glintTopLeft + Offset(glintSize.width / 2, glintSize.height / 2)) {
        drawOval(Color.White.copy(alpha = 0.75f), glintTopLeft, glintSize)
    }
}
