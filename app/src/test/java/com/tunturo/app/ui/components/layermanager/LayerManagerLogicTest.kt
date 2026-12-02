package com.tunturo.app.ui.components.layermanager

import com.tunturo.app.data.db.CompositeEntity
import com.tunturo.app.data.db.ProviderEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ce que decide le gestionnaire de couches sans rien dessiner. */
class LayerManagerLogicTest {

    private val osm = ProviderEntity("osm", "OpenStreetMap", "Monde", "XYZ", "https://tile/{z}/{x}/{y}.png", sortOrder = 2)
    private val scan25 = ProviderEntity("ign_fr", "Scan 25", "Pays", "WMTS", "https://ign", sortOrder = 1)
    private val waymarked = ProviderEntity("wm", "Waymarked", "Overlays", "XYZ", "https://wm", transparent = true, sortOrder = 3)
    private val relief = ProviderEntity("dem", "Relief", "Relief", "DEM", "https://dem", sortOrder = 0)
    private val offline = ProviderEntity("mb_1", "Vallee", "Local", "MBTILES", "vallee.mbtiles", sortOrder = 1000, builtin = false)
    private val disabled = ProviderEntity("off", "Eteinte", "Monde", "XYZ", "https://off", enabled = false, sortOrder = 0)
    private val composite = CompositeEntity(id = 7, name = "Relief + Scan", backgroundProviderId = "ign_fr",
        foregroundProviderId = "dem", sortOrder = 2)
    private val providers = listOf(osm, scan25, waymarked, relief, offline, disabled)

    @Test fun `la page principale montre les cartes activees, sans le relief, dans l'ordre range`() {
        val keys = mainPageItems(providers, listOf(composite, composite.copy(id = 8, enabled = false))).map { it.key }
        assertEquals(listOf("provider:ign_fr", "provider:osm", "composite:7", "provider:wm", "provider:mb_1"), keys)
    }

    @Test fun `a rang egal, un fond passe avant un composite`() {
        val keys = mainPageItems(listOf(osm), listOf(composite)).map { it.key }
        assertEquals(listOf("provider:osm", "composite:7"), keys)
    }

    @Test fun `les cartes en ligne se partagent entre Monde et Pays, relief parmi le Monde`() {
        val world = catalogItems(CatalogTab.ONLINE, OnlineScope.WORLD, providers, listOf(composite)).map { it.key }
        val country = catalogItems(CatalogTab.ONLINE, OnlineScope.COUNTRY, providers, listOf(composite)).map { it.key }
        assertEquals(listOf("provider:dem", "provider:off", "provider:osm", "provider:wm"), world)
        assertEquals(listOf("provider:ign_fr"), country)
    }

    @Test fun `les pages hors ligne et composites montrent aussi les cartes desactivees`() {
        assertEquals(listOf("provider:mb_1"),
            catalogItems(CatalogTab.OFFLINE, OnlineScope.WORLD, providers, emptyList()).map { it.key })
        val inactive = composite.copy(enabled = false)
        assertEquals(listOf("composite:7"),
            catalogItems(CatalogTab.COMPOSITES, OnlineScope.WORLD, providers, listOf(inactive)).map { it.key })
    }

    @Test fun `un composite retient l'identifiant de fond de sa carte`() {
        assertEquals(com.tunturo.app.map.compositeBasemapId(7), LayerItem.Composite(composite).basemapId)
        assertEquals("osm", LayerItem.Provider(osm).basemapId)
    }

    @Test fun `chaque carte a sa phrase`() {
        assertEquals(MapDescription.OnlineWorld, describe(LayerItem.Provider(osm)))
        assertEquals(MapDescription.OnlineCountry, describe(LayerItem.Provider(scan25)))
        assertEquals(MapDescription.OnlineTransparent, describe(LayerItem.Provider(waymarked)))
        assertEquals(MapDescription.Offline(1234L), describe(LayerItem.Provider(offline), 1234L))
        assertEquals(MapDescription.Offline(null), describe(LayerItem.Provider(offline)))
        assertEquals(MapDescription.Composite(2), describe(LayerItem.Composite(composite)))
    }

    @Test fun `les libelles de la barre du bas s'affichent des que les trois tiennent`() {
        val labels = listOf(60, 80, 90)
        assertTrue(labelsFitInEqualSlots(availablePx = 3 * 100, labelWidthsPx = labels, itemPaddingPx = 10))
        assertFalse("le plus long deborde de sa part", labelsFitInEqualSlots(3 * 99, labels, 10))
        assertTrue(labelsFitInEqualSlots(0, emptyList(), 10))
    }

    @Test fun `deplacer un element dans une liste`() {
        val list = listOf("a", "b", "c", "d")
        assertEquals(listOf("b", "c", "a", "d"), list.moved(0, 2))
        assertEquals(listOf("d", "a", "b", "c"), list.moved(3, 0))
        assertEquals(list, list.moved(1, 1))
        assertEquals(list, list.moved(5, 0))
    }

    @Test fun `le bouton du relief ne parait que si un fond de relief est active`() {
        assertTrue(reliefAvailable(listOf(osm, relief)))
        assertFalse(reliefAvailable(listOf(osm, relief.copy(enabled = false))))
        assertFalse(reliefAvailable(listOf(osm)))
    }

    @Test fun `l'etat de deux couches superposees`() {
        assertEquals(ThumbnailState.LOADING, combinedThumbnailState(ThumbnailState.LOADING, ThumbnailState.IMAGE))
        assertEquals(ThumbnailState.IMAGE, combinedThumbnailState(ThumbnailState.MISSING, ThumbnailState.IMAGE))
        assertEquals(ThumbnailState.MISSING, combinedThumbnailState(ThumbnailState.MISSING, ThumbnailState.MISSING))
    }

    @Test fun `le fichier d'une carte hors ligne`() {
        val dir = java.io.File("/cartes")
        assertEquals(java.io.File("/cartes/vallee.mbtiles"), mbtilesFileOf(offline, dir))
        assertEquals(java.io.File("/ailleurs/a.mbtiles"), mbtilesFileOf(offline.copy(urlTemplate = "mbtiles:///ailleurs/a.mbtiles"), dir))
    }

    @Test fun `la carte en grand dessine le fond, ou les deux couches d'un composite`() {
        assertEquals(ExpandedMapPlan(osm, null, 1f, null), expandedMapPlan(LayerItem.Provider(osm), providers))
        val plan = expandedMapPlan(LayerItem.Composite(composite.copy(foregroundProviderId = "wm", foregroundOpacity = 0.4f)), providers)!!
        assertEquals(scan25, plan.base)
        assertEquals(waymarked, plan.overlay)
        assertEquals(0.4f, plan.overlayOpacity)
    }

    @Test fun `un composite au relief en premier plan le pose en ombrage`() {
        val plan = expandedMapPlan(LayerItem.Composite(composite), providers)!!
        assertEquals(scan25, plan.base)
        assertEquals(null, plan.overlay)
        assertEquals(relief, plan.dem)
    }

    @Test fun `le relief seul ne s'ouvre pas en grand`() {
        assertEquals(null, expandedMapPlan(LayerItem.Provider(relief), providers))
    }

    @Test fun `la page Pays suit l'ordre choisi, France, Espagne, Belgique, Suisse puis par proximite`() {
        val shuffled = com.tunturo.app.data.seed.Providers.defaults().shuffled(java.util.Random(7))
        val codes = catalogItems(CatalogTab.ONLINE, OnlineScope.COUNTRY, shuffled, emptyList())
            .map { com.tunturo.app.map.flagCodeFor((it as LayerItem.Provider).provider) }
        assertEquals(listOf("fr", "es", "be", "ch"), codes.take(4))
        assertEquals(CountryPageOrder, codes)
    }

    @Test fun `les cartes retirees ne font plus partie des cartes livrees`() {
        val ids = com.tunturo.app.data.seed.Providers.defaults().map { it.id }
        com.tunturo.app.data.db.MigrationSql.RETIRED_BASEMAP_IDS.forEach { assertFalse(it, it in ids) }
    }

    // ---------------- Largeur du panneau ----------------

    @Test fun `la page principale et les pages de cartes ont chacune leur largeur`() {
        assertEquals(50, layerPanelWidthPct(catalogOpen = false, mainWidthPct = 50, catalogWidthPct = 74))
        assertEquals(74, layerPanelWidthPct(catalogOpen = true, mainWidthPct = 50, catalogWidthPct = 74))
    }

    @Test fun `une largeur hors bornes est ramenee entre 40 et 100 %`() {
        assertEquals(40, layerPanelWidthPct(catalogOpen = false, mainWidthPct = 10, catalogWidthPct = 74))
        assertEquals(100, layerPanelWidthPct(catalogOpen = true, mainWidthPct = 50, catalogWidthPct = 140))
    }

    @Test fun `les largeurs par defaut sont 50 et 74 %, l'opacite 100 %`() {
        assertEquals(50, LayerPanelBounds.DefaultMainWidthPct)
        assertEquals(74, LayerPanelBounds.DefaultCatalogWidthPct)
        assertEquals(100, LayerPanelBounds.DefaultOpacityPct)
    }

    @Test fun `le nombre de colonnes est celui de GridCells Adaptive`() {
        // 78 dp a 3 px/dp = 234 px, ecart de 24 px : une tuile tant que deux n'entrent pas.
        assertEquals(1, adaptiveColumnCount(width = 480, minSize = 234, spacing = 24))
        assertEquals(2, adaptiveColumnCount(width = 492, minSize = 234, spacing = 24))
        assertEquals(2, adaptiveColumnCount(width = 737, minSize = 234, spacing = 24))
        assertEquals(3, adaptiveColumnCount(width = 750, minSize = 234, spacing = 24))
        assertEquals("jamais moins d'une colonne", 1, adaptiveColumnCount(width = 10, minSize = 234, spacing = 24))
    }

    @Test fun `les cellules se partagent la largeur, le reste sur les premieres`() {
        assertEquals(listOf(239, 239), equalCellSizes(availableSize = 502, count = 2, spacing = 24))
        assertEquals(listOf(240, 239), equalCellSizes(availableSize = 503, count = 2, spacing = 24))
        assertEquals(listOf(500), equalCellSizes(availableSize = 500, count = 1, spacing = 24))
    }

    @Test fun `la mosaique des cartes prend d'emblee les colonnes de sa largeur finale`() {
        val density = androidx.compose.ui.unit.Density(3f)
        // Panneau a 50 % d'un ecran de 1080 px (480 px utiles) : une colonne en Adaptive, deux a la largeur
        // finale de 74 % (739 px utiles).
        val columns = ColumnsAtFinalWidth(GridTileMinSize) { 739 }
        val sizes = with(columns) { density.calculateCrossAxisCellSizes(480, 24) }
        assertEquals(listOf(228, 228), sizes)
        // Sans largeur finale connue, comme Adaptive.
        val unknown = ColumnsAtFinalWidth(GridTileMinSize) { 0 }
        assertEquals(listOf(480), with(unknown) { density.calculateCrossAxisCellSizes(480, 24) })
    }

    @Test fun `les cartes ne glissent vers leur place que pendant un rangement au doigt`() {
        assertTrue(reorderPlacementSpec(dragging = true) != null)
        assertEquals("panneau qui se resserre : les tuiles suivent leur place sans retard", null,
            reorderPlacementSpec(dragging = false))
    }
}
