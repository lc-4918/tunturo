package com.tunturo.app.ui.components

import android.content.Context
import android.os.Vibrator
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** La vibration breve d'une selection sur la carte. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class MapHapticsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    @Suppress("DEPRECATION")
    private val vibrator = shadowOf(context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)

    @Test fun `a selection buzzes briefly, less than grabbing a step`() {
        vibrator.setHasVibrator(true)
        assertTrue(MapHaptics.buzz(context, MapHaptics.SELECTION_MS))
        assertEquals(MapHaptics.SELECTION_MS, vibrator.milliseconds)
        assertTrue(MapHaptics.SELECTION_MS < MapHaptics.GRAB_MS)
    }

    @Test fun `a device without vibrator reports it`() {
        vibrator.setHasVibrator(false)
        assertFalse(MapHaptics.buzz(context, MapHaptics.SELECTION_MS))
        assertFalse(MapHaptics.buzz(null, MapHaptics.SELECTION_MS))
    }
}
