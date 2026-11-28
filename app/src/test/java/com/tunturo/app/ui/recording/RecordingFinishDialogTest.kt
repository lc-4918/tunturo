package com.tunturo.app.ui.recording

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.tunturo.app.domain.model.RoutingProfile
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * La boite de fin d'enregistrement : la corbeille jette le parcours apres confirmation, "Continuer" la
 * referme sans rien jeter.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr")
class RecordingFinishDialogTest {

    @get:Rule val compose = createComposeRule()

    private var discarded = 0
    private var dismissed = 0

    private fun show() = compose.setContent {
        RecordingFinishDialog(
            dark = false,
            folders = emptyList(),
            recordingsFolderId = null,
            defaultProfile = RoutingProfile.of(null),
            smoothByDefault = false,
            suggestName = { "Sortie" },
            onSave = {},
            onDismiss = { dismissed++ },
            onDiscard = { discarded++ },
        )
    }

    @Test fun `la corbeille demande confirmation, et Annuler ne jette rien`() {
        show()
        compose.onNodeWithTag("recording_discard").performClick()
        compose.onNodeWithText("Supprimer ce parcours ?").assertExists()
        compose.onNodeWithText("Annuler").performClick()
        compose.onNodeWithText("Supprimer ce parcours ?").assertDoesNotExist()
        assertEquals(0, discarded)
        assertEquals(0, dismissed)
    }

    @Test fun `Supprimer dans la confirmation jette le parcours`() {
        show()
        compose.onNodeWithTag("recording_discard").performClick()
        compose.onNodeWithTag("recording_discard_confirm").performClick()
        assertEquals(1, discarded)
    }

    @Test fun `Continuer referme la boite sans rien jeter`() {
        show()
        compose.onNodeWithText("Continuer").performClick()
        assertEquals(1, dismissed)
        assertEquals(0, discarded)
    }
}
