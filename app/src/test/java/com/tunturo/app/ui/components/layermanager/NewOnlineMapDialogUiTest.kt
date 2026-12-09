package com.tunturo.app.ui.components.layermanager

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.tunturo.app.R
import com.tunturo.app.data.db.ProviderEntity
import com.tunturo.app.ui.settings.SettingsPopupTags
import com.tunturo.app.ui.routes.TestTunturoApp
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** L'editeur d'une nouvelle carte en ligne : la verification commande l'enregistrement. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr-w360dp-h640dp", application = TestTunturoApp::class)
class NewOnlineMapDialogUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val saved = mutableListOf<ProviderEntity>()
    private val checked = mutableListOf<ProviderEntity>()
    private var checkAnswer = true
    private var pendingCheck: CompletableDeferred<Boolean>? = null
    private var dismissed = 0

    private fun dialog(initialCountry: Boolean = false) {
        compose.setContent {
            MaterialTheme {
                NewOnlineMapDialog(
                    providers = listOf(ProviderEntity("osm", "OSM", "Monde", "XYZ", "https://osm", sortOrder = 4)),
                    initialCountry = initialCountry,
                    onSave = { saved += it }, onDismiss = { dismissed++ },
                    check = { checked += it; pendingCheck?.await() ?: checkAnswer },
                )
            }
        }
        compose.waitForIdle()
    }

    private fun type(fieldTag: String, text: String) {
        compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(fieldTag))).performTextInput(text)
        compose.waitForIdle()
    }

    private fun click(tag: String) {
        compose.onNodeWithTag(tag).performClick()
        compose.waitForIdle()
    }

    private fun exists(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test fun `enregistrer reste inactif tant que la connexion n'est pas verifiee`() {
        dialog()
        type(NewOnlineMapTags.Name, "Ma carte")
        compose.onNodeWithTag(NewOnlineMapTags.Check).assertIsNotEnabled()
        type(NewOnlineMapTags.Url, "https://tiles.example/{z}/{x}/{y}.png")
        compose.onNodeWithTag(NewOnlineMapTags.Save).assertIsNotEnabled()
        click(NewOnlineMapTags.Check)
        assertTrue(exists(NewOnlineMapTags.CheckOk))
        compose.onNodeWithTag(NewOnlineMapTags.Save).assertIsEnabled()
        click(NewOnlineMapTags.Save)
        val map = saved.single()
        assertEquals("Ma carte", map.name)
        assertEquals("Monde", map.groupName)
        assertEquals("XYZ", map.type)
        assertEquals(false, map.builtin)
        assertEquals(5, map.sortOrder)
        assertNull(map.countryCode)
    }

    @Test fun `la fenetre s'intitule comme le bouton qui l'ouvre et se ferme par sa croix`() {
        dialog()
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        compose.onNodeWithTag(SettingsPopupTags.Title).assertTextEquals(context.getString(R.string.layer_add_online_map))
        assertEquals("Ajouter une carte en ligne", context.getString(R.string.layer_new_online_map))
        click(SettingsPopupTags.Close)
        assertEquals(1, dismissed)
        assertTrue(saved.isEmpty())
    }

    @Test fun `le curseur des zooms s'ouvre en bulle sur la fourchette`() {
        dialog()
        assertTrue(!exists("${NewOnlineMapTags.Zoom}_bubble"))
        click("${NewOnlineMapTags.Zoom}_value")
        assertTrue(exists("${NewOnlineMapTags.Zoom}_bubble"))
    }

    @Test fun `une connexion refusee montre la croix et laisse enregistrer inactif`() {
        checkAnswer = false
        dialog()
        type(NewOnlineMapTags.Name, "Ma carte")
        type(NewOnlineMapTags.Url, "https://tiles.example/{z}/{x}/{y}.png")
        click(NewOnlineMapTags.Check)
        assertTrue(exists(NewOnlineMapTags.CheckFailed))
        compose.onNodeWithTag(NewOnlineMapTags.Save).assertIsNotEnabled()
    }

    @Test fun `changer l'URL apres la verification demande de verifier a nouveau`() {
        dialog()
        type(NewOnlineMapTags.Name, "Ma carte")
        type(NewOnlineMapTags.Url, "https://tiles.example/{z}/{x}/{y}.png")
        click(NewOnlineMapTags.Check)
        compose.onNodeWithTag(NewOnlineMapTags.Save).assertIsEnabled()
        type(NewOnlineMapTags.Url, "?v=2")
        compose.onNodeWithTag(NewOnlineMapTags.Save).assertIsNotEnabled()
        assertTrue(!exists(NewOnlineMapTags.CheckOk))
    }

    @Test fun `une carte de pays demande un pays, et l'enregistre avec son code`() {
        dialog(initialCountry = true)
        type(NewOnlineMapTags.Name, "Andorre topo")
        type(NewOnlineMapTags.Url, "https://ad.example/{z}/{x}/{y}.png")
        compose.onNodeWithTag(NewOnlineMapTags.Check).assertIsNotEnabled()
        compose.onNodeWithTag(NewOnlineMapTags.CountrySelect).performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("new_online_map_country_ad").performClick()
        compose.waitForIdle()
        click(NewOnlineMapTags.Check)
        assertEquals("ad", checked.single().countryCode)
        click(NewOnlineMapTags.Save)
        assertEquals("Pays", saved.single().groupName)
        assertEquals("ad", saved.single().countryCode)
    }
}
