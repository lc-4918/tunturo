package com.tunturo.app.data.backup

import com.tunturo.app.data.db.ProviderEntity
import com.tunturo.app.map.flagCodeFor
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * La sauvegarde « Cartes » : la liste des fonds de plan, en JSON - le fichier qu'ecrivait le bouton
 * Exporter des cartes en ligne, avec en plus un marqueur de type ([MapsBackup.KIND]). Les anciens exports,
 * sans marqueur, restent lisibles : c'est leur liste `providers` qui les fait reconnaitre.
 */

/** Entrée d'un fournisseur dans le fichier JSON (SPEC section 4.2). Distincte de [ProviderEntity] :
 *  n'inclut pas `folderId`/`sortOrder` (placement propre à cette installation, préservé pour les
 *  fournisseurs déjà connus, ajouté en fin de liste pour les nouveaux). */
@Serializable
data class ProviderExportEntry(
    val id: String, val name: String, val groupName: String, val type: String,
    val urlTemplate: String, val apiKey: String? = null, val subdomains: String? = null,
    val minZoom: Int = 0, val maxZoom: Int = 19, val tileSize: Int = 256,
    val attribution: String? = null, val transparent: Boolean = false,
    val enabled: Boolean = true, val builtin: Boolean = true,
    // Le code pays du drapeau (cf. ProviderEntity.countryCode), absent des exports d'avant la v0.42. Ecrit
    // aussi pour une carte semee, depuis son identifiant : le fichier se suffit ainsi a lui-meme.
    val countryCode: String? = null,
)

/** @param kind le type de fichier ([MapsBackup.KIND]) ; absent des exports d'avant la v0.41. */
@Serializable
data class ProvidersExportFile(
    val kind: String? = null,
    val version: String = "1.0",
    val providers: List<ProviderExportEntry> = emptyList(),
)

object MapsBackup {
    /** Le marqueur d'une sauvegarde « Cartes ». */
    const val KIND = "tunturo-maps"
    const val VERSION = "1.1"

    /** Le nom de l'entree des cartes dans une sauvegarde systeme qui les inclut. */
    const val ZIP_ENTRY = "maps.json"

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    fun encode(providers: List<ProviderEntity>): String = json.encodeToString(
        ProvidersExportFile.serializer(),
        ProvidersExportFile(kind = KIND, version = VERSION, providers = providers.map {
            ProviderExportEntry(it.id, it.name, it.groupName, it.type, it.urlTemplate, it.apiKey,
                it.subdomains, it.minZoom, it.maxZoom, it.tileSize, it.attribution, it.transparent,
                it.enabled, it.builtin, flagCodeFor(it))
        }),
    )

    /**
     * Les fonds d'un fichier de cartes, ou null s'il n'en est pas un : du JSON, un objet, marque comme
     * liste de cartes ou portant au moins une liste `providers` (les anciens exports).
     */
    fun decodeOrNull(text: String): List<ProviderExportEntry>? = runCatching {
        val root = json.parseToJsonElement(text) as? JsonObject ?: return null
        val kind = (root["kind"])?.jsonPrimitive?.content
        if (kind != null && kind != KIND) return null
        if (root["providers"] !is JsonArray) return null
        json.decodeFromJsonElement(ProvidersExportFile.serializer(), root).providers
    }.getOrNull()
}

/** Ce qu'est un fichier choisi pour une restauration. */
enum class BackupKind { SYSTEM_ARCHIVE, MAPS, UNKNOWN }

/**
 * Reconnait un fichier de restauration a ses premiers octets : un zip (`PK`) est une sauvegarde systeme a
 * verifier par son entete (cf. [BackupArchive]) ; un texte qui commence par `{` est une liste de cartes a
 * verifier par son contenu (cf. [MapsBackup.decodeOrNull]). Le reste n'est pas reconnu.
 */
object BackupKindDetector {
    fun detect(head: ByteArray): BackupKind {
        if (head.size >= 4 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte() &&
            head[2] == 3.toByte() && head[3] == 4.toByte()) return BackupKind.SYSTEM_ARCHIVE
        // Une marque d'ordre des octets UTF-8, puis des blancs, peuvent preceder l'accolade.
        var index = if (head.size >= 3 && head[0] == 0xEF.toByte() && head[1] == 0xBB.toByte() && head[2] == 0xBF.toByte()) 3 else 0
        while (index < head.size && head[index].toInt().toChar().isWhitespace()) index++
        return if (index < head.size && head[index] == '{'.code.toByte()) BackupKind.MAPS else BackupKind.UNKNOWN
    }
}
