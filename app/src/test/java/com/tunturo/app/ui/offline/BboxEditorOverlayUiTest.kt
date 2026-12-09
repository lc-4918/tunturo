package com.tunturo.app.ui.offline

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import com.tunturo.app.R
import com.tunturo.app.ui.components.MapController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** La bande du bas de l'ajustement de la zone : sa consigne est centree au-dessus des deux boutons. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr-w360dp-h760dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BboxEditorOverlayUiTest {

    @get:Rule val compose = createComposeRule()

    private val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Test fun `the instruction is centered horizontally`() {
        compose.setContent {
            Box(Modifier.fillMaxSize()) {
                BboxEditorOverlay(controller = MapController(), topInsetPx = 0, onCancel = {}, onNext = {})
            }
        }
        val node = compose.onNodeWithText(ctx.getString(R.string.offline_bbox_adjust)).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        val layout = layouts.single()
        val width = layout.size.width.toFloat()
        val lineLeft = layout.getLineLeft(0)
        val lineRight = layout.getLineRight(0)
        assertTrue("la ligne ne remplit pas la largeur : $lineLeft..$lineRight / $width", lineLeft > 1f)
        // Autant de marge a gauche qu'a droite, au pixel pres.
        assertEquals(lineLeft, width - lineRight, 1.5f)
    }
}
