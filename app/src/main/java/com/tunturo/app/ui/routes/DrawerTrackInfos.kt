package com.tunturo.app.ui.routes

import androidx.compose.runtime.staticCompositionLocalOf
import com.tunturo.app.data.db.LayerEntity
import com.tunturo.app.domain.geo.Format

/**
 * Les statistiques sous le nom d'une trace, dans le menu lateral : celles choisies dans l'onglet Systeme
 * (Bibliotheque > Statistiques de trace), memes cles que la ligne de titre du profil.
 *
 * Une info que la trace ne porte pas est sautee, et non affichee a zero : les altitudes (D+, D-, Alt min,
 * Alt max) demandent une trace en 3D, la duree une trace horodatee. Une couche de points n'en a aucune.
 */
internal fun drawerTrackInfos(
    layer: LayerEntity, csv: String, imperial: Boolean, labels: DrawerInfoLabels,
): List<String> {
    if (!layer.hasLine) return emptyList()
    return csv.split(",").mapNotNull { raw ->
        when (raw.trim()) {
            "dist" -> Format.shortDistance(layer.distance, imperial)
            "asc" -> layer.elevation(labels.ascent, layer.ascent, imperial)
            "desc" -> layer.elevation(labels.descent, layer.descent, imperial)
            "min" -> layer.elevation(labels.altitudeMin, layer.minEle, imperial)
            "max" -> layer.elevation(labels.altitudeMax, layer.maxEle, imperial)
            "dur" -> layer.movingTime?.takeIf { layer.hasTime && it > 0 }?.let(Format::duration)
            else -> null
        }
    }
}

private fun LayerEntity.elevation(label: String, meters: Double, imperial: Boolean): String? =
    if (hasZ) "$label ${Format.elevation(meters, imperial)}" else null

/** Les libelles courts des infos, ceux des colonnes du profil (D+, D-, Alt min, Alt max). */
internal data class DrawerInfoLabels(
    val ascent: String, val descent: String, val altitudeMin: String, val altitudeMax: String,
)

/** Le choix des reglages, lu par les lignes de couche sans traverser tout l'arbre. */
internal val LocalDrawerTrackInfos = staticCompositionLocalOf { DefaultDrawerTrackInfos }

/** Distance et D+ : ce que la ligne montrait avant d'etre reglable, et le defaut de la colonne. */
internal const val DefaultDrawerTrackInfos = "dist,asc"
