package com.tunturo.app.map

import com.tunturo.app.data.db.ProviderEntity
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** Le fond de plan relu pour etre pose sans recharger le style (cf. BasemapLayers). */
@RunWith(RobolectricTestRunner::class)
class BasemapLayersTest {
    private val directory = File("/tmp")

    private fun provider(id: String, type: String, url: String) =
        ProviderEntity(id = id, name = id, groupName = "g", type = type, urlTemplate = url)

    private suspend fun parsed(
        base: ProviderEntity, overlays: List<ProviderEntity> = emptyList(), dem: ProviderEntity? = null,
        opacities: Map<String, Float> = emptyMap(),
    ) = BasemapLayers.parse(StyleBuilder.build(base, overlays, dem, directory, opacities).styleJson)

    @Test fun `le style socle porte le gris et les polices, mais aucun fond`() {
        val root = JSONObject(BasemapLayers.baseStyleJson())
        assertEquals(0, root.getJSONObject("sources").length())
        assertEquals(1, root.getJSONArray("layers").length())
        assertEquals(BasemapLayers.NO_TILE_BACKGROUND, root.getJSONArray("layers").getJSONObject(0).getString("id"))
        assertTrue(root.getString("glyphs").contains("{fontstack}"))
    }

    @Test fun `un fond raster garde ses sous-domaines et ses zooms, sans le gris du socle`() = runTest {
        val basemap = parsed(provider("w", "XYZ", "https://{s}.t/{z}/{x}/{y}").copy(subdomains = "a,b", minZoom = 13, maxZoom = 16))
        val source = basemap.sources.single()
        assertEquals(listOf("https://a.t/{z}/{x}/{y}", "https://b.t/{z}/{x}/{y}"), source.tiles)
        assertEquals(13f, source.minZoom)
        assertEquals(16f, source.maxZoom)
        assertEquals(listOf("base"), basemap.layers.map { it.id })
        assertNull(basemap.spriteUrl)
    }

    @Test fun `une carte hors ligne garde le chemin de son fichier`() = runTest {
        assertEquals(listOf("mbtiles:///tmp/a.mbtiles"), parsed(provider("m", "MBTILES", "a.mbtiles")).sources.single().tiles)
    }

    @Test fun `surcouche et relief gardent leur ordre et leurs reglages`() = runTest {
        val basemap = parsed(
            provider("osm", "XYZ", "https://t/{z}/{x}/{y}"), listOf(provider("over", "XYZ", "https://o/{z}/{x}/{y}")),
            provider("dem", "DEM", "https://d/{z}/{x}/{y}").copy(opacityPct = 40), mapOf("over" to 0.5f),
        )
        assertEquals(listOf("base", "ov_0", "hillshade"), basemap.layers.map { it.id })
        assertEquals(0.5f, basemap.layers[1].paint["raster-opacity"])
        assertEquals(0.4f, basemap.layers[2].paint["hillshade-exaggeration"])
        assertEquals("terrarium", basemap.sources.single { it.type == "raster-dem" }.encoding)
    }

    /** Le vrai style d'OpenFreeMap : toutes ses couches sont d'un type que BasemapPlacer sait creer. */
    @Test fun `le style Liberty est lu en entier`() {
        val json = javaClass.getResource("/fichiers/openfreemap-liberty.json")!!.readText()
        val basemap = BasemapLayers.parse(json)
        assertEquals(JSONObject(json).getJSONArray("layers").length(), basemap.layers.size)
        val known = setOf("background", "raster", "fill", "line", "symbol", "fill-extrusion")
        assertEquals(emptySet<String>(), basemap.layers.map { it.type }.toSet() - known)
        assertEquals("https://tiles.openfreemap.org/planet", basemap.sources.single { it.type == "vector" }.url)
        val fonts = basemap.layers.first { it.layout["text-font"] != null }.layout["text-font"] as Array<*>
        assertTrue(fonts.single().toString().startsWith("Noto Sans"))
    }

    @Test fun `les valeurs imbriquees deviennent des tableaux de flottants`() {
        val basemap = BasemapLayers.parse(
            """{"sources":{},"layers":[{"id":"l","type":"line","filter":["==",["get","a"],1],
                "paint":{"line-dasharray":[2,1.5]}}]}""",
        )
        assertArrayEquals(arrayOf<Any?>(2f, 1.5f), basemap.layers.single().paint["line-dasharray"] as Array<*>)
        assertEquals("""["==",["get","a"],1]""", basemap.layers.single().filter)
    }
}
