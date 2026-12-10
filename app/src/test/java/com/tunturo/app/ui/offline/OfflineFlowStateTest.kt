package com.tunturo.app.ui.offline

import com.tunturo.app.location.TrackWatch
import org.junit.After
import com.tunturo.app.map.offline.Bbox
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * L'ouverture du cadrage d'une zone a telecharger : le cadre se regle sur une carte degagee, sans le
 * profil ni le tableau de bord qui en recouvraient le bas.
 */
class OfflineFlowStateTest {

    @After fun raz() = TrackWatch.setDashboard(false)

    @Test fun `ouvrir le cadrage referme le profil et le tableau de bord`() {
        TrackWatch.setDashboard(true)
        var profilFerme = false
        val flow = OfflineFlowState()
        flow.startDrawing { profilFerme = true }
        assertTrue(flow.drawingActive)
        assertTrue(profilFerme)
        assertFalse(TrackWatch.dashboard.value)
    }

    @Test fun `la fenetre de telechargement ramene a la bibliotheque d'ou venait le cadrage`() {
        val flow = OfflineFlowState()
        flow.startDrawing(fromLibrary = true) {}
        flow.drawingActive = false
        flow.configBbox = Bbox.of(5.0, 45.0, 5.1, 45.1)
        assertTrue(flow.fromLibrary)
        assertTrue(flow.finishConfig())
        assertNull(flow.configBbox)
        assertFalse(flow.fromLibrary)
    }

    @Test fun `depuis les reglages, la fenetre de telechargement ramene sur la carte seule`() {
        val flow = OfflineFlowState()
        flow.startDrawing {}
        flow.configBbox = Bbox.of(5.0, 45.0, 5.1, 45.1)
        assertFalse(flow.finishConfig())
    }

    @Test fun `annuler le cadrage oublie la bibliotheque`() {
        val flow = OfflineFlowState()
        flow.startDrawing(fromLibrary = true) {}
        flow.cancelDrawing()
        assertFalse(flow.fromLibrary)
    }
}
