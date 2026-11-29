package com.tunturo.app.ui.routes

import android.net.Uri
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.tunturo.app.R
import com.tunturo.app.data.db.FolderEntity
import com.tunturo.app.domain.model.RoutingProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * La fenetre "Importer des itineraires" : dossier, discipline, fichiers, puis "Importer" en bas
 * (cf. ImportTrackDialog).
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr")
class ImportTrackDialogTest {

    @get:Rule val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<android.app.Application>()

    private val folders = listOf(FolderEntity(id = 3, name = "Voyages"))

    /** Ce que le bouton "Importer" a rendu : le dossier et la discipline retenus. */
    private var imported: Pair<Long?, RoutingProfile>? = null
    private var createdFolderName: String? = null
    private var pickRequests = 0

    /** Les fichiers charges, que le test fait varier comme le ferait le selecteur. */
    private var selection by mutableStateOf<ImportSelection?>(null)

    private fun selectionOf(vararg names: String) =
        ImportSelection(names.map { Uri.parse("content://test/$it") }, names.toList())

    private fun show(defaultProfile: RoutingProfile = RoutingProfile.GRAVEL) = compose.setContent {
        MaterialTheme {
            ImportTrackDialog(
                dark = false, folders = folders, defaultProfile = defaultProfile,
                selection = selection,
                onPickFiles = { pickRequests++ },
                onCreateFolder = { name, onCreated -> createdFolderName = name; onCreated(7) },
                onImport = { folderId, profile -> imported = folderId to profile },
                onDismiss = {},
            )
        }
    }

    @Test fun `la fenetre s'intitule Importer des itineraires`() {
        show()
        compose.onNodeWithText("Importer des itinéraires").assertExists()
    }

    /** Le bouton de selection ouvre le selecteur, mais n'importe rien. */
    @Test fun `selectionner des fichiers ouvre le selecteur sans importer`() {
        show()
        compose.onNodeWithText(context.getString(R.string.action_select_files)).performClick()
        assertEquals(1, pickRequests)
        assertNull(imported)
    }

    @Test fun `importer reste grise tant qu'aucun fichier n'est charge`() {
        show()
        compose.onNodeWithTag("import_track_confirm").assertIsNotEnabled()
    }

    @Test fun `des fichiers charges s'annoncent en vert et debloquent l'import`() {
        selection = selectionOf("a.gpx", "b.kml")
        show()
        compose.onNodeWithText("2 fichiers chargés").assertExists()
        compose.onNodeWithTag("import_track_confirm").assertIsEnabled()
    }

    @Test fun `un seul fichier charge se dit au singulier`() {
        selection = selectionOf("a.gpx")
        show()
        compose.onNodeWithText("1 fichier chargé").assertExists()
    }

    @Test fun `un fichier illisible s'annonce invalide et bloque l'import`() {
        selection = selectionOf("a.gpx", "photo.jpg")
        show()
        compose.onNodeWithText(context.getString(R.string.import_file_invalid)).assertExists()
        compose.onNodeWithTag("import_track_confirm").assertIsNotEnabled()
    }

    /** Sans rien toucher : la racine, et la discipline des reglages. */
    @Test fun `importer d'emblee vise la racine et la discipline par defaut`() {
        selection = selectionOf("a.gpx")
        show(RoutingProfile.GRAVEL)
        compose.onNodeWithTag("import_track_confirm").performClick()
        assertEquals(null to RoutingProfile.GRAVEL, imported)
    }

    /** Les fichiers deja charges, dossier et discipline restent modifiables. */
    @Test fun `le dossier et la discipline choisis apres les fichiers partent avec l'import`() {
        selection = selectionOf("a.gpx")
        show(RoutingProfile.GRAVEL)
        compose.onNodeWithText(context.getString(R.string.label_root)).performClick()
        compose.onNodeWithText("Voyages").performClick()
        compose.onNodeWithText(context.getString(R.string.profile_foot)).performClick()
        compose.onNodeWithTag("import_track_confirm").performClick()
        assertEquals(3L to RoutingProfile.FOOT, imported)
    }

    /** "Nouveau dossier" ne cree rien a la saisie du nom : seulement a l'import. */
    @Test fun `un nouveau dossier n'est cree qu'a l'import`() {
        selection = selectionOf("a.gpx")
        show()
        compose.onNodeWithText(context.getString(R.string.label_root)).performClick()
        compose.onNodeWithText(context.getString(R.string.label_new_folder)).performClick()
        compose.onNodeWithText(context.getString(R.string.action_create)).performClick()
        assertNull(createdFolderName)
        compose.onNodeWithTag("import_track_confirm").performClick()
        assertEquals(context.getString(R.string.label_new_folder), createdFolderName)
        assertEquals(7L, imported?.first)
    }

    @Test fun `seules les extensions lues par l'import sont valides`() {
        listOf("a.gpx", "B.GPX", "c.kml", "d.kmz", "e.geojson", "f.json", "g.xml").forEach {
            assertTrue(it, isImportableFileName(it))
        }
        listOf("photo.jpg", "doc.pdf", "sans_extension").forEach { assertFalse(it, isImportableFileName(it)) }
        assertFalse(ImportSelection(emptyList(), emptyList()).valid)
    }
}
