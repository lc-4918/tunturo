package com.tunturo.app.ui.alert

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.doubleClick
import androidx.test.core.app.ApplicationProvider
import com.tunturo.app.R
import com.tunturo.app.domain.geo.Format
import com.tunturo.app.domain.geo.Trip
import com.tunturo.app.ui.components.SheetAnimationMs
import com.tunturo.app.domain.model.Sample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Le tableau de bord, cote ecran : les champs qui s'affichent, la cloche qui n'apparait que sur une trace,
 * et la remise a zero qui demande confirmation.
 */
@RunWith(RobolectricTestRunner::class)
// Un ecran de telephone : le panneau ne monte qu'a 70 % de sa hauteur, et l'ecran par defaut de
// Robolectric, petit, couperait le suivi.
@Config(qualifiers = "fr-w411dp-h891dp")
class DashboardUiTest {

    @get:Rule val compose = createComposeRule()

    private val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()

    private val trip = Trip(distanceM = 12_345.0, ascentM = 640.0, descentM = 210.0, movingMs = 108 * 60_000L)

    private val progress = FollowProgress(null, 0.0, 3_200.0, 0.0, 0.0, 180.0, 90.0, 0L, null)

    private fun tableau(
        progress: FollowProgress? = null,
        trackName: String? = null,
        armed: Boolean = false,
        hidden: Set<DashboardField> = emptySet(),
        onBell: () -> Unit = {},
        onReset: () -> Unit = {},
        onCollapse: () -> Unit = {},
        onClose: () -> Unit = {},
        onClosing: (Boolean) -> Unit = {},
        onReverse: () -> Unit = {},
        tripProfile: List<Sample> = emptyList(),
        trackSamples: List<Sample> = emptyList(),
        tripShown: Trip = trip,
        direction: Int = 1,
        onTrackCursor: (Double?) -> Unit = {},
    ) = compose.setContent {
        Dashboard(
            trip = tripShown, speedMps = 2.5f, progress = progress, trackName = trackName, armed = armed,
            alerting = false, hidden = hidden, imperial = false,
            onBell = onBell, onReset = onReset, onCollapse = onCollapse, onClose = onClose, onClosing = onClosing,
            tripProfile = tripProfile, trackSamples = trackSamples, trackPositionM = 1_000.0,
            onReverse = onReverse, direction = direction, onTrackCursor = onTrackCursor,
        )
    }

    private fun texte(res: Int) = ctx.getString(res)

    /** Un libelle de compteur, tel qu'il s'affiche : en petites capitales. */
    private fun libelle(res: Int) = texte(res).uppercase()

    @Test fun `hors trace, les compteurs de la sortie s'affichent`() {
        tableau()
        compose.onNodeWithText(Format.speedFixed(2.5)).assertIsDisplayed()
        compose.onNodeWithText("1:48").assertIsDisplayed()
        compose.onNodeWithText("640 m").assertIsDisplayed()
        compose.onNodeWithText("210 m").assertIsDisplayed()
        compose.onNodeWithText(libelle(R.string.dash_remaining)).assertDoesNotExist()
    }

    /** Hors trace, pas de cloche : il n'y a rien dont s'ecarter. */
    @Test fun `hors trace, ni nom ni cloche`() {
        tableau()
        compose.onNodeWithTag("dashboard_bell").assertDoesNotExist()
        compose.onNodeWithTag("dashboard_track").assertDoesNotExist()
    }

    @Test fun `sur une trace, le restant et la cloche s'ajoutent`() {
        tableau(progress = progress, trackName = "GR 9")
        compose.onNodeWithText("GR 9").assertIsDisplayed()
        compose.onNodeWithText(Format.shortDistance(3_200.0)).assertIsDisplayed()
        compose.onNodeWithText("180 m").assertIsDisplayed()
        compose.onNodeWithText("90 m").assertIsDisplayed()
        // 12,3 km en 1 h 48 de mouvement : les 3,2 km restants demandent un peu moins de 28 minutes.
        compose.onNodeWithText("0:27").assertIsDisplayed()
        compose.onNodeWithTag("dashboard_bell").assertIsDisplayed()
    }

    @Test fun `la cloche repond`() {
        var touchee = false
        tableau(progress = progress, trackName = "GR 9", onBell = { touchee = true })
        compose.onNodeWithTag("dashboard_bell").performClick()
        assertTrue(touchee)
    }

    @Test fun `un champ masque ne s'affiche pas`() {
        tableau(hidden = setOf(DashboardField.SPEED))
        compose.onNodeWithText(libelle(R.string.dash_speed)).assertDoesNotExist()
        compose.onNodeWithText(libelle(R.string.dash_distance)).assertIsDisplayed()
    }

    /** La remise a zero demande confirmation : une sortie effacee d'un doigt qui glisse ne se retrouve pas. */
    @Test fun `la remise a zero demande confirmation`() {
        var remis = 0
        tableau(onReset = { remis++ })
        compose.onNodeWithTag("dashboard_reset").performClick()
        assertEquals("rien avant la confirmation", 0, remis)
        compose.onNodeWithText(texte(R.string.action_cancel)).performClick()
        assertEquals(0, remis)
        compose.onNodeWithTag("dashboard_reset").performClick()
        // Le bouton porte le meme mot que la confirmation : c'est celle de la boite qu'on touche.
        compose.onNode(hasText(texte(R.string.dash_reset)) and hasAnyAncestor(isDialog())).performClick()
        assertEquals(1, remis)
    }

    /**
     * La poignee touchee range le panneau sans le fermer, une fois qu'il est descendu : il rend alors les
     * boutons du coin un a un, au lieu de disparaitre d'un coup.
     */
    @Test fun `la poignee touchee range le panneau sans le fermer, apres l'avoir fait descendre`() {
        var collapseCount = 0
        var closeCount = 0
        tableau(onCollapse = { collapseCount++ }, onClose = { closeCount++ })
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("dashboard_handle").performClick()
        compose.mainClock.advanceTimeBy(SheetAnimationMs / 2L)
        assertEquals("rien n'est range tant que le panneau descend", 0, collapseCount)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(1, collapseCount)
        assertEquals(0, closeCount)
    }

    /** Le bouton de la carte s'eteint des l'appui sur la croix, pas une fois le panneau parti. */
    @Test fun `closing is announced as soon as the cross is tapped`() {
        val announced = mutableListOf<Boolean>()
        var closeCount = 0
        tableau(onClose = { closeCount++ }, onClosing = { announced += it })
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("dashboard_close").performClick()
        compose.mainClock.advanceTimeBy(SheetAnimationMs / 2L)
        assertEquals(listOf(true), announced)
        assertEquals(0, closeCount)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(1, closeCount)
        assertEquals("the button must not light up again", listOf(true), announced)
    }

    /** Range, le tableau de bord reste ouvert : son bouton reste allume. */
    @Test fun `collapsing with the handle does not announce a closing`() {
        val announced = mutableListOf<Boolean>()
        tableau(onClosing = { announced += it })
        compose.onNodeWithTag("dashboard_handle").performClick()
        compose.waitForIdle()
        assertEquals(emptyList<Boolean>(), announced)
    }

    /** Lache sous son cran le plus bas, le panneau finit de descendre avant de se ranger, comme par la croix. */
    @Test fun `a dragged panel slides all the way down before collapsing`() {
        var collapseCount = 0
        tableau(onCollapse = { collapseCount++ })
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        // De quoi passer sous le cran le plus bas sans sortir le panneau de l'ecran.
        compose.onNodeWithTag("dashboard_handle").performTouchInput { swipeDown(startY = top, endY = top + 120f) }
        compose.mainClock.advanceTimeBy(SheetAnimationMs / 2L)
        assertEquals("still sliding down", 0, collapseCount)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(1, collapseCount)
    }

    /** Tiree vers le bas, la poignee range le panneau. */
    @Test fun `la poignee tiree vers le bas range le panneau`() {
        var collapseCount = 0
        var closeCount = 0
        tableau(onCollapse = { collapseCount++ }, onClose = { closeCount++ })
        compose.onNodeWithTag("dashboard_handle").performTouchInput { swipeDown(startY = top, endY = top + 300f) }
        compose.waitForIdle()
        assertEquals(1, collapseCount)
        assertEquals(0, closeCount)
    }

    /** Le panneau entier se tire : un glissement parti du titre, hors de la poignee, le range aussi. */
    @Test fun `un glissement vers le bas depuis le corps du panneau le range`() {
        var ranges = 0
        tableau(onCollapse = { ranges++ })
        compose.onNodeWithText(texte(R.string.dash_counter_title)).performTouchInput { swipeDown(startY = top, endY = top + 300f) }
        compose.waitForIdle()
        assertEquals(1, ranges)
    }

    /** Un glissement vers le haut n'est pas un geste de rangement. */
    @Test fun `la poignee tiree vers le haut ne range rien`() {
        var ranges = 0
        tableau(onCollapse = { ranges++ })
        compose.onNodeWithTag("dashboard_handle").performTouchInput { swipeUp(startY = bottom, endY = bottom - 300f) }
        assertEquals(0, ranges)
    }

    @Test fun `la croix ferme le tableau de bord`() {
        var fermes = 0
        tableau(onClose = { fermes++ })
        compose.onNodeWithContentDescription(texte(R.string.action_close)).performClick()
        compose.waitForIdle()
        assertEquals(1, fermes)
    }

    // ---------- Les champs masques, en base ----------

    @Test fun `la colonne des champs masques se lit et s'ecrit`() {
        assertEquals(emptySet<DashboardField>(), DashboardField.hidden(""))
        val un = DashboardField.withHidden("", DashboardField.DURATION, hide = true)
        assertEquals("duration", un)
        val deux = DashboardField.withHidden(un, DashboardField.SPEED, hide = true)
        assertEquals("dans l'ordre des champs", "speed,duration", deux)
        assertEquals("duration", DashboardField.withHidden(deux, DashboardField.SPEED, hide = false))
        assertEquals("une cle inconnue s'ignore", setOf(DashboardField.SPEED), DashboardField.hidden("speed,vieux"))
    }

    /** Deux rangees : la sortie, puis ce qu'il reste de la trace suivie. */
    @Test fun `les champs se repartissent en deux rangees`() {
        assertEquals(
            listOf(DashboardField.SPEED, DashboardField.DISTANCE, DashboardField.DURATION,
                DashboardField.ASCENT, DashboardField.DESCENT),
            DashboardField.shown(emptySet(), onTrack = false),
        )
        assertEquals(
            listOf(DashboardField.REMAINING, DashboardField.REMAINING_TIME,
                DashboardField.REMAINING_ASCENT, DashboardField.REMAINING_DESCENT),
            DashboardField.shown(emptySet(), onTrack = true),
        )
    }

    // ---------- La vitesse et le temps restant ----------

    /** Les positions cessent d'arriver : la derniere vitesse de marche ne reste pas affichee. */
    @Test fun `une position vieillie ramene la vitesse a zero`() {
        assertEquals(2f, DashboardMath.speed(2f, null, 1_000L, null)!!, 0f)
        assertEquals(0f, DashboardMath.speed(2f, null, DashboardMath.STALE_FIX_MS + 1, null)!!, 0f)
    }

    /** A pied, une vitesse lente mais sure se lit telle quelle : elle n'est pas ramenee a zero. */
    @Test fun `une vitesse lente reste affichee`() {
        assertEquals(0.3f, DashboardMath.speed(0.3f, 0.1f, 1_000L, 2_000L)!!, 0f)
    }

    /** Une vitesse plus petite que sa propre incertitude n'est que du bruit. */
    @Test fun `une vitesse sous son incertitude vaut zero`() {
        assertEquals(0f, DashboardMath.speed(0.8f, 1.0f, 1_000L, 2_000L)!!, 0f)
    }

    /** Telephone pose sur une table : le capteur annonce des km/h, mais on n'a pas bouge depuis 20 s. */
    @Test fun `sans deplacement depuis un moment, la vitesse vaut zero`() {
        assertEquals(0f, DashboardMath.speed(1.2f, null, 1_000L, DashboardMath.STILL_MS + 1)!!, 0f)
    }

    @Test fun `sans position, pas de vitesse`() {
        assertEquals(null, DashboardMath.speed(null, null, null, null))
    }

    // ---------- le corps des compteurs ----------

    /**
     * Chaque champ porte SA taille : celle qu'on regle pour la vitesse ne touche pas aux autres.
     *
     * C'est la demande qui a remplace le corps unique - ce qu'on veut lire d'un coup d'oeil sur un
     * guidon n'est pas la meme chose d'un champ a l'autre, et un corps unique obligeait a choisir
     * pour tous.
     */
    @Test fun `la taille d'un champ ne touche pas a celle des autres`() {
        val csv = DashboardField.withFontSize("", DashboardField.SPEED, 32)
        assertEquals("speed:32", csv)
        val tailles = DashboardField.fontSizes(csv)
        assertEquals(32, tailles[DashboardField.SPEED])
        assertEquals(null, tailles[DashboardField.DISTANCE])
    }

    /** Remise a la taille par defaut : l'entree disparait plutot que de porter la valeur d'origine. */
    @Test fun `revenir a la taille par defaut retire l'entree`() {
        val csv = DashboardField.withFontSize("speed:32,ascent:12", DashboardField.SPEED, DashboardFontDefaultSp)
        assertEquals("ascent:12", csv)
    }

    /** Une base abimee ne doit pas rendre un compteur illisible ni demesure. */
    @Test fun `une taille aberrante se ramene dans ses bornes`() {
        val tailles = DashboardField.fontSizes("speed:999,distance:1,duration:abc,inconnu:20,ascent")
        assertEquals(DashboardFontMaxSp, tailles[DashboardField.SPEED])
        assertEquals(DashboardFontMinSp, tailles[DashboardField.DISTANCE])
        assertEquals(null, tailles[DashboardField.DURATION])
        assertEquals(null, tailles[DashboardField.ASCENT])
    }

    /**
     * Le corps se regle, et le panneau suit.
     *
     * **Ce que ce test protege.** Les compteurs se resserrent d'eux-memes pour tenir dans leur colonne
     * (cf. FitText). Si la rangee ne savait pas passer a la ligne, un corps regle plus grand serait
     * aussitot repris par ce resserrement : le reglage existerait en base, dans l'ecran des reglages, et
     * ne se verrait nulle part. La hauteur du panneau est la preuve observable qu'il agit.
     */
    @Test fun `un corps plus grand fait grandir le panneau, sans perdre de champ`() {
        var corps by mutableIntStateOf(DashboardFontDefaultSp)
        compose.setContent {
            Dashboard(
                trip = trip, speedMps = 2.5f, progress = null, trackName = null, armed = false,
                alerting = false, hidden = emptySet(),
                fontSizes = DashboardField.entries.associateWith { corps },
                imperial = false, onBell = {}, onReset = {}, onCollapse = {}, onClose = {},
            )
        }
        val petit = compose.onNodeWithTag("dashboard").fetchSemanticsNode().size.height
        corps = 40
        compose.waitForIdle()
        val grand = compose.onNodeWithTag("dashboard").fetchSemanticsNode().size.height
        assertTrue("le panneau grandit avec le corps ($petit -> $grand)", grand > petit)
        // Passer a la ligne ne perd aucun champ : ils descendent, ils ne disparaissent pas.
        compose.onNodeWithText("640 m").assertExists()
        compose.onNodeWithText("210 m").assertExists()
        compose.onNodeWithText("1:48").assertExists()
    }

    /** Le restant, a la vitesse moyenne en mouvement : 6 km en 1 h, il en reste 3, soit 30 min. */
    @Test fun `le temps restant suit la moyenne en mouvement`() {
        val t = Trip(distanceM = 6_000.0, movingMs = 3_600_000L)
        assertEquals(1_800_000L, DashboardMath.etaMs(t, 3_000.0))
    }

    /** Moins d'une minute de mouvement : la moyenne ne dit encore rien. */
    @Test fun `pas de temps restant sur une moyenne trop courte`() {
        assertEquals(null, DashboardMath.etaMs(Trip(distanceM = 50.0, movingMs = 30_000L), 3_000.0))
    }

    /** Sur une trace, l'avancement se dit en pourcentage, a cote du nom : ici 1 km de fait sur 4. */
    @Test fun `sur une trace, l'avancement s'affiche`() {
        val avance = progress.copy(doneM = 1_000.0, remainingM = 3_000.0)
        tableau(progress = avance, trackName = "GR 9")
        compose.onNodeWithTag("dashboard_percent").assertIsDisplayed()
        compose.onNodeWithText("25 %").assertIsDisplayed()
    }

    @Test fun `la part parcourue reste entre zero et un`() {
        assertEquals(0f, progressFraction(progress.copy(doneM = 0.0, remainingM = 0.0)), 0f)
        assertEquals(0.25f, progressFraction(progress.copy(doneM = 1_000.0, remainingM = 3_000.0)), 0.0001f)
        assertEquals(1f, progressFraction(progress.copy(doneM = 5_000.0, remainingM = 0.0)), 0f)
    }

    /** Le titre "Compteur" coiffe les compteurs, et la remise a zero lui fait face. */
    @Test fun `le panneau porte son titre`() {
        tableau()
        compose.onNodeWithTag("dashboard_title").assertTextEquals(texte(R.string.dash_counter_title))
        compose.onNodeWithText(texte(R.string.dash_title)).assertDoesNotExist()
        compose.onNodeWithTag("dashboard_reset").assertIsDisplayed()
    }

    /** "Reinitialiser" est une icone seule, comme les boutons de coin : son nom n'est plus qu'une description. */
    @Test fun `reinitialiser est une icone seule`() {
        tableau()
        compose.onNodeWithTag("dashboard_reset").assertContentDescriptionEquals(texte(R.string.dash_reset))
        compose.onNodeWithText(texte(R.string.dash_reset)).assertDoesNotExist()
    }

    // ---------- Inverser et le mode exclusif ----------

    /** Un profil de 4 km, montant puis descendant. */
    private val profil = listOf(0.0 to 200.0, 1_000.0 to 450.0, 2_000.0 to 700.0, 3_000.0 to 500.0, 4_000.0 to 300.0)
        .map { (x, z) -> Sample(x, z, 0.0, null, 0.0, 0.0) }

    /** "Inverser" est retire de l'ecran (2026-12-01) : "Trace suivie :" reste, seul. */
    @Test fun `sur une trace, pas d'inverser`() {
        tableau(progress = progress, trackName = "GR 9")
        compose.onNodeWithText(texte(R.string.dash_follow_title)).assertIsDisplayed()
        compose.onNodeWithTag("dashboard_reverse").assertDoesNotExist()
    }

    @Test fun `hors trace, pas d'inverser`() {
        tableau()
        compose.onNodeWithTag("dashboard_reverse").assertDoesNotExist()
    }

    /** Sans points, pas de bouton de profil : il n'y aurait rien a montrer. */
    @Test fun `sans profil, pas de bouton`() {
        tableau(progress = progress, trackName = "GR 9")
        compose.onNodeWithTag("dashboard_trip_profile_toggle").assertDoesNotExist()
        compose.onNodeWithTag("dashboard_track_profile_toggle").assertDoesNotExist()
    }

    /** Avant 100 m parcourus, le compteur ne propose pas son profil, meme avec des points. */
    @Test fun `sous 100 m, pas de bouton de profil du compteur`() {
        tableau(tripProfile = profil, tripShown = Trip(distanceM = 75.0))
        compose.onNodeWithTag("dashboard_trip_profile_toggle").assertDoesNotExist()
    }

    @Test fun `a 100 m, le bouton de profil du compteur parait`() {
        tableau(tripProfile = profil, tripShown = Trip(distanceM = 100.0))
        compose.onNodeWithTag("dashboard_trip_profile_toggle").assertExists()
    }

    /** Le profil du compteur ouvert masque le suivi ; refermer le rend. */
    @Test fun `le profil du compteur masque le suivi`() {
        tableau(progress = progress, trackName = "GR 9", tripProfile = profil, trackSamples = profil)
        compose.onNodeWithTag("dashboard_trip_profile_toggle").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("dashboard_trip_profile").assertExists()
        compose.onNodeWithTag("dashboard_track").assertDoesNotExist()
        compose.onNodeWithTag("dashboard_trip_profile_toggle").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("dashboard_trip_profile").assertDoesNotExist()
        compose.onNodeWithTag("dashboard_track").assertExists()
    }

    /**
     * Le profil du suivi ouvert masque le compteur : "Trace suivie :" monte en tete, et "Reinitialiser"
     * s'en va avec le compteur. "Inverser" n'apparait pas davantage sur la ligne de position.
     */
    @Test fun `le profil du suivi masque le compteur et monte son titre`() {
        tableau(progress = progress, trackName = "GR 9", tripProfile = profil, trackSamples = profil)
        compose.onNodeWithTag("dashboard_track_profile_toggle").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("dashboard_track_profile").assertExists()
        compose.onNodeWithTag("dashboard_title").assertTextEquals(texte(R.string.dash_follow_title))
        compose.onNodeWithTag("dashboard_reset").assertDoesNotExist()
        compose.onNodeWithText(libelle(R.string.dash_speed)).assertDoesNotExist()
        compose.onNodeWithTag("dashboard_reverse").assertDoesNotExist()
        compose.onNodeWithTag("dashboard_track_profile_toggle").assertTextEquals(texte(R.string.dash_hide_profile))
    }

    /** Le curseur se deplace au doigt ; "Ma position" le ramene sur la position, et s'en va. */
    @Test fun `le curseur du suivi se deplace et revient sur la position`() {
        tableau(progress = progress, trackName = "GR 9", trackSamples = profil)
        compose.onNodeWithTag("dashboard_track_profile_toggle").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("dashboard_profile_my_position").assertDoesNotExist()
        compose.onNodeWithTag("dashboard_track_profile").performTouchInput {
            down(center); moveBy(androidx.compose.ui.geometry.Offset(120f, 0f)); up()
        }
        compose.waitForIdle()
        compose.onNodeWithTag("dashboard_profile_my_position").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("dashboard_profile_my_position").assertDoesNotExist()
    }

    /** Le zoom du profil d'une trace : double-tap pour grossir, et le bouton de la vue entiere y ramene. */
    @Test fun `le profil se zoome comme celui d'une trace`() {
        // Assez de points pour zoomer : sous douze, ProfileZoom garde la vue entiere.
        val fin = (0..40).map { Sample(it * 100.0, 200.0 + 10.0 * it, 0.0, null, 0.0, 0.0) }
        tableau(progress = progress, trackName = "GR 9", trackSamples = fin)
        compose.onNodeWithTag("dashboard_track_profile_toggle").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("dashboard_profile_zoom_expand").assertDoesNotExist()
        compose.onNodeWithTag("dashboard_track_profile").performTouchInput { doubleClick(center) }
        compose.waitForIdle()
        compose.onNodeWithTag("dashboard_profile_zoom_expand").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("dashboard_profile_zoom_expand").assertDoesNotExist()
    }

    /**
     * "Ma position" se range a droite de "Masquer le profil", hors du graphique : pose sur le dessin, il
     * cachait la pastille du point courant.
     */
    @Test fun `ma position se tient hors du graphique`() {
        tableau(progress = progress, trackName = "GR 9", trackSamples = profil)
        compose.onNodeWithTag("dashboard_track_profile_toggle").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("dashboard_track_profile").performTouchInput {
            down(center); moveBy(androidx.compose.ui.geometry.Offset(120f, 0f)); up()
        }
        compose.waitForIdle()
        val bouton = compose.onNodeWithTag("dashboard_profile_my_position").fetchSemanticsNode().boundsInRoot
        val toggle = compose.onNodeWithTag("dashboard_track_profile_toggle").fetchSemanticsNode().boundsInRoot
        val graphique = compose.onNodeWithTag("dashboard_track_profile").fetchSemanticsNode().boundsInRoot
        assertTrue("au-dessus du graphique", bouton.bottom <= graphique.top)
        assertTrue("sur la ligne du bouton du profil", bouton.top < toggle.bottom && bouton.bottom > toggle.top)
        assertTrue("a sa droite", bouton.left >= toggle.right)
    }

    /** Ouvre le profil du suivi et touche son quart gauche. */
    private fun pointTrackProfile(direction: Int, onTrackCursor: (Double?) -> Unit) {
        tableau(progress = progress, trackName = "GR 9", trackSamples = profil, direction = direction,
            onTrackCursor = onTrackCursor)
        compose.onNodeWithTag("dashboard_track_profile_toggle").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("dashboard_track_profile").performTouchInput {
            down(center); moveTo(androidx.compose.ui.geometry.Offset(width * 0.25f, centerY)); up()
        }
        compose.waitForIdle()
    }

    /** Le point vise sort du tableau de bord, pour la carte ; "Ma position" le retire. */
    @Test fun `le point vise sur le suivi est rendu, puis retire par ma position`() {
        var pointed: Double? = null
        pointTrackProfile(direction = 1) { pointed = it }
        assertTrue("dans la premiere moitie", pointed!! < profil.last().x / 2)
        compose.onNodeWithTag("dashboard_profile_my_position").performClick()
        compose.waitForIdle()
        assertEquals(null, pointed)
    }

    /** A l'envers, la gauche du profil est la fin de la trace ; masquer le profil retire le point. */
    @Test fun `a l'envers, le point vise est dans le sens d'enregistrement`() {
        var pointed: Double? = null
        pointTrackProfile(direction = -1) { pointed = it }
        assertTrue("dans la seconde moitie", pointed!! > profil.last().x / 2)
        compose.onNodeWithTag("dashboard_track_profile_toggle").performClick()
        compose.waitForIdle()
        assertEquals(null, pointed)
    }
}
