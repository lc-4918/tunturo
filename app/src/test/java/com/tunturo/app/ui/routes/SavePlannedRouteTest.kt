package com.tunturo.app.ui.routes

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.tunturo.app.data.db.AppDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Le parcours du planificateur range dans la bibliotheque : la trace creee s'ouvre aussitot sur son profil,
 * et la carte est cadree par l'ecran, pas par la fermeture suivante du menu.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr", application = TestTunturoApp::class)
class SavePlannedRouteTest {

    private val app = ApplicationProvider.getApplicationContext<TestTunturoApp>()
    private val db = AppDatabase.get(app)

    private val routeGpx = """
        <?xml version="1.0" encoding="UTF-8"?>
        <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
          <trk><name>Col</name><trkseg>
            <trkpt lat="45.10" lon="5.70"><ele>500</ele></trkpt>
            <trkpt lat="45.11" lon="5.71"><ele>560</ele></trkpt>
            <trkpt lat="45.12" lon="5.73"><ele>640</ele></trkpt>
          </trkseg></trk>
        </gpx>
    """.trimIndent().toByteArray()

    private fun settle(done: () -> Boolean) {
        repeat(100) {
            shadowOf(Looper.getMainLooper()).idle()
            if (done()) return
            Thread.sleep(20)
        }
    }

    @Test fun `la trace enregistree s'ouvre sur son profil, sans curseur`() {
        val vm = MainViewModel(app)
        var savedId: Long? = null
        var savedBounds: DoubleArray? = null
        vm.savePlannedRoute(routeGpx, "Col.gpx", folderId = null, routingProfile = "foot") { id, bounds ->
            savedId = id; savedBounds = bounds
        }
        settle { savedId != null && vm.computed.value != null }

        assertNotNull("l'ecran est prevenu de la trace creee", savedId)
        assertEquals("la trace creee est la trace selectionnee", savedId, vm.activeLayerId.value)
        assertNotNull("son profil est ouvert", vm.computed.value)
        assertNull("aucun point n'a ete tape : pas de curseur", vm.cursor.value)
        val bounds = savedBounds!!
        assertTrue("emprise de la trace", bounds[0] in 5.69..5.71 && bounds[3] in 45.11..45.13)
        assertNull("le menu ne recadrera pas la carte a sa fermeture", vm.consumePendingFit())
        val layer = runBlocking { db.layers().all().first() }.first { it.id == savedId }
        assertEquals("la discipline du calcul est gardee", "foot", layer.routingProfile)
    }
}
