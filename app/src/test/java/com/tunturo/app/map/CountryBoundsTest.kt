package com.tunturo.app.map

import com.tunturo.app.data.db.ProviderEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/** L'emprise du territoire principal des pays, pour recadrer sur une carte de pays creee par l'utilisateur. */
class CountryBoundsTest {

    @Test fun `la France garde la Corse mais pas la Guyane`() {
        val france = CountryBounds.of("fr")!!
        assertTrue(france.east >= 9.5)            // la Corse
        assertTrue(france.west > -10)             // pas la Guyane ni les Antilles
        assertTrue(france.south > 40)
    }

    @Test fun `chaque emprise est un rectangle valable`() {
        assertTrue(CountryBounds.codes().size > 200)
        CountryBounds.codes().forEach { code ->
            val bounds = CountryBounds.of(code)!!
            assertTrue(code, bounds.west < bounds.east && bounds.south < bounds.north)
            assertTrue(code, bounds.west >= -180 && bounds.east <= 180 && bounds.south >= -90 && bounds.north <= 90)
        }
    }

    @Test fun `un code inconnu n'a pas d'emprise, la casse n'importe pas`() {
        assertNull(CountryBounds.of("es-ct"))
        assertNotNull(CountryBounds.of("AD"))
    }

    @Test fun `le nom du pays suit la langue`() {
        assertEquals("Andorre", CountryBounds.displayName("ad", Locale.FRENCH))
        assertEquals("Germany", CountryBounds.displayName("de", Locale.ENGLISH))
    }

    @Test fun `une carte de pays creee par l'utilisateur recadre sur l'emprise de son pays`() {
        val andorra = ProviderEntity("user_1", "Andorre", "Pays", "XYZ", "https://x", builtin = false, countryCode = "ad")
        assertEquals(CountryBounds.of("ad"), CoverageBounds.of(andorra))
        val seeded = ProviderEntity("ign_fr", "Scan 25", "Pays", "WMTS", "https://x")
        assertEquals(CoverageBounds.of("ign_fr"), CoverageBounds.of(seeded))
        assertNull(CoverageBounds.of(ProviderEntity("user_2", "Monde", "Monde", "XYZ", "https://x", builtin = false)))
    }
}
