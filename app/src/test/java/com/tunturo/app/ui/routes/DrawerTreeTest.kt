package com.tunturo.app.ui.routes

import com.tunturo.app.data.db.FolderEntity
import com.tunturo.app.data.db.LayerEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * L'arborescence du menu lateral mise a plat (cf. DrawerTree) : ce que montre chaque ligne, et ou l'on
 * peut lacher ce qu'on deplace.
 *
 * Arbre de test :
 * ```
 * Raids (1)            rang 0
 *   Corse (3)          rang 0
 *     GR20 (12)        rang 0, visible
 *   Larzac (10)        rang 1, masquee
 * Projets (2)          rang 1, vide
 * Dimanche (11)        rang 2, racine, masquee
 * ```
 */
class DrawerTreeTest {

    private val raids = FolderEntity(id = 1, name = "Raids", sortOrder = 0)
    private val projects = FolderEntity(id = 2, name = "Projets", sortOrder = 1)
    private val corsica = FolderEntity(id = 3, name = "Corse", parentId = 1, sortOrder = 0)
    private val folders = listOf(raids, projects, corsica)

    private fun layer(id: Long, folderId: Long?, sortOrder: Int, visible: Boolean) = LayerEntity(
        id = id, name = "trace $id", folderId = folderId, geometryFile = "t$id.geojson",
        sortOrder = sortOrder, visible = visible,
    )

    private val larzac = layer(10, folderId = 1, sortOrder = 1, visible = false)
    private val sunday = layer(11, folderId = null, sortOrder = 2, visible = false).copy(name = "Dimanche")
    private val gr20 = layer(12, folderId = 3, sortOrder = 0, visible = true).copy(name = "GR20")
    private val layers = listOf(larzac, sunday, gr20)

    private val tree = DrawerTree(folders, layers)

    private fun keys(items: List<DrawerItem>) = items.map { it.key }

    // ---------- comptage recursif et visibilite agregee ----------

    @Test fun `folder count includes layers of nested folders`() {
        assertEquals(2, tree.layerCount(1))
        assertEquals(1, tree.layerCount(3))
        assertEquals(0, tree.layerCount(2))
    }

    /** Une seule trace visible, deux niveaux plus bas, suffit a allumer l'interrupteur du dossier. */
    @Test fun `folder is visible as soon as one nested layer is visible`() {
        assertTrue(tree.anyVisible(1))
        assertTrue(tree.anyVisible(3))
    }

    @Test fun `folder with only hidden or no layers is off`() {
        val allHidden = DrawerTree(folders, layers.map { it.copy(visible = false) })
        assertFalse(allHidden.anyVisible(1))
        assertFalse(tree.anyVisible(2))
    }

    // ---------- aplatissement ----------

    @Test fun `fully expanded tree is flattened in unified order with depths`() {
        val items = tree.flatten(isExpanded = { true })
        assertEquals(listOf("folder-1", "folder-3", "layer-12", "layer-10", "folder-2", "layer-11"), keys(items))
        assertEquals(listOf(0, 1, 2, 1, 0, 0), items.map { it.depth })
    }

    @Test fun `collapsed folder hides its whole branch`() {
        val items = tree.flatten(isExpanded = { it != 1L })
        assertEquals(listOf("folder-1", "folder-2", "layer-11"), keys(items))
        assertFalse((items[0] as DrawerItem.Folder).expanded)
    }

    /** Le dossier qu'on deplace est montre replie : ses enfants ne restent pas en place sous le doigt. */
    @Test fun `dragged folder is shown collapsed`() {
        val items = tree.flatten(isExpanded = { true }, collapsedFolderId = 1)
        assertEquals(listOf("folder-1", "folder-2", "layer-11"), keys(items))
    }

    @Test fun `folder line carries its count and aggregated visibility`() {
        val raidsLine = tree.flatten(isExpanded = { true }).first() as DrawerItem.Folder
        assertEquals(2, raidsLine.layerCount)
        assertTrue(raidsLine.anyVisible)
        assertTrue(raidsLine.hasChildren)
    }

    @Test fun `import in progress line comes right under its folder`() {
        val items = tree.flatten(isExpanded = { true }, importState = { if (it == 2L) true else null })
        val index = keys(items).indexOf("folder-2")
        val importing = items[index + 1] as DrawerItem.Importing
        assertEquals(2L, importing.folderId)
        assertEquals(1, importing.depth)
        assertTrue(importing.elevation)
    }

    @Test fun `import at root comes first`() {
        val items = tree.flatten(isExpanded = { true }, importState = { if (it == null) false else null })
        assertEquals("importing-root", items.first().key)
    }

    /** Un cycle en base (qui ne devrait pas exister) ne fait ni boucler ni deborder la pile. */
    @Test fun `cycle in folders does not loop`() {
        val looping = listOf(FolderEntity(id = 5, name = "A", parentId = 6), FolderEntity(id = 6, name = "B", parentId = 5))
        val cyclic = DrawerTree(looping, emptyList())
        assertEquals(0, cyclic.layerCount(5))
        assertTrue(cyclic.flatten(isExpanded = { true }).isEmpty())
    }

    // ---------- recherche ----------

    @Test fun `search returns flat hits with their parent folder name`() {
        val hits = tree.search("trace")
        assertEquals(listOf(10L), hits.map { it.layer.id })
        assertEquals("Raids", hits.single().parentFolderName)
        assertTrue(hits.single().searchHit)
        assertEquals(0, hits.single().depth)
    }

    @Test fun `search ignores folder expansion and accents`() {
        val accented = DrawerTree(folders, layers + layer(13, 3, 1, true).copy(name = "Col des Lèchères"))
        val hits = accented.search("lecheres")
        assertEquals(listOf(13L), hits.map { it.layer.id })
        assertEquals("Corse", hits.single().parentFolderName)
    }

    @Test fun `root hit has no parent folder name`() {
        assertNull(tree.search("dimanche").single().parentFolderName)
    }

    /** Une couche dont le dossier a disparu n'est pas dans l'arbre, mais la recherche la trouve. */
    @Test fun `search finds orphan layers too`() {
        val orphan = DrawerTree(folders, layers + layer(14, 99, 0, true).copy(name = "Perdue"))
        assertEquals(listOf(14L), orphan.search("perdue").map { it.layer.id })
    }

    // ---------- regles de depot ----------

    private val closedFolder = DrawerItem.Folder(projects, 0, expanded = false, layerCount = 0, anyVisible = false, hasChildren = false)
    private val openFolder = DrawerItem.Folder(raids, 0, expanded = true, layerCount = 2, anyVisible = true, hasChildren = true)
    private val layerLine = DrawerItem.Layer(sunday, 0)

    @Test fun `middle third of a folder drops into it`() {
        assertEquals(HoverZone.INTO, DrawerTree.dropZone(0.5f, closedFolder))
        assertEquals(HoverZone.BEFORE, DrawerTree.dropZone(0.2f, closedFolder))
        assertEquals(HoverZone.AFTER, DrawerTree.dropZone(0.8f, closedFolder))
    }

    /** Sous un dossier ouvert, "apres lui" tomberait sous tous ses enfants : le bas le prend dedans. */
    @Test fun `bottom of an expanded non empty folder drops into it`() {
        assertEquals(HoverZone.INTO, DrawerTree.dropZone(0.9f, openFolder))
        assertEquals(HoverZone.BEFORE, DrawerTree.dropZone(0.1f, openFolder))
    }

    @Test fun `layer line splits in halves`() {
        assertEquals(HoverZone.BEFORE, DrawerTree.dropZone(0.4f, layerLine))
        assertEquals(HoverZone.AFTER, DrawerTree.dropZone(0.6f, layerLine))
    }

    @Test fun `import line receives nothing`() {
        assertNull(DrawerTree.dropZone(0.5f, DrawerItem.Importing(null, 0, false)))
    }

    @Test fun `cannot drop an element on itself`() {
        assertFalse(tree.canDrop("layer", 11, layerLine, HoverZone.BEFORE))
        assertFalse(tree.canDrop("folder", 2, closedFolder, HoverZone.INTO))
    }

    @Test fun `folder cannot go into one of its descendants`() {
        val corsicaLine = DrawerItem.Folder(corsica, 1, expanded = true, layerCount = 1, anyVisible = true, hasChildren = true)
        val gr20Line = DrawerItem.Layer(gr20, 2)
        assertFalse(tree.canDrop("folder", 1, corsicaLine, HoverZone.INTO))
        // A cote d'une couche de Corse, c'est encore dans Corse, donc sous Raids.
        assertFalse(tree.canDrop("folder", 1, gr20Line, HoverZone.AFTER))
        // A cote de Corse, c'est dans Raids lui-meme.
        assertFalse(tree.canDrop("folder", 1, corsicaLine, HoverZone.BEFORE))
    }

    @Test fun `folder can go into a sibling or next to it`() {
        assertTrue(tree.canDrop("folder", 3, closedFolder, HoverZone.INTO))
        assertTrue(tree.canDrop("folder", 3, layerLine, HoverZone.BEFORE))
    }

    @Test fun `layer can go anywhere but onto an import line`() {
        assertTrue(tree.canDrop("layer", 12, closedFolder, HoverZone.INTO))
        assertTrue(tree.canDrop("layer", 12, openFolder, HoverZone.BEFORE))
        assertFalse(tree.canDrop("layer", 12, DrawerItem.Importing(1, 1, false), HoverZone.BEFORE))
    }

    @Test fun `move destinations of a folder exclude itself and its descendants`() {
        assertEquals(listOf(2L), tree.moveDestinations("folder", 1).map { it.id })
        assertEquals(listOf(3L, 2L, 1L), tree.moveDestinations("layer", 10).map { it.id })
    }
}
