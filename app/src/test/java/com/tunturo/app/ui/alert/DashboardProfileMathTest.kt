package com.tunturo.app.ui.alert

import com.tunturo.app.domain.geo.ProfileScale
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

    /** "1 cm = 300 m" reste trois cents metres, meme affiche en pieds. */
    @Test fun `en imperial, l'echelle est tenue et les graduations rondes en pieds`() {
        val samples = listOf(sample(0.0, 200.0), sample(20_000.0, 500.0))
        val window = DashboardProfileMath.scaleWindow(samples, ProfileScale.DEFAULT, 3.28084, 800f, 900f, 160f)
        assertEquals(300.0, window.spanZ / (window.heightPx / 160f), 0.1)
        window.ticks.forEach { assertEquals(0.0, Math.IEEEremainder(it * 3.28084, 50.0), 1e-6) }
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
