package com.tunturo.app.ui.routes

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.tunturo.app.data.imp.ImportInbox
import com.tunturo.app.domain.model.RoutingProfile

/**
 * Les fichiers retenus dans la fenetre "Importer des itineraires", pas encore importes.
 *
 * Choisir des fichiers ne les importe plus : on peut encore changer de dossier et de discipline, et c'est le
 * bouton "Importer" du bas qui part. [uris] et [names] vont par paire, dans l'ordre du selecteur.
 */
data class ImportSelection(val uris: List<Uri>, val names: List<String>) {
    /** Tous les fichiers portent une extension que l'import sait lire : sinon, rien ne part. */
    val valid: Boolean get() = names.isNotEmpty() && names.all(::isImportableFileName)
}

/** Les extensions que [com.tunturo.app.data.imp.LayerImporter] sait lire. */
private val importableExtensions = setOf("gpx", "kml", "kmz", "geojson", "json", "xml")

/**
 * Le nom d'un fichier dit-il un format que l'import sait lire ?
 *
 * Le selecteur du systeme filtre par type MIME, mais beaucoup de fournisseurs rangent ces fichiers sous
 * application/octet-stream, qu'il faut donc laisser passer (cf. PickFile) : une photo ou un PDF peuvent
 * etre choisis. C'est ici qu'on les arrete, avant l'import plutot qu'au rapport d'echec.
 */
internal fun isImportableFileName(name: String): Boolean =
    name.substringAfterLast('.', "").lowercase() in importableExtensions

/**
 * Le chemin qu'un fichier emprunte pour devenir une couche, d'ou qu'il vienne.
 *
 * Le bouton "Importer" du menu ouvre la fenetre "Importer des itineraires" : on y choisit le dossier
 * d'accueil, la discipline et les fichiers, dans l'ordre qu'on veut, et le bouton "Importer" du bas lance
 * l'import. Une autre application qui nous confie un fichier (cf. [ImportInbox]) ouvre la meme fenetre,
 * ses fichiers deja charges.
 *
 * S'obtient par [rememberImportFlow] : les deux selecteurs qu'il porte ne peuvent naitre que dans une
 * composition.
 */
@Stable
class ImportFlow internal constructor(
    private val ctx: Context,
    private val onImportLayer: (bytes: ByteArray, name: String, folderId: Long?, profile: RoutingProfile) -> Unit,
    private val onFilesEntrusted: () -> Unit,
) {
    /** La fenetre "Importer des itineraires" (dossier, discipline, fichiers). */
    var destinationDialog by mutableStateOf(false)

    /** Les fichiers charges dans la fenetre, ou null tant qu'aucun ne l'est. */
    var selection by mutableStateOf<ImportSelection?>(null)
        private set

    /**
     * Les fichiers refuses, presentes en une seule fois.
     *
     * Rempli quand plus aucun import ne tourne, et pas au fil de l'eau : un lot de trente fichiers dont
     * cinq sont fautifs ouvrirait cinq boites l'une apres l'autre, en plein import.
     */
    var report by mutableStateOf<List<MainViewModel.ImportFailure>>(emptyList())

    /** Les fichiers charges viennent d'une autre application : le menu s'ouvrira apres l'import. */
    private var entrusted = false

    // Le dossier de depart du selecteur, tel que les reglages le retiennent. Repose a chaque composition
    // plutot que fige a la construction : le reglage change sans que ce porteur soit recree.
    internal var importDir: String? = null

    // Les deux selecteurs, poses par [rememberImportFlow] : ils ne peuvent naitre que dans une composition,
    // et leurs suites appellent des methodes d'ici.
    internal lateinit var filePicker: ActivityResultLauncher<Uri?>
    internal lateinit var mediaPermissionLauncher: ActivityResultLauncher<String>

    /** Le bouton "Importer" du menu : la fenetre s'ouvre, rien n'est encore charge. */
    fun askDestination() { destinationDialog = true }

    /** Une autre application nous confie des fichiers : la fenetre s'ouvre, ses fichiers deja charges. */
    internal fun receiveEntrusted() {
        val entrustedUris = ImportInbox.consume()
        if (entrustedUris.isEmpty()) return
        selection = describe(entrustedUris)
        entrusted = true
        destinationDialog = true
    }

    /**
     * Le bouton "Selectionner des fichiers".
     *
     * Le selecteur s'ouvre sur le dossier du dernier fichier charge s'il y en a, sinon sur celui des
     * reglages. Le selecteur du systeme ne sait pas recocher des fichiers deja choisis : une nouvelle
     * selection remplace donc celle d'avant, et y renoncer la laisse en place.
     */
    fun pickFiles() {
        if (ContextCompat.checkSelfPermission(ctx, mediaPermission) == PackageManager.PERMISSION_GRANTED) openPicker()
        else mediaPermissionLauncher.launch(mediaPermission)
    }

    /** Le bouton "Importer" du bas : les fichiers charges partent au dossier et a la discipline retenus. */
    fun confirm(folderId: Long?, profile: RoutingProfile) {
        val uris = selection?.takeIf { it.valid }?.uris ?: return
        val wasEntrusted = entrusted
        close()
        importUris(uris, folderId, profile)
        if (wasEntrusted) onFilesEntrusted()
    }

    /** Renoncer : la fenetre se ferme, et les fichiers charges - confies ou choisis - sont relaches. */
    fun cancel() {
        close()
        ImportInbox.clear()
    }

    private fun close() {
        destinationDialog = false
        selection = null
        entrusted = false
    }

    /**
     * Importe des fichiers designes par leur URI, quelle que soit la main qui les a choisis : le selecteur
     * de l'application, ou une autre application qui nous les confie.
     */
    internal fun importUris(uris: List<Uri>, folderId: Long?, profile: RoutingProfile) {
        uris.forEach { uri ->
            val bytes = runCatching {
                ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull() ?: return@forEach
            onImportLayer(bytes, displayName(uri), folderId, profile)
        }
    }

    /** Un retour vide est un renoncement : les fichiers deja charges restent. */
    internal fun onFilesPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        selection = describe(uris)
        entrusted = false
    }

    private fun describe(uris: List<Uri>) = ImportSelection(uris, uris.map(::displayName))

    private fun displayName(uri: Uri): String =
        runCatching {
            ctx.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && column >= 0) cursor.getString(column) else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "import"

    // Photos locales des waypoints (GPX OruxMaps/OsmAnd/Locus/Garmin) : lues en acces fichier direct dans
    // le stockage partage a l'import (resolveLocalImages) -> permission de lecture des images. Demandee
    // juste avant le selecteur de fichier ; un refus n'empeche pas l'import (les photos afficheront
    // "introuvable").
    private val mediaPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE

    internal fun openPicker() {
        val lastPicked = selection?.uris?.lastOrNull()
        filePicker.launch(lastPicked ?: importDir?.takeIf { it.isNotBlank() }?.toUri())
    }
}

/**
 * Le chemin d'import, avec ses deux selecteurs et la veille sur ce qu'une autre application nous confie.
 *
 * @param importDir le dossier ou le selecteur de fichier s'ouvre, tel que les reglages le retiennent.
 * @param onFilesEntrusted appele quand des fichiers venus d'ailleurs viennent d'etre importes : c'est le
 *   moment d'ouvrir le menu, faute de quoi la couche arriverait dans un dossier que rien ne montre.
 */
@Composable
fun rememberImportFlow(
    importDir: String?,
    onImportLayer: (bytes: ByteArray, name: String, folderId: Long?, profile: RoutingProfile) -> Unit,
    onFilesEntrusted: () -> Unit,
): ImportFlow {
    val ctx = LocalContext.current
    val flow = remember(ctx) { ImportFlow(ctx, onImportLayer, onFilesEntrusted) }
    flow.importDir = importDir
    flow.filePicker = rememberLauncherForActivityResult(remember { PickFile() }) { uris -> flow.onFilesPicked(uris) }
    flow.mediaPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { flow.openPicker() }

    // Un fichier confie par une autre application : la fenetre d'import s'ouvre d'elle-meme, chargee.
    val inbox by ImportInbox.pending.collectAsState()
    LaunchedEffect(inbox) {
        if (inbox.isNotEmpty()) flow.receiveEntrusted()
    }
    return flow
}

