package com.tunturo.app.ui.planner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Un tap sur le parcours, son depart ou son arrivee : la bande se redeploie, et la carte se cadre sur
 * tout le trajet (une demande de cadrage par tap).
 */
class ShowWholeRouteTest {

    @Test fun `planificateur ferme, rien ne se passe`() {
        val state = RoutePlannerState()
        state.showWholeRoute()
        assertFalse(state.open)
        assertEquals(0, state.frameRequest)
    }

    @Test fun `bande rangee, elle se redeploie et le cadrage est demande`() {
        val state = RoutePlannerState()
        state.openPlanner()
        state.collapse(true)
        state.showWholeRoute()
        assertFalse("bande redeployee", state.collapsed)
        assertEquals(1, state.frameRequest)
    }

    /** Le tap ne sert qu'a regarder : meme avec une etape sur la position actuelle, rien ne se recalcule. */
    @Test fun `redeployer la bande ne relance pas le calcul`() {
        val state = RoutePlannerState()
        state.openPlanner()
        state.choose(state.steps.first(), StepTarget.CurrentPosition)
        state.collapse(true)
        val revisionBefore = state.revision
        state.showWholeRoute()
        assertFalse("bande redeployee", state.collapsed)
        assertEquals("aucun recalcul", revisionBefore, state.revision)
    }

    @Test fun `bande ouverte, chaque tap redemande le cadrage`() {
        val state = RoutePlannerState()
        state.openPlanner()
        state.showWholeRoute()
        state.showWholeRoute()
        assertFalse(state.collapsed)
        assertEquals(2, state.frameRequest)
    }
}
