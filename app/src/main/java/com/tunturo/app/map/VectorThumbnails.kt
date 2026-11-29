package com.tunturo.app.map

import android.content.Context
import android.graphics.Bitmap
import com.tunturo.app.data.db.ProviderEntity
import com.tunturo.app.ui.settings.BasemapPreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.Style
import org.maplibre.android.snapshotter.MapSnapshotter
import java.io.File
import kotlin.coroutines.resume

/**
 * La miniature d'un fond vectoriel (un style MapLibre) : il n'a pas de tuile image a demander, on dessine
 * donc une vraie petite carte de son style, a l'endroit de l'apercu des autres fonds (cf. [BasemapPreview]),
 * avec le MapSnapshotter de MapLibre. Dessinee une fois, relue ensuite ; un style ou une cle modifies
 * donnent une autre image.
 */
object VectorThumbnails {
    /** Le cote de l'image, en pixels logiques (multiplies par la densite de l'ecran). */
    const val SizeDp = 256

    /** Delai au-dela duquel on renonce : un style injoignable laisse l'icone « Carte ». */
    private const val TimeoutMs = 20_000L

    /** Les types dont la miniature se dessine ainsi. */
    fun handles(provider: ProviderEntity): Boolean = provider.type == "VECTOR"

    /**
     * Le zoom MapLibre qui couvre, sur [SizeDp] pixels, la meme etendue qu'une tuile raster de 256 px au
     * zoom [rasterZoom] : MapLibre compte en tuiles de 512 px, d'ou un niveau de moins.
     */
    fun cameraZoom(rasterZoom: Int): Double = rasterZoom - 1.0 + kotlin.math.log2(SizeDp / 256.0)

    /** L'adresse du style, cle comprise : celle que la carte charge. */
    fun styleUrl(provider: ProviderEntity): String = provider.urlTemplate.replace("{KEY}", provider.apiKey ?: "")

    /** Le nom du fichier de la miniature : l'identifiant du fond et une empreinte de son style. */
    fun fileName(provider: ProviderEntity): String {
        val safeId = provider.id.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val fingerprint = Integer.toHexString(styleUrl(provider).hashCode())
        return "${safeId}__$fingerprint.png"
    }

    private fun directory(context: Context): File = File(context.cacheDir, "vector_thumbs").apply { mkdirs() }

    /**
     * Le fichier de la miniature, dessine au besoin ; null quand le style ne se dessine pas (reseau, cle
     * refusee, delai depasse).
     */
    suspend fun ensure(context: Context, provider: ProviderEntity): File? {
        val directory = directory(context)
        val target = File(directory, fileName(provider))
        if (target.length() > 0) return target
        val bitmap = withContext(Dispatchers.Main) {
            withTimeoutOrNull(TimeoutMs) { snapshot(context, provider) }
        } ?: return null
        return withContext(Dispatchers.IO) {
            runCatching {
                // Les images d'un style ou d'une cle d'avant ne servent plus.
                val prefix = fileName(provider).substringBefore("__") + "__"
                directory.listFiles { file -> file.name.startsWith(prefix) }?.forEach { it.delete() }
                val partial = File(directory, target.name + ".part")
                partial.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                partial.renameTo(target)
                target.takeIf { it.length() > 0 }
            }.getOrNull()
        }
    }

    private suspend fun snapshot(context: Context, provider: ProviderEntity): Bitmap? =
        suspendCancellableCoroutine { continuation ->
            val snapshotter = runCatching {
                MapLibre.getInstance(context)
                val (latitude, longitude) = BasemapPreview.spot(provider)
                val options = MapSnapshotter.Options(SizeDp, SizeDp)
                    .withStyleBuilder(Style.Builder().fromUri(styleUrl(provider)))
                    .withCameraPosition(
                        CameraPosition.Builder().target(LatLng(latitude, longitude))
                            .zoom(cameraZoom(BasemapPreview.PreviewZoom)).build(),
                    )
                    .withLogo(false)
                    .withPixelRatio(context.resources.displayMetrics.density)
                MapSnapshotter(context, options)
            }.getOrNull()
            // Sans moteur MapLibre (tests JVM) ou sur une erreur de construction : pas d'image.
            if (snapshotter == null) {
                continuation.resume(null)
                return@suspendCancellableCoroutine
            }
            continuation.invokeOnCancellation { runCatching { snapshotter.cancel() } }
            runCatching {
                snapshotter.start(
                    { snapshot -> if (continuation.isActive) continuation.resume(snapshot.bitmap) },
                    { _ -> if (continuation.isActive) continuation.resume(null) },
                )
            }.onFailure { if (continuation.isActive) continuation.resume(null) }
        }
}
