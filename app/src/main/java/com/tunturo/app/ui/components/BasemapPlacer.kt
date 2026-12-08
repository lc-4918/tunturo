package com.tunturo.app.ui.components

import android.util.Log
import com.tunturo.app.map.BasemapIcon
import com.tunturo.app.map.BasemapLayer
import com.tunturo.app.map.BasemapLayers
import com.tunturo.app.map.BasemapSource
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.BackgroundLayer
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillExtrusionLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.HillshadeLayer
import org.maplibre.android.style.layers.Layer
import org.maplibre.android.style.layers.LayoutPropertyValue
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PaintPropertyValue
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.RasterDemSource
import org.maplibre.android.style.sources.RasterSource
import org.maplibre.android.style.sources.Source
import org.maplibre.android.style.sources.TileSet
import org.maplibre.android.style.sources.VectorSource

/** Un fond pret a poser, avec ses icones deja decoupees. */
class PreparedBasemap(val layers: BasemapLayers, val icons: List<BasemapIcon>)

/**
 * Remplace le fond de plan dans le style en place, sous tout ce que la carte porte : ni les traces ni les
 * marqueurs ne sont touches (cf. [BasemapLayers]).
 */
internal class BasemapPlacer {
    private var generation = 0
    private val placedSources = mutableListOf<String>()
    private val placedLayers = mutableListOf<String>()
    private var placedSprite: String? = null

    /** Le style a ete refait : il ne porte plus aucun fond. */
    fun forget() {
        placedSources.clear()
        placedLayers.clear()
        placedSprite = null
    }

    fun place(style: Style, basemap: PreparedBasemap) {
        placedLayers.forEach { style.removeLayer(it) }
        placedSources.forEach { style.removeSource(it) }
        placedLayers.clear()
        placedSources.clear()
        // Un identifiant neuf a chaque fond : MapLibre ne peut pas montrer les tuiles de l'ancien sous le nouveau.
        generation++
        val sprite = basemap.layers.spriteUrl
        if (sprite != null && sprite != placedSprite && basemap.icons.isNotEmpty()) {
            basemap.icons.forEach { style.addImage(it.name, it.bitmap, it.sdf) }
            placedSprite = sprite
        }
        basemap.layers.sources.forEach { source ->
            attempt(source.id) {
                val id = placedId(source.id)
                style.addSource(createSource(id, source) ?: return@attempt)
                placedSources += id
            }
        }
        var anchor = BasemapLayers.NO_TILE_BACKGROUND
        basemap.layers.layers.forEach { layer ->
            attempt(layer.id) {
                val id = placedId(layer.id)
                style.addLayerAbove(createLayer(id, layer) ?: return@attempt, anchor)
                placedLayers += id
                anchor = id
            }
        }
    }

    private fun placedId(id: String) = "basemap-$generation-$id"

    /** Une couche refusee par MapLibre ne doit pas emporter le reste du fond. */
    private inline fun attempt(id: String, block: () -> Unit) {
        try {
            block()
        } catch (failure: RuntimeException) {
            Log.w("BasemapPlacer", "element du fond ignore : $id", failure)
        }
    }

    private fun createSource(id: String, source: BasemapSource): Source? {
        val tileSet = TileSet("2.2.0", *source.tiles.toTypedArray()).apply {
            source.minZoom?.let { setMinZoom(it) }
            source.maxZoom?.let { setMaxZoom(it) }
            source.encoding?.let { encoding = it }
            source.scheme?.let { scheme = it }
            source.attribution?.let { attribution = it }
        }
        val url: String? = source.url
        return when (source.type) {
            "raster" -> if (url != null) RasterSource(id, url, source.tileSize) else RasterSource(id, tileSet, source.tileSize)
            "raster-dem" ->
                if (url != null) RasterDemSource(id, url, source.tileSize) else RasterDemSource(id, tileSet, source.tileSize)
            "vector" -> if (url != null) VectorSource(id, url) else VectorSource(id, tileSet)
            else -> null
        }
    }

    private fun createLayer(id: String, layer: BasemapLayer): Layer? {
        val sourceId = layer.sourceId?.let { placedId(it) }.orEmpty()
        val filter = layer.filter?.let { Expression.raw(it) }
        val created: Layer = when (layer.type) {
            "background" -> BackgroundLayer(id)
            "raster" -> RasterLayer(id, sourceId)
            "hillshade" -> HillshadeLayer(id, sourceId)
            "fill" -> FillLayer(id, sourceId).apply {
                layer.sourceLayer?.let { setSourceLayer(it) }
                filter?.let { setFilter(it) }
            }
            "line" -> LineLayer(id, sourceId).apply {
                layer.sourceLayer?.let { setSourceLayer(it) }
                filter?.let { setFilter(it) }
            }
            "symbol" -> SymbolLayer(id, sourceId).apply {
                layer.sourceLayer?.let { setSourceLayer(it) }
                filter?.let { setFilter(it) }
            }
            "circle" -> CircleLayer(id, sourceId).apply {
                layer.sourceLayer?.let { setSourceLayer(it) }
                filter?.let { setFilter(it) }
            }
            "fill-extrusion" -> FillExtrusionLayer(id, sourceId).apply {
                layer.sourceLayer?.let { setSourceLayer(it) }
                filter?.let { setFilter(it) }
            }
            else -> return null
        }
        layer.minZoom?.let { created.minZoom = it }
        layer.maxZoom?.let { created.maxZoom = it }
        layer.paint.forEach { (name, value) -> created.setProperties(PaintPropertyValue(name, value)) }
        layer.layout.forEach { (name, value) -> created.setProperties(LayoutPropertyValue(name, value)) }
        return created
    }
}
