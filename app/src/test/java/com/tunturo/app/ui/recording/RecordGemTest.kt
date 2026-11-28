package com.tunturo.app.ui.recording

import com.tunturo.app.domain.geo.RecordingPhase
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** L'onde de la sphere d'enregistrement : elle ne pulse que pendant l'enregistrement, animations permises. */
class RecordGemTest {

    @Test fun `l'onde pulse pendant l'enregistrement`() {
        assertTrue(recordHaloShown(RecordingPhase.RECORDING, animationsEnabled = true))
    }

    @Test fun `ni au repos ni en pause`() {
        assertFalse(recordHaloShown(RecordingPhase.IDLE, animationsEnabled = true))
        assertFalse(recordHaloShown(RecordingPhase.PAUSED, animationsEnabled = true))
    }

    @Test fun `animations coupees, l'onde se fige meme en enregistrement`() {
        assertFalse(recordHaloShown(RecordingPhase.RECORDING, animationsEnabled = false))
    }
}
