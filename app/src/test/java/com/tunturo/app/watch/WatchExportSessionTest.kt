package com.tunturo.app.watch

import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.Color
import com.tunturo.app.data.db.ProviderEntity
import com.tunturo.app.watch.WatchTiles.WatchTile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/** Un envoi complet : un fond MBTiles, le serveur, et la montre simulee par des requetes HTTP. */
@OptIn(ExperimentalCoroutinesApi::class, ExperimentalEncodingApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WatchExportSessionTest {

    // Des couleurs exactes de la palette : un aplat uni n'est pas trame et ressort a l'identique.
    private val paletteRed = Color.rgb(0xFF, 0x00, 0x00)
    private val paletteGreen = Color.rgb(0x55, 0xAA, 0x55)
    private val paletteBlue = Color.rgb(0x00, 0x55, 0xAA)


    private val scope = TestScope()
    private var startedCount = 0
    // Port 0 : le systeme choisit un port libre au premier envoi, sans fenetre ou un autre processus de test
    // pourrait le prendre (cf. WatchExportSession.boundPort).
    private val session = WatchExportSession(scope, onStarted = { startedCount++ }, port = 0)
    private val mbtilesFile = File.createTempFile("export", ".mbtiles").apply { delete() }

    // La tuile standard (16, 16918, 11771), source du niveau FINE (grille de zoom 16) : rouge en haut a gauche, vert en haut a droite, bleu en bas. : rouge en haut a gauche, vert en haut a droite, bleu en bas.
    private val tiles = listOf(WatchTile(33836, 23542), WatchTile(33837, 23542), WatchTile(33836, 23543))

    private val provider = ProviderEntity(id = "zone", name = "Zone", groupName = "Local", type = "MBTILES", urlTemplate = "zone.mbtiles")

    private fun writeMbtiles() {
        val bitmap = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        for (y in 0 until 256) for (x in 0 until 256) {
            bitmap.setPixel(x, y, if (y >= 128) paletteBlue else if (x < 128) paletteRed else paletteGreen)
        }
        val png = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        SQLiteDatabase.openOrCreateDatabase(mbtilesFile, null).use { database ->
            database.execSQL("CREATE TABLE tiles (zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, tile_data BLOB)")
            database.execSQL("INSERT INTO tiles VALUES (16, 16918, ?, ?)", arrayOf((1 shl 16) - 1 - 11771, png))
        }
    }

    private fun get(path: String, port: Int = session.boundPort): HttpURLConnection =
        URL("http://127.0.0.1:$port$path").openConnection() as HttpURLConnection

    @After fun cleanUp() {
        session.stop()
        mbtilesFile.delete()
    }

    @Test fun `the watch receives each quarter of the basemap tile and progress follows`() {
        writeMbtiles()
        assertTrue(session.start("Tour", tiles, provider, mbtilesFile, detail = WatchTiles.Detail.FINE))
        assertEquals(1, startedCount)
        assertEquals(WatchExportSession.State("Tour", 0, 3), session.state.value)

        val expectedColors = listOf(paletteRed, paletteGreen, paletteBlue)
        tiles.forEachIndexed { index, tile ->
            val connection = get("/watch/tile/16/${tile.x}/${tile.y}")
            assertEquals(200, connection.responseCode)
            val body = connection.inputStream.use { it.readBytes() }.toString(Charsets.UTF_8)
            val packed = Base64.decode(Regex(""""pixels":"([^"]+)"""").find(body)!!.groupValues[1])
            val paletteIndex = WatchTilePixels.unpack(packed)[64 * 128 + 64]
            assertEquals(expectedColors[index], WatchTilePixels.PALETTE[paletteIndex] or 0xFF000000.toInt())
        }
        val finalState = session.state.value!!
        assertEquals(3, finalState.servedCount)
        assertTrue(finalState.complete)
    }

    @Test fun `stopping closes the server`() {
        writeMbtiles()
        assertTrue(session.start("Tour", tiles, provider, mbtilesFile, detail = WatchTiles.Detail.FINE))
        val port = session.boundPort
        session.stop()
        assertNull(session.state.value)
        assertFalse(runCatching { get("/watch/manifest", port).responseCode }.isSuccess)
    }

    @Test fun `the export closes itself after a long silence from the watch`() {
        writeMbtiles()
        session.start("Tour", tiles, provider, mbtilesFile, detail = WatchTiles.Detail.FINE)
        scope.advanceTimeBy(WatchExportSession.IDLE_TIMEOUT_MS - 1_000)
        scope.runCurrent()
        assertEquals(3, session.state.value?.tileCount)
        scope.advanceTimeBy(2_000)
        scope.runCurrent()
        assertNull(session.state.value)
    }

    /**
     * Le port est choisi HORS de la plage ephemere, comme le port fixe de la vraie montre. Un port choisi par
     * le systeme (port 0) est pris dans cette plage, celle des connexions sortantes : entre la fermeture du
     * premier envoi et la reouverture, une connexion d'un autre processus de test pouvait le prendre, et le
     * second envoi echouait - l'echec intermittent des passes completes.
     */
    @Test fun `a second export replaces the first on the same port`() {
        writeMbtiles()
        val fixedPortSession = WatchExportSession(scope, onStarted = {}, port = freePortOutsideEphemeralRange())
        try {
            assertTrue(fixedPortSession.start("Premier", tiles, provider, mbtilesFile))
            val firstPort = fixedPortSession.boundPort
            assertTrue(fixedPortSession.start("Second", tiles.take(1), provider, mbtilesFile))
            assertEquals("le second envoi reprend le port du premier", firstPort, fixedPortSession.boundPort)
            assertEquals("Second", fixedPortSession.state.value?.name)
            assertEquals(200, get("/watch/manifest", fixedPortSession.boundPort).responseCode)
        } finally {
            fixedPortSession.stop()
        }
    }

    /** Un port libre sous la plage ephemere du systeme (cf. ip_local_port_range), tire au hasard. */
    private fun freePortOutsideEphemeralRange(): Int {
        val ephemeralLow = runCatching {
            File("/proc/sys/net/ipv4/ip_local_port_range").readText().trim().split(Regex("\\s+")).first().toInt()
        }.getOrDefault(32768)
        val candidates = (10_000 until minOf(ephemeralLow, 32_768)).shuffled()
        return candidates.first { port ->
            runCatching {
                java.net.ServerSocket().use { socket ->
                    socket.reuseAddress = true
                    socket.bind(java.net.InetSocketAddress(java.net.InetAddress.getLoopbackAddress(), port))
                }
            }.isSuccess
        }
    }

    /** Le port du serveur precedent se libere un instant apres sa fermeture : l'envoi suivant l'attend. */
    @Test fun `an export waits for a port that is being released`() {
        writeMbtiles()
        val port = freePortOutsideEphemeralRange()
        val previousServer = java.net.ServerSocket()
        previousServer.bind(java.net.InetSocketAddress(java.net.InetAddress.getLoopbackAddress(), port))
        val release = kotlin.concurrent.thread { Thread.sleep(150); previousServer.close() }
        val waitingSession = WatchExportSession(scope, onStarted = {}, port = port)
        try {
            assertTrue(waitingSession.start("Tour", tiles, provider, mbtilesFile))
        } finally {
            release.join()
            waitingSession.stop()
        }
    }

    /** Un envoi du fond Trailmap : la fiche TileJSON puis la tuile OpenMapTiles du zoom 14 (ici des reponses enregistrees), agrandie au niveau 17,0. */
    @Test fun `the osm basemap is drawn from openmaptiles tiles and sent to the watch`() {
        val realTile = javaClass.getResourceAsStream("/watch/openmaptiles/14_8257_5982.pbf")!!.readBytes()
        val tileJson = """{"tiles":["https://tiles.example.org/planet/v1/{z}/{x}/{y}.pbf"]}"""
        val asked = mutableListOf<String>()
        val osmSession = WatchExportSession(scope, onStarted = {}, port = 0, vectorFetch = { url ->
            asked.add(url)
            when {
                url == com.tunturo.app.watch.vector.WatchOsmSource.TILEJSON_URL -> tileJson.toByteArray()
                url.endsWith("/14/8257/5982.pbf") -> realTile
                else -> null
            }
        })
        try {
            val osmProvider = com.tunturo.app.watch.vector.WatchOsmSource.provider("Trailmap")
            val tile = WatchTile(132119, 95726)
            assertTrue(osmSession.start("Ville", listOf(tile), osmProvider, null, detail = WatchTiles.Detail.ULTRA_FINE))
            val connection = get("/watch/tile/17/${tile.x}/${tile.y}", osmSession.boundPort)
            assertEquals(200, connection.responseCode)
            val body = connection.inputStream.use { it.readBytes() }.toString(Charsets.UTF_8)
            val indices = WatchTilePixels.unpack(Base64.decode(Regex(""""pixels":"([^"]+)"""").find(body)!!.groupValues[1]))
            assertEquals(WatchTilePixels.TILE_PIXELS, indices.size)
            assertTrue("une carte de ville a plusieurs couleurs : ${indices.toSet().size}", indices.toSet().size >= 3)
            assertTrue("le fond n'est demande qu'au zoom 14 : $asked", asked.filter { it != com.tunturo.app.watch.vector.WatchOsmSource.TILEJSON_URL }.all { it.contains("/14/") })
        } finally {
            osmSession.stop()
        }
    }

    /** Un envoi du fond vectoriel : la tuile PLAN.IGN est demandee a l'adresse de l'IGN (ici une reponse enregistree) et rendue en pixels de la montre. */
    @Test fun `the vector basemap is drawn from plan ign tiles and sent to the watch`() {
        val realTile = javaClass.getResourceAsStream("/watch/planign/17_66062_47861.pbf")!!.readBytes()
        val asked = mutableListOf<String>()
        val vectorSession = WatchExportSession(scope, onStarted = {}, port = 0,
            vectorFetch = { url -> asked.add(url); if (url.endsWith("/17/66062/47861.pbf")) realTile else null })
        try {
            val vectorProvider = com.tunturo.app.watch.vector.WatchVectorSource.provider("Scan 25 vectoriel")
            val tile = WatchTile(2 * 66062, 2 * 47861 + 1)
            assertTrue(vectorSession.start("Ville", listOf(tile), vectorProvider, null, detail = WatchTiles.Detail.ULTRA_FINE))
            val connection = get("/watch/tile/17/${tile.x}/${tile.y}", vectorSession.boundPort)
            assertEquals(200, connection.responseCode)
            val body = connection.inputStream.use { it.readBytes() }.toString(Charsets.UTF_8)
            val indices = WatchTilePixels.unpack(Base64.decode(Regex(""""pixels":"([^"]+)"""").find(body)!!.groupValues[1]))
            assertEquals(WatchTilePixels.TILE_PIXELS, indices.size)
            assertTrue("une carte de ville a plusieurs couleurs : ${indices.toSet().size}", indices.toSet().size >= 4)
            assertTrue(asked.all { it.startsWith("https://data.geopf.fr/tms/1.0.0/PLAN.IGN/17/") })
            assertTrue(asked.any { it.endsWith("/17/66062/47861.pbf") })
        } finally {
            vectorSession.stop()
        }
    }

    @Test fun `a vector tile the service cannot give is not found`() {
        val vectorSession = WatchExportSession(scope, onStarted = {}, port = 0, vectorFetch = { null })
        try {
            val tile = WatchTile(10, 10)
            vectorSession.start("Mer", listOf(tile), com.tunturo.app.watch.vector.WatchVectorSource.provider("v"), null, detail = WatchTiles.Detail.ULTRA_FINE)
            assertEquals(404, get("/watch/tile/17/${tile.x}/${tile.y}", vectorSession.boundPort).responseCode)
        } finally {
            vectorSession.stop()
        }
    }
}
