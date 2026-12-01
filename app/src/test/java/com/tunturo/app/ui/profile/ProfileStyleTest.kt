package com.tunturo.app.ui.profile

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Le style commun des profils : ou se pose la pastille du point courant, les ticks de l'axe des distances,
 * et la grille qui suit son reglage.
 */
class ProfileStyleTest {

    private val boxWidth = 60f
    private val boxHeight = 30f
    private val overflow = 14f

    private fun spot(markerX: Float, curve: List<Offset>) = ProfileStyleMath.labelSpot(
        markerX, curve, plotLeft = 30f, plotRight = 400f, boxWidth = boxWidth, boxHeight = boxHeight,
        overflowPx = overflow, gapPx = 8f,
    )

    /** Le point le plus haut de la courbe sous la pastille. */
    private fun highestUnder(spot: LabelSpot, curve: List<Offset>): Float =
        curve.filter { it.x >= spot.left && it.x <= spot.left + boxWidth }.minOf { it.y }

    /** Courbe basse : la pastille se pose au-dessus, a droite du curseur. */
    @Test fun `sur une courbe basse, la pastille est au-dessus`() {
        val curve = (0..100).map { Offset(it * 4f, 85f) }
        val spot = spot(100f, curve)
        assertEquals(108f, spot.left, 0f)
        assertTrue("au-dessus de la courbe", spot.top + boxHeight < highestUnder(spot, curve))
    }

    /**
     * Courbe haute : avant, la pastille se posait en bas du fond, sous le trace - sous le pouce. Elle
     * reste desormais au-dessus, quitte a deborder du dessin.
     */
    @Test fun `sur une courbe haute, la pastille deborde au-dessus et jamais en dessous`() {
        val curve = (0..100).map { Offset(it * 4f, 20f) }
        val spot = spot(100f, curve)
        assertTrue("au-dessus de la courbe", spot.top + boxHeight < 20f)
        assertTrue("dans la limite du debordement", spot.top >= -overflow)
    }

    /** Une courbe qui monte a droite du curseur : la pastille passe a gauche, ou il y a la place. */
    @Test fun `la pastille cherche la place au-dessus de la courbe`() {
        val curve = (0..100).map { Offset(it * 4f, if (it * 4f > 100f) 5f else 80f) }
        val spot = spot(100f, curve)
        assertTrue("a gauche du curseur", spot.left + boxWidth <= 100f)
        assertTrue("au-dessus de la courbe", spot.top + boxHeight < highestUnder(spot, curve))
    }

    /** Pas de place nulle part : le plus haut permis, jamais plus haut. */
    @Test fun `sans place, la pastille se cale au plus haut permis`() {
        val curve = (0..100).map { Offset(it * 4f, 2f) }
        assertEquals(-overflow, spot(100f, curve).top, 0f)
    }

    /**
     * Au bord droit, la pastille revient sur le curseur : elle se posait sur le trait et cachait le rond
     * de la position, qui depasse au-dessus. Elle passe desormais au-dessus du rond.
     */
    @Test fun `la pastille ne cache pas le rond du curseur`() {
        val curve = (0..100).map { Offset(it * 4f, 85f) }
        val markerRadius = 9f
        val spot = ProfileStyleMath.labelSpot(
            395f, curve, plotLeft = 30f, plotRight = 400f, boxWidth = boxWidth, boxHeight = boxHeight,
            overflowPx = overflow, gapPx = 8f, markerY = 85f, markerRadiusPx = markerRadius,
        )
        assertTrue("sur le curseur", spot.left <= 395f && spot.left + boxWidth >= 395f)
        assertTrue("au-dessus du rond", spot.top + boxHeight < 85f - markerRadius)
    }

    /** Pres du bord droit, la pastille reste dans la zone de trace. */
    @Test fun `la pastille reste dans la zone de trace`() {
        val spot = spot(395f, emptyList())
        assertTrue(spot.left + boxWidth <= 400f)
    }

    /** Cinq ticks, debut et fin compris, regulierement espaces. */
    @Test fun `l'axe des distances porte cinq ticks reguliers`() {
        assertEquals(listOf(1_000.0, 3_000.0, 5_000.0, 7_000.0, 9_000.0), ProfileStyleMath.xTicks(1_000.0, 9_000.0))
    }

    /** Le reglage "Grille" eteint, plus aucune ligne. */
    @Test fun `la grille suit son reglage`() {
        val ticks = listOf(200.0, 400.0, 600.0)
        assertEquals(ticks, ProfileStyleMath.gridLines(ticks, grid = true))
        assertEquals(emptyList<Double>(), ProfileStyleMath.gridLines(ticks, grid = false))
    }

    @Test fun `les distances ont une decimale sous 10`() {
        assertTrue(profileDistanceLabel(6.0) in setOf("6.0", "6,0"))
        assertEquals("12", profileDistanceLabel(12.4))
    }
}
