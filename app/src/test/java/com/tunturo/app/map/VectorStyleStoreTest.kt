package com.tunturo.app.map

import android.graphics.Bitmap
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

/** Les styles vectoriels gardes sur disque (cf. VectorStyleStore). */
@RunWith(RobolectricTestRunner::class)
class VectorStyleStoreTest {
    @get:Rule val folder = TemporaryFolder()
    private val realDownload = VectorStyleStore.download
    private val realDirectory = VectorStyleStore.directory
    private val address = "https://t/style"

    @Before fun useTemporaryFolder() { VectorStyleStore.directory = folder.root }

    @After fun restore() {
        VectorStyleStore.download = realDownload
        VectorStyleStore.directory = realDirectory
    }

    private fun serve(content: String) { VectorStyleStore.download = { content.toByteArray() } }
    private fun goOffline() { VectorStyleStore.download = { throw IOException("hors ligne") } }
    private fun ageCopies() = folder.root.listFiles()!!.forEach { it.setLastModified(1_000L) }

    @Test fun `un style deja vu se relit hors ligne, meme ancien`() = runTest {
        serve("""{"version":8}""")
        VectorStyleStore.style(address)
        goOffline()
        ageCopies()
        assertEquals(8, VectorStyleStore.style(address)!!.getInt("version"))
    }

    @Test fun `une copie ancienne est rafraichie, une recente ne l'est pas`() = runTest {
        serve("""{"version":1}""")
        VectorStyleStore.style(address)
        serve("""{"version":2}""")
        assertEquals(1, VectorStyleStore.style(address)!!.getInt("version"))
        ageCopies()
        assertEquals(2, VectorStyleStore.style(address)!!.getInt("version"))
    }

    @Test fun `un contenu illisible n'est pas garde`() = runTest {
        serve("<html>portail wifi</html>")
        assertNull(VectorStyleStore.style(address))
        assertTrue(folder.root.listFiles()!!.isEmpty())
    }

    @Test fun `le suffixe de la planche passe avant la cle`() {
        assertEquals("https://t/sprite@2x.png?key=a", VectorStyleStore.spriteFile("https://t/sprite?key=a", "png"))
        assertEquals("https://t/sprite@2x.json", VectorStyleStore.spriteFile("https://t/sprite", "json"))
    }

    @Test fun `la planche est decoupee, une icone hors cadre est ignoree`() {
        val sheet = Bitmap.createBitmap(40, 20, Bitmap.Config.ARGB_8888)
        val icons = VectorStyleStore.cut(
            JSONObject(
                """{"star":{"x":20,"y":0,"width":20,"height":10,"pixelRatio":2,"sdf":true},
                    "broken":{"x":30,"y":0,"width":20,"height":10}}""",
            ),
            sheet,
        )
        val star = icons.single()
        assertEquals("star", star.name)
        assertEquals(20 to 10, star.bitmap.width to star.bitmap.height)
        assertEquals(320, star.bitmap.density)
        assertTrue(star.sdf)
    }
}
