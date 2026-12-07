package com.tunturo.app.ui.alert

import com.tunturo.app.ui.components.SheetDetents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Les crans du tableau de bord : ou le panneau se pose quand on le lache, et quand il se range.
 */
class DashboardDetentsTest {

    /** Les cinq reperes, puis la hauteur pleine, du plus bas au plus haut. */
    @Test fun `les crans se rangent du plus bas au plus haut, hauteur pleine comprise`() {
        val detents = SheetDetents.of(listOf(300f, 120f, 200f, 380f, 250f), full = 500f, minGapPx = 30f)
        assertEquals(listOf(120f, 200f, 250f, 300f, 380f, 500f), detents)
    }

    /** Un repere sous le bas du panneau - plafonne a 70 % de l'ecran - n'est pas un cran. */
    @Test fun `un repere au-dela de la hauteur pleine disparait`() {
        assertEquals(listOf(120f, 400f), SheetDetents.of(listOf(120f, 450f), full = 400f, minGapPx = 30f))
    }

    /** Deux crans qu'on ne distingue pas n'en font qu'un : le plus haut. */
    @Test fun `deux crans trop proches fusionnent`() {
        assertEquals(listOf(135f, 300f), SheetDetents.of(listOf(120f, 135f, 290f), full = 300f, minGapPx = 30f))
    }

    @Test fun `sans repere, seule reste la hauteur pleine`() {
        assertEquals(listOf(400f), SheetDetents.of(emptyList(), full = 400f, minGapPx = 30f))
    }

    /** Lache sans elan, il se pose sur le cran le plus proche. */
    @Test fun `lache lentement, le panneau va au cran le plus proche`() {
        val detents = listOf(120f, 250f, 500f)
        assertEquals(250f, SheetDetents.settle(detents, 280f, 0f), 0f)
        assertEquals(120f, SheetDetents.settle(detents, 170f, 0f), 0f)
    }

    /** Un geste vif vers le haut l'emmene au cran suivant, au-dela du plus proche. */
    @Test fun `un geste vif porte plus loin`() {
        val detents = listOf(120f, 250f, 500f)
        assertEquals(500f, SheetDetents.settle(detents, 280f, -1500f), 0f)
    }

    /** Un geste fin mais net va au cran voisin, meme loin ; un effleurement revient. */
    @Test fun `un geste fin prend le cran voisin, si loin soit-il`() {
        val detents = listOf(459f, 1596f)
        assertEquals(1596f, SheetDetents.settleFrom(detents, 459f, 650f, 0f, 144f), 0f)
        assertEquals(459f, SheetDetents.settleFrom(detents, 1596f, 1400f, 0f, 144f), 0f)
        assertEquals("effleure", 459f, SheetDetents.settleFrom(detents, 459f, 520f, 0f, 144f), 0f)
        assertEquals("deja en haut", 1596f, SheetDetents.settleFrom(detents, 1596f, 1596f, -3000f, 144f), 0f)
    }

    /** Tire franchement sous le cran le plus bas, il se range, comme le glisser d'avant les crans. */
    @Test fun `tire sous le cran le plus bas, le panneau se range`() {
        val detents = listOf(120f, 500f)
        assertTrue(SheetDetents.collapses(detents, 60f, 0f, 24f))
        assertFalse("a peine sous le cran, il y revient", SheetDetents.collapses(detents, 110f, 0f, 24f))
        assertTrue("un geste vif vers le bas le range de plus haut", SheetDetents.collapses(detents, 140f, 1000f, 24f))
    }

    /** Au-dessus de la hauteur pleine, il resiste ; en dessous, il suit le doigt. */
    @Test fun `au-dessus de la hauteur pleine, le panneau resiste`() {
        assertEquals(530f, SheetDetents.rubber(600f, 500f), 0.01f)
        assertEquals(300f, SheetDetents.rubber(300f, 500f), 0f)
    }

    /** Les tuiles d'une meme ligne ont le meme bas : on retrouve les lignes de la grille. */
    @Test fun `les lignes de tuiles se retrouvent par leur bas`() {
        assertEquals(listOf(100.5f, 181f), SheetDetents.rowBottoms(listOf(100f, 100.5f, 99.5f, 180f, 181f)))
    }

    // ---------- Le mode exclusif ----------

    /** Rien d'ouvert : le compteur et le suivi, le titre "Compteur" en tete. */
    @Test fun `sans profil ouvert, les deux blocs se montrent`() {
        val layout = DashboardLayout.of(DashboardOpenProfile.NONE, following = true, tripProfile = true, trackProfile = true)
        assertTrue(layout.counterShown)
        assertTrue(layout.followShown)
        assertFalse(layout.followTitleInHeader)
    }

    /** Le profil du compteur ouvert : le suivi s'efface. */
    @Test fun `le profil du compteur masque le suivi`() {
        val layout = DashboardLayout.of(DashboardOpenProfile.TRIP, following = true, tripProfile = true, trackProfile = true)
        assertTrue(layout.counterShown)
        assertFalse(layout.followShown)
    }

    /** Le profil du suivi ouvert : le compteur s'efface, et "Trace suivie :" monte en tete. */
    @Test fun `le profil du suivi masque le compteur et monte son titre`() {
        val layout = DashboardLayout.of(DashboardOpenProfile.TRACK, following = true, tripProfile = true, trackProfile = true)
        assertFalse(layout.counterShown)
        assertTrue(layout.followShown)
        assertTrue(layout.followTitleInHeader)
    }

    /** Ouvrir l'un ferme l'autre ; rappuyer ferme. */
    @Test fun `un seul profil ouvert a la fois`() {
        assertEquals(DashboardOpenProfile.TRACK, DashboardLayout.toggle(DashboardOpenProfile.TRIP, DashboardOpenProfile.TRACK))
        assertEquals(DashboardOpenProfile.NONE, DashboardLayout.toggle(DashboardOpenProfile.TRACK, DashboardOpenProfile.TRACK))
    }

    /** La trace perdue, son profil ne peut rester ouvert : le compteur revient. */
    @Test fun `hors trace, le profil du suivi se ferme`() {
        val layout = DashboardLayout.of(DashboardOpenProfile.TRACK, following = false, tripProfile = true, trackProfile = true)
        assertEquals(DashboardOpenProfile.NONE, layout.open)
        assertTrue(layout.counterShown)
        assertFalse(layout.followShown)
    }

    /** Un profil masque dans les reglages, ou sans points, ne s'ouvre pas. */
    @Test fun `un profil indisponible ne s'ouvre pas`() {
        val layout = DashboardLayout.of(DashboardOpenProfile.TRIP, following = true, tripProfile = false, trackProfile = true)
        assertEquals(DashboardOpenProfile.NONE, layout.open)
        assertTrue(layout.followShown)
    }

    // ---------- Les profils masques, en base ----------

    /** Les profils s'ecrivent dans la colonne des champs, sans effacer ceux-ci, et inversement. */
    @Test fun `profils et champs masques partagent leur colonne`() {
        val un = DashboardProfileKind.withHidden("speed", DashboardProfileKind.TRACK, hide = true)
        assertEquals("speed,trackProfile", un)
        assertEquals(setOf(DashboardProfileKind.TRACK), DashboardProfileKind.hidden(un))
        assertEquals(setOf(DashboardField.SPEED), DashboardField.hidden(un))
        val deux = DashboardField.withHidden(un, DashboardField.DURATION, hide = true)
        assertEquals("masquer un champ garde le profil masque", "speed,duration,trackProfile", deux)
        assertEquals("speed,duration", DashboardProfileKind.withHidden(deux, DashboardProfileKind.TRACK, hide = false))
    }
}
