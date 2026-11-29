package com.tunturo.app.map

import com.tunturo.app.data.db.ProviderEntity
import com.tunturo.app.map.offline.TileHttp
import com.tunturo.app.map.offline.TileMath
import com.tunturo.app.map.offline.TileUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * La creation d'une carte en ligne par l'utilisateur (cf. l'editeur du gestionnaire de couches) : le type
 * de service tire de l'URL, la carte a enregistrer, et la verification de la connexion.
 *
 * **Ce que "Verifier" verifie.** Que le service repond a une tuile par une image : la connexion, l'URL et
 * la cle. Pas sa couverture - une carte de pays peut repondre en blanc hors de chez elle, et c'est une
 * connexion valide. La tuile demandee est au centre du pays choisi, sinon au centre du monde, au niveau
 * de zoom le plus proche de [CountryProbeZoom] (ou [WorldProbeZoom]) que la carte sert.
 */
object NewOnlineMap {

    const val GroupWorld = "Monde"
    const val GroupCountry = "Pays"

    /** Un niveau ou un pays tient dans quelques tuiles : la reponse dit quelque chose de sa carte. */
    const val CountryProbeZoom = 8

    /** Le monde entier, comme la sonde de cle (cf. BasemapKeyProbe). */
    const val WorldProbeZoom = 0

    private const val CONNECT_TIMEOUT_MS = 6_000
    private const val READ_TIMEOUT_MS = 8_000

    /** Le type de service que le gabarit designe : WMS s'il attend une emprise, WMTS s'il en a les
     *  parametres, des tuiles XYZ sinon. Les trois se servent de la meme facon a MapLibre (cf. StyleBuilder). */
    fun typeOf(urlTemplate: String): String = when {
        "{bbox-epsg-3857}" in urlTemplate -> "WMS"
        "TILEMATRIX" in urlTemplate.uppercase() -> "WMTS"
        else -> "XYZ"
    }

    /** Le gabarit peut-il donner une tuile ? Une adresse web, et de quoi y placer la tuile demandee. */
    fun isUsableTemplate(urlTemplate: String): Boolean {
        val url = urlTemplate.trim()
        if (!url.startsWith("https://") && !url.startsWith("http://")) return false
        val tiled = "{z}" in url && "{x}" in url && "{y}" in url
        return tiled || "{bbox-epsg-3857}" in url
    }

    /**
     * La carte telle qu'elle sera enregistree. [countryCode] n'est garde que pour une carte de pays : c'est
     * lui qui donne le drapeau (cf. flagCodeFor) et l'emprise du recadrage (cf. CoverageBounds).
     */
    fun build(
        name: String, urlTemplate: String, apiKey: String, minZoom: Int, maxZoom: Int,
        country: Boolean, countryCode: String?, sortOrder: Int, id: String = "user_${UUID.randomUUID()}",
    ): ProviderEntity {
        val url = urlTemplate.trim()
        return ProviderEntity(
            id = id, name = name.trim(), groupName = if (country) GroupCountry else GroupWorld,
            type = typeOf(url), urlTemplate = url, apiKey = apiKey.trim().ifEmpty { null },
            minZoom = minZoom, maxZoom = maxZoom, builtin = false, enabled = true, sortOrder = sortOrder,
            countryCode = if (country) FlagStore.normalize(countryCode) else null,
        )
    }

    /** La tuile (x, y, z) a demander pour verifier [provider]. */
    fun probeTile(provider: ProviderEntity): Triple<Int, Int, Int> {
        val bounds = provider.countryCode?.let { CountryBounds.of(it) }
        val zoom = (if (bounds != null) CountryProbeZoom else WorldProbeZoom).coerceIn(provider.minZoom, provider.maxZoom)
        val lon = bounds?.let { (it.west + it.east) / 2 } ?: 0.0
        val lat = bounds?.let { (it.south + it.north) / 2 } ?: 0.0
        val (x, y) = TileMath.tileAt(lon, lat, zoom)
        return Triple(x, y, zoom)
    }

    /** Le corps recu est-il une image ? PNG, JPEG, WebP ou GIF, reconnus a leurs premiers octets : un
     *  service mal appele repond souvent 200 avec une page d'erreur XML ou HTML. */
    fun isImage(body: ByteArray?): Boolean {
        if (body == null || body.size < 4) return false
        fun at(index: Int) = body[index].toInt() and 0xFF
        val png = at(0) == 0x89 && at(1) == 0x50 && at(2) == 0x4E && at(3) == 0x47
        val jpeg = at(0) == 0xFF && at(1) == 0xD8 && at(2) == 0xFF
        val gif = at(0) == 0x47 && at(1) == 0x49 && at(2) == 0x46
        val webp = body.size >= 12 && at(0) == 0x52 && at(1) == 0x49 && at(2) == 0x46 && at(3) == 0x46 &&
            at(8) == 0x57 && at(9) == 0x45 && at(10) == 0x42 && at(11) == 0x50
        return png || jpeg || gif || webp
    }

    /**
     * La connexion est-elle valide ? Vrai si le service rend une image pour la tuile de [probeTile].
     *
     * @param fetch renvoie le statut et le corps d'une URL ; en parametre pour les tests, sans reseau.
     */
    suspend fun check(
        provider: ProviderEntity,
        fetch: (String) -> TileHttp.Response = { TileHttp.fetch(it, CONNECT_TIMEOUT_MS, READ_TIMEOUT_MS) },
    ): Boolean {
        if (!isUsableTemplate(provider.urlTemplate)) return false
        val (x, y, z) = probeTile(provider)
        val url = TileUrl.build(provider, x, y, z)
        val response = withContext(Dispatchers.IO) { runCatching { fetch(url) }.getOrNull() } ?: return false
        return response.status in 200..299 && isImage(response.body)
    }
}
