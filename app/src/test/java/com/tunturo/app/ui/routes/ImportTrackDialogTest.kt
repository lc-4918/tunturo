package com.tunturo.app.ui.routes

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.tunturo.app.R
import com.tunturo.app.data.db.FolderEntity
import com.tunturo.app.domain.model.RoutingProfile
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** La fenetre "Importer une trace" : bouton d'import, dossier d'accueil et discipline (cf. ImportTrackDialog). */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr")
class ImportTrackDialogTest {

    @get:Rule val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<android.app.Application>()

    private val folders = listOf(FolderEntity(id = 3, name = "Voyages"))

    /** Ce que le bouton "Importer" a rendu : le dossier et la discipline retenus. */
    private var imported: Pair<Long?, RoutingProfile>? = null
    private var createdFolderName: String? = null

    private fun show(defaultProfile: RoutingProfile = RoutingProfile.GRAVEL) = compose.setContent {
        MaterialTheme {
            ImportTrackDialog(
                dark = false, folders = folders, defaultProfile = defaultProfile,
                onCreateFolder = { name, onCreated -> createdFolderName = name; onCreated(3) },
                onImport = { folderId, profile -> imported = folderId to profile },
                onDismiss = {},
            )
        }
    }

    @Test fun `la fenetre s'intitule Importer une trace`() {
        show()
        compose.onNodeWithText(context.getString(R.string.dialog_import_track_title)).assertExists()
    }

    /** Sans rien toucher : la racine, et la discipline des reglages. */
    @Test fun `importer d'emblee vise la racine et la discipline par defaut`() {
        show(RoutingProfile.GRAVEL)
        compose.onNodeWithTag("import_track_pick").performClick()
        assertEquals(null to RoutingProfile.GRAVEL, imported)
    }

    @Test fun `le dossier et la discipline choisis partent avec l'import`() {
        show(RoutingProfile.GRAVEL)
        compose.onNodeWithText(context.getString(R.string.label_root)).performClick()
        compose.onNodeWithText("Voyages").performClick()
        compose.onNodeWithText(context.getString(R.string.profile_foot)).performClick()
        compose.onNodeWithTag("import_track_pick").performClick()
        assertEquals(3L to RoutingProfile.FOOT, imported)
    }

    /** "Nouveau dossier" cree le dossier par-dessus la fenetre, et il devient le dossier retenu. */
    @Test fun `un dossier cree depuis l'import devient le dossier retenu`() {
        show()
        compose.onNodeWithText(context.getString(R.string.label_root)).performClick()
        compose.onNodeWithText(context.getString(R.string.label_new_folder)).performClick()
        compose.onNodeWithText(context.getString(R.string.action_create)).performClick()
        assertEquals(context.getString(R.string.label_new_folder), createdFolderName)
        compose.onNodeWithTag("import_track_pick").performClick()
        assertEquals(3L, imported?.first)
    }
}
