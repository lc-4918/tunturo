package com.tunturo.app.ui.routes

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Les pictogrammes au trait du style "relief" (cf. MapButtonStyle.RELIEF).
 *
 * Ceux de la maquette boutons_carte_uniformises.html, recopies chemin pour chemin : loupe, regle, crayon,
 * marque-page, compteur, itineraire. Les autres sont dessines ici dans le meme trait - grille de 24, trait
 * de 2, bouts et angles ronds, aucun aplat - pour que la colonne reste uniforme : le recentrage (la
 * maquette le reprenait mal, et il a trois etats a dire), le menu, le nord, la legende et les couches.
 *
 * Le trait est noir : l'icone le teinte (Icon(tint)), comme les pictogrammes Material.
 */
internal object MapGlyphs {

    val Search: ImageVector by lazy { glyph("search", circle(11f, 11f, 6.5f), "M20 20l-4.2-4.2") }

    val Ruler: ImageVector by lazy {
        glyph("ruler", roundedRect(2.5f, 8f, 19f, 8f, 2f), "M6.5 8v3M10.5 8v4M14.5 8v3M18.5 8v4")
    }

    val Pencil: ImageVector by lazy {
        glyph(
            "pencil",
            "M4 20l1-4.2L16.2 4.6a1.6 1.6 0 0 1 2.2 0l1 1a1.6 1.6 0 0 1 0 2.2L8.2 19z",
            "M14.5 6.5l3 3",
        )
    }

    val Bookmark: ImageVector by lazy { glyph("bookmark", "M7 4h10v16l-5-4-5 4z") }

    val Gauge: ImageVector by lazy {
        glyph("gauge", "M4 17a8 8 0 1 1 16 0", "M12 15l3.8-4.6", circle(12f, 15f, 1.2f))
    }

    /** Le panneau d'itineraire : un losange (carre tourne de 45 degres) et sa fleche de direction. */
    val Route: ImageVector by lazy {
        builder("route").apply {
            addGroup(rotate = 45f, pivotX = 12f, pivotY = 12f)
            strokePath(roundedRect(4.2f, 4.2f, 15.6f, 15.6f, 3f))
            clearGroup()
            strokePath("M9.5 14.5V11.5a1 1 0 0 1 1-1H15")
            strokePath("M13 8.2l2.4 2.3-2.4 2.3")
        }.build()
    }

    /** La cible du recentrage, vide : la position est ailleurs, l'appui l'y ramene. */
    val Locate: ImageVector by lazy { glyph("locate", *TargetPaths) }

    /** La cible pleine : la position est sous la croix, tenue au centre de la carte. */
    val LocateCentered: ImageVector by lazy {
        builder("locate_centered").apply {
            TargetPaths.forEach { strokePath(it) }
            addPath(addPathNodes(circle(12f, 12f, 2.6f)), fill = SolidColor(Color.Black))
        }.build()
    }

    val Menu: ImageVector by lazy { glyph("menu", "M4.5 7h15M4.5 12h15M4.5 17h15") }

    /** Le nord : une fleche vers le haut, que l'ecran tourne avec la carte. */
    val North: ImageVector by lazy { glyph("north", "M12 20V4.5", "M6.5 10l5.5-5.5 5.5 5.5") }

    val Info: ImageVector by lazy { glyph("info", circle(12f, 12f, 8.5f), "M12 11v5.5", "M12 7.7v.1") }

    /** Deux feuilles empilees : celle du dessus entiere, celle du dessous en chevron. */
    val Layers: ImageVector by lazy {
        glyph("layers", "M12 4l8.5 4.5L12 13 3.5 8.5z", "M3.5 12.5L12 17l8.5-4.5", "M3.5 16.5L12 21l8.5-4.5")
    }

    /** Cercle exterieur et quatre traits d'axe, communs aux deux cibles. */
    private val TargetPaths = arrayOf(circle(12f, 12f, 6.5f), "M12 2.5v3M12 18.5v3M2.5 12h3M18.5 12h3")

    private fun builder(name: String) = ImageVector.Builder(
        name = "map_glyph_$name", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
    )

    private fun glyph(name: String, vararg paths: String): ImageVector =
        builder(name).apply { paths.forEach { strokePath(it) } }.build()

    private fun ImageVector.Builder.strokePath(pathData: String) {
        addPath(
            addPathNodes(pathData),
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
}

/** Un cercle en chemin SVG : deux demi-arcs. */
internal fun circle(cx: Float, cy: Float, r: Float): String =
    "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0z"

/** Un rectangle a angles arrondis en chemin SVG (l'equivalent de <rect rx>). */
internal fun roundedRect(x: Float, y: Float, width: Float, height: Float, r: Float): String =
    "M${x + r} ${y}h${width - 2 * r}a$r $r 0 0 1 $r ${r}v${height - 2 * r}a$r $r 0 0 1 ${-r} ${r}" +
        "h${-(width - 2 * r)}a$r $r 0 0 1 ${-r} ${-r}v${-(height - 2 * r)}a$r $r 0 0 1 $r ${-r}z"
