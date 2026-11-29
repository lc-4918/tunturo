package com.tunturo.app.ui.routes

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.addPathNodes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Le style "relief" des boutons : sa palette deduite du theme, l'ombre des pictogrammes, les animations
 * coupees, l'onde de l'enregistrement et les chemins des pictogrammes.
 */
class ReliefButtonsTest {

    // Les quatre roles du theme Mousse (cf. ui/theme/Color.kt), clair puis sombre.
    private val light = ReliefPalette.from(
        primary = Color(0xFF536525), onPrimary = Color(0xFFFFFFFF), container = Color(0xFFD5EC9C),
    )
    private val dark = ReliefPalette.from(
        primary = Color(0xFFB9CF83), onPrimary = Color(0xFF273500), container = Color(0xFF3C4D0F),
    )

    private fun contrast(first: Color, second: Color): Float = contrastRatio(first, second)

    @Test fun `la face est eclairee en haut et assombrie en bas, au repos comme allumee`() {
        listOf(light, dark).forEach { palette ->
            assertTrue(palette.faceTop.luminance() > palette.faceBottom.luminance())
            assertTrue(palette.faceTopLit.luminance() > palette.faceBottomLit.luminance())
        }
    }

    @Test fun `le pictogramme se lit sur sa face, au repos comme allume, dans les deux themes`() {
        listOf(light, dark).forEach { palette ->
            listOf(palette.faceTop, palette.faceBottom).forEach { face ->
                assertTrue("repos ${contrast(palette.glyph, face)}", contrast(palette.glyph, face) >= 3f)
            }
            // Allumee, la face s'eclaircit franchement : le contraste se mesure au milieu de son degrade.
            val litMiddle = androidx.compose.ui.graphics.lerp(palette.faceTopLit, palette.faceBottomLit, 0.5f)
            assertTrue("allume ${contrast(palette.glyphLit, litMiddle)}", contrast(palette.glyphLit, litMiddle) >= 3f)
        }
    }

    @Test fun `le pictogramme garde la couleur du theme une fois allume`() {
        listOf(light, dark).forEach { palette -> assertEquals(palette.glyph, palette.glyphLit) }
        // Blanc en theme clair, comme le dessin onPrimary de l'aplat.
        assertTrue(light.glyph.luminance() > 0.8f)
    }

    @Test fun `au repos, le contour est la couleur du theme et la face un degrade centre sur elle`() {
        val primary = Color(0xFF536525)
        assertEquals(primary, light.outer)
        val middle = androidx.compose.ui.graphics.lerp(light.faceTop, light.faceBottom, 0.5f)
        assertTrue(contrastRatio(middle, primary) < 1.05f)
    }

    @Test fun `allume, la face est plus claire qu'au repos, dans les deux themes`() {
        listOf(light, dark).forEach { palette ->
            assertTrue(palette.faceTopLit.luminance() > palette.faceTop.luminance())
            assertTrue(palette.faceBottomLit.luminance() > palette.faceBottom.luminance())
        }
    }

    @Test fun `l'eclaircissement s'arrete ou le dessin blanc deviendrait illisible, pas sous un dessin fonce`() {
        val clair = litFaceShift(Color(0xFF6D7C46), Color(0xFF47561F), Color(0xFFD5EC9C), Color.White)
        assertTrue("clair $clair", clair in 0.3f..0.4f)
        val sombre = litFaceShift(Color(0xFFC4D696), Color(0xFF9DB06F), Color.White, Color(0xFF273500))
        assertEquals(0.5f, sombre, 1e-4f)
    }

    @Test fun `allume, la face change franchement de couleur, comme le fond de l'aplat`() {
        listOf(light, dark).forEach { palette ->
            val rest = androidx.compose.ui.graphics.lerp(palette.faceTop, palette.faceBottom, 0.5f)
            val lit = androidx.compose.ui.graphics.lerp(palette.faceTopLit, palette.faceBottomLit, 0.5f)
            assertTrue("ecart ${contrast(lit, rest)}", contrast(lit, rest) >= 1.35f)
        }
    }

    @Test fun `l'ombre d'un pictogramme clair est sombre, celle d'un pictogramme sombre est claire`() {
        assertEquals(Color.Black.copy(alpha = 0.45f), glyphShadowFor(Color.White))
        assertEquals(Color.White.copy(alpha = 0.7f), glyphShadowFor(Color(0xFF3C4D0F)))
        assertEquals(light.glyphShadow(lit = false), light.glyphShadow(lit = true))
    }

    @Test fun `une echelle d'animation nulle coupe les animations`() {
        assertFalse(animationsEnabled(0f))
        assertTrue(animationsEnabled(1f))
        assertTrue(animationsEnabled(0.5f))
    }

    @Test fun `l'onde part de la sphere a 60 pour cent et s'efface a un quart du bouton`() {
        assertEquals(0f, haloSpreadFraction(0f), 1e-6f)
        assertEquals(0.6f, haloAlpha(0f), 1e-6f)
        assertEquals(0.25f, haloSpreadFraction(1f), 1e-6f)
        assertEquals(0f, haloAlpha(1f), 1e-6f)
        // Bornee : une progression hors de [0, 1] ne deborde pas.
        assertEquals(0.25f, haloSpreadFraction(2f), 1e-6f)
        assertEquals(0f, haloAlpha(2f), 1e-6f)
    }

    @Test fun `l'onde ralentit en fin de course, comme l'ease-out de la maquette`() {
        assertEquals(0f, haloProgress(0f), 1e-4f)
        assertEquals(1f, haloProgress(1f), 1e-4f)
        assertTrue(haloProgress(0.5f) > 0.5f)
    }

    @Test fun `les chemins du cercle et du rectangle arrondi se lisent`() {
        assertEquals(4, addPathNodes(circle(12f, 12f, 6.5f)).size)
        assertEquals(10, addPathNodes(roundedRect(2.5f, 8f, 19f, 8f, 2f)).size)
    }

    @Test fun `tous les pictogrammes du relief se construisent`() {
        listOf(
            MapGlyphs.Search, MapGlyphs.Ruler, MapGlyphs.Pencil, MapGlyphs.Bookmark, MapGlyphs.Gauge,
            MapGlyphs.Route, MapGlyphs.Locate, MapGlyphs.LocateCentered, MapGlyphs.Menu, MapGlyphs.North,
            MapGlyphs.Info, MapGlyphs.Layers,
        ).forEach { assertEquals(24f, it.viewportWidth) }
    }

    @Test fun `outline is drawn at 75 percent when the halo does not sweep`() {
        assertEquals(0.75f, reliefOutlineAlpha(alpha = 1f, sweeping = false), 1e-6f)
    }

    @Test fun `sweeping halo keeps its outline fully opaque`() {
        assertEquals(1f, reliefOutlineAlpha(alpha = 1f, sweeping = true), 1e-6f)
    }
}
