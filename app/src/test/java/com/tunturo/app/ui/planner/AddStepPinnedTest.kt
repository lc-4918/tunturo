package com.tunturo.app.ui.planner

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Quand "Ajouter une etape" a-t-il son double fixe sous la liste ? */
class AddStepPinnedTest {

    /** La zone qui defile, de 100 a 500 px. */
    private fun pinned(rowTop: Float?, rowBottom: Float?, canAddStep: Boolean = true) =
        addStepPinned(canAddStep, rowTop, rowBottom, viewportTop = 100f, viewportBottom = 500f)

    @Test fun `ligne en vue, pas de double`() {
        assertFalse(pinned(300f, 340f))
    }

    @Test fun `ligne sous la zone visible, double`() {
        assertTrue(pinned(600f, 640f))
    }

    @Test fun `ligne au-dessus de la zone visible, double`() {
        assertTrue(pinned(20f, 60f))
    }

    /** A demi visible, elle se touche encore : le milieu decide. */
    @Test fun `a demi visible, le milieu decide`() {
        assertFalse("milieu a 490, encore en vue", pinned(470f, 510f))
        assertTrue("milieu a 510, sorti", pinned(490f, 530f))
    }

    @Test fun `plus d'etape possible, pas de double`() {
        assertFalse(pinned(600f, 640f, canAddStep = false))
    }

    @Test fun `sans mesure, pas de double`() {
        assertFalse(pinned(null, null))
        assertFalse(addStepPinned(true, 600f, 640f, null, null))
    }
}
