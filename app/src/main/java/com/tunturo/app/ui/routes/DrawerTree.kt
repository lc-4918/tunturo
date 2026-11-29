package com.tunturo.app.ui.routes

import com.tunturo.app.data.db.FolderEntity
import com.tunturo.app.data.db.LayerEntity

/**
 * L'arborescence du menu lateral, mise a plat : une liste de lignes portant chacune sa profondeur.
 *
 * **Pourquoi a plat.** L'arbre se dessinait en composables imbriques, dossier dans dossier, dans une
 * colonne qui composait TOUT ce qu'elle contenait. A quelques centaines d'itineraires, chaque changement
 * de visibilite recomposait l'ensemble. Une liste a plat se donne telle quelle a une LazyColumn, qui ne
 * compose que ce qui est a l'ecran ; et le glisser-deposer comme la recherche n'ont plus qu'une liste a
 * parcourir, au lieu d'une recursion.
 *
 * **Pur, et sans Android** : c'est ce que verrouillent les tests (DrawerTreeTest). L'etat d'ouverture des
 * dossiers vient de l'appelant, sous la forme d'une fonction : il est garde dans les preferences.
 *
 * Les tables d'enfants et les comptes sont faits UNE fois a la construction : l'ancien rendu filtrait les
 * listes completes a chaque dossier, ce qui coutait le produit du nombre de dossiers par celui des couches.
 */
internal class DrawerTree(folders: List<FolderEntity>, layers: List<LayerEntity>) {

    private val folderById: Map<Long, FolderEntity> = folders.associateBy { it.id }
    private val childFolders: Map<Long?, List<FolderEntity>> = folders.groupBy { it.parentId }
    private val childLayers: Map<Long?, List<LayerEntity>> = layers.groupBy { it.folderId }
    private val allLayers = layers

    /** Nombre de couches sous chaque dossier, sous-dossiers compris. */
    private val layerCounts = HashMap<Long, Int>()

    /** Nombre de couches VISIBLES sous chaque dossier, sous-dossiers compris. */
    private val visibleCounts = HashMap<Long, Int>()

    init {
        // Un passage en profondeur par dossier racine. La garde [visiting] coupe un cycle que la base ne
        // devrait jamais porter, mais qu'une recursion naive transformerait en debordement de pile.
        val visiting = HashSet<Long>()
        fun count(folderId: Long) {
            if (folderId in layerCounts || !visiting.add(folderId)) return
            var total = 0
            var visible = 0
            childLayers[folderId].orEmpty().forEach { layer ->
                total++
                if (layer.visible) visible++
            }
            childFolders[folderId].orEmpty().forEach { child ->
                count(child.id)
                total += layerCounts[child.id] ?: 0
                visible += visibleCounts[child.id] ?: 0
            }
            layerCounts[folderId] = total
            visibleCounts[folderId] = visible
            visiting.remove(folderId)
        }
        folders.forEach { count(it.id) }
    }

    /** Les couches sous ce dossier, sous-dossiers compris : ce que montre son badge. */
    fun layerCount(folderId: Long): Int = layerCounts[folderId] ?: 0

    /**
     * L'interrupteur d'un dossier : allume des qu'UNE de ses couches est visible. Un dossier dont une seule
     * trace est affichee se lit "il y a quelque chose de lui sur la carte", et l'eteindre la masque.
     */
    fun anyVisible(folderId: Long): Boolean = (visibleCounts[folderId] ?: 0) > 0

    /**
     * Les enfants directs d'un parent (null = racine), dossiers et couches meles, dans l'ordre unifie :
     * le rang commun, puis les dossiers avant les couches a rang egal, puis l'identifiant.
     */
    fun children(parentId: Long?): List<Any> {
        val folders = childFolders[parentId].orEmpty()
        val layers = childLayers[parentId].orEmpty()
        return (folders + layers).sortedWith(
            compareBy<Any>({ sortOrderOf(it) }, { if (it is FolderEntity) 0 else 1 }, { idOf(it) })
        )
    }

    /**
     * La liste a plat de ce que montre l'arbre : chaque dossier, puis - s'il est ouvert - sa ligne d'import
     * en cours et ses enfants, recursivement.
     *
     * @param isExpanded l'etat d'ouverture d'un dossier.
     * @param importState pour un dossier (null = racine), null s'il n'attend aucun import, sinon vrai si
     *   ce qu'il attend est l'altimetrie (cf. ImportSpinners).
     * @param collapsedFolderId un dossier montre replie quoi qu'il en soit : celui qu'on deplace. Ses
     *   enfants ne restent pas dans la liste pendant que sa ligne suit le doigt.
     */
    fun flatten(
        isExpanded: (Long) -> Boolean,
        importState: (Long?) -> Boolean? = { null },
        collapsedFolderId: Long? = null,
    ): List<DrawerItem> {
        val result = ArrayList<DrawerItem>()
        val visited = HashSet<Long>()
        fun walk(parentId: Long?, depth: Int) {
            importState(parentId)?.let { result.add(DrawerItem.Importing(parentId, depth, it)) }
            children(parentId).forEach { child ->
                when (child) {
                    is FolderEntity -> {
                        if (!visited.add(child.id)) return@forEach
                        val expanded = child.id != collapsedFolderId && isExpanded(child.id)
                        result.add(
                            DrawerItem.Folder(
                                folder = child, depth = depth, expanded = expanded,
                                layerCount = layerCount(child.id), anyVisible = anyVisible(child.id),
                                hasChildren = hasChildren(child.id),
                            )
                        )
                        if (expanded) walk(child.id, depth + 1)
                    }
                    is LayerEntity -> result.add(DrawerItem.Layer(child, depth))
                }
            }
        }
        walk(null, 0)
        return result
    }

    /**
     * Les couches dont le nom repond a la recherche (cf. TreeSearch), a plat, chacune avec le nom de son
     * dossier : la liste ne montre plus l'arbre, la ligne doit donc dire ou elle est rangee.
     *
     * Dans l'ordre de l'arbre entierement deplie, et non dans celui de la base : les resultats d'un meme
     * dossier restent groupes. Une couche dont le dossier n'existe plus est cherchee aussi, en fin de liste :
     * l'arbre ne la montre pas, mais la recherche ne doit pas la perdre.
     */
    fun search(query: String): List<DrawerItem.Layer> {
        val ordered = flatten(isExpanded = { true }).filterIsInstance<DrawerItem.Layer>().map { it.layer }
        val seen = ordered.mapTo(HashSet()) { it.id }
        val all = ordered + allLayers.filter { it.id !in seen }
        return all.filter { TreeSearch.matches(it.name, query) }.map { layer ->
            DrawerItem.Layer(layer, depth = 0, searchHit = true,
                parentFolderName = layer.folderId?.let { folderById[it]?.name })
        }
    }

    /** Le dossier parent d'un element ("folder" ou "layer"), null a la racine. */
    fun parentOf(kind: String, id: Long): Long? = when (kind) {
        DrawerItem.KIND_FOLDER -> folderById[id]?.parentId
        else -> allLayers.firstOrNull { it.id == id }?.folderId
    }

    /** Vrai si [candidateId] est [ancestorId] lui-meme ou l'un de ses descendants. */
    fun isSelfOrDescendant(candidateId: Long, ancestorId: Long): Boolean {
        var current: Long? = candidateId
        val seen = HashSet<Long>()
        while (current != null && seen.add(current)) {
            if (current == ancestorId) return true
            current = folderById[current]?.parentId
        }
        return false
    }

    /**
     * Peut-on lacher l'element ([draggedKind], [draggedId]) sur [target], dans cette [zone] ?
     *
     * Non sur lui-meme, ni sur une ligne d'import ; et un dossier ne va ni en lui-meme ni dans l'un de ses
     * descendants - ce qui creerait un cycle, et ferait disparaitre la branche entiere de l'arbre.
     */
    fun canDrop(draggedKind: String, draggedId: Long, target: DrawerItem, zone: HoverZone): Boolean {
        val (targetKind, targetId) = when (target) {
            is DrawerItem.Folder -> DrawerItem.KIND_FOLDER to target.folder.id
            is DrawerItem.Layer -> DrawerItem.KIND_LAYER to target.layer.id
            is DrawerItem.Importing -> return false
        }
        if (targetKind == draggedKind && targetId == draggedId) return false
        if (draggedKind != DrawerItem.KIND_FOLDER) return true
        val newParent = if (zone == HoverZone.INTO) targetId else parentOf(targetKind, targetId)
        return newParent == null || !isSelfOrDescendant(newParent, draggedId)
    }

    /**
     * Les dossiers ou l'on peut ranger cet element par "Deplacer vers..." : tous, sauf - pour un dossier -
     * lui-meme et ses descendants.
     */
    fun moveDestinations(kind: String, id: Long): List<FolderEntity> =
        folderById.values
            .filter { kind != DrawerItem.KIND_FOLDER || !isSelfOrDescendant(it.id, id) }
            .sortedWith(compareBy({ it.name.lowercase() }, { it.id }))

    private fun hasChildren(folderId: Long): Boolean =
        childFolders[folderId].orEmpty().isNotEmpty() || childLayers[folderId].orEmpty().isNotEmpty()

    private fun sortOrderOf(element: Any): Int = when (element) {
        is FolderEntity -> element.sortOrder
        is LayerEntity -> element.sortOrder
        else -> 0
    }

    private fun idOf(element: Any): Long = when (element) {
        is FolderEntity -> element.id
        is LayerEntity -> element.id
        else -> 0L
    }

    companion object {
        /**
         * La zone visee dans une ligne survolee, d'apres la hauteur relative du doigt ([fraction], de 0 en
         * haut a 1 en bas), ou null si la ligne ne recoit rien.
         *
         * - Dossier : le tiers central le prend DEDANS ; le tiers haut pose avant lui. Le tiers bas pose
         *   apres lui, sauf s'il est ouvert et non vide : sa premiere ligne est alors juste en dessous, et
         *   "apres le dossier" tomberait loin sous ses enfants, la ou le trait ne serait pas. On le range
         *   donc dedans.
         * - Couche : la moitie haute pose avant elle, la moitie basse apres - ce qui permet aussi d'aller
         *   en derniere position.
         */
        fun dropZone(fraction: Float, target: DrawerItem): HoverZone? = when (target) {
            is DrawerItem.Folder -> when {
                fraction < 1f / 3f -> HoverZone.BEFORE
                fraction > 2f / 3f && !(target.expanded && target.hasChildren) -> HoverZone.AFTER
                else -> HoverZone.INTO
            }
            is DrawerItem.Layer -> if (fraction < 0.5f) HoverZone.BEFORE else HoverZone.AFTER
            is DrawerItem.Importing -> null
        }
    }
}

/** Une ligne de la liste a plat du menu lateral (cf. [DrawerTree.flatten]). */
internal sealed interface DrawerItem {
    /** Cle stable de la ligne dans la LazyColumn. */
    val key: String
    val depth: Int

    data class Folder(
        val folder: FolderEntity,
        override val depth: Int,
        val expanded: Boolean,
        /** Couches sous le dossier, sous-dossiers compris. */
        val layerCount: Int,
        /** Au moins une de ces couches est visible. */
        val anyVisible: Boolean,
        /** Le dossier porte au moins un sous-dossier ou une couche directe. */
        val hasChildren: Boolean,
    ) : DrawerItem {
        override val key: String get() = "folder-${folder.id}"
    }

    data class Layer(
        val layer: LayerEntity,
        override val depth: Int,
        /** Ligne d'un resultat de recherche : elle dit son dossier. */
        val searchHit: Boolean = false,
        /** Le dossier de la couche, pour un resultat de recherche ; null a la racine. */
        val parentFolderName: String? = null,
    ) : DrawerItem {
        override val key: String get() = "layer-${layer.id}"
    }

    /** Ligne "import en cours" d'un dossier (null = racine). */
    data class Importing(val folderId: Long?, override val depth: Int, val elevation: Boolean) : DrawerItem {
        override val key: String get() = "importing-${folderId ?: "root"}"
    }

    companion object {
        const val KIND_FOLDER = "folder"
        const val KIND_LAYER = "layer"
    }
}
