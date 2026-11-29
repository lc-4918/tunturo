package com.tunturo.app.map

import com.tunturo.app.data.db.ProviderEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** La miniature dessinee d'un fond vectoriel : quels fonds, quel zoom, quel fichier. */
class VectorThumbnailsTest {
    private fun provider(id: String = "maptiler_outdoor", type: String = "VECTOR", key: String? = "abc") =
        ProviderEntity(id, "MapTiler Outdoor", "Monde", type, "https://api.maptiler.com/maps/outdoor-v2/style.json?key={KEY}", apiKey = key)

    @Test fun `seuls les fonds vectoriels se dessinent ainsi`() {
        assertTrue(VectorThumbnails.handles(provider()))
        assertFalse(VectorThumbnails.handles(provider(type = "XYZ")))
        assertFalse(VectorThumbnails.handles(provider(type = "MBTILES")))
    }

    @Test fun `256 pixels au zoom MapLibre 12 couvrent une tuile raster de zoom 13`() {
        assertEquals(12.0, VectorThumbnails.cameraZoom(13), 1e-9)
    }

    @Test fun `l'adresse du style porte la cle, comme pour la carte`() {
        assertEquals("https://api.maptiler.com/maps/outdoor-v2/style.json?key=abc", VectorThumbnails.styleUrl(provider()))
        assertEquals("https://api.maptiler.com/maps/outdoor-v2/style.json?key=", VectorThumbnails.styleUrl(provider(key = null)))
    }

    @Test fun `une cle changee donne une autre image, du meme fond`() {
        val before = VectorThumbnails.fileName(provider(key = "abc"))
        val after = VectorThumbnails.fileName(provider(key = "xyz"))
        assertNotEquals(before, after)
        assertEquals(before.substringBefore("__"), after.substringBefore("__"))
        assertTrue(before.startsWith("maptiler_outdoor__") && before.endsWith(".png"))
    }

    @Test fun `un identifiant exotique donne un nom de fichier sur`() {
        assertTrue(VectorThumbnails.fileName(provider(id = "user/1:a b")).startsWith("user_1_a_b__"))
    }
}
