package com.tunturo.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import com.tunturo.app.data.db.SettingsEntity
import com.tunturo.app.ui.routes.MapChrome
import com.tunturo.app.ui.routes.rememberMapChrome
import com.tunturo.app.ui.settings.settingsPaletteOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * La couleur de marque de TM-3 : boutons de la carte comme le bouton "Calculer" de la planche des
 * palettes, cartes des reglages teintees, entetes au fond des cartes (l'aplat de couleur a ete refuse),
 * selections et puces en couleur.
 */
@RunWith(RobolectricTestRunner::class)
class BrandAccentsTest {

    @get:Rule val compose = createComposeRule()

    @Test fun `les cartes des reglages sont teintees, l'entete garde leur fond`() {
        val palette = settingsPaletteOf(TunturoLight, dark = false)
        assertEquals(TunturoLight.surfaceContainerLow, palette.card)
        assertEquals(TunturoLight.surfaceContainerHigh, palette.screen)
        assertEquals(palette.card, palette.header)
        assertEquals(TunturoLight.onSurface, palette.onHeader)
        val darkPalette = settingsPaletteOf(TunturoDark, dark = true)
        assertEquals(TunturoDark.surfaceContainerHigh, darkPalette.card)
        assertEquals(TunturoDark.surface, darkPalette.screen)
    }

    @Test fun `onglet retenu en primary, puce retenue en tertiaire`() {
        val palette = settingsPaletteOf(TunturoLight, dark = false)
        assertEquals(TunturoLight.primary, palette.selected)
        assertEquals(TunturoLight.onPrimary, palette.onSelected)
        assertEquals(TunturoLight.tertiaryContainer, palette.chipSelected)
        assertEquals(TunturoLight.onTertiaryContainer, palette.onChipSelected)
    }

    @Test fun `les boutons de la carte ont les couleurs du bouton Calculer, allumes celles du conteneur`() {
        var chrome: MapChrome? = null
        compose.setContent {
            TunturoTheme {
                // L'aplat : le relief, style par defaut, a sa propre palette (cf. ReliefButtonsTest).
                chrome = rememberMapChrome(SettingsEntity(mapButtonStyle = "flat"))
            }
        }
        compose.waitForIdle()
        assertEquals(TunturoLight.primary, chrome!!.bg)
        assertEquals(TunturoLight.onPrimary, chrome!!.buttonForeground(lit = false))
        assertEquals(TunturoLight.onPrimaryContainer, chrome!!.buttonForeground(lit = true))
    }

    /** Annuler, a cote d'un bouton plein : sans fond, texte et contour du vert du bouton plein. */
    @Test fun `secondary buttons have no fill, a primary text and a primary outline`() {
        var container: Color? = null
        var content: Color? = null
        var border: androidx.compose.foundation.BorderStroke? = null
        compose.setContent {
            TunturoTheme {
                val colors = secondaryButtonColors()
                container = colors.containerColor
                content = colors.contentColor
                border = secondaryButtonBorder()
            }
        }
        compose.waitForIdle()
        assertEquals(Color.Transparent, container)
        assertEquals(TunturoLight.primary, content)
        assertEquals(androidx.compose.ui.graphics.SolidColor(TunturoLight.primary), border!!.brush)
        assertEquals(1f, border!!.width.value)
    }

    @Test fun `les petits boutons prennent primary et onPrimary, translucides sur une image`() {
        var opaque: Color? = null
        var translucent: Color? = null
        var content: Color? = null
        compose.setContent {
            TunturoTheme {
                opaque = smallButtonBackground()
                translucent = smallButtonBackground(translucent = true)
                content = smallButtonContent()
            }
        }
        compose.waitForIdle()
        assertEquals(TunturoLight.primary, opaque)
        assertEquals(TunturoLight.primary.copy(alpha = TranslucentSmallButtonAlpha), translucent)
        assertEquals(TunturoLight.onPrimary, content)
    }

    @Test fun `le theme pose le clair ou le sombre de Mousse selon le reglage`() {
        var lightPrimary: Color? = null
        var darkPrimary: Color? = null
        compose.setContent {
            TunturoTheme("light") { lightPrimary = MaterialTheme.colorScheme.primary }
            TunturoTheme("dark") { darkPrimary = MaterialTheme.colorScheme.primary }
        }
        compose.waitForIdle()
        assertEquals(TunturoLight.primary, lightPrimary)
        assertEquals(TunturoDark.primary, darkPrimary)
    }
}
