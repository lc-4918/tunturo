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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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

/** Entre la pastille et le haut du graphique : la place du rond du curseur pose sur un sommet. */
private val ProfileLabelGap = 6.dp

/** Au-dessus de la pastille, avant ce qui precede le graphique. */
private val ProfileLabelTopMargin = 2.dp

/** Entre deux infos d'une meme ligne de la pastille. */
private val ProfileLabelInfoGap = 8.dp

private val ProfileLabelPadding = 6.dp

/** Nombre d'intervalles de l'axe des distances : cinq ticks, debut et fin compris. */
const val ProfileXIntervals = 4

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
     * Les infos de la pastille, de largeurs [widths], reparties en lignes de [maxWidth] au plus : toutes sur
     * une ligne tant qu'elles tiennent. Une info plus large que tout a sa ligne a elle.
     */
    fun labelRows(widths: List<Float>, gapPx: Float, maxWidth: Float): List<List<Int>> {
        val rows = ArrayList<MutableList<Int>>()
        var rowWidth = 0f
        widths.forEachIndexed { index, width ->
            if (rows.isEmpty() || rowWidth + gapPx + width > maxWidth) {
                rows += mutableListOf(index)
                rowWidth = width
            } else {
                rows.last() += index
                rowWidth += gapPx + width
            }
        }
        return rows
    }

    /** Le bord gauche de la pastille : centree sur le curseur, sans sortir de la zone de trace. */
    fun labelLeft(markerX: Float, boxWidth: Float, plotLeft: Float, plotRight: Float): Float =
        (markerX - boxWidth / 2).coerceIn(plotLeft, (plotRight - boxWidth).coerceAtLeast(plotLeft))

    /**
     * Les graduations d'altitude a ecrire, quand [spacingPx] les separe et qu'un libelle en demande
     * [labelPx] : toutes, ou une sur plusieurs. La plus haute est toujours ecrite.
     */
    fun labelledTicks(count: Int, spacingPx: Float, labelPx: Float): List<Int> {
        if (count <= 0) return emptyList()
        val every = if (spacingPx >= labelPx || spacingPx <= 0f) 1 else kotlin.math.ceil(labelPx / spacingPx).toInt()
        return (count - 1 downTo 0 step every).toList().asReversed()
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

/** Le curseur : une ligne verticale et un rond cercle de la couleur du trait. Se dessine apres la pastille. */
fun DrawScope.drawProfileCursor(x: Float, y: Float, top: Float, baseY: Float, color: Color, colors: ProfileColors) {
    drawLine(colors.marker, Offset(x, top), Offset(x, baseY), strokeWidth = 1.5.dp.toPx())
    drawCircle(colors.surface, radius = CursorDotRadius.toPx(), center = Offset(x, y))
    drawCircle(color, radius = CursorDotRadius.toPx(), center = Offset(x, y), style = Stroke(width = CursorDotStroke.toPx()))
}

/** La pastille mesuree : ses infos, ligne par ligne, et sa taille en pixels. */
class ProfileLabel(val rows: List<List<TextLayoutResult>>, val width: Float, val height: Float)

/** Mesure la pastille de [infos], la premiere en gras, sans depasser [maxWidth] ; null sans info. */
fun Density.measureProfileLabel(
    measurer: TextMeasurer, infos: List<String>, style: TextStyle, maxWidth: Float,
): ProfileLabel? {
    if (infos.isEmpty()) return null
    val texts = infos.mapIndexed { i, text ->
        measurer.measure(text, if (i == 0) style.copy(fontWeight = FontWeight.Bold) else style)
    }
    val gap = ProfileLabelInfoGap.toPx()
    val padding = 2 * ProfileLabelPadding.toPx()
    val rows = ProfileStyleMath.labelRows(texts.map { it.size.width.toFloat() }, gap, maxWidth - padding)
        .map { row -> row.map { texts[it] } }
    return ProfileLabel(
        rows,
        width = rows.maxOf { rowWidth(it, gap) } + padding,
        height = rows.sumOf { row -> row.maxOf { it.size.height } } + 4.dp.toPx(),
    )
}

private fun rowWidth(row: List<TextLayoutResult>, gap: Float): Float = row.sumOf { it.size.width } + gap * (row.size - 1)

/** Le texte de la pastille. */
@Composable
fun profileLabelStyle(): TextStyle =
    MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp)

/**
 * La hauteur a laisser libre au-dessus d'un graphique pour sa pastille, large de [maxWidth] pixels au plus.
 *
 * [reference] est ce que dit la pastille en un point quelconque : la place se reserve avant meme que le
 * curseur soit pose, et le panneau ne saute pas quand il l'est. [infos], celles du curseur.
 */
@Composable
fun profileLabelStripHeight(reference: List<String>, infos: List<String>?, maxWidth: Float): Dp {
    val measurer = rememberTextMeasurer()
    val style = profileLabelStyle()
    return with(LocalDensity.current) {
        val height = maxOf(
            measureProfileLabel(measurer, reference, style, maxWidth)?.height ?: 0f,
            measureProfileLabel(measurer, infos.orEmpty(), style, maxWidth)?.height ?: 0f,
        )
        height.toDp() + ProfileLabelGap + ProfileLabelTopMargin
    }
}

/**
 * La pastille du point courant, AU-DESSUS du graphique, hors de son cadre : quels que soient l'echelle et le
 * relief, elle ne cache ni la courbe ni le rond du curseur. La ligne du curseur monte jusqu'a elle, depuis
 * [plotTop]. L'appelant lui laisse la place (cf. [profileLabelStripHeight]).
 */
fun DrawScope.drawProfilePastille(
    label: ProfileLabel, markerX: Float, plotTop: Float, plotLeft: Float, plotRight: Float,
    color: Color, colors: ProfileColors,
) {
    val bottom = -ProfileLabelGap.toPx()
    val top = bottom - label.height
    val left = ProfileStyleMath.labelLeft(markerX, label.width, plotLeft, plotRight)
    drawLine(colors.marker, Offset(markerX, bottom), Offset(markerX, plotTop), strokeWidth = 1.5.dp.toPx())
    val corner = CornerRadius(7.dp.toPx())
    val box = Size(label.width, label.height)
    drawRoundRect(colors.surface.copy(alpha = 0.95f), Offset(left, top), box, corner)
    drawRoundRect(color.copy(alpha = 0.6f), Offset(left, top), box, corner, style = Stroke(1f))
    val gap = ProfileLabelInfoGap.toPx()
    var y = top + 2.dp.toPx()
    label.rows.forEach { row ->
        var x = left + (label.width - rowWidth(row, gap)) / 2
        row.forEach { text ->
            drawText(text, topLeft = Offset(x, y))
            x += text.size.width + gap
        }
        y += row.maxOf { it.size.height }
    }
}
