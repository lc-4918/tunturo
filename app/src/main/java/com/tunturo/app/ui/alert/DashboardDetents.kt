package com.tunturo.app.ui.alert

import kotlin.math.abs

/**
 * Les crans du tableau de bord : les hauteurs ou le panneau se pose quand on le lache.
 *
 * Le panneau se tire de n'importe ou. Lache, il s'arrete juste sous une ligne de compteurs ou sous un
 * bouton de profil, jamais au milieu d'une tuile coupee en deux : ce qui se voit se lit en entier.
 *
 * Sans Android ni Compose : les hauteurs arrivent en pixels, mesurees par l'ecran.
 */
object DashboardDetents {

    /** Le geste lache se projette d'autant dans le temps : un geste vif va plus loin qu'un geste lent. */
    const val PROJECTION_S = 0.2f

    /** Au-dessus de la hauteur pleine, le panneau ne suit plus le doigt qu'a ce taux : il resiste. */
    const val RUBBER_RATE = 0.3f

    /**
     * Les crans, du plus bas au plus haut : les reperes [marks] qui tiennent dans le panneau, et la
     * hauteur pleine [full]. Deux crans plus proches que [minGapPx] n'en font qu'un, le plus haut : un
     * cran qu'on ne distingue pas du suivant ne ferait qu'arreter le geste.
     */
    fun of(marks: List<Float>, full: Float, minGapPx: Float): List<Float> {
        val all = (marks.filter { it > 0f && it < full } + full).sorted()
        return all.filterIndexed { index, value -> index == all.lastIndex || all[index + 1] - value > minGapPx }
    }

    /** Le cran le plus proche de [heightPx]. */
    fun nearest(detents: List<Float>, heightPx: Float): Float =
        detents.minByOrNull { abs(it - heightPx) } ?: heightPx

    /** La hauteur que vise un geste lache a [heightPx], a la vitesse [velocityPxPerS] (positive vers le bas). */
    fun projected(heightPx: Float, velocityPxPerS: Float): Float = heightPx - velocityPxPerS * PROJECTION_S

    /** Le cran ou se pose un panneau lache a [heightPx], a la vitesse [velocityPxPerS]. */
    fun settle(detents: List<Float>, heightPx: Float, velocityPxPerS: Float): Float =
        nearest(detents, projected(heightPx, velocityPxPerS))

    /**
     * Le geste range le panneau : lache franchement sous le cran le plus bas, d'au moins
     * [collapseDistancePx]. C'est le glisser vers le bas d'avant les crans, qui range toujours.
     */
    fun collapses(detents: List<Float>, heightPx: Float, velocityPxPerS: Float, collapseDistancePx: Float): Boolean {
        val lowest = detents.firstOrNull() ?: return false
        return projected(heightPx, velocityPxPerS) < lowest - collapseDistancePx
    }

    /** La hauteur montree pour un doigt qui tire a [rawPx] : au-dessus de [full], elle resiste. */
    fun rubber(rawPx: Float, full: Float): Float =
        if (rawPx > full) full + (rawPx - full) * RUBBER_RATE else rawPx.coerceAtLeast(0f)

    /**
     * Les lignes d'une grille de tuiles, par le bas de chacune : les tuiles d'une meme ligne ont le meme
     * bas, a [tolerancePx] pres. Rend le bas de chaque ligne, de la premiere a la derniere.
     */
    fun rowBottoms(tileBottoms: List<Float>, tolerancePx: Float = 2f): List<Float> {
        val rows = ArrayList<Float>()
        tileBottoms.sorted().forEach { bottom ->
            if (rows.isEmpty() || bottom - rows.last() > tolerancePx) rows += bottom
            else rows[rows.lastIndex] = maxOf(rows.last(), bottom)
        }
        return rows
    }
}
