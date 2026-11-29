package com.tunturo.app.ui.components.layermanager

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.tunturo.app.data.db.ProviderEntity
import com.tunturo.app.ui.routes.TestTunturoApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** L'editeur d'une carte existante : la ligne Supprimer / Retour, et les niveaux de zoom en bulle. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr-w360dp-h640dp", application = TestTunturoApp::class)
class ProviderEditorDialogUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val google = ProviderEntity("google", "Google Street", "Monde", "XYZ", "https://mt/{z}/{x}/{y}", maxZoom = 20)
    private var deleted = 0
    private var dismissed = 0

    private fun editor(provider: ProviderEntity = google, deletable: Boolean = true) {
        compose.setContent {
            MaterialTheme {
                ProviderEditorDialog(provider, File("/nulle-part"), onSave = {}, onDismiss = { dismissed++ },
                    onDelete = if (deletable) ({ deleted++ }) else null)
            }
        }
        compose.waitForIdle()
    }

    private fun exists(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun click(tag: String) {
        compose.onNodeWithTag(tag).performClick()
        compose.waitForIdle()
    }

    @Test fun `Retour ferme l'editeur comme la fleche`() {
        editor()
        click("basemap_editor_back")
        assertEquals(1, dismissed)
        assertEquals(0, deleted)
    }

    @Test fun `Supprimer demande confirmation, puis supprime et ferme`() {
        editor()
        click("basemap_editor_delete")
        assertEquals(0, deleted)
        click("basemap_editor_delete_confirm")
        assertEquals(1, deleted)
        assertEquals(1, dismissed)
    }

    @Test fun `sans suppression offerte, pas de poubelle mais toujours Retour`() {
        editor(deletable = false)
        assertFalse(exists("basemap_editor_delete"))
        assertTrue(exists("basemap_editor_back"))
    }

    @Test fun `le curseur des zooms s'ouvre en bulle sur la fourchette`() {
        editor()
        assertFalse(exists("basemap_editor_zoom_bubble"))
        click("basemap_editor_zoom_value")
        assertTrue(exists("basemap_editor_zoom_bubble"))
    }

    @Test fun `seules les cartes en ligne se suppriment depuis l'editeur`() {
        assertTrue(isOnlineMap(google))
        assertFalse(isOnlineMap(google.copy(type = "MBTILES")))
        assertFalse(isOnlineMap(google.copy(type = "DEM")))
    }
}
