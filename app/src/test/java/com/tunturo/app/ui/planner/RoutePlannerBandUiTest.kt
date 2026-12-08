package com.tunturo.app.ui.planner

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.tunturo.app.R
import com.tunturo.app.data.db.SettingsEntity
import com.tunturo.app.domain.geo.TrackMath
import com.tunturo.app.domain.model.PlannerHistory
import com.tunturo.app.domain.model.TrackPoint
import com.tunturo.app.domain.model.RoutingProfile
import com.tunturo.app.geocode.GeocodePlace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.getUnclippedBoundsInRoot

/**
 * La bande du planificateur, jouee pour de vrai.
 *
 * **Ce test existe a cause d'un plantage** : toucher le champ de depart d'un itineraire deja calcule
 * fermait l'application, net (cf. le commit "revenir sur une etape deja remplie ne ferme plus
 * l'application"). Une etape remplie n'affiche pas son champ mais un cadre, qui demandait le focus a un
 * champ non compose - le `FocusRequester` n'avait aucun noeud a saisir et levait.
 *
 * Aucun test de domaine ne pouvait voir cela : la faute n'etait ni dans l'etat, ni dans le calcul, mais
 * dans l'ordre de composition. C'est exactement ce qu'un test d'interface attrape, et rien d'autre.
 *
 * Le geocodeur n'est jamais interroge ici : rien n'est tape, et une etape qui porte deja un lieu ne
 * demande rien (cf. la garde `step.target != null` de la recherche).
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr")
class RoutePlannerBandUiTest {

    @get:Rule val compose = createComposeRule()

    private val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()

    private val grenoble = GeocodePlace(listOf("Grenoble", "Isere, France"), 5.72, 45.18)

    private fun affiche(
        state: RoutePlannerState, settings: SettingsEntity = SettingsEntity(),
        maxHeight: androidx.compose.ui.unit.Dp = 600.dp, stretchMaxHeight: androidx.compose.ui.unit.Dp = maxHeight,
        onAlertSound: (Boolean) -> Unit = {},
    ) = compose.setContent {
        MaterialTheme {
            // Dans une Box, en bas, comme sur la carte : Surface seule lui imposerait toute la hauteur.
            Surface(Modifier.fillMaxSize()) { androidx.compose.foundation.layout.Box {
                RoutePlannerBand(
                    state = state,
                    imperial = false,
                    settings = settings,
                    lastLabelInsetPx = 0f,
                    maxHeight = maxHeight,
                    stretchMaxHeight = stretchMaxHeight,
                    onPickCurrentPosition = {},
                    onPickOnMap = { state.startPickingOnMap(it) },
                    sensorEnabled = false,
                    geocoding = GeocodingParams("http://localhost", "fr", 5),
                    history = PlannerHistory(),
                    onPlaceChosen = {},
                    onPlaceForgotten = {},
                    onImport = {},
                    onDownload = {},
                    onAlertSound = onAlertSound,
                    modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter),
                )
            } }
        }
    }

    private fun planificateurOuvert() = RoutePlannerState().apply { openPlanner() }

    @Test fun `la bande s'ouvre sur un depart et une arrivee`() {
        affiche(planificateurOuvert())
        compose.onNodeWithText(ctx.getString(R.string.planner_start)).assertIsDisplayed()
        compose.onNodeWithText(ctx.getString(R.string.planner_end)).assertIsDisplayed()
    }

    @Test fun `une etape retenue montre son lieu`() {
        val state = planificateurOuvert().apply { setStart(grenoble) }
        affiche(state)
        compose.onNodeWithText(grenoble.label).assertIsDisplayed()
    }

    /**
     * LE test de non-regression : revenir sur une etape deja remplie.
     *
     * Le cadre cede la place au champ de saisie, qui s'ouvre SUR le libelle du lieu : on corrige une adresse
     * sans la retaper. Le lieu reste pose tant qu'on n'a rien tape - l'itineraire ne s'efface pas d'un tap.
     */
    @Test fun `toucher une etape remplie ouvre son champ sur le libelle, sans l'effacer`() {
        val state = planificateurOuvert().apply { setStart(grenoble) }
        affiche(state)
        compose.onNodeWithText(grenoble.label).performClick()
        compose.waitForIdle()
        compose.onNode(hasSetTextAction() and hasText(grenoble.label)).assertExists()
        assertEquals(StepTarget.Place(grenoble), state.steps.first().target)
    }

    /** La frappe corrige le libelle en place : le texte modifie remplace le lieu, et part au geocodeur. */
    @Test fun `taper dans une etape remplie corrige son libelle`() {
        val state = planificateurOuvert().apply { setStart(grenoble) }
        affiche(state)
        compose.onNodeWithText(grenoble.label).performClick()
        compose.waitForIdle()
        compose.onNode(hasSetTextAction() and hasText(grenoble.label)).performTextInput("x")
        compose.waitForIdle()
        val step = state.steps.first()
        assertEquals(null, step.target)
        assertEquals(grenoble.label.length + 1, step.query.length)
        assertTrue("le libelle n'est pas efface", step.query.replace("x", "") == grenoble.label.replace("x", ""))
    }

    /** Un tap ailleurs sur la bande - ici sur son titre - quitte la saisie : clavier et propositions se retirent. */
    @Test fun `toucher la bande hors du champ quitte la saisie`() {
        val state = planificateurOuvert().apply { setStart(grenoble) }
        affiche(state)
        compose.onNodeWithText(grenoble.label).performClick()
        compose.waitForIdle()
        assertEquals("le champ a le focus", state.steps.first().id, state.editingId)
        compose.onNodeWithText(ctx.getString(R.string.planner_title)).performClick()
        compose.waitForIdle()
        assertEquals("le champ a rendu le focus", null, state.editingId)
        assertEquals("le lieu est toujours la", StepTarget.Place(grenoble), state.steps.first().target)
    }

    /** La croix d'une etape la vide, lieu compris. */
    @Test fun `la croix efface l'etape`() {
        val state = planificateurOuvert().apply { setStart(grenoble) }
        affiche(state)
        compose.onNode(
            androidx.compose.ui.test.hasContentDescription(ctx.getString(R.string.planner_clear_step)),
        ).performClick()
        compose.waitForIdle()
        assertEquals(null, state.steps.first().target)
    }

    /** Repliee, la bande n'est plus qu'un bouton : la carte doit rester entierement visible dessous. */
    @Test fun `repliee, la bande ne montre plus ses etapes`() {
        val state = planificateurOuvert().apply { collapse(true) }
        affiche(state)
        compose.onNodeWithText(ctx.getString(R.string.planner_start)).assertDoesNotExist()
    }

    /** La poignee range la bande et garde le trajet, comme la croix. */
    @Test fun `la poignee range la bande sans perdre le trajet`() {
        val state = planificateurOuvert().apply { setStart(grenoble) }
        affiche(state)
        compose.onNodeWithTag("planner_handle").performTouchInput { swipeDown(startY = top, endY = top + 300f) }
        compose.waitForIdle()
        assertTrue(state.collapsed)
        assertTrue(state.open)
        assertEquals(StepTarget.Place(grenoble), state.steps.first().target)
    }

    /** Le glissement n'a pas besoin de partir de la poignee : le titre, au corps de la bande, suffit. */
    @Test fun `un glissement vers le bas depuis le corps de la bande la range`() {
        val state = planificateurOuvert().apply { setStart(grenoble) }
        affiche(state)
        compose.onNodeWithText(ctx.getString(R.string.planner_title))
            .performTouchInput { swipeDown(startY = top, endY = top + 300f) }
        compose.waitForIdle()
        assertTrue(state.collapsed)
    }

    /**
     * Le bouton Actualiser n'apparait qu'en cas de panne : le calcul n'a pu aboutir, ni reseau ni zone hors
     * ligne. Une etape sur la position actuelle ne le fait pas paraitre.
     */
    @Test fun `le bouton actualiser n'apparait qu'en cas de panne de reseau`() {
        val state = planificateurOuvert().apply { setStart(grenoble); choose(steps.last(), StepTarget.CurrentPosition) }
        affiche(state)
        compose.onNodeWithTag("planner_refresh").assertDoesNotExist()
        compose.runOnIdle { state.publish(RouteState.NoNetwork) }
        compose.waitForIdle()
        compose.onNodeWithTag("planner_refresh").assertIsDisplayed()
        compose.runOnIdle { state.publish(RouteState.Failed) }
        compose.waitForIdle()
        compose.onNodeWithTag("planner_refresh").assertDoesNotExist()
    }

    /** Actualiser relance le calcul : l'empreinte des entrees change. */
    @Test fun `actualiser relance le calcul`() {
        val state = planificateurOuvert().apply { setStart(grenoble); setEnd(grenoble); publish(RouteState.NoNetwork) }
        affiche(state)
        val before = state.revision
        compose.onNodeWithTag("planner_refresh").performClick()
        compose.waitForIdle()
        assertTrue(state.revision > before)
    }

    /** Rouvrir la bande rangee refait le parcours qui part de la position actuelle, et lui seul. */
    @Test fun `rouvrir la bande rafraichit un parcours en position actuelle`() {
        val withPosition = planificateurOuvert().apply { setStart(grenoble); choose(steps.last(), StepTarget.CurrentPosition) }
        val before = withPosition.revision
        withPosition.collapse(true)
        withPosition.collapse(false)
        assertTrue(withPosition.revision > before)

        val fixed = planificateurOuvert().apply { setStart(grenoble); setEnd(grenoble) }
        val fixedBefore = fixed.revision
        fixed.collapse(true)
        fixed.collapse(false)
        assertEquals(fixedBefore, fixed.revision)
    }

    /** La croix, sur son rond gris, range elle aussi la bande. */
    @Test fun `la croix de l'en-tete range la bande`() {
        val state = planificateurOuvert().apply { setStart(grenoble) }
        affiche(state)
        compose.onNode(
            androidx.compose.ui.test.hasContentDescription(ctx.getString(R.string.action_close)),
        ).performClick()
        compose.waitForIdle()
        assertTrue(state.collapsed)
        assertTrue(state.open)
    }

    /**
     * "Choisir un point sur la carte" est offert au focus d'un champ vierge, SANS condition de capteur -
     * a la difference de la position actuelle : montrer un endroit ne demande rien a personne.
     *
     * Le test compose sans capteur (`sensorEnabled = false`), ce qui est exactement le cas ou la liste
     * etait auparavant vide.
     */
    @Test fun `un champ vierge propose de montrer un point sur la carte`() {
        val state = planificateurOuvert()
        affiche(state)
        compose.onNodeWithText(ctx.getString(R.string.planner_start)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(ctx.getString(R.string.planner_pick_on_map)).assertIsDisplayed()
    }

    /** Les propositions flottent par-dessus la suite de la bande : l'etape suivante ne bouge pas. */
    @Test fun `les propositions passent par-dessus, sans repousser l'etape suivante`() {
        val state = planificateurOuvert()
        affiche(state)
        val arrivee = compose.onNodeWithText(ctx.getString(R.string.planner_end))
        val topBefore = arrivee.getUnclippedBoundsInRoot().top
        compose.onNodeWithText(ctx.getString(R.string.planner_start)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(ctx.getString(R.string.planner_pick_on_map)).assertIsDisplayed()
        assertEquals(topBefore, arrivee.getUnclippedBoundsInRoot().top)
    }

    /** L'arrivee est tout pres du clavier : ses propositions s'ouvrent au-dessus d'elle, jamais sur lui. */
    @Test fun `les propositions de l'arrivee s'ouvrent au-dessus du champ`() {
        affiche(planificateurOuvert())
        val field = compose.onNodeWithText(ctx.getString(R.string.planner_end))
        field.performClick()
        compose.waitForIdle()
        val suggestions = compose.onNodeWithTag("planner_suggestions").fetchSemanticsNode()
        val suggestionsBottom = suggestions.positionOnScreen.y + suggestions.size.height
        val fieldTop = compose.onNode(hasSetTextAction() and androidx.compose.ui.test.isFocused())
            .fetchSemanticsNode().positionOnScreen.y
        assertTrue("$suggestionsBottom <= $fieldTop", suggestionsBottom <= fieldTop)
    }

    private fun space(rowTop: Float, bottomLimit: Float) = suggestionsSpace(
        rowTopPx = rowTop, rowBottomPx = rowTop + 48f, topLimitPx = 24f, bottomLimitPx = bottomLimit,
        gapPx = 4f, enoughPx = 96f, maxAbovePx = 240f,
    )

    @Test fun `les propositions ne depassent jamais la place du cote retenu`() {
        assertEquals(SuggestionsSpace(false, 148f), space(rowTop = 300f, bottomLimit = 500f))
        assertEquals("trop pres du clavier, au-dessus", SuggestionsSpace(true, 240f), space(rowTop = 400f, bottomLimit = 500f))
        assertEquals("rien au-dessus, dessous meme a l'etroit", SuggestionsSpace(false, 48f), space(rowTop = 40f, bottomLimit = 140f))
    }

    /** Au plafond et contenu cache, l'en-tete tire vers le haut agrandit la bande, et elle seule y mene. */
    @Test fun `le doigt agrandit la bande pleine au-dessus du plafond`() {
        val state = planificateurOuvert().apply { repeat(14) { addStep() } }
        affiche(state, maxHeight = 250.dp, stretchMaxHeight = 400.dp)
        compose.waitForIdle()
        val title = compose.onNodeWithText(ctx.getString(R.string.planner_title))
        fun pull(distanceDp: Int) {
            title.performTouchInput {
                down(center)
                repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(0f, -distanceDp.dp.toPx() / 10)); advanceEventTime(50) }
                advanceEventTime(500)
                up()
            }
            compose.waitForIdle()
        }
        // D'ou qu'il parte, le premier geste s'arrete au plafond.
        pull(300)
        val capped = title.getUnclippedBoundsInRoot().top
        pull(100)
        val extended = title.getUnclippedBoundsInRoot().top
        assertTrue("agrandie : $capped puis $extended", capped - extended > 60.dp && capped - extended < 110.dp)
        compose.runOnIdle { state.addStep() }
        compose.waitForIdle()
        assertEquals("une etape ajoutee ne la bouge pas", extended.value, title.getUnclippedBoundsInRoot().top.value, 1f)
    }

    /** Le choisir range la bande et passe la main a la carte (cf. RoutePlannerState.startPickingOnMap). */
    @Test fun `choisir un point sur la carte range la bande`() {
        val state = planificateurOuvert()
        affiche(state)
        compose.onNodeWithText(ctx.getString(R.string.planner_start)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(ctx.getString(R.string.planner_pick_on_map)).performClick()
        compose.waitForIdle()
        assertTrue(state.pickingOnMap)
        assertTrue(state.collapsed)
    }

    /**
     * La discipline se choisit dans un menu : ferme, le selecteur ne montre que celle en cours ; ouvert, il
     * les offre toutes, et en retenir une la fait sienne - le libelle COURT du velo de route compris.
     */
    @Test fun `le selecteur de discipline ouvre son menu et en change`() {
        val state = planificateurOuvert()
        affiche(state)
        compose.onNodeWithText(ctx.getString(R.string.profile_hybrid_bike)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(ctx.getString(R.string.profile_road_short)).performClick()
        compose.waitForIdle()
        assertEquals(RoutingProfile.ROAD_BIKE, state.profile)
        // Le menu referme, le selecteur porte la nouvelle discipline, et elle seule.
        compose.onNodeWithText(ctx.getString(R.string.profile_road_short)).assertIsDisplayed()
        compose.onNodeWithText(ctx.getString(R.string.profile_hybrid_bike)).assertDoesNotExist()
    }

    /** Enregistrer et le menu des autres gestes n'apparaissent qu'une fois un parcours calcule. */
    @Test fun `actions hidden until route is computed`() {
        affiche(planificateurOuvert())
        assertFalse(existe("planner_save"))
        assertFalse(existe("planner_more"))
    }

    /** Enregistrer reste visible dans l'en-tete ; Exporter et Reinitialiser sont dans le menu 3 points. */
    @Test fun `actions shown once route is computed`() {
        affiche(calcule())
        compose.onNodeWithContentDescription(ctx.getString(R.string.planner_action_save)).assertIsEnabled()
        compose.onNodeWithText(ctx.getString(R.string.planner_action_export)).assertDoesNotExist()
        compose.onNodeWithTag("planner_more").performClick()
        compose.waitForIdle()
        compose.onNodeWithText(ctx.getString(R.string.planner_action_export)).assertIsDisplayed()
        compose.onNodeWithText(ctx.getString(R.string.planner_reset)).assertIsDisplayed()
    }

    /** Actualiser est dans le menu quand une etape est sur la position actuelle, et relance le calcul. */
    @Test fun `refresh from the menu recomputes a route from the current position`() {
        val state = calcule()
        affiche(state)
        compose.onNodeWithTag("planner_more").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("planner_menu_refresh").assertDoesNotExist()
        compose.runOnIdle { state.choose(state.steps.first(), StepTarget.CurrentPosition) }
        compose.waitForIdle()
        val revisionBefore = state.revision
        compose.onNodeWithTag("planner_menu_refresh").performClick()
        compose.waitForIdle()
        assertTrue(state.revision > revisionBefore)
    }

    /** Le son de l'alerte se regle dans le menu : un appui demande l'inverse de ce qui est regle. */
    @Test fun `alert sound toggles from the menu`() {
        var requested: Boolean? = null
        affiche(calcule(), SettingsEntity(offTrackAlertSound = true)) { requested = it }
        compose.onNodeWithTag("planner_more").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("planner_alert_sound").performClick()
        compose.waitForIdle()
        assertEquals(false, requested)
    }

    /** L'alerte eteinte dans les reglages n'a pas de son a regler. */
    @Test fun `alert sound hidden when the alert is off`() {
        affiche(calcule(), SettingsEntity(offTrackAlertActive = false))
        compose.onNodeWithTag("planner_more").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("planner_alert_sound").assertDoesNotExist()
    }

    /** Reinitialiser demande confirmation avant d'effacer : la boite s'ouvre, rien n'est encore perdu. */
    @Test fun `reinitialiser demande confirmation`() {
        val state = calcule()
        state.choose(state.steps.first(), StepTarget.Place(grenoble))
        affiche(state)
        compose.onNodeWithTag("planner_more").performClick()
        compose.waitForIdle()
        compose.onNodeWithText(ctx.getString(R.string.planner_reset)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(ctx.getString(R.string.planner_reset_confirm_title)).assertIsDisplayed()
        compose.onNodeWithText(grenoble.label).assertExists()
    }

    /** La ligne fantome ajoute une etape avant l'arrivee, par son texte comme par son rond du rail. */
    @Test fun `la ligne fantome ajoute une etape, par son texte ou son rond`() {
        val state = planificateurOuvert()
        affiche(state)
        compose.onNodeWithTag("planner_add_step").performClick()
        compose.waitForIdle()
        assertEquals("le texte ajoute une etape", 3, state.steps.size)
        compose.onNodeWithTag("planner_add_step_icon").performClick()
        compose.waitForIdle()
        assertEquals("le rond aussi", 4, state.steps.size)
        assertTrue("l'arrivee reste la derniere", state.steps.last().id == 1L)
    }

    /** Beaucoup d'etapes : plus de bouton epingle, la ligne fantome se rejoint en faisant defiler la liste. */
    @Test fun `avec beaucoup d'etapes, la ligne fantome se rejoint en defilant`() {
        val state = planificateurOuvert().apply { repeat(14) { addStep() } }
        affiche(state)
        compose.waitForIdle()
        assertFalse(existe("planner_add_step_pinned"))
        compose.onNodeWithTag("planner_add_step").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals("elle ajoute une etape", 17, state.steps.size)
    }

    /** Un itineraire calcule, qui monte : de quoi colorier par pente et montrer un profil. */
    private fun calcule(): RoutePlannerState = planificateurOuvert().apply {
        val pts = List(50) { TrackPoint(5.72 + it * 0.001, 45.18, 200.0 + it * 5, null) }
        publish(RouteState.Done(4000.0, 1200.0, TrackMath.compute(pts)))
    }

    private fun existe(tag: String) =
        compose.onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    /**
     * Profil replie, le "i" de la legende des pentes se tient au bout de "Ajouter une etape", et la
     * legende se deplie SOUS cette ligne ; profil deplie, il passe sur la ligne du profil.
     */
    @Test fun `le i de la legende suit le profil, de la ligne d'ajout a celle du profil`() {
        val state = calcule()
        affiche(state, SettingsEntity(routeSlopeLine = true))
        assertTrue(existe("planner_slope_legend_info"))
        assertTrue("pas de i sur la ligne du profil replie", !existe("slope_legend_info"))
        assertTrue(!existe("planner_slope_legend"))
        compose.onNodeWithTag("planner_slope_legend_info").performClick()
        compose.waitForIdle()
        val ajout = compose.onNodeWithText(ctx.getString(R.string.planner_add_step)).fetchSemanticsNode().positionInRoot.y
        val legende = compose.onNodeWithTag("planner_slope_legend").fetchSemanticsNode().positionInRoot.y
        assertTrue("la legende sous la ligne d'ajout", legende > ajout)

        compose.onNodeWithTag("planner_tab_profile").performClick()
        compose.waitForIdle()
        assertTrue(existe("slope_legend_info"))
        assertTrue("plus de i sur la ligne d'ajout", !existe("planner_slope_legend_info"))
    }

    @Test fun `sans coloration par pente, pas de legende`() {
        affiche(calcule(), SettingsEntity(routeSlopeLine = false))
        assertTrue(!existe("planner_slope_legend_info"))
        compose.onNodeWithTag("planner_tab_profile").performClick()
        compose.waitForIdle()
        assertTrue(!existe("slope_legend_info"))
    }

    /** Un parcours calcule par BRouter, avec les attributs de ses voies. */
    private fun calculeAvecVoies(): RoutePlannerState = planificateurOuvert().apply {
        val pts = List(50) { TrackPoint(5.72 + it * 0.001, 45.18, 200.0 + it * 5, null) }
        publish(RouteState.Done(4000.0, 1200.0, TrackMath.compute(pts), segments = listOf(
            com.tunturo.app.domain.model.WaySegment(3000.0, "highway=tertiary surface=asphalt"),
            com.tunturo.app.domain.model.WaySegment(1000.0, "highway=track surface=gravel"),
        )))
    }

    /**
     * La zone "Details", repliee sous le profil : l'ouvrir montre les deux rubriques, avec la part de
     * chaque categorie ; toucher une rubrique ouvre son VIEWER, la plus longue categorie en evidence.
     *
     * L'ecran de Robolectric est petit : la bande y est pleine avant meme les details, exactement le cas
     * ou ils recevaient une hauteur nulle - et ou `performScrollTo` bouclait sans fin sur une fenetre vide.
     */
    @Test fun `les details s'ouvrent, et une rubrique ouvre son viewer`() {
        val state = calculeAvecVoies()
        affiche(state)
        assertTrue(!existe("planner_details_surfaces"))
        compose.onNodeWithTag("planner_details_toggle").performClick()
        compose.waitForIdle()
        compose.onNodeWithText(ctx.getString(R.string.planner_details_surfaces)).assertExists()
        compose.onNodeWithText(ctx.getString(R.string.planner_details_ways)).assertExists()
        compose.onNodeWithTag("planner_details_surfaces")
            .assert(androidx.compose.ui.test.hasText(ctx.getString(R.string.surface_asphalt)))
            .assert(androidx.compose.ui.test.hasText("75 %"))
        // La bande pleine ne doit pas laisser aux details une hauteur nulle : ils y etaient, mais invisibles.
        val rubrique = compose.onNodeWithTag("planner_details_ways").performScrollTo().fetchSemanticsNode()
        assertTrue("rubrique visible, et non ecrasee", rubrique.boundsInRoot.height > 0f)
        compose.onNodeWithTag("planner_details_ways").performClick()
        compose.waitForIdle()
        assertEquals(PlannerViewer.WAYS, state.viewer)
        assertEquals(com.tunturo.app.domain.model.WayKind.ROAD, state.highlight)
    }

    /** Un parcours sans attributs de voies (Valhalla) le dit, au lieu d'afficher un trajet "inconnu". */
    @Test fun `sans attributs de voies, les details le disent`() {
        affiche(calcule())
        compose.onNodeWithTag("planner_details_toggle").performClick()
        compose.waitForIdle()
        compose.onNodeWithText(ctx.getString(R.string.planner_details_unavailable)).assertExists()
        assertTrue(!existe("planner_details_surfaces"))
    }

    /** Un calcul fait sur le telephone ne porte plus de pastille sur la ligne du profil. */
    @Test fun `un calcul hors ligne ne le dit pas sur la ligne du profil`() {
        val state = planificateurOuvert().apply {
            val pts = List(50) { TrackPoint(5.72 + it * 0.001, 45.18, 200.0 + it * 5, null) }
            publish(RouteState.Done(4000.0, 1200.0, TrackMath.compute(pts), offline = true))
        }
        affiche(state)
        fun shown(res: Int) = compose.onAllNodesWithText(ctx.getString(res)).fetchSemanticsNodes().isNotEmpty()
        assertTrue("les segments Profil | Details", shown(R.string.planner_tab_profile) && shown(R.string.planner_tab_details))
        assertTrue(compose.onAllNodesWithText("hors ligne", substring = true, ignoreCase = true)
            .fetchSemanticsNodes().isEmpty())
    }

    /** Le panneau VIEWER : sa fleche rend la bande, et son menu passe d'un VIEWER a l'autre. */
    @Test fun `le panneau viewer change d'affichage et rend la bande`() {
        val state = calculeAvecVoies().apply {
            openViewer(PlannerViewer.SURFACES, com.tunturo.app.domain.model.SurfaceKind.ASPHALT)
        }
        compose.setContent {
            MaterialTheme { Surface(Modifier.fillMaxSize()) {
                PlannerViewerPanel(state, imperial = false, settings = SettingsEntity(), lastLabelInsetPx = 0f)
            } }
        }
        compose.onNodeWithTag("planner_viewer_bar").assertExists()
        compose.onNodeWithText(ctx.getString(R.string.planner_details_surfaces)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(ctx.getString(R.string.planner_viewer_elevation)).performClick()
        compose.waitForIdle()
        assertEquals(PlannerViewer.PROFILE, state.viewer)
        assertTrue(existe("planner_viewer_profile"))
        compose.onNodeWithTag("planner_viewer_back").performClick()
        compose.waitForIdle()
        assertEquals(null, state.viewer)
    }

    /**
     * La poignee d'une etape la range des que le doigt glisse, SANS appui long : le geste qui exigeait de
     * rester appuye avant de bouger passait pour un defaut (la poignee ne sert qu'a ranger).
     */
    @Test fun `glisser la poignee d'une etape la deplace sans appui long`() {
        val state = RoutePlannerState().apply { openPlanner() }
        state.setStart(GeocodePlace("Revel", 1.99, 43.46))
        state.setEnd(GeocodePlace("Malegoude", 1.5, 43.2))
        state.addWaypoint(GeocodePlace("Soreze", 2.07, 43.45))
        affiche(state)
        fun names() = state.steps.map { (it.target as StepTarget.Place).place.lines.first() }
        val before = names()
        assertEquals(3, before.size)
        val handle = ctx.getString(R.string.planner_drag_step)
        // Un balayage vif vers le bas depuis la premiere poignee : bien plus qu'une ligne, rien d'appuye avant.
        compose.onAllNodesWithContentDescription(handle)[0].performTouchInput {
            swipeDown(startY = center.y, endY = center.y + 600f, durationMillis = 200)
        }
        compose.waitForIdle()
        assertEquals("la premiere etape a quitte sa place", false, names() == before)
        assertEquals(before.first(), names().last())
    }

    /**
     * Profil ou details ouverts, ils se retirent des qu'un champ prend le focus. Ce retrait changeait la mise
     * en page de la bande et detruisait le champ touche : il perdait le focus, plus rien ne se saisissait.
     */
    private fun assertFieldKeepsFocus(state: RoutePlannerState, label: String) {
        affiche(state)
        compose.onNodeWithText(label).performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals("le champ garde le focus", state.steps.last().id, state.editingId)
        compose.onNode(hasSetTextAction() and androidx.compose.ui.test.isFocused()).assertExists()
    }

    @Test fun `profil ouvert puis trajet reinitialise, un champ se saisit`() {
        val state = calcule().apply { toggleProfile(); reset() }
        assertFieldKeepsFocus(state, ctx.getString(R.string.planner_end))
        compose.onNodeWithText(ctx.getString(R.string.planner_pick_on_map)).assertIsDisplayed()
    }

    @Test fun `profil ouvert, une etape remplie se saisit`() =
        assertFieldKeepsFocus(calcule().apply { setEnd(grenoble); toggleProfile() }, grenoble.label)

    @Config(qualifiers = "fr-w360dp-h760dp")
    @Test fun `details ouverts, une etape remplie se saisit`() =
        assertFieldKeepsFocus(calculeAvecVoies().apply { setEnd(grenoble); toggleDetails() }, grenoble.label)

    /** Le parcours arrive pendant qu'on saisit une etape : le champ garde la main. */
    @Test fun `un calcul qui aboutit ne coupe pas la saisie`() {
        val state = planificateurOuvert().apply { toggleProfile() }
        assertFieldKeepsFocus(state, ctx.getString(R.string.planner_end))
        val pts = List(50) { TrackPoint(5.72 + it * 0.001, 45.18, 200.0 + it * 5, null) }
        compose.runOnIdle { state.publish(RouteState.Done(4000.0, 1200.0, TrackMath.compute(pts))) }
        compose.waitForIdle()
        assertEquals(state.steps.last().id, state.editingId)
    }

    /** Les details ne tiennent pas : les totaux sortent ENTIEREMENT de la vue, les segments restent. */
    @Test fun `ouvrir de longs details sort les totaux de la vue, jamais a moitie`() {
        val surfaces = listOf("asphalt", "gravel", "fine_gravel", "compacted", "sand", "paving_stones", "concrete", "ground", "grass")
        val state = planificateurOuvert().apply {
            val pts = List(50) { TrackPoint(5.72 + it * 0.001, 45.18, 200.0 + it * 5, null) }
            publish(RouteState.Done(9000.0, 1200.0, TrackMath.compute(pts),
                segments = surfaces.map { com.tunturo.app.domain.model.WaySegment(1000.0, "highway=track surface=$it") }))
        }
        affiche(state)
        compose.onNodeWithTag("planner_details_toggle").performClick()
        compose.waitForIdle()
        assertEquals("totaux hors de vue", 0f,
            compose.onNodeWithTag("planner_totals").fetchSemanticsNode().boundsInRoot.height, 1f)
        val tab = compose.onNodeWithTag("planner_details_toggle").fetchSemanticsNode()
        assertEquals("segments entiers", tab.size.height.toFloat(), tab.boundsInRoot.height, 1f)
        // Refermer les details rend les totaux.
        compose.onNodeWithTag("planner_details_toggle").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("planner_totals").assertIsDisplayed()
    }

    /** Comme le tableau de bord : un geste fin descend d'un cran, un geste vif descend tout le panneau. */
    @Config(qualifiers = "fr-w360dp-h760dp")
    @Test fun `un geste fin descend d'un cran, un geste vif range la bande`() {
        val state = calcule()
        affiche(state)
        compose.waitForIdle()
        val title = compose.onNodeWithText(ctx.getString(R.string.planner_title))
        val before = title.getUnclippedBoundsInRoot().top
        title.performTouchInput { swipeDown(startY = center.y, endY = center.y + 110f, durationMillis = 800) }
        compose.waitForIdle()
        assertFalse("la bande reste la", state.collapsed)
        assertTrue("descendue d'un cran", title.getUnclippedBoundsInRoot().top > before)
        compose.onNodeWithTag("planner_details_toggle").assertIsDisplayed()
        title.performTouchInput { swipeDown(startY = center.y, endY = center.y + 70f, durationMillis = 80) }
        compose.waitForIdle()
        assertTrue(state.collapsed)
    }

    /** Une liste qui n'a rien a defiler tire la bande, comme le reste du panneau. */
    @Config(qualifiers = "fr-w360dp-h760dp")
    @Test fun `la bande se tire aussi depuis les etapes`() {
        val state = calcule()
        affiche(state)
        compose.waitForIdle()
        fun titleTop() = compose.onNodeWithText(ctx.getString(R.string.planner_title)).getUnclippedBoundsInRoot().top
        val before = titleTop()
        compose.onNodeWithTag("planner_add_step").performTouchInput {
            swipeDown(startY = center.y, endY = center.y + 110f, durationMillis = 600)
        }
        compose.waitForIdle()
        assertTrue("la bande a suivi le doigt", titleTop() > before)
        assertFalse(state.collapsed)
    }

    /** Saisir une etape deplie la bande, au-dessus du clavier ; elle revient ensuite a son cran. */
    @Config(qualifiers = "fr-w360dp-h760dp")
    @Test fun `la bande se deplie le temps d'une saisie`() {
        // Six etapes : la bande s'ouvre sur le cran de la troisieme, sous sa pleine hauteur.
        val state = calcule().apply { repeat(4) { addStep() }; consumeReveal(revealRequest!!) }
        affiche(state)
        compose.waitForIdle()
        fun titleTop() = compose.onNodeWithText(ctx.getString(R.string.planner_title)).getUnclippedBoundsInRoot().top
        val resting = titleTop()
        compose.onNodeWithText(ctx.getString(R.string.planner_start)).performClick()
        compose.waitForIdle()
        assertTrue("depliee", titleTop() < resting)
        compose.onNodeWithText(ctx.getString(R.string.planner_title)).performClick()
        compose.waitForIdle()
        assertEquals("revenue a sa place", resting.value, titleTop().value, 1f)
    }

    /** Le parcours arrive : la bande se cale sur un cran, les etapes ne restent pas coupees par le bord. */
    private fun assertWholeOnceComputed(profileOpen: Boolean, tag: String) {
        val state = planificateurOuvert().apply { if (profileOpen) toggleProfile() }
        affiche(state)
        compose.waitForIdle()
        val pts = List(50) { TrackPoint(5.72 + it * 0.001, 45.18, 200.0 + it * 5, null) }
        compose.runOnIdle { state.publish(RouteState.Done(4000.0, 1200.0, TrackMath.compute(pts))) }
        compose.waitForIdle()
        val shown = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot()
        assertTrue("$tag entier : $shown", shown.bottom <= 760.dp)
    }

    @Config(qualifiers = "fr-w360dp-h760dp")
    @Test fun `le parcours calcule, les etapes se voient entieres`() = assertWholeOnceComputed(false, "planner_add_step")

    @Config(qualifiers = "fr-w360dp-h760dp")
    @Test fun `le parcours calcule, le profil ouvert se voit entier`() = assertWholeOnceComputed(true, "planner_profile")

    /** Le cran le plus bas : les totaux entiers, les segments Profil | Details juste sous le bord. */
    @Config(qualifiers = "fr-w360dp-h760dp")
    @Test fun `le cran le plus bas montre les totaux sans les segments`() {
        val state = calcule()
        affiche(state)
        compose.waitForIdle()
        val title = compose.onNodeWithText(ctx.getString(R.string.planner_title))
        // Jusqu'a l'apercu, puis un cran de plus.
        title.performTouchInput { swipeDown(startY = center.y, endY = center.y + 110f, durationMillis = 800) }
        compose.waitForIdle()
        compose.onNodeWithTag("planner_details_toggle").assertIsDisplayed()
        title.performTouchInput { swipeDown(startY = center.y, endY = center.y + 45f, durationMillis = 1000) }
        compose.waitForIdle()
        assertFalse("la bande reste la", state.collapsed)
        assertTrue("totaux entiers", compose.onNodeWithTag("planner_totals").getUnclippedBoundsInRoot().bottom <= 760.dp)
        assertTrue("segments sous le bord", compose.onNodeWithTag("planner_details_toggle").getUnclippedBoundsInRoot().top >= 759.dp)
    }
}
