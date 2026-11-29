package com.tunturo.app.ui.routes

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** La rangee du burger, en haut de la colonne de gauche : posee seulement si elle porte quelque chose. */
class TopLeftRowTest {

    @Test fun `without burger nor download the row is not laid out`() {
        assertFalse(topLeftRowShown(burgerVisible = false, offlineMinimized = false, routingIndicatorShown = false))
    }

    @Test fun `the burger alone lays the row out`() {
        assertTrue(topLeftRowShown(burgerVisible = true, offlineMinimized = false, routingIndicatorShown = false))
    }

    @Test fun `a download indicator lays the row out even without burger`() {
        assertTrue(topLeftRowShown(burgerVisible = false, offlineMinimized = true, routingIndicatorShown = false))
        assertTrue(topLeftRowShown(burgerVisible = false, offlineMinimized = false, routingIndicatorShown = true))
    }
}
