package com.tunturo.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MapHeadOverlaysTest {

    @Test
    fun `aucun calque de tete - rien a passer dessous`() {
        assertNull(MapHeadOverlays.lowest(listOf("base", "trace-ln", "trace-pt")))
    }

    @Test
    fun `le repere GPS pose, une trace enregistree ensuite passe dessous`() {
        // L'ordre du style va du bas vers le haut : le GPS est allume avant que la trace n'arrive.
        val style = listOf("base", MapHeadOverlays.USER_ACCURACY, MapHeadOverlays.USER_DOT)
        assertEquals(MapHeadOverlays.USER_ACCURACY, MapHeadOverlays.lowest(style))
    }

    @Test
    fun `le plus bas des calques de tete, et non le premier de la liste des identifiants`() {
        val style = listOf("base", MapHeadOverlays.CURSOR_DOT, MapHeadOverlays.USER_DOT)
        assertEquals(MapHeadOverlays.CURSOR_DOT, MapHeadOverlays.lowest(style))
    }

    @Test
    fun `le curseur du profil seul compte aussi`() {
        assertEquals(
            MapHeadOverlays.CURSOR_DOT,
            MapHeadOverlays.lowest(listOf("base", "trace-ln", MapHeadOverlays.CURSOR_DOT)),
        )
    }

    @Test
    fun `un point d'interet ajoute pendant un calcul passe sous les epingles et les pastilles`() {
        // Le parcours est pose, puis les points d'interet arrivent : ils se glissent sous l'epingle A/B.
        val style = listOf("base", "route-ln", MapHeadOverlays.PLANNER_PINS, MapHeadOverlays.PLANNER_BADGES)
        assertEquals(MapHeadOverlays.PLANNER_PINS, MapHeadOverlays.lowest(style))
    }

    @Test
    fun `les marqueurs du calcul restent sous le repere de position`() {
        val style = listOf("base", "poi-pt", MapHeadOverlays.USER_ACCURACY, MapHeadOverlays.USER_DOT)
        assertEquals(MapHeadOverlays.USER_ACCURACY, MapHeadOverlays.lowestPosition(style))
    }

    @Test
    fun `sans repere de position, les marqueurs du calcul vont au sommet`() {
        assertNull(MapHeadOverlays.lowestPosition(listOf("base", "poi-pt", "photo-pt")))
    }

    @Test
    fun `les marqueurs du calcul ne comptent pas comme repere de position`() {
        val style = listOf("base", MapHeadOverlays.PLANNER_PINS, MapHeadOverlays.CURSOR_DOT)
        assertEquals(MapHeadOverlays.CURSOR_DOT, MapHeadOverlays.lowestPosition(style))
    }
}
