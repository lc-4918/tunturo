package com.tunturo.app.ui.routes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** L'infobulle du nom d'une ligne du menu lateral (cf. TooltipHolder). */
class DrawerRowLabelTest {

    // ---------- Fond d'appui des noms (infobulle) ----------

    /** Le fond gris ne parait qu'a l'ouverture : ni infobulle ouverte, ni appui qui vient d'en fermer une. */
    @Test fun `le fond d'appui ne parait que pour ouvrir une infobulle`() {
        val b = TooltipHolder()
        assertTrue("rien d'ouvert : l'appui peut ouvrir", b.pressFeedback)
        b.onPress(); b.onLabelClick("a")
        assertFalse("une infobulle ouverte : un appui la fermera", b.pressFeedback)
        b.onPress()
        assertFalse("l'appui qui ferme reste sans fond jusqu'au bout", b.pressFeedback)
        b.onLabelClick("b")
        assertEquals("et il n'ouvre rien", null, b.open)
        b.onPress()
        assertTrue("l'appui suivant peut de nouveau ouvrir", b.pressFeedback)
    }
}
