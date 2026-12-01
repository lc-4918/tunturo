package com.tunturo.app.ui.alert

import com.tunturo.app.domain.model.Sample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Le profil du tableau de bord : zoom, graduations, sens de lecture et etiquette du curseur.
 */
class DashboardProfileMathTest {

    /** Sans zoom, la trace entiere ; zoome, la portion des echantillons de la fenetre. */
    @Test fun `la vue suit la fenetre de zoom`() {
        val samples = (0..10).map { sample(it * 100.0, 200.0) }
        assertEquals(ProfileWindow(0.0, 1_000.0), DashboardProfileMath.viewOf(samples, null))
        assertEquals(ProfileWindow(200.0, 500.0), DashboardProfileMath.viewOf(samples, 2..5))
    }

    /** "Ma position" recentre la fenetre sans en changer la largeur, ni sortir de la trace. */
    @Test fun `recentrer garde la largeur et reste dans la trace`() {
        assertEquals(45..54, DashboardProfileMath.centerIndices(10..19, 100, 50))
        assertEquals(90..99, DashboardProfileMath.centerIndices(10..19, 100, 98))
        assertEquals(0..9, DashboardProfileMath.centerIndices(40..49, 100, 1))
    }

    /** Des graduations rondes, quatre intervalles au plus, qui encadrent la trace. */
    @Test fun `les graduations sont rondes et encadrent la trace`() {
        val ticks = DashboardProfileMath.ticks(212.0, 958.0)
        assertTrue("au plus quatre intervalles", ticks.size in 2..5)
        assertTrue(ticks.first() <= 212.0 && ticks.last() >= 958.0)
        val step = ticks[1] - ticks[0]
        ticks.zipWithNext().forEach { (a, b) -> assertEquals(step, b - a, 1e-9) }
        ticks.forEach { assertEquals(0.0, it % step, 1e-9) }
    }

    /** A l'envers, le profil se lit dans le sens de la marche : l'arrivee est a gauche. */
    @Test fun `a l'envers, le profil se retourne`() {
        val samples = listOf(sample(0.0, 100.0), sample(1_000.0, 300.0), sample(3_000.0, 200.0))
        val mirrored = DashboardProfileMath.mirrored(samples)
        assertEquals(listOf(0.0, 2_000.0, 3_000.0), mirrored.map { it.x })
        assertEquals(listOf(200.0, 300.0, 100.0), mirrored.map { it.z })
        assertEquals(2_500.0, DashboardProfileMath.mirroredX(samples, 500.0), 0.0)
    }

    private fun sample(x: Double, z: Double) = Sample(x, z, 0.0, null, 0.0, 0.0)
}
