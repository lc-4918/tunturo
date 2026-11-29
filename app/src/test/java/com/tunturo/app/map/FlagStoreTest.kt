package com.tunturo.app.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Les drapeaux telecharges pour les cartes importees d'un pays que l'application ne livre pas. */
class FlagStoreTest {

    @get:Rule val temporaryFolder = TemporaryFolder()

    private val andorraSvg = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512"></svg>""".toByteArray()

    @Before fun setUp() {
        FlagStore.init(bundled = setOf("fr", "es"), directory = temporaryFolder.newFolder("flags"))
    }

    @Test fun `seuls les codes de la forme flag-icons sont acceptes`() {
        listOf("fr", "es-ct", "gb-eng").forEach { assertTrue(it, FlagStore.isValidCode(it)) }
        listOf("", "f", "FR", "../fr", "fr/x", "fr.svg", "france", "es-").forEach { assertFalse(it, FlagStore.isValidCode(it)) }
        assertEquals("ad", FlagStore.normalize(" AD "))
        assertEquals(null, FlagStore.normalize("../etc"))
    }

    @Test fun `un drapeau livre ne se telecharge pas et pointe vers l'asset`() {
        val requested = mutableListOf<String>()
        FlagStore.download(listOf("fr")) { requested += it; andorraSvg }
        assertTrue(requested.isEmpty())
        assertEquals("file:///android_asset/flags/fr.svg", FlagStore.model("fr"))
    }

    @Test fun `un drapeau manquant se telecharge depuis flag-icons puis pointe vers le fichier`() {
        val requested = mutableListOf<String>()
        val downloaded = FlagStore.download(listOf("ad", "ad")) { requested += it; andorraSvg }
        assertEquals(listOf("ad"), downloaded)
        assertEquals(listOf("https://raw.githubusercontent.com/lipis/flag-icons/main/flags/1x1/ad.svg"), requested)
        val file = FlagStore.downloadedFile("ad")!!
        assertEquals("file://${file.absolutePath}", FlagStore.model("ad"))
        assertTrue(FlagStore.missingCodes(listOf("ad")).isEmpty())
    }

    @Test fun `un echec ou un corps qui n'est pas un SVG ne laisse aucun fichier`() {
        assertTrue(FlagStore.download(listOf("ad")) { null }.isEmpty())
        assertTrue(FlagStore.download(listOf("ad")) { "<html>404</html>".toByteArray() }.isEmpty())
        assertTrue(FlagStore.download(listOf("ad")) { error("reseau") }.isEmpty())
        assertTrue(FlagStore.download(listOf("ad")) { ByteArray(FlagStore.MAX_SVG_BYTES + 1) { 'a'.code.toByte() } }.isEmpty())
        assertFalse(FlagStore.downloadedFile("ad")!!.exists())
        assertEquals("file:///android_asset/flags/ad.svg", FlagStore.model("ad"))
    }

    @Test fun `un code invalide ne declenche aucune requete`() {
        val requested = mutableListOf<String>()
        FlagStore.download(listOf("../secret")) { requested += it; andorraSvg }
        assertTrue(requested.isEmpty())
    }
}
