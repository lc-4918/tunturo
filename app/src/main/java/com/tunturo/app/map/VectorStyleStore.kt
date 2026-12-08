package com.tunturo.app.map

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.DisplayMetrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.URL

/** Une icone d'un fond vectoriel. [sdf] : une forme que le style recolorie. */
class BasemapIcon(val name: String, val bitmap: Bitmap, val sdf: Boolean)

/**
 * Les styles des fonds vectoriels et leurs planches d'icones, gardes sur disque : MapLibre ne charge plus ces
 * styles lui-meme (cf. [BasemapLayers]), et sans cette copie un fond vectoriel serait gris hors connexion.
 */
object VectorStyleStore {
    /** Le dossier des copies, donne au demarrage (cf. TunturoApp). Null : rien n'est garde. */
    @Volatile var directory: File? = null

    /** Le telechargement, remplace dans les tests. */
    internal var download: (String) -> ByteArray = { address ->
        URL(address).openConnection().run {
            connectTimeout = TimeoutMs
            readTimeout = TimeoutMs
            getInputStream().use { it.readBytes() }
        }
    }

    private const val TimeoutMs = 10_000
    private const val FreshMs = 7L * 24 * 3600 * 1000

    /** Le style de cette adresse ; null s'il est injoignable et qu'aucune copie n'existe. */
    suspend fun style(url: String): JSONObject? = withContext(Dispatchers.IO) { read(url) { JSONObject(String(it)) } }

    /** Les icones de la planche [spriteUrl], en double definition ; vide si elle est injoignable. */
    suspend fun icons(spriteUrl: String): List<BasemapIcon> = withContext(Dispatchers.IO) {
        val index = read(spriteFile(spriteUrl, "json")) { JSONObject(String(it)) } ?: return@withContext emptyList()
        val sheet = read(spriteFile(spriteUrl, "png")) { BitmapFactory.decodeByteArray(it, 0, it.size)!! }
            ?: return@withContext emptyList()
        cut(index, sheet)
    }

    /** L'adresse d'un fichier de la planche : le suffixe passe avant les parametres (une cle, par exemple). */
    internal fun spriteFile(spriteUrl: String, extension: String): String {
        val path = spriteUrl.substringBefore('?')
        return "$path@2x.$extension" + spriteUrl.removePrefix(path)
    }

    internal fun cut(index: JSONObject, sheet: Bitmap): List<BasemapIcon> =
        index.keys().asSequence().mapNotNull { name ->
            runCatching {
                val icon = index.getJSONObject(name)
                val bitmap = Bitmap.createBitmap(
                    sheet, icon.getInt("x"), icon.getInt("y"), icon.getInt("width"), icon.getInt("height"),
                )
                // MapLibre deduit l'echelle de l'icone de la densite de l'image.
                bitmap.density = (icon.optDouble("pixelRatio", 1.0) * DisplayMetrics.DENSITY_DEFAULT).toInt()
                BasemapIcon(name, bitmap, icon.optBoolean("sdf"))
            }.getOrNull()
        }.toList()

    /** La copie recente, sinon le reseau, sinon la copie ancienne. Un contenu illisible n'est jamais garde. */
    private fun <T> read(url: String, parse: (ByteArray) -> T): T? {
        val copy = directory?.let { File(it, "${Integer.toHexString(url.hashCode())}_${url.length}") }
        fun fromCopy(): T? = copy?.takeIf { it.length() > 0 }?.let { runCatching { parse(it.readBytes()) }.getOrNull() }
        if (copy != null && System.currentTimeMillis() - copy.lastModified() < FreshMs) fromCopy()?.let { return it }
        return runCatching {
            val bytes = download(url)
            parse(bytes).also { runCatching { if (copy != null) save(copy, bytes) } }
        }.getOrNull() ?: fromCopy()
    }

    private fun save(copy: File, bytes: ByteArray) {
        copy.parentFile?.mkdirs()
        val partial = File.createTempFile(copy.name, ".part", copy.parentFile)
        partial.writeBytes(bytes)
        if (!partial.renameTo(copy)) partial.delete()
    }
}
