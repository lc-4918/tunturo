package com.tunturo.app.data

import com.tunturo.app.data.db.BasemapControlMode
import com.tunturo.app.data.db.SettingsEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsSnapshotTest {
    @Test fun `la copie rend les reglages de la session precedente`() {
        val settings = SettingsEntity(
            sideMenuMode = "swipe", basemapControlMode = BasemapControlMode.SWIPE,
            lastLat = 45.2, lastLon = 5.7, basemapControlWidthPct = 80,
        )
        assertEquals(settings, SettingsSnapshot.decode(SettingsSnapshot.encode(settings)))
    }

    @Test fun `un champ inconnu est ignore et un champ absent prend son defaut`() {
        val decoded = SettingsSnapshot.decode("""{"sideMenuMode":"swipe","champDisparu":3}""")
        assertEquals(SettingsEntity(sideMenuMode = "swipe"), decoded)
    }

    @Test fun `une copie absente ou illisible ne donne rien`() {
        assertNull(SettingsSnapshot.decode(null))
        assertNull(SettingsSnapshot.decode("pas du json"))
    }
}
