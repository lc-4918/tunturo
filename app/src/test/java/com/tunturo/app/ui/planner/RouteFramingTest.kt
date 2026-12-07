package com.tunturo.app.ui.planner

import org.junit.Assert.assertEquals
import org.junit.Test

/** La carte se cadre sur le parcours dans la place que laisse la bande, donc une fois celle-ci mesuree. */
class RouteFramingTest {
    @Test fun `framing waits for an expanded band to report its height`() {
        assertEquals(RouteFraming.UnmeasuredMs, RouteFraming.settleDelayMs(bandExpanded = true, bandHeightPx = 0))
        assertEquals(RouteFraming.SettledMs, RouteFraming.settleDelayMs(bandExpanded = true, bandHeightPx = 900))
    }

    @Test fun `a collapsed band does not delay framing`() {
        assertEquals(RouteFraming.SettledMs, RouteFraming.settleDelayMs(bandExpanded = false, bandHeightPx = 0))
    }
}
