package com.tunturo.app.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Test

/** Les crans d'un curseur entier en bulle : un par valeur, comme le pas-a-pas qu'il remplace. */
class UnitStepsTest {

    @Test fun `font sizes from 7 to 28 keep every value reachable`() {
        // 22 valeurs : 20 crans entre les deux bornes.
        assertEquals(20, unitSteps(7, 28))
    }

    @Test fun `round trip through the slider fraction lands on each integer`() {
        (7..28).forEach { value -> assertEquals(value, valueOf(fractionOf(value, 7, 28), 7, 28)) }
    }

    @Test fun `degenerate ranges have no intermediate step`() {
        assertEquals(0, unitSteps(5, 6))
        assertEquals(0, unitSteps(5, 5))
    }
}
