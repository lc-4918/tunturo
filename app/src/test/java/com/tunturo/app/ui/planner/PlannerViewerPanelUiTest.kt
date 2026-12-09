package com.tunturo.app.ui.planner

import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import com.tunturo.app.data.db.SettingsEntity
import com.tunturo.app.domain.geo.TrackMath
import com.tunturo.app.domain.model.TrackPoint
import com.tunturo.app.domain.model.WaySegment
import com.tunturo.app.geocode.GeocodePlace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Les VIEWER du calcul d'itineraire sont le panneau du profil d'une trace : sur toute la largeur, le
 * parcours en titre, le choix du VIEWER, et le point courant pose AU-DESSUS du panneau.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr")
class PlannerViewerPanelUiTest {
    @get:Rule val compose = createComposeRule()

    private fun computed(): RoutePlannerState = RoutePlannerState().apply {
        openPlanner()
        setStart(GeocodePlace("Grenoble, Isere", 5.72, 45.18))
        setEnd(GeocodePlace("Vizille, Isere", 5.77, 45.08))
        val points = List(50) { TrackPoint(5.72 + it * 0.001, 45.18, 200.0 + it * 5, null) }
        publish(RouteState.Done(4000.0, 1200.0, TrackMath.compute(points), segments = listOf(
            WaySegment(3000.0, "highway=tertiary surface=asphalt"),
            WaySegment(1000.0, "highway=track surface=gravel"),
        )))
        openViewer(PlannerViewer.PROFILE, null)
    }

    private fun show(state: RoutePlannerState) {
        compose.setContent {
            MaterialTheme { Surface(Modifier.fillMaxSize()) {
                PlannerViewerPanel(state, imperial = false, settings = SettingsEntity(), lastLabelInsetPx = 0f)
            } }
        }
        compose.waitForIdle()
    }

    @Test fun `le panneau prend toute la largeur et porte le parcours en titre`() {
        show(computed())
        val panel = compose.onNodeWithTag("planner_viewer").fetchSemanticsNode().boundsInRoot
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        assertEquals("toute la largeur, comme le profil d'une trace", root.width, panel.width, 1f)
        assertTrue(compose.onAllNodesWithText("Grenoble - Vizille").fetchSemanticsNodes().isNotEmpty())
        compose.onNodeWithTag("track_viewer_select").fetchSemanticsNode()
    }

    /**
     * Le point courant ne flotte plus au-dessus du panneau : ses infos sont dans la pastille, dessinee sur
     * le graphique (cf. ProfileStyle), comme sur le profil d'une trace et ceux du tableau de bord.
     */
    @Test fun `le point courant ne flotte plus au-dessus du panneau`() {
        val state = computed()
        show(state)
        state.tapProfile(1000.0)
        compose.waitForIdle()
        val titleTop = compose.onAllNodesWithText("Grenoble - Vizille").fetchSemanticsNodes().single().boundsInRoot.top
        val above = compose.onAllNodesWithText("~", substring = true).fetchSemanticsNodes()
            .filter { it.boundsInRoot.bottom <= titleTop }
        assertTrue("rien du point au-dessus du titre du panneau", above.isEmpty())
    }

    @Test fun `seul le profil porte les statistiques generales du parcours`() {
        val state = computed()
        show(state)
        compose.onNodeWithTag(com.tunturo.app.ui.routes.PROFILE_TITLE_INFOS_TAG).fetchSemanticsNode()
        for (viewer in listOf(PlannerViewer.SURFACES, PlannerViewer.WAYS)) {
            state.openViewer(viewer, null)
            compose.waitForIdle()
            assertTrue("pas de statistiques sur $viewer",
                compose.onAllNodesWithTag(com.tunturo.app.ui.routes.PROFILE_TITLE_INFOS_TAG).fetchSemanticsNodes().isEmpty())
        }
    }

    /**
     * Comme le panneau du profil d'une trace : abaisse d'un cran, il perd le choix de la vue mais garde sa
     * fleche de retour ; un geste vif sous le titre rend la bande.
     */
    @Config(qualifiers = "fr-w360dp-h760dp")
    @Test fun `abaisse, le panneau garde sa fleche, et un geste vif rend la bande`() {
        val state = computed()
        show(state)
        compose.onNodeWithTag("planner_viewer_back").assertIsDisplayed()
        val titleNode = compose.onNodeWithTag(com.tunturo.app.ui.routes.PROFILE_TITLE_INFOS_TAG)
        titleNode.performTouchInput { swipeDown(startY = center.y, endY = center.y + 60f, durationMillis = 800) }
        compose.waitForIdle()
        assertTrue("toujours ouvert", state.viewer != null)
        assertTrue("plus de choix de la vue",
            compose.onAllNodesWithTag("track_viewer_select").fetchSemanticsNodes().isEmpty())
        compose.onNodeWithTag("planner_viewer_back").assertIsDisplayed()
        // Gestes vifs jusqu'a la fermeture : le premier peut ne descendre qu'au cran du titre.
        repeat(3) {
            if (compose.onAllNodesWithTag("planner_viewer_back").fetchSemanticsNodes().isEmpty()) return@repeat
            compose.onNodeWithTag("planner_viewer_back").performTouchInput {
                swipeDown(startY = center.y, endY = center.y + 70f, durationMillis = 80)
            }
            compose.waitForIdle()
        }
        assertEquals("la bande est rendue", null, state.viewer)
    }
}
