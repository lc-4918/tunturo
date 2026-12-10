package com.tunturo.app.ui.components.layermanager

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.layout
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.layout.Layout
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import com.tunturo.app.R
import com.tunturo.app.data.db.CompositeEntity
import com.tunturo.app.data.db.ProviderEntity
import com.tunturo.app.ui.routes.TestTunturoApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Le gestionnaire de couches : en-tetes, pages, mosaique et liste, info-bulle, miniatures. */
// Rendu natif : la mesure des textes (libelles qui tiennent ou non) doit etre celle d'un appareil.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "fr-w360dp-h640dp", application = TestTunturoApp::class)
class LayerManagerPanelUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    // Des fonds vectoriels : sans tuile image, leur miniature est l'icone « Carte », sans reseau.
    private val osm = ProviderEntity("osm", "OpenStreetMap", "Monde", "VECTOR", "https://style.json", sortOrder = 0)
    private val longName = ProviderEntity("long", "Une carte au nom vraiment tres tres long qui ne tient pas", "Monde",
        "VECTOR", "https://long.json", sortOrder = 1)
    private val relief = ProviderEntity("dem", "Relief", "Relief", "DEM", "https://dem", sortOrder = 2)
    private val disabled = ProviderEntity("off", "Eteinte", "Monde", "VECTOR", "https://off.json", enabled = false, sortOrder = 3)
    private val composite = CompositeEntity(id = 7, name = "Composite", backgroundProviderId = "osm",
        foregroundProviderId = "long", sortOrder = 4)

    private var providers by mutableStateOf(listOf(osm, longName, relief, disabled))
    private var composites by mutableStateOf(listOf(composite))
    private var settings by mutableStateOf(
        // La page principale a sa largeur par defaut (50 %) : en une colonne, ses tuiles y tiennent a l'ecran.
        LayerManagerSettings("osm", mainWidthPct = 50, catalogWidthPct = 100, opacityPct = 90, mainGrid = true, catalogGrid = true, reliefOn = false),
    )
    private val selected = mutableListOf<String>()
    private val reorders = mutableListOf<List<String>>()
    private val gridChanges = mutableListOf<Pair<Boolean, Boolean>>()
    private var closed = false
    private var importRequests = 0
    private var downloadRequests = 0

    private fun string(id: Int) = compose.activity.getString(id)

    /** Ouvert ou ferme : le panneau reste compose une fois ferme (cf. MainScreen). */
    private var panelOpen by mutableStateOf(true)

    /** Le panneau garde-t-il sa page une fois ferme (telechargement d'une zone parti de ses cartes) ? */
    private var keepPageWhileClosed by mutableStateOf(false)

    private fun panel() {
        val actions = LayerManagerActions(
            onSelect = { selected += it },
            onReorder = { reorders += it },
            onToggleRelief = { settings = settings.copy(reliefOn = !settings.reliefOn) },
            onClose = { closed = true },
            onGridChange = { main, grid ->
                gridChanges += main to grid
                settings = if (main) settings.copy(mainGrid = grid) else settings.copy(catalogGrid = grid)
            },
            onSaveProvider = { saved -> providers = providers.map { if (it.id == saved.id) saved else it } },
            onDeleteProvider = { deleted -> providers = providers - deleted },
            onSaveComposite = { saved -> composites = composites.map { if (it.id == saved.id) saved else it } },
            onDeleteComposite = { deleted -> composites = composites - deleted },
            onImportMbtiles = { importRequests++ }, onDownloadArea = { downloadRequests++ },
        )
        compose.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopEnd) {
                    LayerManagerPanel(providers, composites, settings, File("/nulle-part"), actions, open = panelOpen,
                        keepPageWhileClosed = keepPageWhileClosed)
                }
            }
        }
        compose.waitForIdle()
    }

    /** Le noeud est-il a l'ecran : present, et hors de la page composee d'avance mais cachee (cf. HiddenPage). */
    private fun exists(tag: String) = shownNodes(tag).isNotEmpty()

    private fun shownNodes(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes()
        .filter { node -> generateSequence(node.parent) { it.parent }.none { it.config.getOrNull(SemanticsProperties.TestTag) == LayerManagerTags.HiddenPage } }

    private fun openCatalog() {
        compose.onNodeWithTag(LayerManagerTags.Add).performClick()
        compose.waitForIdle()
    }

    // ---------------- En-tetes ----------------

    @Test fun `la page principale porte relief, plus, bascule et croix, sans curseurs`() {
        panel()
        listOf(LayerManagerTags.Relief, LayerManagerTags.Add, LayerManagerTags.ViewToggle).forEach { assertTrue(it, exists(it)) }
        compose.onNodeWithContentDescription(string(R.string.action_close)).assertIsDisplayed()
        listOf(LayerManagerTags.Back, LayerManagerTags.BottomBar).forEach { assertFalse(it, exists(it)) }
    }

    @Test fun `les pages de cartes portent retour et bascule, sans curseurs, et la barre du bas`() {
        panel()
        openCatalog()
        listOf(LayerManagerTags.Back, LayerManagerTags.ViewToggle, LayerManagerTags.BottomBar).forEach { assertTrue(it, exists(it)) }
        // L'opacite et la largeur se reglent dans l'onglet Parcours des reglages, plus dans l'en-tete.
        listOf(string(R.string.settings_label_panel_opacity), string(R.string.settings_label_panel_width)).forEach {
            assertTrue(it, compose.onAllNodesWithContentDescription(it).fetchSemanticsNodes().isEmpty())
        }
        listOf(LayerManagerTags.Relief, LayerManagerTags.Add).forEach { assertFalse(it, exists(it)) }
        compose.onNodeWithTag(LayerManagerTags.Back).performClick()
        compose.waitForIdle()
        assertTrue(exists(LayerManagerTags.Add))
    }

    @Test fun `le plus des cartes en ligne ouvre l'editeur d'une nouvelle carte, sur Monde comme sur Pays`() {
        panel()
        openCatalog()
        compose.onNodeWithTag(LayerManagerTags.ActionAddOnline).performClick()
        compose.waitForIdle()
        assertTrue(exists(NewOnlineMapTags.Dialog))
        assertFalse("Monde : pas de liste des pays", exists(NewOnlineMapTags.CountrySelect))
        compose.onNodeWithText(string(R.string.action_save)).assertIsNotEnabled()
    }

    @Test fun `ouvert depuis la page Pays, l'editeur propose l'emprise Pays et sa liste`() {
        panel()
        openCatalog()
        compose.onNodeWithTag(LayerManagerTags.scope(OnlineScope.COUNTRY)).performClick()
        compose.onNodeWithTag(LayerManagerTags.ActionAddOnline).performClick()
        compose.waitForIdle()
        assertTrue(exists(NewOnlineMapTags.CountrySelect))
    }

    /** Ferme puis rouvert, il revient a sa page principale, comme lorsqu'il etait recree a chaque ouverture. */
    @Test fun `ferme, le panneau revient a sa page principale`() {
        panel()
        openCatalog()
        assertTrue(exists(LayerManagerTags.Back))
        panelOpen = false
        compose.waitForIdle()
        panelOpen = true
        compose.waitForIdle()
        assertTrue(exists(LayerManagerTags.Add))
        assertFalse(exists(LayerManagerTags.Back))
    }

    /** Ferme, il laisse le geste retour a l'ecran : ce n'est plus lui qui revient de sa page de cartes. */
    @Test fun `ferme, le panneau ne prend plus le geste retour`() {
        panel()
        openCatalog()
        panelOpen = false
        compose.waitForIdle()
        assertFalse(compose.activity.onBackPressedDispatcher.hasEnabledCallbacks())
    }

    @Test fun `le geste retour du systeme ramene a la page principale`() {
        panel()
        openCatalog()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertTrue(exists(LayerManagerTags.Add))
    }

    private fun rowHeight(key: String) = shownNodes("layer_row_$key").single().size.height

    private fun rowNameLineCount(name: String): Int {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNode(hasText(name) and !hasAnyAncestor(hasTestTag(LayerManagerTags.HiddenPage)), useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single().lineCount
    }

    @Test fun `en liste, un nom long passe sur deux lignes sans agrandir sa ligne`() {
        settings = settings.copy(mainGrid = false)
        panel()
        assertEquals(1, rowNameLineCount(osm.name))
        assertEquals(2, rowNameLineCount(longName.name))
        assertEquals(with(compose.density) { 54.dp.roundToPx() }, rowHeight("provider:osm"))
        assertEquals(rowHeight("provider:osm"), rowHeight("provider:long"))
    }

    @Test fun `sur la liste d'une page de cartes aussi, le nom long garde la hauteur de ligne`() {
        settings = settings.copy(catalogGrid = false, catalogWidthPct = 74)
        panel()
        openCatalog()
        assertEquals(with(compose.density) { 58.dp.roundToPx() }, rowHeight("provider:osm"))
        assertEquals(rowHeight("provider:osm"), rowHeight("provider:long"))
    }

    private fun panelBounds() = compose.onNodeWithTag(LayerManagerTags.Panel).fetchSemanticsNode().boundsInRoot

    /** Largeur visible du panneau en dp, de son bord gauche au bord droit de l'ecran de 360 dp des tests. */
    private fun panelWidthDp() = 360f - with(compose.density) { panelBounds().left.toDp().value }

    /** Largeur de mise en page du panneau en dp. */
    private fun panelLayoutWidthDp() = with(compose.density) { panelBounds().width.toDp().value }

    @Test fun `chaque page a sa largeur, le plus elargit le panneau et le retour le resserre`() {
        settings = settings.copy(mainWidthPct = 50, catalogWidthPct = 74)
        panel()
        assertEquals(180f, panelWidthDp(), 1f)
        openCatalog()
        assertEquals(266.4f, panelWidthDp(), 1f)
        compose.onNodeWithTag(LayerManagerTags.Back).performClick()
        compose.waitForIdle()
        assertEquals(180f, panelWidthDp(), 1f)
    }

    /** Le passage d'une largeur a l'autre suit le mouvement de l'ouverture du panneau, sans saut. */
    @Test fun `le plus elargit le panneau progressivement, en 256 ms`() {
        settings = settings.copy(mainWidthPct = 50, catalogWidthPct = 74)
        panel()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag(LayerManagerTags.Add).performClick()
        compose.mainClock.advanceTimeBy(LayerPanelMotion.SLIDE_DURATION_MS / 2L)
        val midway = panelWidthDp()
        assertTrue("a mi-course : $midway", midway > 181f && midway < 265f)
        // La mosaique est la des l'appui, et se remet en page avec le panneau qui s'elargit.
        assertEquals(midway, panelLayoutWidthDp(), 1f)
        assertTrue(exists(LayerManagerTags.Back))
        assertTrue(exists("layer_catalog_grid"))
        compose.mainClock.advanceTimeBy(LayerPanelMotion.SLIDE_DURATION_MS.toLong())
        assertEquals(266.4f, panelWidthDp(), 1f)
    }

    /** Composee d'avance une fois le panneau ouvert, la page de cartes reste cachee et muette sous la principale. */
    @Test fun `la page de cartes composee d'avance ne se montre ni ne se touche depuis la page principale`() {
        panel()
        assertFalse("cachee pour le lecteur d'ecran", exists("layer_catalog_grid"))
        assertTrue(exists("layer_main_grid"))
        openCatalog()
        assertTrue(exists("layer_catalog_grid"))
        assertFalse(exists("layer_main_grid"))
    }

    /** Ferme sur une page de cartes, il sort a sa largeur et reprend celle de la page principale une fois sorti. */
    @Test fun `ferme sur une page de cartes, il se rouvre a la largeur de la page principale`() {
        settings = settings.copy(mainWidthPct = 50, catalogWidthPct = 74)
        panel()
        openCatalog()
        compose.mainClock.autoAdvance = false
        panelOpen = false
        compose.mainClock.advanceTimeBy(LayerPanelMotion.SLIDE_DURATION_MS / 2L)
        assertEquals("pas de saut pendant la sortie", 266.4f, panelWidthDp(), 1f)
        compose.mainClock.advanceTimeBy(LayerPanelMotion.SLIDE_DURATION_MS.toLong())
        compose.mainClock.autoAdvance = true
        panelOpen = true
        compose.waitForIdle()
        assertEquals(180f, panelWidthDp(), 1f)
        assertTrue(exists(LayerManagerTags.Add))
    }

    @Test fun `la mosaique de la page principale n'a qu'une colonne, meme a pleine largeur`() {
        settings = settings.copy(mainWidthPct = 100)
        panel()
        val first = compose.onNodeWithTag("layer_tile_provider:osm").fetchSemanticsNode().boundsInRoot
        val second = compose.onNodeWithTag("layer_tile_provider:long").fetchSemanticsNode().boundsInRoot
        assertEquals(first.left, second.left, 0.5f)
        assertTrue("l'une sous l'autre", second.top >= first.bottom)
    }

    @Test fun `la bascule montre le mode vise et se retient a part pour chaque page`() {
        panel()
        compose.onNodeWithContentDescription(string(R.string.layer_manager_show_list)).performClick()
        compose.waitForIdle()
        assertEquals(listOf(true to false), gridChanges)
        assertTrue(exists("layer_main_list"))
        compose.onNodeWithContentDescription(string(R.string.layer_manager_show_grid)).assertIsDisplayed()
        openCatalog()
        // Les pages de cartes gardent leur propre mode : la mosaique.
        assertTrue(exists("layer_catalog_grid"))
        compose.onNodeWithContentDescription(string(R.string.layer_manager_show_list)).performClick()
        compose.waitForIdle()
        assertEquals(false to false, gridChanges.last())
    }

    // ---------------- Page principale ----------------

    @Test fun `la page principale montre les cartes activees, et un tap rend la carte active`() {
        panel()
        assertTrue(exists("layer_tile_provider:osm"))
        assertTrue(exists("layer_tile_composite:7"))
        assertFalse("une carte desactivee n'y est pas", exists("layer_tile_provider:off"))
        assertFalse("le relief n'est pas une carte", exists("layer_tile_provider:dem"))
        compose.onNodeWithTag("layer_tile_provider:long").performClick()
        compose.waitForIdle()
        assertEquals(listOf("long"), selected)
        assertFalse("pas d'info-bulle sur la page principale", exists("layer_details"))
    }

    @Test fun `un appui long puis un glisser range une carte ailleurs`() {
        panel()
        val first = compose.onNodeWithTag("layer_tile_provider:osm").fetchSemanticsNode().boundsInRoot
        val target = compose.onNodeWithTag("layer_tile_composite:7").fetchSemanticsNode().boundsInRoot
        compose.onNodeWithTag("layer_main_grid").performTouchInput {
            val origin = compose.onNodeWithTag("layer_main_grid").fetchSemanticsNode().boundsInRoot.topLeft
            down(first.center - origin)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            moveTo(target.center - origin)
            advanceEventTime(50)
            moveTo(target.center - origin + Offset(1f, 1f))
            up()
        }
        compose.waitForIdle()
        assertEquals(listOf(listOf("provider:long", "composite:7", "provider:osm")), reorders)
        assertTrue("le lacher n'a pas choisi la carte", selected.isEmpty())
    }

    // ---------------- Pages de cartes ----------------

    @Test fun `en mosaique, un tap sur la tuile active et le titre ouvre l'info-bulle`() {
        panel()
        openCatalog()
        // Le haut de l'image : le titre, en bas, a sa zone de toucher elargie (48 dp au moins).
        compose.onNodeWithTag("layer_tile_provider:off").performTouchInput { click(Offset(centerX, height * 0.3f)) }
        compose.waitForIdle()
        assertFalse("pas d'info-bulle", exists("layer_details"))
        assertTrue(providers.first { it.id == "off" }.enabled)
        compose.onNodeWithTag("layer_title_provider:off", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        assertTrue(exists("layer_details"))
        compose.onNodeWithTag("layer_details_toggle").performClick()
        compose.waitForIdle()
        assertFalse(providers.first { it.id == "off" }.enabled)
    }

    @Test fun `en liste, la miniature ouvre l'info-bulle et la ligne bascule l'interrupteur`() {
        settings = settings.copy(catalogGrid = false)
        panel()
        openCatalog()
        compose.onNodeWithTag("layer_row_provider:osm").performClick()
        compose.waitForIdle()
        assertFalse(providers.first { it.id == "osm" }.enabled)
        compose.onNodeWithTag("layer_thumbnail_button_provider:osm").performClick()
        compose.waitForIdle()
        assertTrue(exists("layer_details"))
    }

    @Test fun `a 40 %, l'interrupteur reste visible et dans le panneau malgre un nom tres long`() {
        settings = settings.copy(catalogGrid = false, catalogWidthPct = 40)
        panel()
        openCatalog()
        val panelBounds = compose.onNodeWithTag(LayerManagerTags.Panel).fetchSemanticsNode().boundsInRoot
        val switch = compose.onNodeWithTag("layer_switch_provider:long")
        switch.assertIsDisplayed()
        val switchBounds = switch.fetchSemanticsNode().boundsInRoot
        assertTrue("l'interrupteur deborde", switchBounds.right <= panelBounds.right + 0.5f)
        assertTrue("l'interrupteur est ecrase", switchBounds.width > 30f)
    }

    @Test fun `les libelles de la barre du bas tombent quand le panneau est etroit`() {
        settings = settings.copy(catalogWidthPct = 40)
        panel()
        openCatalog()
        assertFalse(exists(LayerManagerTags.tabLabel(CatalogTab.OFFLINE)))
        // Sans libelle, l'icone garde son nom pour le lecteur d'ecran.
        compose.onNodeWithContentDescription(string(R.string.layer_tab_offline)).assertIsDisplayed()
    }

    @Test fun `a pleine largeur, les trois libelles tiennent sur une ligne`() {
        panel()
        openCatalog()
        CatalogTab.entries.forEach { tab ->
            val label = compose.onNodeWithTag(LayerManagerTags.tabLabel(tab), useUnmergedTree = true)
            label.assertIsDisplayed()
            val height = label.fetchSemanticsNode().boundsInRoot.height
            assertTrue("$tab sur deux lignes", with(compose.density) { height.toDp() } < 24.dp)
        }
    }

    /** Les libelles tiennent des qu'ils entrent sur une ligne, avec une petite marge : a 75 % sur 360 dp, oui. */
    @Test fun `les libelles de la barre du bas s'affichent tant qu'ils tiennent sur une ligne`() {
        settings = settings.copy(catalogWidthPct = 75)
        panel()
        openCatalog()
        CatalogTab.entries.forEach { compose.onNodeWithTag(LayerManagerTags.tabLabel(it), useUnmergedTree = true).assertIsDisplayed() }
    }

    /** Dans les details d'une carte hybride : la poubelle seule a gauche, puis Editer et Desactiver, sur une ligne. */
    @Test fun `les details rangent la poubelle a gauche, puis editer et desactiver`() {
        panel()
        openCatalog()
        compose.onNodeWithTag(LayerManagerTags.tab(CatalogTab.COMPOSITES)).performClick()
        compose.onNodeWithTag("layer_title_composite:7", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        fun bounds(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
        val delete = bounds("layer_details_delete")
        val edit = bounds("layer_details_edit")
        val toggle = bounds("layer_details_toggle")
        assertTrue("poubelle a gauche", delete.right <= edit.left)
        assertTrue("editer avant desactiver", edit.right <= toggle.left)
        assertEquals("une seule ligne", delete.center.y, toggle.center.y, 1f)
        // La poubelle n'est qu'une icone : pas de texte "Supprimer".
        assertTrue(compose.onAllNodesWithText(string(R.string.action_delete)).fetchSemanticsNodes().isEmpty())
        compose.onNodeWithTag("layer_details_delete").assertContentDescriptionEquals(string(R.string.action_delete))
    }

    /** L'onglet actif porte un fond, exactement sur sa case (l'etendue de son onde), et lui seul. */
    @Test fun `l'onglet actif a un fond qui couvre toute sa case`() {
        panel()
        openCatalog()
        fun activeFillBounds() = shownNodes(LayerManagerTags.ActiveTabFill).single().boundsInRoot
        val onlineTab = compose.onNodeWithTag(LayerManagerTags.tab(CatalogTab.ONLINE)).fetchSemanticsNode().boundsInRoot
        assertEquals(onlineTab, activeFillBounds())
        compose.onNodeWithTag(LayerManagerTags.tab(CatalogTab.COMPOSITES)).performClick()
        compose.waitForIdle()
        val hybridTab = compose.onNodeWithTag(LayerManagerTags.tab(CatalogTab.COMPOSITES)).fetchSemanticsNode().boundsInRoot
        assertEquals(hybridTab, activeFillBounds())
    }

    @Test fun `les cartes composites s'appellent hybrides`() {
        panel()
        openCatalog()
        compose.onNodeWithTag(LayerManagerTags.tab(CatalogTab.COMPOSITES))
            .assert(androidx.compose.ui.test.hasText("Hybride", substring = false))
        assertEquals("Créer une carte hybride", string(R.string.layer_action_create_composite))
    }

    @Test fun `le message d'une page vide s'affiche a faible opacite`() {
        settings = settings.copy(opacityPct = 20)
        panel()
        openCatalog()
        compose.onNodeWithTag(LayerManagerTags.tab(CatalogTab.OFFLINE)).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(LayerManagerTags.EmptyMessage).assertIsDisplayed()
    }

    @Test fun `sans carte hors ligne, la page le dit et propose d'importer ou de telecharger`() {
        panel()
        openCatalog()
        compose.onNodeWithTag(LayerManagerTags.tab(CatalogTab.OFFLINE)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(string(R.string.layer_offline_none)).assertIsDisplayed()
        compose.onNodeWithTag(LayerManagerTags.EmptyImport).assert(hasText(string(R.string.layer_empty_import))).performClick()
        compose.onNodeWithTag(LayerManagerTags.EmptyDownload).assert(hasText(string(R.string.layer_empty_download))).performClick()
        compose.waitForIdle()
        assertEquals(1, importRequests)
        assertEquals(1, downloadRequests)
        assertFalse(exists(LayerManagerTags.EmptyCreate))
    }

    @Test fun `les cartes d'une page vide portent l'icone a gauche et le texte a droite`() {
        panel()
        openCatalog()
        compose.onNodeWithTag(LayerManagerTags.tab(CatalogTab.OFFLINE)).performClick()
        compose.waitForIdle()
        val import = compose.onNodeWithTag(LayerManagerTags.EmptyImport).fetchSemanticsNode().boundsInRoot
        val download = compose.onNodeWithTag(LayerManagerTags.EmptyDownload).fetchSemanticsNode().boundsInRoot
        assertTrue("l'une sous l'autre", download.top >= import.bottom)
        assertEquals("meme largeur", import.width, download.width, 0.5f)
        val text = compose.onNode(hasText(string(R.string.layer_empty_download)) and hasAnyAncestor(hasTestTag(LayerManagerTags.EmptyDownload)),
            useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("texte a droite de l'icone", text.left - download.left > 40f)
        assertTrue("texte dans la carte", text.right <= download.right + 0.5f)
    }

    @Test fun `sans carte hybride, la page le dit et propose d'en creer une`() {
        composites = emptyList()
        panel()
        openCatalog()
        compose.onNodeWithTag(LayerManagerTags.tab(CatalogTab.COMPOSITES)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(string(R.string.layer_composites_none)).assertIsDisplayed()
        assertFalse(exists(LayerManagerTags.EmptyImport))
        compose.onNodeWithTag(LayerManagerTags.EmptyCreate).assert(hasText(string(R.string.layer_action_create_composite))).performClick()
        compose.waitForIdle()
        assertTrue(compose.onAllNodesWithText(string(R.string.dialog_composite_title), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun `panneau transparent, les pages et leurs boutons restent utilisables`() {
        settings = settings.copy(opacityPct = 50)
        panel()
        openCatalog()
        compose.onNodeWithTag(LayerManagerTags.scope(OnlineScope.COUNTRY)).performClick()
        compose.onNodeWithTag(LayerManagerTags.tab(CatalogTab.OFFLINE)).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(LayerManagerTags.ActionImport).assertIsDisplayed()
        compose.onNodeWithTag(LayerManagerTags.tabLabel(CatalogTab.OFFLINE), useUnmergedTree = true).assertIsDisplayed()
    }

    // ---------------- Lisibilite (halo, puces) ----------------

    @Test fun `a 70 % de largeur, le titre OpenStreetMap tient sur une ligne`() {
        providers = providers.map { if (it.id == "osm") it.copy(name = "OpenStreetMap") else it }
        settings = settings.copy(catalogWidthPct = 70)
        panel()
        openCatalog()
        val title = compose.onNodeWithTag("layer_title_provider:osm", useUnmergedTree = true).fetchSemanticsNode()
        val tile = compose.onNodeWithTag("layer_tile_provider:osm").fetchSemanticsNode().boundsInRoot
        val heightDp = with(compose.density) { title.boundsInRoot.height.toDp() }
        // Une ligne plus 12 dp de marges : sur deux lignes, le titre passerait 40 dp (15 et 14 sp y passent).
        assertTrue("titre sur deux lignes ($heightDp)", heightDp < 32.dp)
        assertTrue("deux colonnes", with(compose.density) { tile.width.toDp() } > 100.dp)
    }

    @Test fun `la croix de la page principale ferme le panneau`() {
        panel()
        compose.onNodeWithTag(LayerManagerTags.Close).performClick()
        assertTrue(closed)
    }

    @Test fun `le halo ne double pas les textes pour le lecteur d'ecran`() {
        settings = settings.copy(opacityPct = 20)
        panel()
        openCatalog()
        // Le libelle d'un onglet et celui d'une puce ne se lisent qu'une fois, malgre leur copie en halo.
        assertEquals(1, compose.onAllNodesWithText(string(R.string.layer_tab_offline), useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(1, compose.onAllNodesWithText(string(R.string.layer_scope_country), useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test fun `les puces Monde et Pays disent laquelle est choisie`() {
        panel()
        openCatalog()
        compose.onNodeWithTag(LayerManagerTags.scope(OnlineScope.WORLD)).assertIsSelected()
        compose.onNodeWithTag(LayerManagerTags.scope(OnlineScope.COUNTRY)).assertIsNotSelected().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(LayerManagerTags.scope(OnlineScope.COUNTRY)).assertIsSelected()
        compose.onNodeWithTag(LayerManagerTags.scope(OnlineScope.WORLD)).assertIsNotSelected()
    }

    @Test fun `chaque page de cartes a son plus tout a droite, et Importer juste avant hors ligne`() {
        panel()
        openCatalog()
        val panelBounds = compose.onNodeWithTag(LayerManagerTags.Panel).fetchSemanticsNode().boundsInRoot
        val addOnline = compose.onNodeWithTag(LayerManagerTags.ActionAddOnline).fetchSemanticsNode().boundsInRoot
        compose.onNodeWithTag(LayerManagerTags.tab(CatalogTab.COMPOSITES)).performClick()
        compose.waitForIdle()
        // Le « + » des composites, a la place de l'ancienne puce Creer : une icone decrite, sans libelle.
        compose.onNodeWithContentDescription(string(R.string.layer_action_create_composite)).assertIsDisplayed()
        assertTrue(compose.onAllNodesWithText(string(R.string.action_create), useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        val create = compose.onNodeWithTag(LayerManagerTags.ActionCreate).fetchSemanticsNode().boundsInRoot
        assertEquals("meme place que le plus des cartes en ligne", addOnline.right, create.right, 0.5f)
        compose.onNodeWithTag(LayerManagerTags.tab(CatalogTab.OFFLINE)).performClick()
        compose.waitForIdle()
        // Le telechargement d'une zone : le « + » de la page, a la meme place.
        compose.onNodeWithContentDescription(string(R.string.offline_action_download)).assertIsDisplayed()
        val download = compose.onNodeWithTag(LayerManagerTags.ActionDownload).fetchSemanticsNode().boundsInRoot
        assertEquals(addOnline.right, download.right, 0.5f)
        // "Importer" : une icone decrite, sans libelle, juste a gauche du « + ».
        compose.onNodeWithContentDescription(string(R.string.action_import)).assertIsDisplayed()
        assertTrue(compose.onAllNodesWithText(string(R.string.action_import), useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        val import = compose.onNodeWithTag(LayerManagerTags.ActionImport).fetchSemanticsNode().boundsInRoot
        assertTrue("a droite", import.center.x > panelBounds.center.x)
        val gapDp = with(compose.density) { (download.left - import.right).toDp().value }
        assertTrue("juste avant le plus : $gapDp dp", gapDp in 0f..12f)
    }

    @Test fun `le plus des composites ouvre l'editeur d'un nouveau composite`() {
        panel()
        openCatalog()
        compose.onNodeWithTag(LayerManagerTags.tab(CatalogTab.COMPOSITES)).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(LayerManagerTags.ActionCreate).performClick()
        compose.waitForIdle()
        assertTrue(compose.onAllNodesWithText(string(R.string.dialog_composite_title), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun `la barre du bas passe aux composites, avec le bouton de creation`() {
        panel()
        openCatalog()
        compose.onNodeWithTag(LayerManagerTags.tab(CatalogTab.COMPOSITES)).performClick()
        compose.waitForIdle()
        assertTrue(exists(LayerManagerTags.ActionCreate))
        assertTrue(exists("layer_tile_composite:7"))
        compose.onNodeWithTag(LayerManagerTags.tab(CatalogTab.OFFLINE)).performClick()
        compose.waitForIdle()
        assertTrue(exists(LayerManagerTags.ActionImport))
        assertTrue(exists(LayerManagerTags.ActionDownload))
    }

    @Test fun `l'info-bulle d'un composite dit ses couches, s'edite et se supprime`() {
        panel()
        openCatalog()
        compose.onNodeWithTag(LayerManagerTags.tab(CatalogTab.COMPOSITES)).performClick()
        compose.onNodeWithTag("layer_title_composite:7", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        val text = compose.activity.resources.getQuantityString(R.plurals.map_desc_composite, 2, 2)
        assertTrue(compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty())
        compose.onNodeWithTag("layer_details_edit").performClick()
        compose.waitForIdle()
        assertTrue(compose.onAllNodesWithText(string(R.string.dialog_composite_edit_title)).fetchSemanticsNodes().isNotEmpty())
        // La croix ferme la fenetre, a la place d'Annuler.
        compose.onNodeWithTag(com.tunturo.app.ui.settings.SettingsPopupTags.Close).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("layer_title_composite:7", useUnmergedTree = true).performClick()
        compose.onNodeWithTag("layer_details_delete").performClick()
        compose.waitForIdle()
        assertTrue(composites.isEmpty())
        assertFalse(exists("layer_details"))
    }

    /** Quarante cartes hors ligne : de quoi faire defiler la page Hors ligne, meme sur trois colonnes. */
    private fun manyOfflineMaps() = (1..40).map { index ->
        ProviderEntity("mb_$index", "Vallee $index", "Local", "MBTILES", "vallee$index.mbtiles", builtin = false, sortOrder = 10 + index)
    }

    /** La page Hors ligne ouverte et defilee jusqu'a la vingtieme carte. */
    private fun scrolledOfflinePage() {
        providers = providers + manyOfflineMaps()
        panel()
        openCatalog()
        compose.onNodeWithTag(LayerManagerTags.tab(CatalogTab.OFFLINE)).performClick()
        compose.onNodeWithTag("layer_catalog_grid").performScrollToIndex(19)
        compose.waitForIdle()
        assertFalse(exists("layer_tile_provider:mb_1"))
    }

    @Test fun `ferme le temps d'un telechargement, le panneau rouvre sur sa page et son defilement`() {
        scrolledOfflinePage()
        keepPageWhileClosed = true
        panelOpen = false
        compose.waitForIdle()
        // Le retour : la garde tombe a la reouverture meme (cf. OfflineFlowState.finishConfig).
        keepPageWhileClosed = false
        panelOpen = true
        compose.waitForIdle()
        assertTrue(exists(LayerManagerTags.ActionDownload))
        assertTrue(exists("layer_tile_provider:mb_20"))
        assertFalse("le debut de la page, passe", exists("layer_tile_provider:mb_1"))
    }

    @Test fun `sans retour, la garde tombee ramene le panneau ferme a sa page principale`() {
        scrolledOfflinePage()
        keepPageWhileClosed = true
        panelOpen = false
        compose.waitForIdle()
        // Le cadrage annule : le panneau reste ferme, et se remet comme a une fermeture ordinaire.
        keepPageWhileClosed = false
        compose.waitForIdle()
        panelOpen = true
        compose.waitForIdle()
        assertFalse(exists(LayerManagerTags.ActionDownload))
        assertTrue(exists(LayerManagerTags.Add))
    }

    @Test fun `une carte hors ligne importee se decrit sans zoom et se supprime`() {
        providers = providers + ProviderEntity("mb_1", "Vallee", "Local", "MBTILES", "vallee.mbtiles", builtin = false)
        panel()
        openCatalog()
        compose.onNodeWithTag(LayerManagerTags.tab(CatalogTab.OFFLINE)).performClick()
        compose.onNodeWithTag("layer_title_provider:mb_1", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        // Fichier introuvable : pas de taille, et jamais les niveaux de zoom.
        assertTrue(compose.onAllNodesWithText(string(R.string.map_desc_offline_no_size)).fetchSemanticsNodes().isNotEmpty())
        compose.onNodeWithTag("layer_details_delete").performClick()
        compose.waitForIdle()
        assertTrue(providers.none { it.id == "mb_1" })
    }

    @Test fun `une carte en ligne ne se supprime pas, et Editer ouvre son editeur`() {
        panel()
        openCatalog()
        compose.onNodeWithTag("layer_title_provider:osm", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        assertTrue(compose.onAllNodesWithText(string(R.string.map_desc_online_world)).fetchSemanticsNodes().isNotEmpty())
        assertFalse(exists("layer_details_delete"))
        compose.onNodeWithTag("layer_details_edit").performClick()
        // Le 2026-11-29, ce geste bouclait sans fin (boite a largeur tiree de l'editeur) : le test le garde.
        compose.waitForIdle()
        assertTrue(exists("layer_provider_editor"))
        assertTrue(compose.onAllNodesWithText(string(R.string.settings_field_url)).fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun `la miniature de l'info-bulle porte le bouton d'agrandissement, sauf pour le relief`() {
        panel()
        openCatalog()
        compose.onNodeWithTag("layer_title_provider:osm", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(ExpandButtonTag).assertIsDisplayed()
        compose.onNodeWithContentDescription(string(R.string.offline_thumb_expand)).assertIsDisplayed()
        // Dans l'angle haut droit de la miniature.
        val thumbnail = shownNodes(ThumbnailTag).map { it.boundsInRoot }.maxBy { it.width }
        val button = compose.onNodeWithTag(ExpandButtonTag).fetchSemanticsNode().boundsInRoot
        assertTrue(button.right <= thumbnail.right && button.top >= thumbnail.top)
        assertTrue(button.left > thumbnail.center.x && button.bottom < thumbnail.center.y)
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
    }

    @Test fun `le relief n'a pas de bouton d'agrandissement`() {
        panel()
        openCatalog()
        compose.onNodeWithTag("layer_title_provider:dem", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        assertTrue(exists("layer_details"))
        assertFalse(exists(ExpandButtonTag))
    }

    // ---------------- Miniatures ----------------

    @Test fun `sans image, la miniature montre l'icone Carte en mosaique, en liste et dans l'info-bulle`() {
        panel()
        assertTrue(exists(ThumbnailMissingTag))
        compose.onNodeWithContentDescription(string(R.string.layer_manager_show_list)).performClick()
        compose.waitForIdle()
        assertTrue(exists(ThumbnailMissingTag))
        openCatalog()
        compose.onNodeWithTag("layer_title_provider:osm", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        assertTrue(compose.onAllNodesWithTag(ThumbnailMissingTag, useUnmergedTree = true).fetchSemanticsNodes().size > 1)
    }

    @Test fun `sur la page principale, une carte hors ligne et un composite portent leur pastille`() {
        providers = providers + ProviderEntity("mb_1", "Vallee", "Local", "MBTILES", "vallee.mbtiles", builtin = false, sortOrder = 9)
        panel()
        assertEquals(1, compose.onAllNodesWithTag(OfflineBadgeTag, useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(1, compose.onAllNodesWithTag(CompositeBadgeTag, useUnmergedTree = true).fetchSemanticsNodes().size)
        // En liste aussi.
        compose.onNodeWithContentDescription(string(R.string.layer_manager_show_list)).performClick()
        compose.waitForIdle()
        assertEquals(1, compose.onAllNodesWithTag(OfflineBadgeTag, useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(1, compose.onAllNodesWithTag(CompositeBadgeTag, useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test fun `la miniature du relief porte l'icone de son bouton`() {
        panel()
        openCatalog()
        assertTrue(exists(ThumbnailReliefTag))
        // Les pages de cartes ne portent pas les pastilles de nature.
        compose.onNodeWithTag(LayerManagerTags.tab(CatalogTab.COMPOSITES)).performClick()
        compose.waitForIdle()
        assertFalse(exists(CompositeBadgeTag))
    }

    @Test fun `pendant le chargement, la miniature montre un rond d'attente`() {
        compose.setContent {
            MaterialTheme { ThumbnailStateIndicator(ThumbnailState.LOADING, 44.dp) }
        }
        assertTrue(exists(ThumbnailLoadingTag))
        assertFalse(exists(ThumbnailMissingTag))
    }

    @Test fun `le rond d'attente suit le cote du cadre, borne entre 14 et 40 dp`() {
        var frameSide by mutableStateOf(50.dp)
        compose.setContent {
            MaterialTheme {
                Box(Modifier.size(frameSide), contentAlignment = Alignment.Center) {
                    ThumbnailStateIndicator(ThumbnailState.LOADING, side = null)
                }
            }
        }
        compose.onNodeWithTag(ThumbnailLoadingTag).assertWidthIsEqualTo(18.dp)
        frameSide = 200.dp
        compose.waitForIdle()
        compose.onNodeWithTag(ThumbnailLoadingTag).assertWidthIsEqualTo(40.dp)
        frameSide = 20.dp
        compose.waitForIdle()
        compose.onNodeWithTag(ThumbnailLoadingTag).assertWidthIsEqualTo(14.dp)
    }

    @Test fun `pendant le mouvement une page cachee n'est pas remesuree, au repos elle suit le panneau`() {
        var panelWidth by mutableStateOf(200.dp)
        var shown by mutableStateOf(false)
        var widthAnimating by mutableStateOf(true)
        val measuredWidths = mutableListOf<Int>()
        val frozen = HiddenPageConstraints { widthAnimating }
        compose.setContent {
            // Comme le panneau, la largeur n'est lue qu'a la mise en page : son animation ne recompose rien.
            val panel = Modifier.layout { measurable, _ ->
                val placeable = measurable.measure(Constraints.fixed(panelWidth.roundToPx(), 300))
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            }
            Box(panel.shownPage(shown, frozen)) {
                Layout(Modifier.fillMaxSize()) { _, constraints ->
                    measuredWidths += constraints.maxWidth
                    layout(constraints.maxWidth, constraints.maxHeight) {}
                }
            }
        }
        val startWidth = measuredWidths.single()
        panelWidth = 260.dp
        compose.waitForIdle()
        panelWidth = 320.dp
        compose.waitForIdle()
        assertEquals("cachee, pendant le mouvement, la page garde ses contraintes", listOf(startWidth), measuredWidths)
        // Le mouvement fini, elle prend la largeur du panneau, celle d'ou elle partira quand on la montrera.
        widthAnimating = false
        compose.waitForIdle()
        assertEquals(2, measuredWidths.size)
        assertTrue(measuredWidths.last() > startWidth)
        // Montree, elle suit la largeur du panneau a chaque image.
        shown = true
        widthAnimating = true
        compose.waitForIdle()
        val countWhenShown = measuredWidths.size
        panelWidth = 280.dp
        compose.waitForIdle()
        assertEquals(countWhenShown + 1, measuredWidths.size)
    }
}
