package com.tunturo.app.ui.components

import com.tunturo.app.ui.components.TrackEmphasis.Level
import com.tunturo.app.ui.components.TrackEmphasis.Role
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

    @Test fun `shadow is a little wider than the casing it underlines`() {
        val shadow = TrackEmphasis.shadowStops(4f)
        val casing = TrackEmphasis.casingStops(4f)
        shadow.zip(casing).forEach { (s, c) -> assertTrue(s.second > c.second) }
    }

    /** Le reglage d'epaisseur vaut pour tous les traits : doubler la trace double tout ce qui la borde. */
    @Test fun `every emphasis width scales with the track width`() {
        val stopsByTrack = listOf<(Float) -> List<Pair<Float, Float>>>(
            HighlightWidth::lineStops, HighlightWidth::casingStops,
            TrackEmphasis::routeCasingStops, TrackEmphasis::shadowStops,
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

    /** La largeur par defaut garde le rendu qu'elle avait avant le passage en proportion. */
    @Test fun `default track width keeps its former highlight widths`() {
        assertEquals(listOf(6f to 4.25f, 11f to 7f), HighlightWidth.lineStops(4f))
        assertEquals(listOf(6f to 5.5f, 11f to 11f), HighlightWidth.casingStops(4f))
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
