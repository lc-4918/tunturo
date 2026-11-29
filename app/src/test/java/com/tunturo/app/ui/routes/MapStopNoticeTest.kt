package com.tunturo.app.ui.routes

import com.tunturo.app.location.LocationHub.StopReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Le bandeau d'arret du suivi sur la carte : plus rien pour la localisation coupee. */
class MapStopNoticeTest {

    @Test fun `location switched off in the phone shows no banner`() {
        assertNull(mapStopNotice(StopReason.SENSOR_OFF))
    }

    @Test fun `other stops keep their banner`() {
        listOf(StopReason.SYSTEM, StopReason.SENSOR_SILENT).forEach { assertEquals(it, mapStopNotice(it)) }
    }

    @Test fun `no stop shows no banner`() {
        assertNull(mapStopNotice(null))
    }
}
