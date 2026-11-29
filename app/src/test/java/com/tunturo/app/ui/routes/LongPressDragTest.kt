package com.tunturo.app.ui.routes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Le deplacement d'une ligne du menu par un appui long n'importe ou sur elle (cf. longPressDrag) : le
 * geste ne doit ni voler les appuis simples de ce qu'elle porte, ni les declencher au lacher.
 */
@RunWith(RobolectricTestRunner::class)
class LongPressDragTest {

    @get:Rule val compose = createComposeRule()

    private var starts = 0
    private var ends = 0
    private var lastOffset = 0f
    private var startY = 0f
    private var childClicks = 0

    /** Une ligne porteuse du geste, et dedans une cible cliquable qui la remplit (le nom d'un dossier). */
    private fun row() = compose.setContent {
        MaterialTheme {
            Box(
                Modifier.fillMaxWidth().height(44.dp)
                    .longPressDrag(
                        onStart = { startY = it.y; starts++; true },
                        onDrag = { lastOffset = it.y - startY },
                        onEnd = { ends++ },
                    )
                    .testTag("row"),
            ) {
                Box(Modifier.fillMaxWidth().height(44.dp).clickable { childClicks++ }.testTag("child"))
            }
        }
    }

    @Test fun `un appui simple reste un clic sur la cible`() {
        row()
        compose.onNodeWithTag("child").performClick()
        compose.waitForIdle()
        assertEquals(1, childClicks)
        assertEquals(0, starts)
    }

    @Test fun `un appui long suivi d'un glisse deplace la ligne, sans clic au lacher`() {
        row()
        compose.onNodeWithTag("row").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            moveBy(Offset(0f, 60f))
            moveBy(Offset(0f, 40f))
            up()
        }
        compose.waitForIdle()
        assertEquals(1, starts)
        assertEquals(1, ends)
        assertTrue("le glisse est cumule depuis la prise : $lastOffset", lastOffset > 90f)
        assertEquals("lacher la ligne ne clique pas dessous", 0, childClicks)
    }

    /** Un appui long sans bouger : la ligne est prise puis relachee, et le dossier ne s'ouvre pas pour autant. */
    @Test fun `un appui long immobile ne clique pas`() {
        row()
        compose.onNodeWithTag("row").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            up()
        }
        compose.waitForIdle()
        assertEquals(1, starts)
        assertEquals(1, ends)
        assertEquals(0, childClicks)
    }

    /** Un doigt qui file avant le delai fait defiler l'arbre : la ligne n'est pas prise. */
    @Test fun `un glisse rapide ne prend pas la ligne`() {
        row()
        compose.onNodeWithTag("row").performTouchInput {
            down(center)
            moveBy(Offset(0f, 80f))
            up()
        }
        compose.waitForIdle()
        assertEquals(0, starts)
    }
}
