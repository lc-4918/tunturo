package com.tunturo.app.ui.routes

import com.tunturo.app.data.db.BasemapControlMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BasemapPanelSwipeTest {
    @Test fun `un glissement vers la gauche au-dela du seuil ouvre le panneau`() {
        assertTrue(BasemapPanelSwipe.edgeSwipeOpens(-41f))
        assertFalse("trop court", BasemapPanelSwipe.edgeSwipeOpens(-40f))
        assertFalse("vers la droite", BasemapPanelSwipe.edgeSwipeOpens(200f))
    }

    @Test fun `le panneau suit le doigt sans passer a gauche de sa place ni au-dela de sa largeur`() {
        assertEquals(30f, BasemapPanelSwipe.dragOffset(10f, 20f, 500f), 0f)
        assertEquals(0f, BasemapPanelSwipe.dragOffset(10f, -50f, 500f), 0f)
        assertEquals(500f, BasemapPanelSwipe.dragOffset(490f, 50f, 500f), 0f)
    }

    @Test fun `lache au-dela du tiers de sa largeur, le panneau se ferme`() {
        assertTrue(BasemapPanelSwipe.closesOnRelease(160f, 500f, 0f))
        assertFalse("revient en place", BasemapPanelSwipe.closesOnRelease(140f, 500f, 0f))
    }

    @Test fun `un geste vif vers la droite ferme, un geste vif vers la gauche retient`() {
        assertTrue(BasemapPanelSwipe.closesOnRelease(20f, 500f, 1500f))
        assertFalse(BasemapPanelSwipe.closesOnRelease(300f, 500f, -1500f))
    }

    @Test fun `un panneau pas encore mesure ne se ferme que sur un geste vif`() {
        assertFalse(BasemapPanelSwipe.closesOnRelease(100f, 0f, 0f))
        assertTrue(BasemapPanelSwipe.closesOnRelease(0f, 0f, 1500f))
    }

    @Test fun `chaque mode donne son bouton et son glissement`() {
        assertTrue(BasemapControlMode.buttonVisible(BasemapControlMode.BUTTON))
        assertFalse(BasemapControlMode.swipeEnabled(BasemapControlMode.BUTTON))
        assertFalse(BasemapControlMode.buttonVisible(BasemapControlMode.SWIPE))
        assertTrue(BasemapControlMode.swipeEnabled(BasemapControlMode.SWIPE))
        assertTrue(BasemapControlMode.buttonVisible(BasemapControlMode.BOTH))
        assertTrue(BasemapControlMode.swipeEnabled(BasemapControlMode.BOTH))
    }

    /** Le menu, depuis le bord gauche : le meme seuil, dans l'autre sens. */
    @Test fun `un glissement vers la droite au-dela du seuil ouvre le menu`() {
        assertTrue(BasemapPanelSwipe.edgeSwipeOpensDrawer(BasemapPanelSwipe.OPEN_THRESHOLD_PX + 1f))
        assertFalse(BasemapPanelSwipe.edgeSwipeOpensDrawer(BasemapPanelSwipe.OPEN_THRESHOLD_PX - 1f))
        assertFalse("vers la gauche", BasemapPanelSwipe.edgeSwipeOpensDrawer(-200f))
    }

    @Test fun `une course horizontale qui domine et franchit le seuil est reclamee par le panneau`() {
        assertEquals(PanelDragClaim.Horizontal, BasemapPanelDragClaim.claim(30f, 12f, 50, 24f, 400))
        assertEquals(PanelDragClaim.Pending, BasemapPanelDragClaim.claim(20f, 5f, 50, 24f, 400))
    }

    @Test fun `une course d'abord verticale revient au defilement de la grille`() {
        assertEquals(PanelDragClaim.Released, BasemapPanelDragClaim.claim(10f, 30f, 50, 24f, 400))
        assertEquals("diagonale a egalite", PanelDragClaim.Released, BasemapPanelDragClaim.claim(30f, 30f, 50, 24f, 400))
    }

    @Test fun `un doigt reste pose au-dela de l'appui long revient au rangement`() {
        assertEquals(PanelDragClaim.Released, BasemapPanelDragClaim.claim(5f, 2f, 450, 24f, 400))
    }

    @Test fun `ferme, le panneau ne glisse que lorsqu'on vient de le fermer`() {
        assertTrue(BasemapPanelDragClaim.closingSlides(justClosed = true, offsetPx = 100f, panelWidthPx = 700))
        assertFalse("largeur changee au demarrage", BasemapPanelDragClaim.closingSlides(false, 650f, 700))
        assertFalse("deja range", BasemapPanelDragClaim.closingSlides(true, 700f, 700))
    }
}
