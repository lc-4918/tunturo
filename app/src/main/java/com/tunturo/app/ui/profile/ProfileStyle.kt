package com.tunturo.app.ui.profile

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp

/**
 * Le style commun des profils altimetriques : ceux du tableau de bord, du drawer d'une trace et du calcul
 * d'itineraire se dessinent tous ici, pour se ressembler.
 *
 * Un fond gris arrondi ; la grille, quand le reglage "Grille" la demande ; des ticks sur l'axe des
 * distances ; une aire en degrade de la couleur du trait - ou par pente, quand la trace l'est - et un
 * trait de 2 dp ; un curseur, ligne et rond cercle ; et, la ou on la veut, la pastille du point courant.
 */

/** Les couleurs d'un profil, toutes du theme sauf celle du trait. */
@Immutable
data class ProfileColors(
    val background: Color,
    val grid: Color,
    val axisText: Color,
    val marker: Color,
    val surface: Color,
)

/** Les couleurs du theme pour un profil. */
@Composable
fun profileColors(): ProfileColors {
    val scheme = MaterialTheme.colorScheme
    return ProfileColors(
        background = scheme.surfaceContainerLow,
        grid = scheme.onSurfaceVariant.copy(alpha = 0.3f),
        axisText = scheme.onSurfaceVariant,
        marker = scheme.onSurface,
        surface = scheme.surface,
    )
}

/** La pastille peut deborder du dessin d'autant, vers le haut. */
val ProfileLabelOverflow = 14.dp

/** Nombre d'intervalles de l'axe des distances : cinq ticks, debut et fin compris. */
const val ProfileXIntervals = 4

/** L'emplacement de la pastille, en pixels : son coin haut gauche. */
data class LabelSpot(val left: Float, val top: Float)

/**
 * Les calculs du style, sans Android : une faute y est muette - une pastille posee sous le pouce, une
 * grille qui ignore son reglage.
 */
object ProfileStyleMath {

    /** Les abscisses des ticks, de [start] a [end], regulierement espacees. */
    fun xTicks(start: Double, end: Double, intervals: Int = ProfileXIntervals): List<Double> =
        (0..intervals).map { start + (end - start) * it / intervals }

    /** Les altitudes ou tracer une ligne de grille : aucune quand le reglage "Grille" est eteint. */
    fun gridLines(ticks: List<Double>, grid: Boolean): List<Double> = if (grid) ticks else emptyList()

    /**
     * Ou poser la pastille, une boite de [boxWidth] sur [boxHeight], pres du curseur [markerX].
     *
     * **Jamais sous la courbe** [curve] (ses points, en pixels) : on lit le profil le pouce pose dessous,
     * et une pastille sous le trace serait sous le doigt. Elle se pose donc au-dessus de la courbe, sur
     * toute sa largeur - a droite du curseur, sinon a gauche, sinon centree -, avec le droit de deborder
     * du dessin de [overflowPx] vers le haut. Faute de place, elle se cale au plus haut permis.
     *
     * Le rond du curseur, centre en [markerY] et de rayon [markerRadiusPx], depasse du trait : il compte
     * comme la courbe, et la pastille ne le cache pas.
     */
    fun labelSpot(
        markerX: Float, curve: List<Offset>, plotLeft: Float, plotRight: Float,
        boxWidth: Float, boxHeight: Float, overflowPx: Float, gapPx: Float,
        markerY: Float? = null, markerRadiusPx: Float = 0f,
    ): LabelSpot {
        val xs = listOf(markerX + gapPx, markerX - gapPx - boxWidth, markerX - boxWidth / 2)
            .map { it.coerceIn(plotLeft + 2f, (plotRight - boxWidth - 2f).coerceAtLeast(plotLeft + 2f)) }
        // Le point le plus haut de la courbe sous la boite (le y le plus petit).
        fun highest(left: Float): Float {
            var highest = Float.POSITIVE_INFINITY
            curve.forEach { p -> if (p.x >= left - 2f && p.x <= left + boxWidth + 2f) highest = minOf(highest, p.y) }
            if (markerY != null && markerX >= left - markerRadiusPx - 2f && markerX <= left + boxWidth + markerRadiusPx + 2f) {
                highest = minOf(highest, markerY - markerRadiusPx)
            }
            return highest
        }
        val ceiling = -overflowPx
        xs.forEach { left ->
            val highest = highest(left)
            // Pas de courbe sous la boite : elle se pose en haut du dessin.
            if (highest == Float.POSITIVE_INFINITY) return LabelSpot(left, 0f)
            val top = highest - boxHeight - 4f
            if (top >= ceiling) return LabelSpot(left, top)
        }
        // Pas de place au-dessus : le plus haut permis, la ou la courbe est la plus basse.
        val left = xs.maxByOrNull { highest(it) } ?: xs.first()
        return LabelSpot(left, ceiling)
    }
}

/** Le libelle d'un tick de distance : une decimale sous 10, aucune au-dela. */
fun profileDistanceLabel(km: Double): String =
    if (km < 10) "%.1f".format(km) else "${Math.round(km)}"

/** Le fond d'un profil : gris, arrondi. */
fun DrawScope.drawProfileBackground(colors: ProfileColors) {
    drawRoundRect(colors.background, size = size, cornerRadius = CornerRadius(12.dp.toPx()))
}

/** Un petit trait sous la ligne de base, a chaque tick de l'axe des distances. */
fun DrawScope.drawXTicks(xs: List<Float>, baseY: Float, colors: ProfileColors) {
    val length = 3.dp.toPx()
    xs.forEach { x -> drawLine(colors.axisText, Offset(x, baseY), Offset(x, baseY + length), strokeWidth = 1.dp.toPx()) }
}

/** L'aire en degrade de la couleur du trait, plus soutenue en haut. */
fun profileAreaBrush(color: Color, top: Float, baseY: Float): Brush =
    Brush.verticalGradient(listOf(color.copy(alpha = 0.45f), color.copy(alpha = 0.08f)), startY = top, endY = baseY)

/** Le trait du profil : 2 dp, de la couleur de la trace. */
fun DrawScope.drawProfileLine(line: Path, color: Color, alpha: Float = 1f) {
    drawPath(line, color, alpha = alpha, style = Stroke(width = 2.dp.toPx()))
}

/** Rayon du rond du curseur, et epaisseur de son cercle. */
private val CursorDotRadius = 5.dp
private val CursorDotStroke = 2.5.dp

/** Le curseur : une ligne verticale et un rond cercle de la couleur du trait. */
fun DrawScope.drawProfileCursor(x: Float, y: Float, top: Float, baseY: Float, color: Color, colors: ProfileColors) {
    drawLine(colors.marker, Offset(x, top), Offset(x, baseY), strokeWidth = 1.5.dp.toPx())
    drawProfileCursorDot(x, y, color, colors)
}

/** Le rond du curseur seul : redessine par-dessus la pastille, il n'est jamais cache. */
private fun DrawScope.drawProfileCursorDot(x: Float, y: Float, color: Color, colors: ProfileColors) {
    drawCircle(colors.surface, radius = CursorDotRadius.toPx(), center = Offset(x, y))
    drawCircle(color, radius = CursorDotRadius.toPx(), center = Offset(x, y), style = Stroke(width = CursorDotStroke.toPx()))
}

/**
 * La pastille du point courant, une ligne par info, posee par [ProfileStyleMath.labelSpot] : jamais sous
 * la courbe ni sur le rond du curseur en ([markerX], [markerY]), quitte a deborder du dessin vers le haut.
 * Faute de place, le rond est redessine par-dessus : la position reste visible.
 */
fun DrawScope.drawProfilePastille(
    lines: List<TextLayoutResult>, markerX: Float, markerY: Float, curve: List<Offset>, plotLeft: Float, plotRight: Float,
    color: Color, colors: ProfileColors,
) {
    if (lines.isEmpty()) return
    val padding = 6.dp.toPx()
    val boxWidth = lines.maxOf { it.size.width } + 2 * padding
    val boxHeight = lines.sumOf { it.size.height }.toFloat() + 4.dp.toPx()
    val spot = ProfileStyleMath.labelSpot(
        markerX, curve, plotLeft, plotRight, boxWidth, boxHeight, ProfileLabelOverflow.toPx(), 8.dp.toPx(),
        markerY = markerY, markerRadiusPx = (CursorDotRadius + CursorDotStroke / 2).toPx(),
    )
    val corner = CornerRadius(7.dp.toPx())
    drawRoundRect(colors.surface.copy(alpha = 0.95f), Offset(spot.left, spot.top), Size(boxWidth, boxHeight), corner)
    drawRoundRect(color.copy(alpha = 0.6f), Offset(spot.left, spot.top), Size(boxWidth, boxHeight), corner, style = Stroke(1f))
    var y = spot.top + 2.dp.toPx()
    lines.forEach { line ->
        drawText(line, topLeft = Offset(spot.left + (boxWidth - line.size.width) / 2, y))
        y += line.size.height
    }
    val dotReach = (CursorDotRadius + CursorDotStroke / 2).toPx()
    val covered = markerX + dotReach > spot.left && markerX - dotReach < spot.left + boxWidth &&
        markerY + dotReach > spot.top && markerY - dotReach < spot.top + boxHeight
    if (covered) drawProfileCursorDot(markerX, markerY, color, colors)
}
