package com.tunturo.app.location

import com.tunturo.app.domain.model.Sample
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** L'alerte de l'itineraire calcule : elle s'arme seule, sans tableau de bord, et se tait a l'arrivee. */
class RouteAlertWatchTest {

    // Une ligne droite vers le nord, de 1112 m.
    private val samples = listOf(
        Sample(0.0, 0.0, 0.0, null, 5.7, 45.2),
        Sample(1112.0, 0.0, 0.0, null, 5.7, 45.21),
    )
    private val threshold = 50.0

    @Before @After fun reset() {
        TrackWatch.acceptRouteAlert()
        TrackWatch.stop()
        TrackWatch.setDashboard(false)
        FollowCatalog.setRoute(null, "")
    }

    private fun follow(layerId: Long = FollowCatalog.ROUTE_ID) =
        TrackWatch.follow(TrackWatch.Followed(layerId, "Trajet", 0, 1, samples), 2.0, threshold)

    private fun step(alongM: Double, awayM: Double = 2.0) =
        TrackWatch.step(awayM, threshold, alongM, autoArmRoute = true)

    @Test fun `wrong way at the start raises the alert`() {
        follow()
        step(0.0)
        assertTrue(TrackWatch.armed.value)
        assertEquals(TrackWatch.Step.Alert, step(0.0, awayM = 60.0))
    }

    @Test fun `a library track never arms itself`() {
        follow(layerId = 7)
        step(0.0)
        assertFalse(TrackWatch.armed.value)
    }

    @Test fun `crossing the route stays silent`() {
        follow()
        step(550.0)
        assertFalse(TrackWatch.armed.value)
        assertEquals(TrackWatch.Step.Stay, step(552.0, awayM = 60.0))
        assertEquals(TrackWatch.Step.Leave, step(552.0, awayM = 90.0))
    }

    @Test fun `following from the middle arms after a hundred metres`() {
        follow()
        step(400.0)
        step(510.0)
        assertTrue(TrackWatch.armed.value)
        assertEquals(TrackWatch.Step.Alert, step(520.0, awayM = 60.0))
    }

    @Test fun `leaving after arrival stays silent`() {
        follow()
        listOf(0.0, 500.0, 1100.0).forEach { step(it) }
        assertTrue(TrackWatch.armed.value)
        assertEquals(TrackWatch.Step.Stay, step(1112.0, awayM = 60.0))
        assertEquals(TrackWatch.Step.Leave, step(1112.0, awayM = 90.0))
        assertFalse(TrackWatch.alerting.value)
    }

    @Test fun `passing by a finished route again stays silent`() {
        follow()
        listOf(0.0, 500.0, 1100.0).forEach { step(it) }
        step(1112.0, awayM = 60.0)
        TrackWatch.stop()
        follow()
        step(1100.0)
        assertFalse("pres de l'arrivee", TrackWatch.armed.value)
        step(950.0)
        assertTrue("le retour par le meme chemin", TrackWatch.armed.value)
    }

    @Test fun `closing the dashboard keeps watching the route`() {
        TrackWatch.setDashboard(true)
        follow()
        TrackWatch.setDashboard(false)
        assertTrue(TrackWatch.followsRoute)
        assertFalse(TrackWatch.dashboard.value)
    }

    @Test fun `bell turned off is remembered until another route`() {
        FollowCatalog.setRoute(samples, "Trajet")
        follow()
        step(0.0)
        TrackWatch.setArmed(false)
        step(5.0)
        assertFalse(TrackWatch.armed.value)
        FollowCatalog.setRoute(samples.toList(), "Trajet")
        assertTrue("meme itineraire", TrackWatch.routeAlertDeclined)
        FollowCatalog.setRoute(samples.reversed(), "Retour")
        assertFalse("autre itineraire", TrackWatch.routeAlertDeclined)
    }

    @Test fun `stop from the notification declines the alert`() {
        follow()
        TrackWatch.stopFromNotification()
        assertNull(TrackWatch.followed.value)
        assertTrue(TrackWatch.routeAlertDeclined)
    }

    @Test fun `a recomputed route replaces the old one only when on it`() {
        follow()
        step(0.0)
        val recomputed = samples + Sample(2224.0, 0.0, 0.0, null, 5.7, 45.22)
        val candidate = FollowCatalog.candidate(FollowCatalog.ROUTE_ID, "Trajet", 0, 1, recomputed)
        assertTrue(TrackWatch.replaceRoute(candidate, 45.205, 5.7))
        assertEquals(recomputed, TrackWatch.followed.value?.samples)
        assertTrue("la cloche reste", TrackWatch.armed.value)
        assertFalse(TrackWatch.replaceRoute(candidate, 45.205, 5.71))
        assertNull(TrackWatch.followed.value)
    }
}
