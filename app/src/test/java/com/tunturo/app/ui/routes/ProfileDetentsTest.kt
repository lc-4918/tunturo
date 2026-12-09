package com.tunturo.app.ui.routes

import org.junit.Assert.assertEquals
import org.junit.Test

/** Les crans nommes du panneau du profil : leurs hauteurs, et celui ou il est pose. */
class ProfileDetentsTest {

    private val heights = ProfileDetents.heights(
        titleBottomPx = 100f, bodyBottomPx = 200f, marginPx = 8f, extraPx = 20f, fullPx = 400f,
    )

    @Test fun `le titre au ras de sa ligne, le corps a sa marge, tous au-dessus de la barre`() {
        assertEquals(120f, heights.getValue(ProfileDetent.TITLE))
        assertEquals(228f, heights.getValue(ProfileDetent.BODY))
        assertEquals(400f, heights.getValue(ProfileDetent.FULL))
    }

    @Test fun `aucun cran ne depasse la hauteur pleine`() {
        val short = ProfileDetents.heights(100f, 390f, 8f, 20f, 400f)
        assertEquals(400f, short.getValue(ProfileDetent.BODY))
    }

    @Test fun `le cran pose est le plus proche, le plus haut a egalite`() {
        assertEquals(ProfileDetent.TITLE, ProfileDetents.recognize(heights, 125f))
        assertEquals(ProfileDetent.BODY, ProfileDetents.recognize(heights, 230f))
        assertEquals(ProfileDetent.FULL, ProfileDetents.recognize(heights, 398f))
        val merged = ProfileDetents.heights(100f, 390f, 8f, 20f, 400f)
        assertEquals(ProfileDetent.FULL, ProfileDetents.recognize(merged, 400f))
    }

    @Test fun `un cran absent cede la place a celui du titre`() {
        val noBody = ProfileDetents.heights(100f, null, 8f, 20f, 400f)
        assertEquals(120f, ProfileDetents.heightOf(ProfileDetent.BODY, noBody))
        assertEquals(400f, ProfileDetents.heightOf(ProfileDetent.FULL, noBody))
    }
}
