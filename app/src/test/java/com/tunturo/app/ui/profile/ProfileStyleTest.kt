package com.tunturo.app.ui.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Le style commun des profils : ou se pose la pastille du point courant, les ticks de l'axe des distances,
 * et la grille qui suit son reglage.
 */
class ProfileStyleTest {

    /** La pastille suit le curseur, et s'arrete aux bords de la zone de trace. */
    @Test fun `la pastille suit le curseur entre les bords`() {
        fun left(markerX: Float) = ProfileStyleMath.labelLeft(markerX, boxWidth = 60f, plotLeft = 30f, plotRight = 400f)
        assertEquals("au debut", 30f, left(30f), 0f)
        assertEquals("au milieu, centree", 170f, left(200f), 0f)
        assertEquals("a la fin", 340f, left(400f), 0f)
    }

    @Test fun `les infos tiennent sur une ligne`() {
        assertEquals(listOf(listOf(0, 1, 2)), ProfileStyleMath.labelRows(listOf(80f, 50f, 50f), 10f, 200f))
    }

    @Test fun `trop larges, les infos passent a la ligne`() {
        assertEquals(listOf(listOf(0, 1), listOf(2)), ProfileStyleMath.labelRows(listOf(80f, 50f, 50f), 10f, 199f))
        assertEquals("une info trop large a sa ligne", listOf(listOf(0), listOf(1)),
            ProfileStyleMath.labelRows(listOf(300f, 50f), 10f, 200f))
        assertEquals(emptyList<List<Int>>(), ProfileStyleMath.labelRows(emptyList(), 10f, 200f))
    }

    @Test fun `les altitudes trop serrees sont ecrites une sur plusieurs, la plus haute toujours`() {
        assertEquals(listOf(0, 1, 2, 3), ProfileStyleMath.labelledTicks(4, 30f, 20f))
        assertEquals(listOf(1, 3), ProfileStyleMath.labelledTicks(4, 12f, 20f))
        assertEquals(listOf(0), ProfileStyleMath.labelledTicks(1, 0f, 20f))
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
