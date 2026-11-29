package com.tunturo.app.map

import com.tunturo.app.map.offline.TileHttp
import com.tunturo.app.map.offline.TileMath
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** La creation d'une carte en ligne : type de service, carte enregistree, verification de la connexion. */
class NewOnlineMapTest {

    private val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())

    @Test fun `le type de service se lit dans l'URL`() {
        assertEquals("WMS", NewOnlineMap.typeOf("https://x/wms?BBOX={bbox-epsg-3857}"))
        assertEquals("WMTS", NewOnlineMap.typeOf("https://x/wmts?TileMatrix={z}&TileCol={x}&TileRow={y}"))
        assertEquals("XYZ", NewOnlineMap.typeOf("https://x/{z}/{x}/{y}.png"))
    }

    @Test fun `seule une adresse web avec de quoi placer la tuile est utilisable`() {
        assertTrue(NewOnlineMap.isUsableTemplate("https://x/{z}/{x}/{y}.png"))
        assertTrue(NewOnlineMap.isUsableTemplate(" https://x/wms?BBOX={bbox-epsg-3857} "))
        assertFalse(NewOnlineMap.isUsableTemplate("https://x/tile.png"))
        assertFalse(NewOnlineMap.isUsableTemplate("ftp://x/{z}/{x}/{y}"))
        assertFalse(NewOnlineMap.isUsableTemplate(""))
    }

    @Test fun `une carte de pays garde son code, une carte du monde non`() {
        val country = NewOnlineMap.build(" Andorre ", "https://x/{z}/{x}/{y}.png", " ", 3, 17, true, "AD", 9, id = "user_1")
        assertEquals("Andorre", country.name)
        assertEquals("Pays", country.groupName)
        assertEquals("ad", country.countryCode)
        assertNull(country.apiKey)
        assertFalse(country.builtin)
        val world = NewOnlineMap.build("Monde", "https://x/{z}/{x}/{y}.png", "k", 0, 19, false, "ad", 9)
        assertEquals("Monde", world.groupName)
        assertNull(world.countryCode)
        assertTrue(world.id.startsWith("user_"))
    }

    @Test fun `la tuile verifiee est au centre du pays, dans la plage de zoom servie`() {
        val andorra = NewOnlineMap.build("A", "https://x/{z}/{x}/{y}.png", "", 10, 17, true, "ad", 0)
        val (x, y, z) = NewOnlineMap.probeTile(andorra)
        assertEquals(10, z)
        val bounds = CountryBounds.of("ad")!!
        assertEquals(TileMath.tileAt((bounds.west + bounds.east) / 2, (bounds.south + bounds.north) / 2, 10), x to y)
        val world = NewOnlineMap.build("M", "https://x/{z}/{x}/{y}.png", "", 0, 19, false, null, 0)
        assertEquals(Triple(0, 0, 0), NewOnlineMap.probeTile(world))
    }

    @Test fun `une image est reconnue a ses premiers octets, une page d'erreur non`() {
        assertTrue(NewOnlineMap.isImage(png))
        assertTrue(NewOnlineMap.isImage(jpeg))
        assertFalse(NewOnlineMap.isImage("<?xml version".toByteArray()))
        assertFalse(NewOnlineMap.isImage(null))
    }

    @Test fun `la verification demande la tuile avec la cle, et ne vaut que pour une image servie`() = runTest {
        val map = NewOnlineMap.build("M", "https://x/{z}/{x}/{y}.png?key={KEY}", "secret", 0, 19, false, null, 0)
        val requested = mutableListOf<String>()
        assertTrue(NewOnlineMap.check(map) { requested += it; TileHttp.Response(200, png) })
        assertEquals(listOf("https://x/0/0/0.png?key=secret"), requested)
        assertFalse(NewOnlineMap.check(map) { TileHttp.Response(200, "<html>".toByteArray()) })
        assertFalse(NewOnlineMap.check(map) { TileHttp.Response(403, null) })
        assertFalse(NewOnlineMap.check(map) { TileHttp.Response(0, null) })
        assertFalse(NewOnlineMap.check(map) { error("reseau") })
    }
}
