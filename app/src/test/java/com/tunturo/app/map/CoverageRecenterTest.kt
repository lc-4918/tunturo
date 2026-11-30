package com.tunturo.app.map

import com.tunturo.app.map.offline.Bbox
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Le rond d'attente du recadrage : il couvre l'attente quand la carte va bouger, et seulement alors.
 * Temps VIRTUEL (`runTest`) : les delais ne coutent rien a l'horloge reelle.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CoverageRecenterTest {

    private val franceBounds = CoverageBounds.of("ign_fr")!!

    /** Madrid au zoom 18 : une vue minuscule, loin de la France. */
    private val madridZoom18 = Bbox(-3.704, 40.415, -3.702, 40.417)

    /** L'Espagne au zoom 6 : la vue deborde sur le sud de la France. */
    private val spainZoom6 = Bbox(-14.0, 34.0, 7.0, 46.0)

    private class Recorder {
        val busyChanges = mutableListOf<Boolean>()
        var fittedTo: Bbox? = null
        var followReleased = false
        val busy get() = busyChanges.lastOrNull() ?: false
    }

    @Test fun `hors de l'emprise, le rond s'affiche des l'activation et jusqu'au recadrage`() = runTest {
        val recorder = Recorder()
        val job = launch {
            CoverageRecenter.run(franceBounds, { madridZoom18 }, { CoverageProbe.Coverage.EMPTY }, { recorder.followReleased = true },
                { recorder.fittedTo = it }, { recorder.busyChanges += it })
        }
        runCurrent()
        assertEquals("recadre sans delai", franceBounds, recorder.fittedTo)
        assertTrue("rond visible pendant le deplacement", recorder.busy)
        job.join()
        assertFalse(recorder.busy)
    }

    @Test fun `vue qui chevauche l'emprise et tuile couverte, ni rond ni deplacement`() = runTest {
        val recorder = Recorder()
        CoverageRecenter.run(franceBounds, { spainZoom6 }, { CoverageProbe.Coverage.COVERED }, { recorder.followReleased = true },
            { recorder.fittedTo = it }, { recorder.busyChanges += it })
        assertNull(recorder.fittedTo)
        assertFalse("le rond ne s'est jamais montre", recorder.busyChanges.contains(true))
    }

    @Test fun `vue qui chevauche l'emprise et tuile vide, rond le temps du deplacement seulement`() = runTest {
        val recorder = Recorder()
        val job = launch {
            CoverageRecenter.run(franceBounds, { spainZoom6 }, { CoverageProbe.Coverage.EMPTY }, { recorder.followReleased = true },
                { recorder.fittedTo = it }, { recorder.busyChanges += it })
        }
        runCurrent()
        assertTrue(recorder.busy)
        assertEquals("recadre sans delai", franceBounds, recorder.fittedTo)
        job.join()
        assertFalse(recorder.busy)
    }

    @Test fun `sonde sans avis, le rond affiche par l'emprise disparait sans deplacement`() = runTest {
        val recorder = Recorder()
        CoverageRecenter.run(franceBounds, { madridZoom18 }, { CoverageProbe.Coverage.UNKNOWN }, { recorder.followReleased = true },
            { recorder.fittedTo = it }, { recorder.busyChanges += it })
        assertNull(recorder.fittedTo)
        assertEquals(listOf(true, false), recorder.busyChanges)
    }

    @Test fun `un autre fond choisi pendant la sonde cache le rond`() = runTest {
        val recorder = Recorder()
        val probeStarted = kotlinx.coroutines.CompletableDeferred<Unit>()
        val job = launch {
            CoverageRecenter.run(franceBounds, { madridZoom18 },
                { probeStarted.complete(Unit); kotlinx.coroutines.awaitCancellation() }, { recorder.followReleased = true },
                { recorder.fittedTo = it }, { recorder.busyChanges += it })
        }
        runCurrent()
        assertTrue(probeStarted.isCompleted)
        assertTrue(recorder.busy)
        job.cancel()
        runCurrent()
        assertFalse(recorder.busy)
        assertNull(recorder.fittedTo)
    }

    @Test fun `le recadrage coupe le suivi, avant de deplacer la carte`() = runTest {
        val events = mutableListOf<String>()
        CoverageRecenter.run(franceBounds, { madridZoom18 }, { CoverageProbe.Coverage.EMPTY },
            { events += "release" }, { events += "fit" }, {})
        assertEquals(listOf("release", "fit"), events)
    }

    @Test fun `sans recadrage, le suivi reste arme`() = runTest {
        for (verdict in listOf(CoverageProbe.Coverage.COVERED, CoverageProbe.Coverage.UNKNOWN)) {
            val recorder = Recorder()
            CoverageRecenter.run(franceBounds, { madridZoom18 }, { verdict },
                { recorder.followReleased = true }, { recorder.fittedTo = it }, {})
            assertFalse("$verdict", recorder.followReleased)
        }
    }
}
