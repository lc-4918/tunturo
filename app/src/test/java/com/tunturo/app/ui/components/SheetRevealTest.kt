package com.tunturo.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Montrer une etape ajoutee (cf. [SheetDetents.planReveal]), ouvrir un bloc juste assez (cf.
 * [SheetDetents.revealBlock]) et le cran des etapes (cf. [SheetDetents.stepsDetentRow]).
 *
 * Une feuille type : la liste commence a 200 px du haut de la feuille, ses lignes font 48 px.
 */
class SheetRevealTest {

    private val rowHeight = 48f
    private val scrollerTop = 200f

    /** Une ligne au milieu d'une longue liste : le cran courant suffit, la liste defile pour la centrer. */
    @Test fun `une ligne se centre sans changer de cran quand il montre trois lignes`() {
        val plan = SheetDetents.planReveal(
            rowTopPx = 5 * rowHeight, rowHeightPx = rowHeight, scrollerTopPx = scrollerTop,
            viewportPx = 3 * rowHeight, maxScrollPx = 10 * rowHeight,
            detents = listOf(250f, 344f, 600f), currentPx = 344f, rowsWanted = 3,
        )
        assertEquals(344f, plan.heightPx)
        // La ligne 5 au milieu de trois lignes visibles : la ligne 4 en tete.
        assertEquals(4 * rowHeight, plan.scrollPx, 0.5f)
    }

    /** La feuille ne descend jamais pour montrer une ligne : les crans plus bas sont ecartes. */
    @Test fun `la feuille ne descend jamais`() {
        val plan = SheetDetents.planReveal(
            rowTopPx = 0f, rowHeightPx = rowHeight, scrollerTopPx = scrollerTop,
            viewportPx = 6 * rowHeight, maxScrollPx = 0f,
            detents = listOf(344f, 500f), currentPx = 500f, rowsWanted = 3,
        )
        assertEquals(500f, plan.heightPx)
    }

    /**
     * Une ligne en fin de liste, la liste deja au bout : au cran bas elle resterait collee au bord ; un
     * cran plus haut la rapproche du milieu, et c'est lui qui est retenu.
     */
    @Test fun `une ligne en fin de liste fait monter d'un cran`() {
        val plan = SheetDetents.planReveal(
            rowTopPx = 5 * rowHeight, rowHeightPx = rowHeight, scrollerTopPx = scrollerTop,
            viewportPx = 5 * rowHeight, maxScrollPx = rowHeight,
            detents = listOf(scrollerTop + 3 * rowHeight, scrollerTop + 5 * rowHeight), currentPx = 0f, rowsWanted = 3,
        )
        assertEquals(scrollerTop + 5 * rowHeight, plan.heightPx)
        assertEquals(rowHeight, plan.scrollPx, 0.5f)
    }

    /** Aucun cran ne montre trois lignes : la feuille monte au plus haut. */
    @Test fun `sans cran qui convienne, le plus haut`() {
        val plan = SheetDetents.planReveal(
            rowTopPx = 0f, rowHeightPx = rowHeight, scrollerTopPx = scrollerTop,
            viewportPx = 2 * rowHeight, maxScrollPx = 0f,
            detents = listOf(250f, 300f), currentPx = 0f, rowsWanted = 3,
        )
        assertEquals(300f, plan.heightPx)
    }

    /** Un profil deja visible en entier : rien ne bouge. */
    @Test fun `un bloc deja visible ne fait rien bouger`() {
        val plan = SheetDetents.revealBlock(
            wantedBottomPx = 400f, blockTopPx = 280f, currentPx = 450f, scrollPx = 0f,
            fullPx = 600f, scrollerTopPx = 100f, maxScrollPx = 300f, marginPx = 8f,
        )
        assertEquals(RevealPlan(450f, 0f), plan)
    }

    /** Un profil coupe par le bord : la feuille monte juste jusqu'a son bas, pas jusqu'au plein. */
    @Test fun `la feuille monte juste assez pour le bloc`() {
        val plan = SheetDetents.revealBlock(
            wantedBottomPx = 420f, blockTopPx = 280f, currentPx = 300f, scrollPx = 0f,
            fullPx = 600f, scrollerTopPx = 100f, maxScrollPx = 300f, marginPx = 8f,
        )
        assertEquals(RevealPlan(420f, 0f), plan)
    }

    /** Au plafond, le reste se gagne en defilant, sans remonter le haut du bloc au-dessus de la zone. */
    @Test fun `au plafond, le contenu defile sans cacher le haut du bloc`() {
        val plan = SheetDetents.revealBlock(
            wantedBottomPx = 900f, blockTopPx = 300f, currentPx = 400f, scrollPx = 0f,
            fullPx = 600f, scrollerTopPx = 100f, maxScrollPx = 800f, marginPx = 8f,
        )
        assertEquals(600f, plan.heightPx)
        // Il faudrait 300 px de defilement ; le haut du bloc (300) ne remonte pas au-dessus de 100 + 8.
        assertEquals(192f, plan.scrollPx)
    }

    /** Le cran des etapes : sous la ligne d'ajout jusqu'a trois etapes, sous la troisieme au-dela. */
    @Test fun `le cran des etapes suit la ligne d'ajout jusqu'a trois etapes`() {
        assertEquals(2, SheetDetents.stepsDetentRow(stepCount = 2, rowCount = 3))
        assertEquals(3, SheetDetents.stepsDetentRow(stepCount = 3, rowCount = 4))
        assertEquals(2, SheetDetents.stepsDetentRow(stepCount = 5, rowCount = 6))
        // Planificateur plein, sans ligne d'ajout : la derniere etape.
        assertEquals(2, SheetDetents.stepsDetentRow(stepCount = 3, rowCount = 3))
    }
}
