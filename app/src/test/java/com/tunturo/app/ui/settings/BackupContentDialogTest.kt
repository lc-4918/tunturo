package com.tunturo.app.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.tunturo.app.R
import com.tunturo.app.ui.routes.TestTunturoApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** La boite « Que voulez-vous inclure dans la sauvegarde ? ». */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr", application = TestTunturoApp::class)
class BackupContentDialogTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var confirmed: BackupContent? = null

    private fun dialog() {
        compose.setContent { MaterialTheme { BackupContentDialog(onConfirm = { confirmed = it }, onDismiss = {}) } }
    }

    @Test fun `les deux sections sont la, cochees, avec leur description`() {
        dialog()
        listOf(R.string.backup_dialog_title, R.string.backup_section_system_desc, R.string.backup_section_maps_desc).forEach {
            assertTrue(compose.onAllNodesWithText(compose.activity.getString(it)).fetchSemanticsNodes().isNotEmpty())
        }
        compose.onNodeWithTag(BackupContentTags.System).assertIsOn()
        compose.onNodeWithTag(BackupContentTags.Maps).assertIsOn()
    }

    @Test fun `sans case cochee, Enregistrer est desactive`() {
        dialog()
        compose.onNodeWithTag(BackupContentTags.System).performClick()
        compose.onNodeWithTag(BackupContentTags.Maps).performClick()
        compose.onNodeWithTag(BackupContentTags.Maps).assertIsOff()
        compose.onNodeWithTag(BackupContentTags.Confirm).assertIsNotEnabled()
        compose.onNodeWithTag(BackupContentTags.Maps).performClick()
        compose.onNodeWithTag(BackupContentTags.Confirm).assertIsEnabled().performClick()
        assertEquals(BackupContent(system = false, maps = true), confirmed)
    }

    @Test fun `les cartes seules s'ecrivent en JSON, avec le systeme en archive`() {
        assertEquals("application/json", BackupContent(system = false, maps = true).mimeType)
        assertEquals("application/zip", BackupContent(system = true, maps = true).mimeType)
        assertEquals("application/zip", BackupContent(system = true, maps = false).mimeType)
    }
}
