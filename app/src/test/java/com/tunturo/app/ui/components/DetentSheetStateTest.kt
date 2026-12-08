package com.tunturo.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

/** Le geste qui tire une feuille a crans, hors de l'ecran. */
class DetentSheetStateTest {

    /**
     * Sur le telephone, le premier deplacement arrive avant `onDragStarted` : la feuille partait de zero, et
     * se rangeait des qu'on la touchait. Les tests d'ecran, eux, recoivent les deux dans le bon ordre.
     */
    @Test fun `le premier deplacement part de la hauteur montree, meme avant le debut du geste`() {
        val sheet = DetentSheetState(pinned = false).apply { fullPx = 963; heightPx = 963f }
        sheet.dragBy(40f)
        sheet.startDrag()
        sheet.dragBy(60f)
        assertEquals(863f, sheet.visible(), 0f)
    }

    /** Le geste suivant repart de la ou la feuille s'est posee, pas de la ou le doigt l'avait laissee. */
    @Test fun `un nouveau geste repart de la hauteur posee`() {
        val sheet = DetentSheetState(pinned = false).apply { fullPx = 963; heightPx = 963f }
        sheet.dragBy(300f)
        sheet.dragging = false
        sheet.heightPx = 459f
        sheet.dragBy(-100f)
        assertEquals(559f, sheet.visible(), 0f)
    }

    /** Une feuille au plafond de 700, dont le contenu cache encore [hidden] pixels. */
    private fun cappedSheet(shown: Float = 700f, hidden: Int = 500) = DetentSheetState(pinned = false).apply {
        capPx = 700f; stretchMaxPx = 950f; fullPx = 700; heightPx = shown; hiddenContentPx = { hidden }
    }

    @Test fun `au plafond, le doigt agrandit la feuille jusqu'au maximum`() {
        val sheet = cappedSheet()
        sheet.dragBy(-100f)
        assertEquals(100f, sheet.extraPx, 0f)
        sheet.dragBy(-400f)
        assertEquals(250f, sheet.extraPx, 0f)
    }

    @Test fun `la feuille ne s'agrandit pas plus que son contenu`() {
        val sheet = cappedSheet(hidden = 60)
        sheet.dragBy(-200f)
        assertEquals(60f, sheet.extraPx, 0f)
    }

    @Test fun `un geste parti sous le plafond s'y arrete`() {
        val sheet = cappedSheet(shown = 400f)
        sheet.dragBy(-500f)
        assertEquals(0f, sheet.extraPx, 0f)
        assertEquals(700f, sheet.visible(), 0f)
    }

    @Test fun `une liste arrivee au bout n'agrandit pas la feuille`() {
        val sheet = cappedSheet().apply { draggedFromScroll = true }
        sheet.dragBy(-200f)
        assertEquals(0f, sheet.extraPx, 0f)
    }

    /** Les details refermes puis rouverts : la feuille agrandie au doigt ne remonte pas seule. */
    @Test fun `le contenu qui se vide rend ce que le doigt avait ajoute`() {
        val sheet = cappedSheet().apply { extraPx = 200f; heightPx = 900f }
        sheet.measured(900)
        assertEquals(200f, sheet.extraPx, 0f)
        sheet.measured(500)
        assertEquals(0f, sheet.extraPx, 0f)
    }

    private fun settle(height: Float, velocity: Float = 0f) =
        SheetDetents.settleExtended(height, velocity, basePx = 700f, ceilingPx = 950f, snapPx = 24f)

    @Test fun `lachee au-dessus du plafond, la feuille reste sous le doigt`() {
        assertEquals(820f, settle(820f))
        assertEquals("un geste vif vers le haut ne l'emporte pas", 820f, settle(820f, velocity = -5000f))
        assertEquals("tout pres du maximum, elle s'y cale", 950f, settle(940f))
        assertEquals("a peine au-dessus du plafond, elle y revient", null, settle(715f))
        assertEquals("un geste vif vers le bas la fait descendre", null, settle(900f, velocity = 2000f))
    }
}
