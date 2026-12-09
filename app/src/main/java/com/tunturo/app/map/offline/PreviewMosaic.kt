package com.tunturo.app.map.offline

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.tan

/**
 * Ce qu'il faut lire d'un fichier MBTiles pour montrer sa zone en miniature : un niveau, un bloc de tuiles
 * (en XYZ, rangees depuis le nord), et le cadre de l'emprise dans la mosaique assemblee, en pixels.
 */
internal data class MosaicPlan(
    val zoom: Int,
    val xMin: Int, val xMax: Int, val yMin: Int, val yMax: Int,
    val cropLeft: Int, val cropTop: Int, val cropRight: Int, val cropBottom: Int,
) {
    val columns: Int get() = xMax - xMin + 1
    val rows: Int get() = yMax - yMin + 1
}

/**
 * La miniature d'une carte hors ligne, tiree du fichier lui-meme et sans reseau : la zone emportee, rien
 * autour, et aucun cadre dessine dessus. Le calcul seul, pour qu'il se teste hors d'Android.
 */
internal object PreviewMosaic {
    const val TILE = 256

    /** Le plus de tuiles par cote : une miniature reste legere, et 4 tuiles donnent 1024 px, bien assez. */
    const val MAX_SPAN = 4

    /**
     * Le plus haut niveau present dans le fichier ou l'emprise tient sur [MAX_SPAN] tuiles par cote. Si
     * aucun n'y arrive (une tres grande zone), le plus bas, dont on ne garde que le bloc du centre.
     *
     * @return null sans niveau, ou pour une emprise vide.
     */
    fun plan(bbox: Bbox, zooms: Collection<Int>): MosaicPlan? {
        if (zooms.isEmpty() || bbox.east <= bbox.west || bbox.north <= bbox.south) return null
        val zoom = zooms.sortedDescending().firstOrNull { span(bbox, it) <= MAX_SPAN } ?: zooms.min()
        val world = (TILE.toDouble() * (1 shl zoom))
        val left = pxX(bbox.west, world); val right = pxX(bbox.east, world)
        val top = pxY(bbox.north, world); val bottom = pxY(bbox.south, world)
        val last = (1 shl zoom) - 1
        var xMin = floor(left / TILE).toInt().coerceIn(0, last)
        var xMax = floor((right - 1e-9) / TILE).toInt().coerceIn(xMin, last)
        var yMin = floor(top / TILE).toInt().coerceIn(0, last)
        var yMax = floor((bottom - 1e-9) / TILE).toInt().coerceIn(yMin, last)
        // Trop large meme au plus bas niveau : le bloc du centre.
        if (xMax - xMin + 1 > MAX_SPAN) { xMin = (xMin + xMax + 1) / 2 - MAX_SPAN / 2; xMax = xMin + MAX_SPAN - 1 }
        if (yMax - yMin + 1 > MAX_SPAN) { yMin = (yMin + yMax + 1) / 2 - MAX_SPAN / 2; yMax = yMin + MAX_SPAN - 1 }
        val originX = xMin * TILE.toDouble(); val originY = yMin * TILE.toDouble()
        val width = (xMax - xMin + 1) * TILE; val height = (yMax - yMin + 1) * TILE
        val cropLeft = (left - originX).roundToInt().coerceIn(0, width - 1)
        val cropTop = (top - originY).roundToInt().coerceIn(0, height - 1)
        val cropRight = (right - originX).roundToInt().coerceIn(cropLeft + 1, width)
        val cropBottom = (bottom - originY).roundToInt().coerceIn(cropTop + 1, height)
        return MosaicPlan(zoom, xMin, xMax, yMin, yMax, cropLeft, cropTop, cropRight, cropBottom)
    }

    /** La rangee d'une tuile dans un fichier MBTiles, comptee depuis le sud (TMS), pour une rangee XYZ. */
    fun tmsRow(zoom: Int, y: Int): Int = (1 shl zoom) - 1 - y

    /** Le nombre de tuiles du plus grand cote de l'emprise, au niveau [zoom]. */
    internal fun span(bbox: Bbox, zoom: Int): Int {
        val world = (TILE.toDouble() * (1 shl zoom))
        val columns = floor((pxX(bbox.east, world) - 1e-9) / TILE).toInt() - floor(pxX(bbox.west, world) / TILE).toInt() + 1
        val rows = floor((pxY(bbox.south, world) - 1e-9) / TILE).toInt() - floor(pxY(bbox.north, world) / TILE).toInt() + 1
        return maxOf(columns, rows)
    }

    private fun pxX(lon: Double, world: Double): Double = (lon + 180.0) / 360.0 * world
    private fun pxY(lat: Double, world: Double): Double {
        val latRad = Math.toRadians(lat.coerceIn(-85.0511, 85.0511))
        return (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * world
    }
}
