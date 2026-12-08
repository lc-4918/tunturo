package com.tunturo.app.ui.components

import kotlin.math.abs

/**
 * Les crans d'une feuille posee au bas de la carte - le tableau de bord, le calcul d'itineraire : les
 * hauteurs ou le panneau se pose quand on le lache.
 *
 * Le panneau se tire de n'importe ou. Lache, il s'arrete juste sous une ligne de compteurs ou sous un
 * bouton de profil, jamais au milieu d'une tuile coupee en deux : ce qui se voit se lit en entier.
 *
 * Sans Android ni Compose : les hauteurs arrivent en pixels, mesurees par l'ecran.
 */
object SheetDetents {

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

    /** Le premier cran qui montre au moins autant que [heightPx] : rien de ce qui se voyait ne se cache. */
    fun atLeast(detents: List<Float>, heightPx: Float): Float =
        detents.firstOrNull { it >= heightPx - 1f } ?: detents.lastOrNull() ?: heightPx

    /** La hauteur que vise un geste lache a [heightPx], a la vitesse [velocityPxPerS] (positive vers le bas). */
    fun projected(heightPx: Float, velocityPxPerS: Float): Float = heightPx - velocityPxPerS * PROJECTION_S

    /** Le cran ou se pose un panneau lache a [heightPx], a la vitesse [velocityPxPerS]. */
    fun settle(detents: List<Float>, heightPx: Float, velocityPxPerS: Float): Float =
        nearest(detents, projected(heightPx, velocityPxPerS))

    /**
     * Comme [settle], pour un geste parti de [startPx] : tire d'au moins [stepPx] dans un sens, le panneau
     * prend au moins le cran voisin de ce cote. Entre deux crans tres eloignes (details ouverts), un geste
     * fin n'atteignait pas la moitie du chemin, et le panneau revenait d'ou il partait.
     */
    fun settleFrom(detents: List<Float>, startPx: Float, heightPx: Float, velocityPxPerS: Float, stepPx: Float): Float {
        val target = settle(detents, heightPx, velocityPxPerS)
        val origin = nearest(detents, startPx)
        if (target != origin) return target
        val travelled = projected(heightPx, velocityPxPerS) - startPx
        return when {
            travelled >= stepPx -> detents.firstOrNull { it > origin }
            travelled <= -stepPx -> detents.lastOrNull { it < origin }
            else -> null
        } ?: target
    }

    /**
     * Le geste range le panneau : lache franchement sous le cran le plus bas, d'au moins
     * [collapseDistancePx]. C'est le glisser vers le bas d'avant les crans, qui range toujours.
     */
    fun collapses(detents: List<Float>, heightPx: Float, velocityPxPerS: Float, collapseDistancePx: Float): Boolean {
        val lowest = detents.firstOrNull() ?: return false
        return projected(heightPx, velocityPxPerS) < lowest - collapseDistancePx
    }

    /**
     * Ou se pose une feuille lachee AU-DESSUS de son plafond [basePx], ou seul le doigt la mene : la ou il
     * l'a laissee. Trop pres du plafond ou du maximum [ceilingPx] (moins de [snapPx]), elle s'y cale. Null :
     * elle redescend sous le plafond, et les crans decident.
     *
     * Un geste vif vers le haut ne l'emporte pas plus loin que le doigt ; vers le bas, il la fait descendre.
     */
    fun settleExtended(heightPx: Float, velocityPxPerS: Float, basePx: Float, ceilingPx: Float, snapPx: Float): Float? {
        val target = if (velocityPxPerS > 0f) projected(heightPx, velocityPxPerS) else heightPx
        return when {
            target <= basePx + snapPx -> null
            target >= ceilingPx - snapPx -> ceilingPx
            else -> target
        }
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

    /**
     * Ou poser la feuille, et de combien faire defiler sa liste, pour montrer une ligne AU MILIEU de la
     * partie visible de la liste : une etape qu'on vient d'ajouter.
     *
     * Parmi les crans [detents] au moins aussi hauts que [currentPx] (la feuille ne descend jamais ; 0 si
     * elle est rangee) qui montrent au moins [rowsWanted] lignes et la ligne entiere, celui ou elle tombe le
     * plus pres du milieu ; a ecart egal (moins de 4 % de la hauteur visible), le plus bas. Une ligne en fin
     * de liste ne peut pas remonter au milieu - le defilement bute - : un cran plus haut la rapproche du
     * milieu et montre ce qui la suit, plutot que de la laisser collee au bord. Aucun cran ne convient : le
     * plus haut.
     *
     * @param rowTopPx le haut de la ligne dans le contenu defilant (defilement compris).
     * @param scrollerTopPx le haut de la zone qui defile, dans la feuille.
     * @param viewportPx la hauteur de la zone qui defile.
     */
    fun planReveal(
        rowTopPx: Float,
        rowHeightPx: Float,
        scrollerTopPx: Float,
        viewportPx: Float,
        maxScrollPx: Float,
        detents: List<Float>,
        currentPx: Float,
        rowsWanted: Int,
    ): RevealPlan {
        val maxScroll = maxScrollPx.coerceAtLeast(0f)
        fun centered(visible: Float) = (rowTopPx + rowHeightPx / 2 - visible / 2).coerceIn(0f, maxScroll)
        var best: RevealPlan? = null
        var bestScore = Float.MAX_VALUE
        for (height in detents.filter { it > 0f && it >= currentPx - 1f }.distinct().sorted()) {
            val visible = minOf(viewportPx, height - scrollerTopPx)
            if (visible < rowsWanted * rowHeightPx - 2f) continue
            val scroll = centered(visible)
            val top = rowTopPx - scroll
            if (top < -1f || top + rowHeightPx > visible + 1f) continue
            val score = abs(top + rowHeightPx / 2 - visible / 2) / visible
            if (best == null || score < bestScore - REVEAL_TIE) { best = RevealPlan(height, scroll); bestScore = score }
        }
        val full = detents.maxOrNull() ?: currentPx
        return best ?: RevealPlan(maxOf(full, currentPx), centered(minOf(viewportPx, full - scrollerTopPx)))
    }

    /**
     * La hauteur juste suffisante pour voir un bloc qui vient de s'ouvrir (le profil, les details), et le
     * defilement qui complete quand la feuille bute sur son plafond.
     *
     * Le bloc est vu quand [wantedBottomPx] (contenu, defilement compris - le bas du profil, la fin des
     * surfaces) passe au-dessus du bord. La feuille ne descend jamais. Au plafond, s'il manque encore de la
     * place, le contenu defile de [hiddenHeadPx] d'un coup : ce qui precede le bloc (les totaux) sort
     * ENTIEREMENT de la vue, jamais a moitie. Sinon la liste est en tete.
     */
    fun revealBlock(
        wantedBottomPx: Float,
        currentPx: Float,
        fullPx: Float,
        hiddenHeadPx: Float,
        maxScrollPx: Float,
    ): RevealPlan {
        if (wantedBottomPx <= currentPx) return RevealPlan(currentPx, 0f)
        if (wantedBottomPx <= fullPx) return RevealPlan(wantedBottomPx, 0f)
        return RevealPlan(fullPx, hiddenHeadPx.coerceIn(0f, maxScrollPx.coerceAtLeast(0f)))
    }

    /**
     * La ligne sous laquelle se pose le cran des etapes : la troisieme etape, ou - avec 3 etapes ou moins -
     * la derniere ligne, celle d'ajout comprise : sans quoi l'ajout tomberait juste sous le bord.
     *
     * @param stepCount le nombre d'etapes ; [rowCount] le nombre de lignes, celle d'ajout comprise.
     */
    fun stepsDetentRow(stepCount: Int, rowCount: Int): Int =
        if (stepCount <= 3) rowCount - 1 else 2

    /** Ecart au milieu sous lequel deux crans se valent : le plus bas l'emporte. */
    private const val REVEAL_TIE = 0.04f
}

/** Une hauteur de feuille et un defilement de sa liste, en pixels. */
data class RevealPlan(val heightPx: Float, val scrollPx: Float)
