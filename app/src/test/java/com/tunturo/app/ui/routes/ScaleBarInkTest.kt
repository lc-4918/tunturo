package com.tunturo.app.ui.routes

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** La barre d'echelle, sans fond : noire cernee d'un halo en clair, blanche avec une ombre (et un leger cerne) en sombre. */
class ScaleBarInkTest {

    @Test fun `light theme draws black ink with a white halo all around`() {
        val look = scaleBarInk(dark = false)
        assertEquals(Color.Black, look.ink)
        assertEquals(Color.White, look.outline)
        assertTrue(look.outlineWidth > 0.dp)
        assertEquals(0.dp, look.shadowOffset)
    }

    @Test fun `dark theme draws white ink with an offset black shadow`() {
        val look = scaleBarInk(dark = true)
        assertEquals(Color.White, look.ink)
        assertEquals(0f, look.shadow.red, 1e-6f)
        assertTrue(look.shadow.alpha >= 0.8f)
        assertTrue(look.shadowOffset > 0.dp)
        assertEquals(0f, look.outline.red, 1e-6f)
    }
}
