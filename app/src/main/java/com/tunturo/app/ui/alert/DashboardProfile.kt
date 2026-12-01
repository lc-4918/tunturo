package com.tunturo.app.ui.alert

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunturo.app.R
import com.tunturo.app.domain.geo.Format
import com.tunturo.app.domain.model.Sample
import com.tunturo.app.domain.geo.TrackMath
import com.tunturo.app.ui.profile.ProfileColors
import com.tunturo.app.ui.profile.ProfileStyleMath
import com.tunturo.app.ui.profile.ProfileZoom
import com.tunturo.app.ui.profile.cursorInfos
import com.tunturo.app.ui.profile.drawProfileBackground
import com.tunturo.app.ui.profile.drawProfileCursor
import com.tunturo.app.ui.profile.drawProfileLine
import com.tunturo.app.ui.profile.drawProfilePastille
import com.tunturo.app.ui.profile.drawXTicks
import com.tunturo.app.ui.profile.profileAreaBrush
import com.tunturo.app.ui.profile.profileColors
import com.tunturo.app.ui.profile.profileDistanceLabel
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** La portion affichee d'un profil, en metres depuis le debut de la trace. */
data class ProfileWindow(val start: Double, val end: Double) {
    val span: Double get() = end - start
    operator fun contains(x: Double): Boolean = x in start..end
}

/**
 * Les calculs du profil du tableau de bord : zoom, graduations, etiquette. Sans Android ni Compose : une
 * faute y est muette - un zoom qui derive sous les doigts, une etiquette posee sur la courbe.
 */
object DashboardProfileMath {

    /** Pas des graduations d'altitude, les plus fins d'abord. */
    private val TickSteps = listOf(5.0, 10.0, 20.0, 25.0, 50.0, 100.0, 200.0, 250.0, 500.0, 1000.0, 2000.0, 5000.0)

    /**
     * La portion vue, en metres, pour la fenetre de zoom [range] - des indices d'echantillons, comme les
     * tient [ProfileZoom] -, ou la trace entiere sans zoom.
     */
    fun viewOf(samples: List<Sample>, range: IntRange?): ProfileWindow {
        val first = range?.first?.coerceIn(0, samples.lastIndex) ?: 0
        val last = range?.last?.coerceIn(first, samples.lastIndex) ?: samples.lastIndex
        return ProfileWindow(samples[first].x, samples[last].x)
    }

    /**
     * La fenetre de zoom [range] recentree sur l'echantillon [index], de meme largeur, sans sortir des
     * [total] echantillons de la trace.
     */
    fun centerIndices(range: IntRange, total: Int, index: Int): IntRange {
        val length = range.last - range.first + 1
        val start = (index - length / 2).coerceIn(0, (total - length).coerceAtLeast(0))
        return start..(start + length - 1)
    }

    /**
     * Les graduations d'altitude, de [minZ] a [maxZ] : des valeurs rondes, quatre intervalles au plus. La
     * premiere est sous le point le plus bas, la derniere au-dessus du plus haut. Elles valent pour toute
     * la trace : le zoom ne les change pas, et une montee garde sa pente a l'oeil.
     */
    fun ticks(minZ: Double, maxZ: Double): List<Double> {
        val low = minOf(minZ, maxZ)
        val high = maxOf(minZ, maxZ, low + 1.0)
        val margin = (high - low) * 0.1
        val step = TickSteps.firstOrNull { ceil((high + margin) / it) - floor((low - margin) / it) <= 4 } ?: TickSteps.last()
        val first = floor((low - margin) / step) * step
        val last = ceil((high + margin) / step) * step
        val count = ((last - first) / step).roundToInt()
        return (0..count).map { first + it * step }
    }

    /**
     * La trace retournee : on la suit a l'envers, et le profil se lit dans le sens de la marche. Les
     * abscisses partent toujours du debut affiche.
     */
    fun mirrored(samples: List<Sample>): List<Sample> {
        if (samples.isEmpty()) return samples
        val sum = samples.first().x + samples.last().x
        return samples.asReversed().map { it.copy(x = sum - it.x, slope = -it.slope) }
    }

    /** L'abscisse retournee de la meme facon que [mirrored]. */
    fun mirroredX(samples: List<Sample>, x: Double): Double =
        if (samples.isEmpty()) x else samples.first().x + samples.last().x - x
}

/**
 * Le zoom et le curseur d'un profil du tableau de bord. Ils vivent hors du graphique : ses boutons - la vue
 * entiere, "Ma position" - se tiennent a cote du bouton du profil, hors du dessin, ou la pastille ne peut
 * pas passer dessous (cf. [DashboardProfileActions]).
 */
@Stable
class DashboardProfileState {
    /** La fenetre de zoom, en indices d'echantillons : celle du profil d'une trace (cf. ProfileZoom). */
    var zoom by mutableStateOf<IntRange?>(null)

    /** Le curseur deplace au doigt, ou null : il est alors sur la position. */
    var cursor by mutableStateOf<Double?>(null)
}

/** L'etat d'un profil, repris a zero quand la trace [key] change. */
@Composable
internal fun rememberDashboardProfileState(key: Any?): DashboardProfileState = remember(key) { DashboardProfileState() }

/** Hauteur du profil, fond gris compris. */
private val ProfileHeight = 110.dp


/**
 * Le profil altimetrique du tableau de bord.
 *
 * Le parcours entier, sur un fond gris arrondi : une aire en degrade et une ligne de la couleur de la
 * trace, la grille et ses altitudes a gauche, les distances du debut et de la fin en bas. Avec une
 * position [positionX], la partie deja parcourue s'attenue, un point et une ligne marquent ou l'on est,
 * et une etiquette dit le kilometre et l'altitude.
 *
 * Avec une position, le curseur se deplace : un doigt pose ou glisse sur le profil l'y amene, et
 * l'etiquette donne le kilometre et l'altitude du point vise. La partie attenuee reste celle reellement
 * parcourue. "Ma position" ramene le curseur sur la position.
 *
 * Il se zoome comme le profil d'une trace (cf. ProfileZoom) : ecarter les doigts, ou double-tap pour
 * grossir au point touche ; zoome, le bouton de la vue entiere y ramene. Le curseur sorti de la vue, une
 * fleche au bord dit a quelle distance il est.
 *
 * Les gestes poses sur lui sont les siens : ils ne tirent pas le panneau.
 */
@Composable
internal fun DashboardProfile(
    samples: List<Sample>,
    color: Color,
    imperial: Boolean,
    state: DashboardProfileState,
    modifier: Modifier = Modifier,
    positionX: Double? = null,
    /** Le reglage "Grille". */
    grid: Boolean = true,
    /** Le reglage "Statistiques du point courant" : ce que dit la pastille (cf. cursorInfos). */
    cursorInfosCsv: String = "dist,ele",
) {
    if (samples.size < 2) return
    val scheme = MaterialTheme.colorScheme
    val fullStart = samples.first().x
    val fullEnd = samples.last().x
    var zoom by state::zoom
    var cursor by state::cursor
    val movable = positionX != null
    val view = DashboardProfileMath.viewOf(samples, zoom)
    val unitFactor = if (imperial) 3.28084 else 1.0
    val ticks = remember(samples, imperial) {
        DashboardProfileMath.ticks(samples.minOf { it.z } * unitFactor, samples.maxOf { it.z } * unitFactor)
            .map { it / unitFactor }
    }
    val measurer = rememberTextMeasurer()
    val axisStyle = MaterialTheme.typography.labelSmall.copy(color = scheme.onSurfaceVariant, fontSize = 10.sp)
    val labelStyle = MaterialTheme.typography.labelMedium.copy(color = scheme.onSurface, fontSize = 12.sp)
    val total by rememberUpdatedState(samples.size)
    val currentView by rememberUpdatedState(view)
    val currentMovable by rememberUpdatedState(movable)
    val markerX = if (positionX == null) null else (cursor?.coerceIn(fullStart, fullEnd) ?: positionX)
    val colors = profileColors()
    // La pastille : les infos reglees du point sous le curseur.
    val pastille = markerX?.let { TrackMath.sampleAt(samples, it) }?.let { point ->
        cursorInfos(point, cursorInfosCsv, imperial).map { it.value }
    }

    Box(modifier.fillMaxWidth().height(ProfileHeight)) {
        Canvas(
            Modifier.fillMaxWidth().height(ProfileHeight)
                // Les gestes du profil d'une trace (cf. ElevationProfile) : le double-tap grossit au point
                // touche, l'ecartement des doigts zoome, un doigt deplace le curseur.
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { offset ->
                            if (currentMovable) cursor = xAt(offset.x, size.width.toFloat(), currentView)
                        },
                        onDoubleTap = { offset ->
                            zoom = ProfileZoom.window(zoom, total, 2f, fractionAt(offset.x, size.width.toFloat()))
                        },
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures(panZoomLock = false) { centroid, _, scale, _ ->
                        val width = size.width.toFloat()
                        if (scale != 1f) zoom = ProfileZoom.window(zoom, total, scale, fractionAt(centroid.x, width))
                        else if (currentMovable) cursor = xAt(centroid.x, width, currentView)
                    }
                },
        ) {
            drawProfile(
                samples, view, ticks, positionX, markerX, color, imperial, unitFactor, grid, pastille, colors,
                measurer = measurer, axisStyle = axisStyle, labelStyle = labelStyle,
            )
        }
    }
}

/**
 * Les boutons d'un profil du tableau de bord, poses a droite de son bouton "Masquer le profil" et non sur
 * le dessin : la pastille du point courant y passait dessous.
 *
 * - zoome, le retour a la vue entiere, celui du profil d'une trace ;
 * - "Ma position", des que le curseur a quitte la position ou que celle-ci n'est pas dans la vue.
 */
@Composable
internal fun DashboardProfileActions(
    state: DashboardProfileState,
    samples: List<Sample>,
    positionX: Double?,
    modifier: Modifier = Modifier,
) {
    if (samples.size < 2) return
    val view = DashboardProfileMath.viewOf(samples, state.zoom)
    val awayFromPosition = positionX != null && (state.cursor != null || positionX !in view)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (awayFromPosition) {
            ProfileChip(rememberVectorPainter(Icons.Filled.MyLocation), stringResource(R.string.dash_profile_my_position), null,
                Modifier.testTag("dashboard_profile_my_position")) {
                state.cursor = null
                state.zoom = state.zoom?.let { range ->
                    val index = samples.indexOfFirst { it.x >= positionX!! }.let { if (it < 0) samples.lastIndex else it }
                    DashboardProfileMath.centerIndices(range, samples.size, index)
                }
            }
        }
        if (state.zoom != null) {
            ProfileChip(painterResource(R.drawable.ic_profile_zoom_expand), null,
                stringResource(R.string.content_desc_profile_zoom_expand),
                Modifier.testTag("dashboard_profile_zoom_expand")) { state.zoom = null }
        }
    }
}

/** Un petit bouton d'un profil : il se detache du panneau par une ombre. */
@Composable
private fun ProfileChip(
    icon: Painter, label: String?, description: String?,
    modifier: Modifier = Modifier, onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier.shadow(2.dp, shape).clip(shape).background(scheme.surface).clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, description, Modifier.size(if (label == null) 18.dp else 14.dp), tint = scheme.onSurface)
        if (label != null) Text(label, style = MaterialTheme.typography.labelSmall, color = scheme.onSurface)
    }
}

/** Marges de la zone de trace, en dp : les altitudes a gauche, les distances en bas. */
private const val PadLeftDp = 34f
private const val PadRightDp = 6f
private const val PadTopDp = 6f
private const val PadBottomDp = 18f

private fun androidx.compose.ui.unit.Density.plotWidth(width: Float): Float =
    (width - (PadLeftDp + PadRightDp) * density).coerceAtLeast(1f)

private fun androidx.compose.ui.unit.Density.fractionAt(px: Float, width: Float): Float =
    ((px - PadLeftDp * density) / plotWidth(width)).coerceIn(0f, 1f)

private fun androidx.compose.ui.unit.Density.xAt(px: Float, width: Float, view: ProfileWindow): Double {
    val fraction = ((px - PadLeftDp * density) / plotWidth(width)).coerceIn(0f, 1f)
    return view.start + fraction * view.span
}

private fun DrawScope.drawProfile(
    samples: List<Sample>, view: ProfileWindow, ticks: List<Double>, positionX: Double?, markerPosition: Double?, color: Color,
    imperial: Boolean, unitFactor: Double, grid: Boolean, pastille: List<String>?, colors: ProfileColors,
    measurer: androidx.compose.ui.text.TextMeasurer, axisStyle: TextStyle, labelStyle: TextStyle,
) {
    val left = PadLeftDp.dp.toPx()
    val right = size.width - PadRightDp.dp.toPx()
    val top = PadTopDp.dp.toPx()
    val baseY = size.height - PadBottomDp.dp.toPx()
    val low = ticks.first()
    val high = ticks.last()
    fun sx(x: Double) = left + ((x - view.start) / view.span * (right - left)).toFloat()
    fun sy(z: Double) = baseY - ((z - low) / (high - low) * (baseY - top)).toFloat()

    drawProfileBackground(colors)
    // Les altitudes a gauche, toujours ; leurs lignes, si le reglage "Grille" les demande.
    ProfileStyleMath.gridLines(ticks, grid).forEach { z ->
        drawLine(colors.grid, Offset(left, sy(z)), Offset(right, sy(z)), strokeWidth = 1f)
    }
    ticks.forEach { z ->
        val text = measurer.measure("${(z * unitFactor).roundToInt()}", axisStyle)
        drawText(text, topLeft = Offset(left - 4.dp.toPx() - text.size.width, sy(z) - text.size.height / 2f))
    }
    // L'axe des distances : cinq ticks, et leurs kilometres (ou miles) depuis le debut de la trace.
    val xTicks = ProfileStyleMath.xTicks(view.start, view.end)
    val xs = xTicks.map { sx(it) }
    if (grid) xs.drop(1).dropLast(1).forEach { x -> drawLine(colors.grid, Offset(x, top), Offset(x, baseY), strokeWidth = 1f) }
    drawXTicks(xs, baseY, colors)
    val origin = samples.first().x
    xTicks.forEachIndexed { i, x ->
        val distance = (x - origin) / if (imperial) 1609.344 else 1000.0
        val text = measurer.measure(profileDistanceLabel(distance), axisStyle)
        val textX = when (i) {
            0 -> xs[i]
            xTicks.lastIndex -> xs[i] - text.size.width
            else -> xs[i] - text.size.width / 2f
        }
        drawText(text, topLeft = Offset(textX, size.height - text.size.height))
    }

    // Les points vus, et un de chaque cote : la courbe touche les deux bords de la fenetre.
    val firstIndex = (samples.indexOfFirst { it.x >= view.start } - 1).coerceAtLeast(0)
    val lastIndex = samples.indexOfLast { it.x <= view.end }.let { if (it < 0) samples.lastIndex else (it + 1).coerceAtMost(samples.lastIndex) }
    val visible = samples.subList(firstIndex, lastIndex + 1)
    val points = visible.map { Offset(sx(it.x), sy(it.z)) }
    val line = Path().apply { points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
    val area = Path().apply {
        addPath(line)
        lineTo(points.last().x, baseY)
        lineTo(points.first().x, baseY)
        close()
    }
    val gradient = profileAreaBrush(color, top, baseY)
    // L'attenuation suit la position reelle ; le curseur et sa pastille suivent le doigt.
    val fadeX = positionX?.takeIf { it in view }?.let { sx(it) }
    val inside = markerPosition != null && markerPosition in view
    val markerX = if (inside) sx(markerPosition!!) else 0f
    fun art(alpha: Float) {
        drawPath(area, gradient, alpha = alpha)
        drawProfileLine(line, color, alpha)
    }
    clipRect(left, 0f, right, size.height) {
        if (fadeX != null) {
            // Le deja parcouru s'attenue : ce qui compte est devant.
            clipRect(left, 0f, fadeX, size.height) { art(0.4f) }
            clipRect(fadeX, 0f, right, size.height) { art(1f) }
        } else if (positionX != null && positionX > view.end) {
            art(0.4f)
        } else {
            art(1f)
        }
    }

    if (markerPosition == null) return
    if (inside) {
        val markerY = sy(FollowProgressMath.altitudeAt(samples, markerPosition))
        drawProfileCursor(markerX, markerY, top, baseY, color, colors)
        val lines = pastille.orEmpty().mapIndexed { i, text ->
            measurer.measure(text, if (i == 0) labelStyle.copy(fontWeight = FontWeight.Bold) else labelStyle)
        }
        drawProfilePastille(lines, markerX, markerY, points, left, right, color, colors)
    } else {
        // Le curseur hors de la vue : une fleche au bord, et la distance qui l'en separe.
        val before = markerPosition < view.start
        val edgeX = if (before) left + 4.dp.toPx() else right - 4.dp.toPx()
        val midY = (top + baseY) / 2
        val arrow = 12.dp.toPx()
        val half = 9.dp.toPx()
        val direction = if (before) 1f else -1f
        drawPath(Path().apply {
            moveTo(edgeX, midY)
            lineTo(edgeX + direction * arrow, midY - half)
            lineTo(edgeX + direction * arrow, midY + half)
            close()
        }, color)
        val gap = if (before) view.start - markerPosition else markerPosition - view.end
        val text = measurer.measure(Format.shortDistance(gap, imperial), axisStyle.copy(color = colors.marker, fontWeight = FontWeight.SemiBold))
        val textX = if (before) edgeX + arrow + 4.dp.toPx() else edgeX - arrow - 4.dp.toPx() - text.size.width
        val textTop = midY - text.size.height / 2f
        drawRoundRect(colors.surface.copy(alpha = 0.85f), Offset(textX - 2.dp.toPx(), textTop),
            Size(text.size.width + 4.dp.toPx(), text.size.height.toFloat()), CornerRadius(4.dp.toPx()))
        drawText(text, topLeft = Offset(textX, textTop))
    }
}
