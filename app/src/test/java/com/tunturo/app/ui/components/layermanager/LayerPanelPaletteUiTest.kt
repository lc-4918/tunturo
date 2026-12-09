@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.tunturo.app.ui.components.layermanager

import androidx.activity.ComponentActivity
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.tunturo.app.ui.routes.TestTunturoApp
import com.tunturo.app.ui.theme.TunturoDark
import com.tunturo.app.ui.theme.TunturoLight
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Les couleurs du choix dans le gestionnaire de cartes : la puce Monde ou Pays retenue et l'onglet actif de
 * la barre du bas prennent la secondaire claire du theme, leur contour le vert des boutons secondaires.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr-w360dp-h640dp", application = TestTunturoApp::class)
class LayerPanelPaletteUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun paletteFor(colorScheme: ColorScheme): LayerPanelPalette {
        var palette: LayerPanelPalette? = null
        compose.setContent { MaterialTheme(colorScheme = colorScheme) { palette = layerPanelPalette() } }
        compose.waitForIdle()
        return palette!!
    }

    @Test fun `en theme clair, le choix prend la secondaire claire du theme`() {
        val palette = paletteFor(TunturoLight)
        assertEquals(TunturoLight.secondaryContainer, palette.activeFill)
        assertEquals(TunturoLight.onSecondaryContainer, palette.onActive)
        assertEquals(TunturoLight.primary, palette.chipBorder)
        assertEquals(TunturoLight.secondaryContainer, layerPanelRipple(palette).color)
    }

    @Test fun `en theme sombre aussi`() {
        val palette = paletteFor(TunturoDark)
        assertEquals(TunturoDark.secondaryContainer, palette.activeFill)
        assertEquals(TunturoDark.onSecondaryContainer, palette.onActive)
        assertEquals(TunturoDark.primary, palette.chipBorder)
    }

    @Test fun `le contour des puces est le trait fin des boutons secondaires`() {
        assertEquals(1f, ChipBorderWidth.value)
    }
}
