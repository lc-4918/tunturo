package com.tunturo.app.ui.routes

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextStyle
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Le nom d'une ligne du menu et son infobulle. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr")
class DrawerRowLabelUiTest {

    @get:Rule val compose = createComposeRule()


    private val long = "EV1 Nantes - Hendaye par la cote atlantique, version longue"

    private fun bulles() = compose.onAllNodesWithTag("name_tooltip").fetchSemanticsNodes().size

    /** Comme le menu : un porteur des infobulles, et l'observateur des appuis qui les ferme. */
    private fun menu(content: @Composable () -> Unit) = compose.setContent {
        val porteur = remember { TooltipHolder() }
        MaterialTheme {
            CompositionLocalProvider(LocalTooltipHolder provides porteur) {
                Column(Modifier.closesTooltips(porteur)) { content() }
            }
        }
    }

    @Test fun `un appui sur le nom montre le nom entier, un second le masque`() {
        menu { RowLabel(long, TextStyle.Default, Color.Black, null) }
        assertEquals(0, bulles())
        compose.onNodeWithTag("row_label").performClick()
        compose.waitForIdle()
        assertEquals(1, bulles())
        compose.onNodeWithTag("name_tooltip").assertExists()
        // Le second appui tombe hors de la bulle : il la ferme.
        compose.onNodeWithTag("row_label").performClick()
        compose.waitForIdle()
        assertEquals(0, bulles())
    }

    /** Un dossier : l'appui sur son nom l'ouvre ou le ferme, et ne montre aucune infobulle. */
    @Test fun `un appui sur le nom d'un dossier declenche son action, sans infobulle`() {
        var taps = 0
        menu { RowLabel(long, TextStyle.Default, Color.Black, null, onClick = { taps++ }) }
        compose.onNodeWithTag("row_label").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("row_label").performClick()
        compose.waitForIdle()
        assertEquals(2, taps)
        assertEquals(0, bulles())
    }

    /** Un appui sur le nom d'un AUTRE element ferme la bulle ouverte, sans en ouvrir une seconde. */
    @Test fun `un appui sur un autre nom ferme la bulle sans en ouvrir d'autre`() {
        menu {
            RowLabel("Premier", TextStyle.Default, Color.Black, null)
            RowLabel("Second", TextStyle.Default, Color.Black, null)
        }
        compose.onAllNodesWithTag("row_label")[0].performClick()
        compose.waitForIdle()
        assertEquals(1, bulles())
        compose.onAllNodesWithTag("row_label")[1].performClick()
        compose.waitForIdle()
        assertEquals(0, bulles())
    }

    /** Un appui qui n'a rien ferme ne doit pas avaler le clic suivant sur un nom. */
    @Test fun `apres une bulle fermee ailleurs, un nom s'ouvre au premier appui`() {
        menu {
            RowLabel("Premier", TextStyle.Default, Color.Black, null)
            RowLabel("Second", TextStyle.Default, Color.Black, null)
        }
        compose.onAllNodesWithTag("row_label")[0].performClick()
        compose.onAllNodesWithTag("row_label")[1].performClick()   // ferme
        compose.waitForIdle()
        assertEquals(0, bulles())
        compose.onAllNodesWithTag("row_label")[1].performClick()   // ouvre, du premier coup
        compose.waitForIdle()
        assertEquals(1, bulles())
    }
}
