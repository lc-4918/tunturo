package com.tunturo.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

/** L'aspect des boutons de la carte, lu depuis sa cle en base. */
class MapButtonStyleTest {

    @Test fun `les deux cles connues donnent leur style`() {
        assertEquals(MapButtonStyle.FLAT, MapButtonStyle.of("flat"))
        assertEquals(MapButtonStyle.RELIEF, MapButtonStyle.of("relief"))
    }

    @Test fun `une cle inconnue, vide ou absente retombe sur l'aplat`() {
        assertEquals(MapButtonStyle.FLAT, MapButtonStyle.of("gemme"))
        assertEquals(MapButtonStyle.FLAT, MapButtonStyle.of(""))
        assertEquals(MapButtonStyle.FLAT, MapButtonStyle.of(null))
    }

    @Test fun `le defaut du reglage est l'aplat, celui de toujours`() {
        assertEquals(MapButtonStyle.FLAT, MapButtonStyle.of(com.tunturo.app.data.db.SettingsEntity().mapButtonStyle))
    }
}
