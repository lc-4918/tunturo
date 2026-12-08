package com.tunturo.app.ui.planner

import com.tunturo.app.domain.model.ComputedTrack
import com.tunturo.app.domain.model.RoutingPrefs
import com.tunturo.app.domain.model.RoutingProfile
import com.tunturo.app.domain.model.Sample
import com.tunturo.app.domain.model.TrackStats
import com.tunturo.app.geocode.GeocodePlace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Le parcours calcule : quand il doit etre REFAIT, quand il ne doit surtout pas l'etre, et ce qu'on en
 * garde pour le retrouver apres la mort du processus.
 *
 * JUnit nu, et non Robolectric : instancier un porteur d'etat Compose depuis une classe Robolectric
 * empoisonne la JVM que tous les tests partagent (cf. `PlannerStoreTest`). L'ecriture sur le disque, elle,
 * demande un `Context` et vit la-bas.
 *
 * L'effet de calcul se relance chaque fois que la composition repart de zero, et pas seulement quand ses
 * cles changent : une rotation renvoyait donc au moteur, par le reseau, un itineraire que le `ViewModel`
 * avait garde intact. Un service muet ou un reseau absent le publiait alors en echec - c'est-a-dire
 * l'effacait, pour n'avoir rien change du tout.
 *
 * La faute ne leve rien : elle rend un ecran vide la ou il y avait un trajet.
 */
class RouteReuseTest {

    private val parcours = ComputedTrack(
        samples = listOf(
            Sample(0.0, 210.0, 0.0, null, 5.70, 45.20),
            Sample(120.0, 224.0, 11.6, null, 5.71, 45.21),
        ),
        stats = TrackStats(120.0, 14.0, 0.0, 210.0, 224.0, 11.6, null, 2),
        hasZ = true,
        hasTime = false,
    )

    /** Un trajet tel qu'il a ete garde sur le disque : deux etapes, une discipline, un parcours. */
    private fun instantane(collapsed: Boolean = false) = PlannerSnapshot(
        steps = listOf(
            StepSnapshot(listOf("Mirepoix"), 1.87, 43.09),
            StepSnapshot(listOf("Soreze"), 2.07, 43.45),
        ),
        profile = RoutingProfile.GRAVEL.key,
        collapsed = collapsed,
        meters = 120.0,
        seconds = 600.0,
        track = parcours,
    )

    private fun etatCalcule(): Pair<RoutePlannerState, RouteInputs> {
        val etat = RoutePlannerState()
        etat.openPlanner()
        etat.setStart(GeocodePlace("Mirepoix", 1.87, 43.09))
        etat.setEnd(GeocodePlace("Soreze", 2.07, 43.45))
        val entrees = entrees(etat)
        etat.publish(RouteState.Done(120.0, 600.0, parcours), entrees)
        return etat to entrees
    }

    private fun entrees(
        etat: RoutePlannerState,
        url: String = "https://valhalla.example/route",
        prefs: RoutingPrefs = RoutingPrefs.Balanced,
        smoothingM: Double = 30.0,
    ) = RouteInputs(etat.revision, url, etat.profile, prefs, smoothingM)

    /** Rien n'a bouge : le parcours a l'ecran repond deja a la question, on ne redemande rien au moteur. */
    @Test fun `un parcours calcule ne se recalcule pas pour les memes entrees`() {
        val (etat, entrees) = etatCalcule()
        assertTrue(etat.adopt(entrees))
    }

    /** Une etape ajoutee, retiree, deplacee ou changee incremente la revision : le parcours affiche n'est
     *  plus celui des etapes, il faut le refaire. */
    @Test fun `une etape changee demande un recalcul`() {
        val (etat, _) = etatCalcule()
        etat.setEnd(GeocodePlace("Revel", 2.00, 43.46))
        assertFalse(etat.adopt(entrees(etat)))
    }

    /** Les reglages de trace entrent dans l'empreinte : changer de service, de preferences ou de lissage
     *  pendant qu'un parcours est affiche le recalcule, comme avant. */
    @Test fun `un reglage de trace change demande un recalcul`() {
        val (etat, _) = etatCalcule()
        assertFalse("autre service", etat.adopt(entrees(etat, url = "https://autre.example/route")))
        assertFalse(
            "autres preferences",
            etat.adopt(entrees(etat, prefs = RoutingPrefs.defaultFor(RoutingProfile.ROAD_BIKE))),
        )
        assertFalse("autre lissage", etat.adopt(entrees(etat, smoothingM = 5.0)))
    }

    /** Sans parcours, il n'y a rien a garder : le calcul doit avoir lieu. */
    @Test fun `sans parcours, il faut calculer`() {
        val etat = RoutePlannerState()
        etat.openPlanner()
        assertFalse(etat.adopt(entrees(etat)))
    }

    /** Un echec ne laisse aucune empreinte : le calcul suivant doit repartir, et non se croire a jour. */
    @Test fun `un echec ne se prend pas pour un parcours a jour`() {
        val (etat, entrees) = etatCalcule()
        etat.publish(RouteState.Failed)
        assertNull(etat.computedFrom)
        assertFalse(etat.adopt(entrees))
    }

    /**
     * Un parcours REPRIS DU DISQUE arrive sans empreinte, et il est adopte tel quel pour les entrees du
     * moment : le recalculer serait demander le reseau a une application qui vient de renaitre, pour
     * retrouver au mieux ce qu'on a deja - et au pire le perdre.
     */
    @Test fun `un parcours repris du disque est adopte, jamais recalcule`() {
        val etat = RoutePlannerState()
        etat.restore(instantane())
        assertNull("il arrive sans empreinte", etat.computedFrom)
        val entrees = entrees(etat)
        assertTrue("adopte", etat.adopt(entrees))
        assertTrue("et il la porte desormais", etat.adopt(entrees))
    }

    /** Parti "d'ou je suis" ou non, un parcours repris reste celui qu'on suivait, pastille comprise. */
    @Test fun `un parcours repris qui part d'ou je suis reste tel quel`() {
        val state = RoutePlannerState()
        val snapshot = instantane(collapsed = true).copy(steps = listOf(
            StepSnapshot(lon = 5.70, lat = 45.20, currentPosition = true),
            StepSnapshot(listOf("Soreze"), 2.07, 43.45),
        ))
        state.restore(snapshot)
        assertTrue("adopte", state.adopt(entrees(state)))
        assertEquals(5.70 to 45.20, state.currentPositionUsed)
        assertEquals(snapshot, state.snapshot())
    }

    /** Rouvrir la bande ou toucher le trace ne remplace pas le parcours suivi ; seul Actualiser le refait. */
    @Test fun `seul Actualiser refait un parcours parti d'ou je suis`() {
        val state = RoutePlannerState()
        state.restore(instantane(collapsed = true).copy(steps = listOf(
            StepSnapshot(lon = 5.70, lat = 45.20, currentPosition = true),
            StepSnapshot(listOf("Soreze"), 2.07, 43.45),
        )))
        val revisionBefore = state.revision
        state.openPlanner()
        state.collapse(true)
        state.collapse(false)
        state.collapse(true)
        state.showWholeRoute()
        assertEquals(revisionBefore, state.revision)
        state.refreshCurrentPosition()
        assertTrue(state.revision > revisionBefore)
    }

    private fun routeFromCurrentPosition() = RoutePlannerState().apply {
        restore(instantane().copy(steps = listOf(
            StepSnapshot(lon = 5.70, lat = 45.20, currentPosition = true),
            StepSnapshot(listOf("Soreze"), 2.07, 43.45),
        )))
    }

    /** Actualiser sans reseau : le parcours reste, sa pastille aussi, et une rotation ne retente rien. */
    @Test fun `un Actualiser rate garde le parcours`() {
        val state = routeFromCurrentPosition()
        state.refreshCurrentPosition()
        state.rememberCurrentPosition(45.30 to 5.80)
        state.refreshCurrentPosition()
        val inputs = entrees(state)
        assertTrue(state.publishFailure(RouteState.NoNetwork, inputs))
        assertEquals(parcours, state.done?.track)
        assertEquals(5.70 to 45.20, state.currentPositionUsed)
        assertTrue(state.adopt(inputs))
        assertFalse("un reglage change recalcule toujours", state.adopt(entrees(state, smoothingM = 5.0)))
    }

    private val home = 5.70 to 45.20
    private val address = GeocodePlace(listOf("12 rue des Alpes", "Grenoble"), 5.70, 45.20)

    private fun routeFromFixedPosition() = routeFromCurrentPosition().apply {
        fixCurrentPosition(home, address.lines, "45.20000, 5.70000")
    }

    /** Le parcours calcule, "Position actuelle" devient l'adresse d'ou il part, sans rien recalculer. */
    @Test fun `la position actuelle devient une adresse une fois le parcours calcule`() {
        val state = routeFromCurrentPosition()
        val revisionBefore = state.revision
        state.fixCurrentPosition(home, address.lines, "45.20000, 5.70000")
        assertEquals(StepTarget.Place(address), state.steps.first().target)
        assertEquals(revisionBefore, state.revision)
        assertFalse(state.usesCurrentPosition)
        assertTrue("Actualiser reste offert", state.canRefreshPosition)
    }

    @Test fun `sans adresse trouvee, la position prend ses coordonnees`() {
        val state = routeFromCurrentPosition()
        state.fixCurrentPosition(home, null, "45.20000, 5.70000")
        assertEquals("45.20000, 5.70000", (state.steps.first().target as StepTarget.Place).place.label)
    }

    /** Un calcul reparti pendant la recherche d'adresse lira une autre position : l'adresse ne vaut plus. */
    @Test fun `une adresse arrivee trop tard est ignoree`() {
        val state = routeFromCurrentPosition()
        state.beginRecompute()
        state.fixCurrentPosition(home, address.lines, "")
        assertTrue(state.usesCurrentPosition)
        val moved = routeFromCurrentPosition().apply { rememberCurrentPosition(45.30 to 5.80) }
        moved.fixCurrentPosition(home, address.lines, "")
        assertTrue(moved.usesCurrentPosition)
    }

    @Test fun `ajouter une etape garde l'adresse de depart`() {
        val state = routeFromFixedPosition()
        state.addWaypoint(GeocodePlace("Revel", 2.00, 43.46))
        assertEquals(StepTarget.Place(address), state.steps.first().target)
    }

    /** Actualiser relit la position ; rate, l'adresse d'avant revient avec le parcours. */
    @Test fun `Actualiser relit la position, et un echec rend l'adresse`() {
        val state = routeFromFixedPosition()
        state.refreshCurrentPosition()
        assertEquals(StepTarget.CurrentPosition, state.steps.first().target)
        state.refreshCurrentPosition()
        assertTrue(state.publishFailure(RouteState.NoNetwork, entrees(state)))
        assertEquals(StepTarget.Place(address), state.steps.first().target)
        assertTrue(state.canRefreshPosition)
    }

    /** Un lieu choisi a la place de l'adresse n'a plus rien de la position. */
    @Test fun `choisir un autre depart retire Actualiser`() {
        val state = routeFromFixedPosition()
        state.choose(state.steps.first(), StepTarget.Place(GeocodePlace("Revel", 2.00, 43.46)))
        assertFalse(state.canRefreshPosition)
    }

    /** Une boucle : les deux bouts fixes au meme endroit, rapproches, ne font jamais un troncon nul. */
    @Test fun `deux positions fixees voisines ne comptent qu'une fois`() {
        val state = RoutePlannerState()
        state.restore(instantane().copy(steps = listOf(
            StepSnapshot(lon = 5.70, lat = 45.20, currentPosition = true),
            StepSnapshot(listOf("Soreze"), 2.07, 43.45),
            StepSnapshot(lon = 5.70, lat = 45.20, currentPosition = true),
        )))
        state.fixCurrentPosition(home, address.lines, "")
        assertEquals(3, state.targets.size)
        state.moveStepTo(1, 2)
        assertEquals(2, state.targets.size)
    }

    @Test fun `l'adresse et Actualiser reviennent du disque`() {
        val restored = RoutePlannerState().apply { restore(routeFromFixedPosition().snapshot()) }
        assertEquals(StepTarget.Place(address), restored.steps.first().target)
        assertTrue(restored.canRefreshPosition)
    }

    /** Une etape changee : l'ancien parcours ne repond plus a la demande, l'echec l'efface. */
    @Test fun `un changement d'etape rate efface le parcours`() {
        val state = routeFromCurrentPosition()
        state.refreshCurrentPosition()
        state.setEnd(GeocodePlace("Revel", 2.00, 43.46))
        assertFalse(state.publishFailure(RouteState.NoNetwork, entrees(state)))
        assertNull(state.done)
    }

    /** Sans parcours - position introuvable -, rouvrir la bande retente : il n'y a rien a perdre. */
    @Test fun `sans parcours, rouvrir la bande retente le calcul`() {
        val state = RoutePlannerState()
        state.openPlanner()
        state.choose(state.steps.first(), StepTarget.CurrentPosition)
        state.publish(RouteState.NoPosition)
        state.collapse(true)
        val revisionBefore = state.revision
        state.openPlanner()
        assertTrue(state.revision > revisionBefore)
    }

    // ---------- Ce qu'on garde, et ce qu'on repose ----------

    /** Un planificateur sans parcours CALCULE n'a rien a garder : des etapes a moitie saisies ne se
     *  ressuscitent pas, ce qu'on regrette de perdre est le trajet qu'on suivait. */
    @Test fun `sans parcours calcule, il n'y a rien a garder`() {
        val etat = RoutePlannerState()
        assertNull("planificateur ferme", etat.snapshot())
        etat.openPlanner()
        etat.setStart(GeocodePlace("Mirepoix", 1.87, 43.09))
        assertNull("une seule etape, aucun parcours", etat.snapshot())
    }

    /** L'instantane repose le trajet tel qu'il etait : ses etapes, sa discipline, son parcours, et jusqu'a
     *  la bande reduite dans laquelle on roulait. */
    @Test fun `le trajet repris revient tel qu'il etait`() {
        val etat = RoutePlannerState()
        etat.restore(instantane(collapsed = true))
        assertTrue("la bande est la", etat.open)
        assertTrue("reduite, comme on l'avait laissee", etat.collapsed)
        assertEquals(RoutingProfile.GRAVEL, etat.profile)
        assertEquals(
            StepTarget.Place(GeocodePlace(listOf("Mirepoix"), 1.87, 43.09)),
            etat.steps.first().target,
        )
        assertEquals(parcours, etat.done?.track)
        assertEquals(120.0, etat.done?.meters ?: 0.0, 1e-9)
    }

    /** Et il se re-garde a l'identique : ce qui est repris doit pouvoir traverser une seconde coupure. */
    @Test fun `un trajet repris se regarde a l'identique`() {
        val etat = RoutePlannerState()
        val snap = instantane(collapsed = true)
        etat.restore(snap)
        assertEquals(snap, etat.snapshot())
    }

    /**
     * La reprise n'ecrase jamais un trajet en cours : elle n'a lieu qu'au demarrage, et ecraser ce qu'on
     * vient de composer serait pire que la perte qu'on repare.
     */
    @Test fun `la reprise ne touche pas a un trajet deja compose`() {
        val etat = RoutePlannerState()
        etat.openPlanner()
        etat.setStart(GeocodePlace("Revel", 2.00, 43.46))
        etat.restore(instantane())
        assertEquals(
            StepTarget.Place(GeocodePlace("Revel", 2.00, 43.46)),
            etat.steps.first().target,
        )
        assertNull("aucun parcours repose", etat.done)
    }

    /** Un instantane tronque - moins de deux etapes, ou un parcours sans geometrie - ne se repose pas :
     *  il n'y aurait rien a montrer, et la bande s'ouvrirait sur du vide. */
    @Test fun `un instantane tronque ne se repose pas`() {
        val etat = RoutePlannerState()
        etat.restore(instantane().copy(steps = instantane().steps.take(1)))
        assertFalse("rien n'est ouvert", etat.open)
        etat.restore(instantane().copy(track = parcours.copy(samples = parcours.samples.take(1))))
        assertFalse("rien n'est ouvert non plus", etat.open)
    }

    /** ... mais la premiere retouche le rend caduc comme n'importe quel autre. */
    @Test fun `un parcours repris se recalcule des qu'on y touche`() {
        val etat = RoutePlannerState()
        etat.restore(instantane())
        etat.adopt(entrees(etat))
        etat.addStep()
        etat.choose(etat.steps.last(), StepTarget.Place(GeocodePlace("Revel", 2.00, 43.46)))
        assertFalse(etat.adopt(entrees(etat)))
    }
}
