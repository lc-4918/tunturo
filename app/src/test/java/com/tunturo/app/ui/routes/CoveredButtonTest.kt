package com.tunturo.app.ui.routes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Les boutons du coin bas-droit sous le profil d'une trace (cf. coveredBy) : entierement ou en partie
 * dessous, ils s'effacent ; au-dessus, ils restent.
 */
class CoveredButtonTest {

    // Le panneau du profil (ou les infos du point) commence a y = 1400.

    @Test fun `un bouton entierement sous le panneau s'efface`() {
        assertTrue(coveredBy(buttonBottomPx = 1700f, coverTopPx = 1400))
    }

    /** A moitie cache, il se touche et se lit mal : il s'efface aussi. */
    @Test fun `un bouton en partie sous le panneau s'efface`() {
        assertTrue(coveredBy(buttonBottomPx = 1420f, coverTopPx = 1400))
    }

    @Test fun `un bouton au-dessus du panneau reste`() {
        assertFalse(coveredBy(buttonBottomPx = 1380f, coverTopPx = 1400))
        assertFalse(coveredBy(buttonBottomPx = 1400f, coverTopPx = 1400))
    }

    /** Sans profil ouvert, rien ne recouvre le coin. */
    @Test fun `sans profil, aucun bouton ne s'efface`() {
        assertFalse(coveredBy(buttonBottomPx = 2200f, coverTopPx = null))
    }

    // ---------- Le bouton de suivi au-dessus du tableau de bord (cf. followLiftPx) ----------
    // Colonne posee a 24 px du bas, bouton de suivi a 400 px au-dessus du bas de la colonne : son bas est
    // donc a 424 px du bas de l'ecran. Ecart de 16 px entre les boutons.

    @Test fun `sans tableau de bord, le bouton de suivi reste a sa place`() {
        assertEquals(0, followLiftPx(dashboardPx = 0, gapPx = 16, columnBottomPaddingPx = 24, followFromColumnBottomPx = 400))
    }

    /** Le panneau ne monte pas jusqu'au bouton de suivi : il recouvre les autres, et lui ne bouge pas. */
    @Test fun `un tableau de bord bas ne fait pas bouger le bouton de suivi`() {
        assertEquals(0, followLiftPx(dashboardPx = 300, gapPx = 16, columnBottomPaddingPx = 24, followFromColumnBottomPx = 400))
        assertEquals(0, followLiftPx(dashboardPx = 408, gapPx = 16, columnBottomPaddingPx = 24, followFromColumnBottomPx = 400))
    }

    /** Il monte au-dela : le bouton de suivi remonte juste de quoi rester a l'ecart au-dessus. */
    @Test fun `un tableau de bord haut remonte le bouton de suivi juste assez`() {
        assertEquals(1, followLiftPx(dashboardPx = 409, gapPx = 16, columnBottomPaddingPx = 24, followFromColumnBottomPx = 400))
        assertEquals(492, followLiftPx(dashboardPx = 900, gapPx = 16, columnBottomPaddingPx = 24, followFromColumnBottomPx = 400))
    }
}
