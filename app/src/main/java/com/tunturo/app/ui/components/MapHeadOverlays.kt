package com.tunturo.app.ui.components

/**
 * Les calques de tete de la carte : ceux que rien ne doit recouvrir.
 *
 * Le repere de position GPS (son cercle de precision et son symbole) et le curseur du profil disent OU
 * l'on est. Un trait de trace pose par-dessus les efface, et la carte ment alors sur la position.
 *
 * MapLibre empile les calques dans leur ordre d'ajout : une couche ajoutee apres le repere passe devant
 * lui. Tout ce qui s'ajoute a la carte se glisse donc SOUS le plus bas des calques de tete presents.
 */
object MapHeadOverlays {
    const val USER_ACCURACY = "user-location-accuracy"
    const val USER_DOT = "user-location-dot"
    const val CURSOR_DOT = "cursor-dot"
    const val PLANNER_PINS = "planner-pins"
    const val PLANNER_BADGES = "planner-badges"

    /** Les reperes de position : tout en haut, au-dessus meme des marqueurs du calcul d'itineraire. */
    val positionIds = setOf(USER_ACCURACY, USER_DOT, CURSOR_DOT)

    /**
     * Les epingles A/B et les pastilles des etapes du calcul d'itineraire (Luc, 2026-12-09) : un point
     * d'interet, une photo ou un trait ajoute apres elles les masquait, et l'on ne voyait plus ou commence,
     * passe et finit le parcours. Elles passent donc au-dessus de tout, sauf des reperes de position.
     */
    val plannerIds = setOf(PLANNER_PINS, PLANNER_BADGES)

    val ids = positionIds + plannerIds

    /**
     * Le plus bas des calques de tete presents dans [layerIds], ou null s'il n'y en a aucun - la nouvelle
     * couche va alors au sommet, elle n'a rien a passer dessous.
     *
     * [layerIds] est l'ordre du style, du bas vers le haut : le premier trouve est donc le plus bas.
     */
    fun lowest(layerIds: List<String>): String? = layerIds.firstOrNull { it in ids }

    /** Le plus bas des reperes de position presents, sous lequel se posent les marqueurs du calcul. */
    fun lowestPosition(layerIds: List<String>): String? = layerIds.firstOrNull { it in positionIds }
}
