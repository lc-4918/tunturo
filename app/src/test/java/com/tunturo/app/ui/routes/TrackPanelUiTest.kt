package com.tunturo.app.ui.routes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import androidx.test.core.app.ApplicationProvider
import com.tunturo.app.R
import com.tunturo.app.data.db.SettingsEntity
import com.tunturo.app.domain.geo.TrackMath
import com.tunturo.app.domain.model.ComputedTrack
import com.tunturo.app.domain.model.LayerWays
import com.tunturo.app.domain.model.Sample
import com.tunturo.app.domain.model.WaySegment
import com.tunturo.app.ui.planner.PlannerViewer
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Le panneau du profil d'une trace touchee sur la carte, avec ses VIEWER des surfaces et des types de voies.
 *
 * Le panneau ne connait pas le ViewModel : il recoit ce qu'il montre et rend les gestes. L'etat est tenu ici
 * comme le ViewModel le tiendrait (cf. TrackPanelView).
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr")
class TrackPanelUiTest {

    @get:Rule val compose = createComposeRule()

    private val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()

    private val profil = List(11) { i ->
        Sample(x = i * 100.0, z = 200.0 + i * 10, slope = 0.1, t = null, lon = 2.0 + i * 0.001, lat = 43.0)
    }.let { ComputedTrack(it, TrackMath.statsOf(it), hasZ = true, hasTime = false) }

    private val voies = LayerWays(listOf(listOf(
        WaySegment(750.0, "highway=track surface=gravel"),
        WaySegment(250.0, "highway=tertiary surface=asphalt"),
    )))

    private var vue by mutableStateOf(TrackPanelView.Initial)
    private var chargement by mutableStateOf<WaysLoad?>(null)
    private val demandes = mutableListOf<PlannerViewer>()
    private var relances = 0
    private var fermetures = 0
    private var coucheActive by mutableStateOf<Long?>(1)
    private var enChargement by mutableStateOf(false)
    private var calcul by mutableStateOf<ComputedTrack?>(null)
    private var hauteurRendue = -1
    private var hautCouvert: Int? = -1

    /** Un profil plus vallonne que [profil] : son graphique est plus haut. */
    private val profilHaut = List(11) { i ->
        Sample(x = i * 100.0, z = 200.0 + (i % 2) * 900.0, slope = 0.1, t = null, lon = 2.0 + i * 0.001, lat = 43.0)
    }.let { ComputedTrack(it, TrackMath.statsOf(it), hasZ = true, hasTime = false) }

    private fun affiche() = compose.setContent {
        MaterialTheme {
            Box(Modifier.fillMaxSize()) {
                TrackProfileLayer(
                    activeLayerId = coucheActive, computed = calcul ?: profil.takeIf { !enChargement },
                    lastComputed = calcul ?: profil, loading = enChargement, zoom = null,
                    cursor = 450.0, title = "Soreze - Arfons", lineColor = Color.Blue,
                    settings = SettingsEntity(), imperial = false, onHeightChange = { hauteurRendue = it }, onExpandZoom = {},
                    slopeColored = false, onScrub = {}, onZoom = { _, _ -> }, onDoubleTapZoom = {},
                    panel = vue, ways = chargement, trackIndex = 0,
                    onViewer = { v ->
                        demandes += v
                        vue = vue.showing(v, (chargement as? WaysLoad.Done)?.ways?.let { lineWays(it, 0) }.orEmpty())
                    },
                    onSelect = { vue = vue.selecting(it) },
                    onRetryWays = { relances++ },
                    onCollapse = { fermetures++ },
                    onRightCoverTop = { hautCouvert = it },
                )
            }
        }
    }

    private fun existe(texte: String) =
        compose.onAllNodesWithText(texte, substring = true, ignoreCase = true).fetchSemanticsNodes().isNotEmpty()

    @Test fun `le choix du viewer est a droite du titre et propose les trois`() {
        affiche()
        compose.onNodeWithText("Soreze - Arfons").assertExists()
        val titre = compose.onNodeWithText("Soreze - Arfons").fetchSemanticsNode().boundsInRoot
        val choix = compose.onNodeWithTag("track_viewer_select").fetchSemanticsNode().boundsInRoot
        assertEquals(true, choix.left >= titre.right)
        compose.onNodeWithTag("track_viewer_select").performClick()
        compose.waitForIdle()
        compose.onNodeWithText(ctx.getString(R.string.planner_details_surfaces)).assertExists()
        compose.onNodeWithText(ctx.getString(R.string.planner_details_ways)).assertExists()
    }

    /**
     * Les infos du point courant ne flottent plus au-dessus du panneau : elles sont dans la pastille,
     * dessinee sur le graphique (cf. ProfileStyle). Les surfaces remplacent toujours le profil.
     */
    @Test fun `plus d'infos du point au-dessus du panneau, et les surfaces remplacent le profil`() {
        chargement = WaysLoad.Done(voies)
        affiche()
        val pente = ctx.getString(R.string.chip_slope)
        assertEquals("pas de bloc du point au-dessus du panneau", false, existe(pente))
        compose.onNodeWithTag("track_viewer_select").performClick()
        compose.onNodeWithText(ctx.getString(R.string.planner_details_surfaces)).performClick()
        compose.waitForIdle()
        assertEquals(listOf(PlannerViewer.SURFACES), demandes)
        compose.onNodeWithTag("planner_viewer_bar").assertExists()
        compose.onNodeWithText(ctx.getString(R.string.surface_gravel)).assertExists()
        // Retour sur le profil : toujours pas de bloc.
        compose.onNodeWithTag("track_viewer_select").performClick()
        compose.onNodeWithText(ctx.getString(R.string.planner_viewer_elevation)).performClick()
        compose.waitForIdle()
        assertEquals(false, existe(pente))
    }

    @Test fun `pendant la recherche des voies, le panneau le dit`() {
        vue = TrackPanelView(PlannerViewer.WAYS)
        chargement = WaysLoad.Analyzing
        affiche()
        compose.onNodeWithText(ctx.getString(R.string.stats_ways_analyzing)).assertExists()
    }

    @Test fun `un service injoignable se redemande depuis le panneau`() {
        vue = TrackPanelView(PlannerViewer.SURFACES)
        chargement = WaysLoad.Unreachable
        affiche()
        compose.onNodeWithText(ctx.getString(R.string.stats_ways_unreachable)).assertExists()
        compose.onNodeWithTag("track_panel_retry").performClick()
        assertEquals(1, relances)
    }

    // ---------- Crans ----------

    private val titre get() = compose.onNodeWithText("Soreze - Arfons")
    private fun haut(tag: String) = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot().top
    private fun bas(tag: String) = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot().bottom
    private fun choixVisible() =
        compose.onAllNodesWithTag("track_viewer_select").fetchSemanticsNodes().isNotEmpty()

    /** Un geste fin, lent et court : le panneau descend d'un cran (cf. SheetStepDistance). */
    private fun crantVersLeBas() {
        titre.performTouchInput { swipeDown(startY = center.y, endY = center.y + 60f, durationMillis = 800) }
        compose.waitForIdle()
    }

    /** Ouvert, le panneau est deplie : le choix de la vue est a droite du titre, le graphique entier. */
    @Config(qualifiers = "fr-w360dp-h760dp")
    @Test fun `ouvert, le panneau est deplie avec le choix de la vue`() {
        affiche()
        compose.waitForIdle()
        assertTrue(choixVisible())
        assertTrue("graphique entier", bas("track_panel_chart_box") <= 760.dp)
    }

    /**
     * Le profil se pose sous ses statistiques, puis sous son titre ; un geste vif sous le titre le ferme.
     * Abaisse, il n'a plus le choix de la vue, et la ligne du titre garde sa hauteur.
     */
    @Config(qualifiers = "fr-w360dp-h760dp")
    @Test fun `le profil a un cran sous les statistiques et un sous le titre`() {
        affiche()
        compose.waitForIdle()
        val ecart = haut(PROFILE_TITLE_INFOS_TAG) - titre.getUnclippedBoundsInRoot().top
        crantVersLeBas()
        assertEquals(0, fermetures)
        assertTrue("statistiques entieres", bas(PROFILE_TITLE_INFOS_TAG) <= 760.dp)
        assertTrue("graphique sous le bord", haut("track_panel_chart_box") >= 759.dp)
        assertEquals("plus de choix de la vue", false, choixVisible())
        assertEquals("la ligne du titre garde sa hauteur", ecart.value,
            (haut(PROFILE_TITLE_INFOS_TAG) - titre.getUnclippedBoundsInRoot().top).value, 1f)
        crantVersLeBas()
        assertEquals(0, fermetures)
        assertTrue("titre entier", titre.getUnclippedBoundsInRoot().bottom <= 760.dp)
        assertTrue("statistiques sous le bord", haut(PROFILE_TITLE_INFOS_TAG) >= 759.dp)
        titre.performTouchInput { swipeDown(startY = center.y, endY = center.y + 70f, durationMillis = 80) }
        compose.waitForIdle()
        assertEquals(1, fermetures)
    }

    /** Remonte a sa hauteur pleine, le panneau retrouve le choix de la vue. */
    @Config(qualifiers = "fr-w360dp-h760dp")
    @Test fun `remonte en entier, le choix de la vue revient`() {
        affiche()
        compose.waitForIdle()
        crantVersLeBas()
        assertEquals(false, choixVisible())
        titre.performTouchInput { swipeUp(startY = center.y, endY = center.y - 300f, durationMillis = 800) }
        compose.waitForIdle()
        assertTrue(choixVisible())
    }

    /** Les surfaces et les voies se posent sous le choix de la categorie, la barre des parts sous le bord. */
    @Config(qualifiers = "fr-w360dp-h760dp")
    @Test fun `les surfaces ont un cran sous le choix de la categorie`() {
        vue = TrackPanelView(PlannerViewer.SURFACES)
        chargement = WaysLoad.Done(voies)
        affiche()
        compose.waitForIdle()
        crantVersLeBas()
        assertEquals(0, fermetures)
        assertTrue("choix de la categorie entier", bas("planner_viewer_kind") <= 760.dp)
        assertTrue("barre sous le bord", haut("planner_viewer_bar") >= 759.dp)
        crantVersLeBas()
        assertTrue("titre entier", titre.getUnclippedBoundsInRoot().bottom <= 760.dp)
        assertTrue("categorie sous le bord", haut("planner_viewer_kind") >= 759.dp)
    }

    /** Une autre trace, chargee puis montree : [nouveau] remplace le profil. */
    private fun autreTrace(nouveau: ComputedTrack) {
        compose.runOnIdle { coucheActive = 2; enChargement = true; calcul = null; vue = TrackPanelView.Initial }
        compose.waitForIdle()
        compose.runOnIdle { calcul = nouveau; enChargement = false }
        compose.waitForIdle()
    }

    /** Une grosse trace finit de se calculer pendant l'ouverture : le panneau finit deplie. */
    @Config(qualifiers = "fr-w360dp-h760dp")
    @Test fun `un profil qui arrive apres l'ouverture deplie le panneau`() {
        enChargement = true
        affiche()
        compose.waitForIdle()
        compose.runOnIdle { calcul = profilHaut; enChargement = false }
        compose.waitForIdle()
        assertTrue("graphique entier", bas("track_panel_chart_box") <= 760.dp)
        assertTrue("choix de la vue", choixVisible())
    }

    /** Au cran des statistiques, une autre trace s'ouvre au cran des statistiques, a sa hauteur. */
    @Config(qualifiers = "fr-w360dp-h760dp")
    @Test fun `une autre trace s'ouvre sur le cran des statistiques`() {
        affiche()
        compose.waitForIdle()
        crantVersLeBas()
        autreTrace(profilHaut)
        assertTrue("statistiques entieres", bas(PROFILE_TITLE_INFOS_TAG) <= 760.dp)
        assertTrue("graphique sous le bord", haut("track_panel_chart_box") >= 759.dp)
        assertEquals(false, choixVisible())
    }

    /** Au cran du titre, une autre trace s'ouvre au cran du titre. */
    @Config(qualifiers = "fr-w360dp-h760dp")
    @Test fun `une autre trace s'ouvre sur le cran du titre`() {
        affiche()
        compose.waitForIdle()
        crantVersLeBas()
        crantVersLeBas()
        autreTrace(profilHaut)
        assertEquals(0, fermetures)
        assertTrue("titre entier", titre.getUnclippedBoundsInRoot().bottom <= 760.dp)
        assertTrue("statistiques sous le bord", haut(PROFILE_TITLE_INFOS_TAG) >= 759.dp)
        assertEquals(false, choixVisible())
    }

    /** Deplie, une autre trace s'ouvre depliee, plus haute si son profil l'est. */
    @Config(qualifiers = "fr-w360dp-h760dp")
    @Test fun `deplie, une autre trace s'ouvre depliee`() {
        affiche()
        compose.waitForIdle()
        val avant = titre.getUnclippedBoundsInRoot().top
        autreTrace(profilHaut)
        assertTrue("graphique entier", bas("track_panel_chart_box") <= 760.dp)
        assertTrue("plus haut", titre.getUnclippedBoundsInRoot().top < avant)
        assertTrue(choixVisible())
    }

    /** La trace deselectionnee : le panneau se replie, et rend sa place a la carte. */
    @Config(qualifiers = "fr-w360dp-h760dp")
    @Test fun `deselectionnee, la trace ferme son panneau`() {
        affiche()
        compose.waitForIdle()
        compose.runOnIdle { coucheActive = null }
        compose.waitForIdle()
        assertTrue(compose.onAllNodesWithText("Soreze - Arfons").fetchSemanticsNodes().isEmpty())
        assertEquals(0, hauteurRendue)
        assertEquals(null, hautCouvert)
        assertEquals(0, fermetures)
    }
}
