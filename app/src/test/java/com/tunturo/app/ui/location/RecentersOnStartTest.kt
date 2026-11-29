package com.tunturo.app.ui.location

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * L'allumage de la localisation, ou le retour dans l'application, recentre la carte selon le reglage. Le
 * recentrage auto, lui, n'en depend pas (cf. MapFollow.follows, qui ne connait pas ce reglage).
 */
class RecentersOnStartTest {

    @Test fun `reglage actif, la carte se recentre`() {
        assertTrue(recentersOnStart(recenterOnStart = true, plannerExpanded = false))
    }

    @Test fun `reglage eteint, la carte reste ou elle est`() {
        assertFalse(recentersOnStart(recenterOnStart = false, plannerExpanded = false))
    }

    @Test fun `le planificateur deploye empeche le recentrage`() {
        assertFalse(recentersOnStart(recenterOnStart = true, plannerExpanded = true))
    }
}
