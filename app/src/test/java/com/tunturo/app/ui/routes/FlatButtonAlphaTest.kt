package com.tunturo.app.ui.routes

import org.junit.Assert.assertEquals
import org.junit.Test

/** L'opacite des boutons plats suit le reglage sans plancher. */
class FlatButtonAlphaTest {

    @Test fun `low opacity is applied as set, without the former 90 percent floor`() {
        assertEquals(0.3f, flatButtonAlpha(30), 1e-6f)
        assertEquals(0f, flatButtonAlpha(0), 1e-6f)
    }

    @Test fun `full opacity stays full`() {
        assertEquals(1f, flatButtonAlpha(100), 1e-6f)
    }

    @Test fun `out of range values are clamped`() {
        assertEquals(0f, flatButtonAlpha(-5), 1e-6f)
        assertEquals(1f, flatButtonAlpha(140), 1e-6f)
    }
}
