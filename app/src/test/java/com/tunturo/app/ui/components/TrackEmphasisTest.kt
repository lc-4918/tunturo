package com.tunturo.app.ui.components

import com.tunturo.app.domain.model.Sample
import com.tunturo.app.ui.components.TrackEmphasis.Level
import com.tunturo.app.ui.components.TrackEmphasis.Role
import com.tunturo.app.ui.theme.PlannerColorGuard
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** La grammaire des traits (rien / lisere / lisere et ombrage) et la brillance de la trace suivie. */
class TrackEmphasisTest {

    @Test fun `each role gets the level decided for it`() {
        assertEquals(Level.NONE, TrackEmphasis.levelOf(Role.RESTING))
        assertEquals(Level.CASING, TrackEmphasis.levelOf(Role.RECORDING))
        assertEquals(Level.CASING, TrackEmphasis.levelOf(Role.ROUTE))
        assertEquals(Level.CASING, TrackEmphasis.levelOf(Role.SEGMENT))
        assertEquals(Level.FOREGROUND, TrackEmphasis.levelOf(Role.SELECTED))
        assertEquals(Level.FOREGROUND, TrackEmphasis.levelOf(Role.FOLLOWED))
        assertEquals(Level.FOREGROUND, TrackEmphasis.levelOf(Role.ROUTE_OPEN))
    }

    /** Le parcours passe au premier plan bande deployee, et seulement s'il existe. */
    @Test fun `route comes to the foreground only with the planner expanded on a route`() {
        assertTrue(TrackEmphasis.routeInForeground(plannerExpanded = true, hasRoute = true))
        assertFalse(TrackEmphasis.routeInForeground(plannerExpanded = false, hasRoute = true))
        assertFalse(TrackEmphasis.routeInForeground(plannerExpanded = true, hasRoute = false))
        assertTrue(TrackEmphasis.routeInForeground(plannerExpanded = false, hasRoute = true, shownAsFollowed = true))
    }

    /** Le tableau de bord qui suit l'itineraire le montre comme une trace suivie, sauf pendant le calcul. */
    @Test fun `the followed route looks followed until the planner comes back`() {
        fun shown(followsRoute: Boolean = true, dashboardOpen: Boolean = true, planning: Boolean = false) =
            TrackEmphasis.routeShownAsFollowed(followsRoute, dashboardOpen, planning, hasRoute = true)
        assertTrue(shown())
        assertFalse("bande du calcul deployee", shown(planning = true))
        assertFalse("tableau de bord ferme", shown(dashboardOpen = false))
        assertFalse("autre trace suivie", shown(followsRoute = false))
    }

    /** Une trace a la fois selectionnee et suivie ne recoit que l'emphase de la suivie. */
    @Test fun `a selected track that is also followed is emphasized once`() {
        assertNull(TrackEmphasis.selectedKey("ly3", "ly3"))
        assertEquals("ly3", TrackEmphasis.selectedKey("ly3", "ly5"))
        assertEquals("ly3", TrackEmphasis.selectedKey("ly3", null))
        assertNull(TrackEmphasis.selectedKey(null, "ly5"))
    }

    /** Le lisere du parcours reste sous celui d'une mise en evidence, qui doit se lire par-dessus. */
    @Test fun `route casing stays thinner than a highlight casing at every zoom`() {
        for (trackDp in listOf(2f, 4f, 8f)) {
            val route = TrackEmphasis.routeCasingStops(trackDp)
            val highlight = HighlightWidth.casingStops(trackDp)
            var zoom = 3f
            while (zoom <= 18f) {
                val routeWidth = HighlightWidth.at(route, zoom)
                assertTrue("zoom $zoom", routeWidth < HighlightWidth.at(highlight, zoom))
                assertTrue("zoom $zoom", routeWidth > trackDp)
                zoom += 0.5f
            }
        }
    }

    @Test fun `shadow is a little wider than the outline it underlines`() {
        val shadow = TrackEmphasis.shadowStops(4f)
        val outline = TrackEmphasis.outlineStops(TrackEmphasis.casingStops(4f), 4f)
        shadow.zip(outline).forEach { (s, o) -> assertTrue(s.second > o.second) }
    }

    /**
     * De la moitie d'un pays au sentier, chaque surbrillance garde un bord blanc d'au moins 0,28 largeur de
     * trace par cote, cerne d'un contour sombre : en dessous, la trace se perd sur le Scan 25.
     */
    @Test fun `every highlight keeps a visible casing and outline at every zoom`() {
        val roles = listOf<Pair<(Float) -> List<Pair<Float, Float>>, (Float) -> List<Pair<Float, Float>>>>(
            TrackEmphasis::lineStops to TrackEmphasis::casingStops,
            HighlightWidth::lineStops to HighlightWidth::casingStops,
            TrackEmphasis::routeLineStops to TrackEmphasis::routeCasingStops,
        )
        for (trackDp in listOf(2f, 4f, 8f)) for ((lineStops, casingStops) in roles) {
            val outlineStops = TrackEmphasis.outlineStops(casingStops(trackDp), trackDp)
            for (zoom in 3..18) {
                val line = HighlightWidth.at(lineStops(trackDp), zoom.toFloat())
                val casing = HighlightWidth.at(casingStops(trackDp), zoom.toFloat())
                val outline = HighlightWidth.at(outlineStops, zoom.toFloat())
                assertTrue("zoom $zoom", (casing - line) / 2 >= trackDp * 0.28f)
                assertTrue("zoom $zoom", outline > casing)
            }
        }
    }

    /** Du plus bas au plus haut : suivie, parcours, selection. Seuls les calques mal places bougent. */
    @Test fun `selected line ends above the route, itself above the followed and resting lines`() {
        val order = mutableListOf("map", "selected", "followed", "route-casing", "route", "ly1", "ly2", "pin")
        val moved = mutableListOf<String>()
        val stacks = listOf(listOf("followed"), listOf("route-shadow", "route-casing", "route"), listOf("selected"))
        restackLines(order, setOf("ly1", "ly2"), stacks) { id, _ -> moved += id }
        assertEquals(listOf("map", "ly1", "ly2", "followed", "route-casing", "route", "selected", "pin"), order)
        assertEquals(listOf("followed", "route-casing", "route", "selected"), moved)
    }

    @Test fun `lines already stacked are left in place`() {
        val order = mutableListOf("map", "ly1", "followed", "route", "selected", "pin")
        val before = order.toList()
        val stacks = listOf(listOf("followed"), listOf("absent", "route"), emptyList(), listOf("selected"))
        restackLines(order, setOf("ly1", "ly9"), stacks) { id, _ -> throw AssertionError("moved $id") }
        assertEquals(before, order)
    }

    /** Une selection abandonnee redevient une trace au repos : le parcours repasse devant elle. */
    @Test fun `a deselected line goes back under the route`() {
        val order = mutableListOf("map", "ly1", "route", "ly2", "pin")
        restackLines(order, setOf("ly1", "ly2"), listOf(listOf("route"))) { _, _ -> }
        assertEquals(listOf("map", "ly1", "ly2", "route", "pin"), order)
    }

    /** Le parcours calcule a le bleu des segments, et palit sous eux pour qu'ils ressortent. */
    @Test fun `planner route shares the segment color and turns pale under highlighted segments`() {
        assertEquals(RouteHighlightColor, PlannerRouteColor.of(segmentsHighlighted = false))
        assertEquals(PlannerRouteColor.Pale, PlannerRouteColor.of(segmentsHighlighted = true))
        assertTrue(PlannerColorGuard.distance(PlannerRouteColor.Pale, RouteHighlightColor)!! > 2 * PlannerColorGuard.MinimumDistance)
    }

    /** La coloration par pente l'emporte : la couleur unie, pale ou non, n'y apparait pas. */
    @Test fun `slope coloring overrides the planner route color`() {
        val samples = listOf(Sample(0.0, 0.0, 0.0, null, 1.44, 43.60), Sample(100.0, 8.0, 8.0, null, 1.45, 43.60))
        assertTrue(SlopeLines.features(samples, null, PlannerRouteColor.Pale).contains(PlannerRouteColor.Pale))
        assertFalse(SlopeLines.features(samples, 10, PlannerRouteColor.Pale).contains(PlannerRouteColor.Pale))
    }

    /** Le reglage d'epaisseur vaut pour tous les traits : doubler la trace double tout ce qui la borde. */
    @Test fun `every emphasis width scales with the track width`() {
        val stopsByTrack = listOf<(Float) -> List<Pair<Float, Float>>>(
            HighlightWidth::lineStops, HighlightWidth::casingStops,
            TrackEmphasis::routeLineStops, TrackEmphasis::routeCasingStops, TrackEmphasis::shadowStops,
            TrackEmphasis::lineStops, TrackEmphasis::casingStops,
        )
        stopsByTrack.forEach { stops ->
            stops(3f).zip(stops(6f)).forEach { (thin, thick) -> assertEquals(thin.second * 2, thick.second, 1e-4f) }
        }
        assertEquals(TrackEmphasis.shadowBlurDp(3f) * 2, TrackEmphasis.shadowBlurDp(6f), 1e-4f)
        assertEquals(TrackEmphasis.shineBlurDp(3f) * 2, TrackEmphasis.shineBlurDp(6f), 1e-4f)
        assertArrayEquals(TrackEmphasis.shadowTranslateDp(3f).map { it * 2 }.toTypedArray(), TrackEmphasis.shadowTranslateDp(6f))
    }

    /**
     * Une trace au premier plan s'elargit moins que l'enregistrement ou qu'un segment, jamais moins que la
     * trace au repos, et son lisere la borde a tout zoom.
     */
    @Test fun `foreground trace is widened less than a highlight`() {
        var zoom = 3f
        while (zoom <= 18f) {
            val line = HighlightWidth.at(TrackEmphasis.lineStops(4f), zoom)
            assertTrue("zoom $zoom", line >= 4f)
            assertTrue("zoom $zoom", line <= HighlightWidth.at(HighlightWidth.lineStops(4f), zoom))
            assertTrue("zoom $zoom", HighlightWidth.at(TrackEmphasis.casingStops(4f), zoom) > line)
            zoom += 0.5f
        }
    }

    /** Ou commence le reflet dans le motif : la longueur des vides qui le precedent. */
    private fun glintStart(pattern: Array<Float>): Float =
        if (pattern[0] > 0f) FollowShine.PERIOD - (FollowShine.DASH - pattern[0]) else pattern[1]

    @Test fun `every shine pattern spans one period with one glint`() {
        for (forward in listOf(true, false)) for (phase in 0 until FollowShine.STEPS) {
            val pattern = FollowShine.dashArray(phase, forward)
            assertEquals(4, pattern.size)
            assertEquals(FollowShine.PERIOD, pattern.sum(), 1e-4f)
            assertEquals(FollowShine.DASH, pattern[0] + pattern[2], 1e-4f)
            assertTrue(pattern.all { it >= 0f })
        }
    }

    @Test fun `shine moves forward along the track, backward when reversed`() {
        val step = FollowShine.PERIOD / FollowShine.STEPS
        val forwardShift = glintStart(FollowShine.dashArray(1, true)) - glintStart(FollowShine.dashArray(0, true))
        val backwardShift = glintStart(FollowShine.dashArray(1, false)) - glintStart(FollowShine.dashArray(0, false))
        assertEquals(step, forwardShift, 1e-4f)
        assertEquals(-step, (backwardShift + FollowShine.PERIOD / 2) % FollowShine.PERIOD - FollowShine.PERIOD / 2, 1e-4f)
    }

    /** Le centre d'un palier dans la periode, d'apres son motif. */
    private fun center(pattern: Array<Float>, dash: Float): Float {
        val start = if (pattern[0] > 0f) FollowShine.PERIOD - (dash - pattern[0]) else pattern[1]
        return (start + dash / 2) % FollowShine.PERIOD
    }

    /** Les paliers se superposent en fondu : ils doivent rester centres sur le meme point a chaque pas. */
    @Test fun `all shine steps stay centered on the same point`() {
        for (forward in listOf(true, false)) for (phase in 0 until FollowShine.STEPS) {
            val centers = FollowShine.LENGTHS.map { length ->
                val pattern = FollowShine.dashArray(phase, forward, length)
                assertEquals(FollowShine.PERIOD, pattern.sum(), 1e-4f)
                assertEquals(length, pattern[0] + pattern[2], 1e-4f)
                center(pattern, length)
            }
            centers.forEach { c ->
                val gap = Math.abs(c - centers.first())
                assertTrue("phase $phase : $centers", minOf(gap, FollowShine.PERIOD - gap) < 1e-3f)
            }
        }
    }

    @Test fun `shine cycle loops back to its first pattern`() {
        assertArrayEquals(FollowShine.dashArray(0, true), FollowShine.dashArray(FollowShine.STEPS, true))
        assertEquals(0, FollowShine.phaseAt(0))
        assertEquals(0, FollowShine.phaseAt(FollowShine.CYCLE_MS))
        assertEquals(FollowShine.STEPS - 1, FollowShine.phaseAt(FollowShine.CYCLE_MS - 1))
    }
}
