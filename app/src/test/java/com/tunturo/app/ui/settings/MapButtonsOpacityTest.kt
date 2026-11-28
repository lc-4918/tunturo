package com.tunturo.app.ui.settings

import com.tunturo.app.domain.model.MapButtonStyle
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Le curseur d'opacite de la ligne "Boutons de la carte" : present a plat, retire en relief. */
class MapButtonsOpacityTest {

    @Test fun `a plat, l'opacite se regle`() {
        assertTrue(opacityAdjustable(MapButtonStyle.FLAT))
    }

    @Test fun `en relief, le reglage d'opacite disparait`() {
        assertFalse(opacityAdjustable(MapButtonStyle.RELIEF))
    }
}
