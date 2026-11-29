package com.tunturo.app.location

import com.tunturo.app.domain.geo.RecordingPhase
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Le suivi ecran eteint, et sa notification, seulement pour une trace suivie ou un enregistrement en cours. */
class BackgroundTrackingTest {

    @Test fun `nothing followed and nothing recorded keeps tracking on screen only`() {
        assertFalse(BackgroundTracking.needed(trackFollowed = false, recordingPhase = RecordingPhase.IDLE))
    }

    @Test fun `a followed track needs screen-off tracking`() {
        assertTrue(BackgroundTracking.needed(trackFollowed = true, recordingPhase = RecordingPhase.IDLE))
    }

    @Test fun `a running recording needs screen-off tracking`() {
        assertTrue(BackgroundTracking.needed(trackFollowed = false, recordingPhase = RecordingPhase.RECORDING))
    }

    @Test fun `a paused recording alone does not`() {
        RecordingPhase.entries.filter { it != RecordingPhase.RECORDING }.forEach { phase ->
            assertFalse(phase.name, BackgroundTracking.needed(trackFollowed = false, recordingPhase = phase))
        }
    }

    @Test fun `a followed track during a paused recording still does`() {
        RecordingPhase.entries.forEach { phase ->
            assertTrue(phase.name, BackgroundTracking.needed(trackFollowed = true, recordingPhase = phase))
        }
    }
}
