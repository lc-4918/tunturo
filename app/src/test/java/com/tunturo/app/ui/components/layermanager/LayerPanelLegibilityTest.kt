package com.tunturo.app.ui.components.layermanager

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Les valeurs de lisibilite du gestionnaire de couches, tirees de l'opacite du panneau. */
class LayerPanelLegibilityTest {
    private val tolerance = 1e-4f

    @Test fun `la transparence va de 0 a 100 % d'opacite a 1 a 20 %`() {
        assertEquals(0f, panelTransparency(100), tolerance)
        assertEquals(0.25f, panelTransparency(80), tolerance)
        assertEquals(0.5f, panelTransparency(60), tolerance)
        assertEquals(1f, panelTransparency(20), tolerance)
    }

    @Test fun `hors bornes, l'opacite est ramenee entre 20 et 100 %`() {
        assertEquals(1f, panelTransparency(5), tolerance)
        assertEquals(0f, panelTransparency(120), tolerance)
    }

    @Test fun `le facteur du halo va de 0,55 a 100 % a 1,45 a 20 %`() {
        assertEquals(0.55f, haloFactor(100), tolerance)
        assertEquals(1f, haloFactor(60), tolerance)
        assertEquals(1.45f, haloFactor(20), tolerance)
    }

    @Test fun `l'ombre des miniatures reste celle de 80 % jusqu'a 100 %, puis croit lineairement`() {
        assertEquals(0.25f, thumbnailShadowProgress(100), tolerance)
        assertEquals(0.25f, thumbnailShadowProgress(90), tolerance)
        assertEquals(0.25f, thumbnailShadowProgress(80), tolerance)
        assertEquals(0.5f, thumbnailShadowProgress(60), tolerance)
        assertEquals(1f, thumbnailShadowProgress(20), tolerance)
    }

    @Test fun `le halo des textes et celui des icones sont distincts et suivent le meme facteur`() {
        val opaque = layerPanelLook(100)
        assertEquals(2.5f * 0.55f, opaque.textHalo.value, tolerance)
        assertEquals(0.55f, opaque.iconHalo.value, tolerance)
        val transparent = layerPanelLook(20)
        assertEquals(2.5f * 1.45f, transparent.textHalo.value, tolerance)
        assertEquals(1.45f, transparent.iconHalo.value, tolerance)
        assertEquals(1f, transparent.thumbnailShadow, tolerance)
        assertTrue(transparent.textHalo > transparent.iconHalo)
    }

    @Test fun `les valeurs maximales de l'ombre sont celles de la reference`() {
        assertEquals(0.55f, LayerPanelLegibility.ThumbnailShadowMaxAlpha, tolerance)
        assertEquals(16.dp, LayerPanelLegibility.ThumbnailShadowMaxBlur)
        assertEquals(5.dp, LayerPanelLegibility.ThumbnailShadowMaxOffsetY)
    }

    @Test fun `le flou CSS devient un rayon de BlurMaskFilter de meme ecart type`() {
        // CSS : ecart type = flou / 2 ; Android : ecart type = 0,57735 x rayon + 0,5.
        val radius = blurRadiusForCss(16f)!!
        assertEquals(8f, 0.57735f * radius + 0.5f, tolerance)
        assertNull("rien a flouter", blurRadiusForCss(0f))
        assertNull(blurRadiusForCss(1f))
    }
}
