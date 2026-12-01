package com.tunturo.app.ui.routes

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** La barre d'echelle, sans fond : noire cernee d'un halo en clair, blanche avec une ombre en sombre. */
class ScaleBarInkTest {

    @Test fun `light theme draws black ink with a white halo all around`() {
        val look = scaleBarInk(dark = false)
        assertEquals(Color.Black, look.ink)
        assertEquals(1f, look.outline.red, 1e-6f)
        assertTrue(look.outlineWidth > 0.dp)
        assertEquals(0.dp, look.shadowOffset)
    }

    @Test fun `dark theme draws white ink with an offset black shadow`() {
        val look = scaleBarInk(dark = true)
        assertEquals(Color.White, look.ink)
        assertEquals(0f, look.outline.red, 1e-6f)
        assertEquals(0.dp, look.outlineWidth)
        assertTrue(look.shadowOffset > 0.dp)
    }
}
