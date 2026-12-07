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
}
