package com.tunturo.app.ui.planner

import com.tunturo.app.geocode.GeocodePlace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Ce que la bande doit montrer apres un ajout (cf. [RoutePlannerState.revealRequest]), et les segments
 * Profil | Details, qui s'excluent.
 */
class PlannerRevealTest {

    private val revel = GeocodePlace("Revel", 1.99, 43.46)
    private val malegoude = GeocodePlace("Malegoude", 1.5, 43.2)
    private val soreze = GeocodePlace("Soreze", 2.07, 43.45)

    private fun planner() = RoutePlannerState().apply { openPlanner() }

    @Test fun `le plus de la bande demande a montrer l'etape vide, en rapide`() {
        val state = planner()
        state.addStep()
        val request = state.revealRequest!!
        assertEquals(state.steps[state.steps.lastIndex - 1].id, request.stepId)
        assertTrue(request.quick)
    }

    @Test fun `un depart, une arrivee, une etape depuis la carte demandent a montrer leur ligne`() {
        val state = planner()
        state.setStart(revel)
        assertEquals(state.steps.first().id, state.revealRequest!!.stepId)
        assertFalse(state.revealRequest!!.quick)
        state.setEnd(malegoude)
        assertEquals(state.steps.last().id, state.revealRequest!!.stepId)
        state.addWaypoint(soreze)
        val inserted = state.steps.first { (it.target as? StepTarget.Place)?.place == soreze }
        assertEquals(inserted.id, state.revealRequest!!.stepId)
    }

    /** Deux ajouts de suite sur la meme ligne restent deux demandes : la bande rejoue l'effet. */
    @Test fun `deux demandes pour la meme ligne se distinguent`() {
        val state = planner()
        state.setStart(revel)
        val first = state.revealRequest
        state.setStart(soreze)
        assertNotEquals(first, state.revealRequest)
    }

    @Test fun `une demande montree est levee, sauf si une autre l'a remplacee`() {
        val state = planner()
        state.setStart(revel)
        val first = state.revealRequest!!
        state.setEnd(malegoude)
        state.consumeReveal(first)
        assertTrue("la plus recente reste", state.revealRequest != null)
        state.consumeReveal(state.revealRequest!!)
        assertNull(state.revealRequest)
    }

    @Test fun `planificateur plein, aucune demande`() {
        val state = planner()
        repeat(MaxPlannerSteps) { state.addStep() }
        state.consumeReveal(state.revealRequest!!)
        assertFalse(state.canAddStep)
        state.addStep()
        assertNull(state.revealRequest)
    }

    @Test fun `profil et details s'excluent`() {
        val state = planner()
        state.toggleProfile()
        assertTrue(state.profileVisible)
        state.toggleDetails()
        assertTrue(state.detailsVisible)
        assertFalse("ouvrir les details ferme le profil", state.profileVisible)
        state.toggleProfile()
        assertFalse("ouvrir le profil ferme les details", state.detailsVisible)
        state.toggleProfile()
        assertFalse("toucher le segment ouvert le referme", state.profileVisible)
    }
}
