package com.tunturo.app.data.db

/**
 * La mise a plat des dossiers du gestionnaire de couches (migration 84 -> 85).
 *
 * Le gestionnaire a perdu ses dossiers : les cartes y sont desormais a plat, rangees au doigt. Pour que
 * personne ne voie sa liste se reordonner a la mise a jour, l'ordre a plat reprend exactement celui que
 * l'arbre affichait : un parcours en profondeur, chaque dossier deplie a sa place, ses enfants dans
 * l'ordre ou ils paraissaient.
 *
 * Fonction pure, sans base : c'est la que se joue l'ordre, et c'est ce qui se teste.
 */
internal object BasemapFlattening {

    /** Un element de l'arbre tel que la base le decrit. */
    data class Node(val kind: Kind, val id: String, val parentId: Long?, val sortOrder: Int)

    /** Le rang de chaque sorte d'element, a ordre egal : dossiers, puis fonds, puis composites. */
    enum class Kind { FOLDER, PROVIDER, COMPOSITE }

    /**
     * Les fonds et composites dans l'ordre ou l'arbre les montrait. Les dossiers disparaissent ; un
     * element rattache a un dossier qui n'existe plus est range avec la racine, en fin de liste, plutot
     * que perdu.
     */
    fun flatOrder(nodes: List<Node>): List<Node> {
        val comparator = compareBy<Node>({ it.sortOrder }, { it.kind.ordinal }, { it.id })
        val byParent = nodes.groupBy { it.parentId }
        val result = mutableListOf<Node>()
        val visitedFolders = mutableSetOf<Long>()

        fun visit(parentId: Long?) {
            byParent[parentId].orEmpty().sortedWith(comparator).forEach { node ->
                if (node.kind == Kind.FOLDER) {
                    val folderId = node.id.toLong()
                    // Un cycle dans les dossiers (base abimee) ne doit pas boucler sans fin.
                    if (visitedFolders.add(folderId)) visit(folderId)
                } else {
                    result += node
                }
            }
        }
        visit(null)
        // Les orphelins : rattaches a un dossier absent, ou pris dans un cycle jamais atteint depuis la racine.
        val placed = result.map { it.kind to it.id }.toSet()
        result += nodes.filter { it.kind != Kind.FOLDER && (it.kind to it.id) !in placed }.sortedWith(comparator)
        return result
    }
}
