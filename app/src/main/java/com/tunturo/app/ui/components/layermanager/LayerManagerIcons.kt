package com.tunturo.app.ui.components.layermanager

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Les deux pictogrammes du gestionnaire de couches que Material n'a pas : la largeur du panneau (deux
 * bords et une double fleche) et la liste a miniatures - jamais le menu « burger », qui dirait autre
 * chose. Dessines sur la grille 24 de Material ; la teinte vient de l'Icon qui les pose.
 */
internal object LayerManagerIcons {

    private fun icon(name: String, build: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(build).build()

    private fun ImageVector.Builder.stroke(pathData: String, width: Float) = addPath(
        pathData = addPathNodes(pathData),
        stroke = SolidColor(Color.Black), strokeLineWidth = width,
        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
    )

    private fun ImageVector.Builder.fill(pathData: String) =
        addPath(pathData = addPathNodes(pathData), fill = SolidColor(Color.Black))

    /** La largeur du panneau. */
    val PanelWidth: ImageVector by lazy {
        icon("PanelWidth") {
            stroke("M3,5v14M21,5v14M7,12h10M9,9l-3,3 3,3M15,9l3,3 -3,3", 2f)
        }
    }

    /** La liste, chaque ligne avec sa petite miniature. */
    val ThumbnailList: ImageVector by lazy {
        icon("ThumbnailList") {
            listOf(4f, 10f, 16f).forEach { top ->
                fill(
                    "M4.2,${top}h2.6a1.2,1.2 0 0 1 1.2,1.2v2.6a1.2,1.2 0 0 1 -1.2,1.2h-2.6" +
                        "a1.2,1.2 0 0 1 -1.2,-1.2v-2.6a1.2,1.2 0 0 1 1.2,-1.2z",
                )
            }
            stroke("M11,6.5h10M11,12.5h10M11,18.5h10", 2.2f)
        }
    }
}
