package com.tunturo.app.map

import org.json.JSONArray
import org.json.JSONObject

/** Une source de tuiles d'un fond : raster, raster-dem ou vector. [url] designe un TileJSON, [tiles] les tuiles. */
data class BasemapSource(
    val id: String,
    val type: String,
    val url: String?,
    val tiles: List<String>,
    val tileSize: Int,
    val minZoom: Float?,
    val maxZoom: Float?,
    val encoding: String?,
    val scheme: String?,
    val attribution: String?,
)

/** Une couche d'un fond. [paint] et [layout] portent des valeurs que MapLibre accepte telles quelles. */
data class BasemapLayer(
    val id: String,
    val type: String,
    val sourceId: String?,
    val sourceLayer: String?,
    val minZoom: Float?,
    val maxZoom: Float?,
    /** Le filtre, en JSON brut. */
    val filter: String?,
    val paint: Map<String, Any>,
    val layout: Map<String, Any>,
)

/**
 * Un fond de plan, lu dans le JSON de [StyleBuilder], pret a etre pose dans un style deja charge.
 *
 * **Pourquoi ne pas donner ce JSON a MapLibre.** `setStyle` detruit tout ce que la carte porte : les traces,
 * les points d'interet et les marqueurs etaient relus et redecoupes a chaque changement de fond. La carte
 * garde maintenant un seul style, le [baseStyleJson], et seules les couches du fond y sont remplacees.
 */
data class BasemapLayers(
    val sources: List<BasemapSource>,
    /** Du bas vers le haut. */
    val layers: List<BasemapLayer>,
    val spriteUrl: String?,
) {
    companion object {
        /** Le gris clair pose sous le fond : c'est au-dessus de lui que chaque fond vient se placer. */
        const val NO_TILE_BACKGROUND = "no-tile-background"
        private const val NO_TILE_COLOR = "#E8E8E8"

        /** L'adresse des polices ne se change plus une fois le style charge : celle d'OpenFreeMap, seul fond
         *  vectoriel livre. Rien n'est telecharge tant qu'aucune couche n'ecrit de texte. */
        private const val GLYPHS_URL = "https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf"

        /**
         * Sans couche de fond, MapLibre laisse son canevas nu, donc NOIR, partout où une tuile manque : hors
         * zone téléchargée, au-delà des niveaux de zoom couverts, ou serveur muet. Les boutons de la carte,
         * dessinés en noir, y devenaient alors introuvables. Ce gris clair est posé sous tout le reste : un
         * fond vectoriel de base repose sa propre couche "background" par-dessus (cf. StyleBuilder.addLayer, isBase), il ne
         * se voit donc que là où il n'y a effectivement rien à afficher.
         */
        fun noTileBackground(): JSONObject = JSONObject()
            .put("id", NO_TILE_BACKGROUND).put("type", "background")
            .put("paint", JSONObject().put("background-color", NO_TILE_COLOR))

        /** Le style que la carte charge une seule fois : le gris, les polices, et aucun fond. */
        fun baseStyleJson(): String = JSONObject()
            .put("version", 8).put("glyphs", GLYPHS_URL).put("sources", JSONObject())
            .put("layers", JSONArray().put(noTileBackground())).toString()

        fun parse(styleJson: String): BasemapLayers {
            val root = JSONObject(styleJson)
            val sources = root.optJSONObject("sources") ?: JSONObject()
            val layers = root.optJSONArray("layers") ?: JSONArray()
            return BasemapLayers(
                sources = sources.keys().asSequence().map { source(it, sources.getJSONObject(it)) }.toList(),
                layers = (0 until layers.length()).map { layer(layers.getJSONObject(it)) }
                    .filter { it.id != NO_TILE_BACKGROUND },
                spriteUrl = root.text("sprite"),
            )
        }

        private fun source(id: String, json: JSONObject): BasemapSource {
            val tiles = json.optJSONArray("tiles") ?: JSONArray()
            return BasemapSource(
                id = id, type = json.getString("type"), url = json.text("url"),
                tiles = (0 until tiles.length()).map { tiles.getString(it) },
                tileSize = json.optInt("tileSize", 512),
                minZoom = json.number("minzoom"), maxZoom = json.number("maxzoom"),
                encoding = json.text("encoding"), scheme = json.text("scheme"), attribution = json.text("attribution"),
            )
        }

        private fun layer(json: JSONObject) = BasemapLayer(
            id = json.getString("id"), type = json.getString("type"),
            sourceId = json.text("source"), sourceLayer = json.text("source-layer"),
            minZoom = json.number("minzoom"), maxZoom = json.number("maxzoom"),
            filter = json.optJSONArray("filter")?.toString(),
            paint = properties(json.optJSONObject("paint")), layout = properties(json.optJSONObject("layout")),
        )

        private fun properties(json: JSONObject?): Map<String, Any> =
            json?.keys()?.asSequence()?.filter { !json.isNull(it) }?.associateWith { nativeValue(json.get(it))!! }.orEmpty()

        /** Une valeur JSON telle que le moteur natif la lit : tableaux Java, HashMap et nombres flottants. */
        private fun nativeValue(value: Any?): Any? = when (value) {
            null, JSONObject.NULL -> null
            is JSONArray -> Array<Any?>(value.length()) { nativeValue(value.get(it)) }
            is JSONObject -> HashMap<String, Any?>().apply { value.keys().forEach { put(it, nativeValue(value.get(it))) } }
            is Number -> value.toFloat()
            else -> value
        }

        private fun JSONObject.text(key: String): String? = if (isNull(key)) null else optString(key).ifBlank { null }
        private fun JSONObject.number(key: String): Float? = if (isNull(key)) null else getDouble(key).toFloat()
    }
}
