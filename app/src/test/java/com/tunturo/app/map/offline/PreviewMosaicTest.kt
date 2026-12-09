package com.tunturo.app.map.offline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** La miniature d'une carte hors ligne tiree de ses tuiles : niveau, bloc de tuiles et recadrage. */
class PreviewMosaicTest {
    // L'emprise de la carte « tyy » des captures : la Montagne Noire, une vingtaine de km de cote.
    private val montagneNoire = Bbox(west = 2.05, south = 43.30, east = 2.30, north = 43.45)

    @Test fun `le plus haut niveau ou la zone tient sur quatre tuiles par cote`() {
        val plan = PreviewMosaic.plan(montagneNoire, (8..16).toList())!!
        assertTrue(PreviewMosaic.span(montagneNoire, plan.zoom) <= PreviewMosaic.MAX_SPAN)
        assertTrue(PreviewMosaic.span(montagneNoire, plan.zoom + 1) > PreviewMosaic.MAX_SPAN)
        assertEquals(plan.columns, plan.xMax - plan.xMin + 1)
        assertTrue(plan.columns <= PreviewMosaic.MAX_SPAN && plan.rows <= PreviewMosaic.MAX_SPAN)
    }

    @Test fun `seuls les niveaux presents dans le fichier sont retenus`() {
        assertEquals(10, PreviewMosaic.plan(montagneNoire, listOf(6, 10, 17))!!.zoom)
    }

    @Test fun `le recadrage garde la zone et rien autour`() {
        val plan = PreviewMosaic.plan(montagneNoire, (8..16).toList())!!
        val tile = PreviewMosaic.TILE
        // Le cadre tombe dans la premiere et la derniere tuile du bloc, d'un bord a l'autre.
        assertTrue(plan.cropLeft in 0 until tile)
        assertTrue(plan.cropTop in 0 until tile)
        assertTrue(plan.cropRight > (plan.columns - 1) * tile && plan.cropRight <= plan.columns * tile)
        assertTrue(plan.cropBottom > (plan.rows - 1) * tile && plan.cropBottom <= plan.rows * tile)
        // La zone est plus large que haute en pixels a cette latitude (0,25 deg sur 0,15 deg).
        assertTrue(plan.cropRight - plan.cropLeft > plan.cropBottom - plan.cropTop)
    }

    @Test fun `une tres grande zone garde le bloc du centre au plus bas niveau`() {
        val france = Bbox(west = -5.0, south = 42.0, east = 8.0, north = 51.0)
        val plan = PreviewMosaic.plan(france, listOf(12, 13))!!
        assertEquals(12, plan.zoom)
        assertEquals(PreviewMosaic.MAX_SPAN, plan.columns)
        assertEquals(PreviewMosaic.MAX_SPAN, plan.rows)
        assertEquals(0, plan.cropLeft)
        assertEquals(PreviewMosaic.MAX_SPAN * PreviewMosaic.TILE, plan.cropRight)
    }

    @Test fun `ni niveau ni emprise, pas de plan`() {
        assertNull(PreviewMosaic.plan(montagneNoire, emptyList()))
        assertNull(PreviewMosaic.plan(Bbox(2.0, 43.0, 2.0, 43.0), listOf(10)))
    }

    @Test fun `la rangee d'un fichier MBTiles se compte depuis le sud`() {
        assertEquals(0, PreviewMosaic.tmsRow(1, 1))
        assertEquals(1023, PreviewMosaic.tmsRow(10, 0))
    }
}
