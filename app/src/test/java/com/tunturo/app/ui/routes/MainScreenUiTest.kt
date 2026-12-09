package com.tunturo.app.ui.routes

import androidx.activity.ComponentActivity
import androidx.lifecycle.ViewModelProvider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.tunturo.app.R
import com.tunturo.app.data.db.BasemapControlMode
import com.tunturo.app.data.db.LayerEntity
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performScrollToNode
import com.tunturo.app.data.db.FolderEntity
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import com.tunturo.app.data.db.SettingsEntity
import com.tunturo.app.location.LocationHub
import com.tunturo.app.domain.geo.RecordingPhase
import com.tunturo.app.location.TrackRecorder
import com.tunturo.app.location.TrackWatch
import com.tunturo.app.ui.planner.StepTarget
import com.tunturo.app.ui.components.MapController
import com.tunturo.app.ui.components.MapSurface
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * L'ecran de carte entier, compose pour de vrai.
 *
 * **Ce qui n'etait pas teste, et pourquoi.** `MainScreen` ne calcule presque rien : il CABLE. Les reglages
 * aux ornements de la carte, les gestes de la carte aux infobulles, les modes de saisie exclusifs entre
 * eux. Ce cablage ne vit nulle part ailleurs - aucun test de domaine ne peut le voir - et rien n'en etait
 * verifie, parce qu'un seul appel rendait les 1800 lignes incomposables sur la JVM : `MapLibreView`
 * construit une `MapView`, dont les bibliotheques natives n'existent pas ici.
 *
 * La surface de carte est donc passee en parametre (cf. `MapSurface`). Tout le reste est de production :
 * l'application, la base, le depot, les reglages, le ViewModel, les effets et les 1800 lignes de
 * composition.
 *
 * **Le fil qu'on tient a la place de MapLibre est [MapController]**, par lequel la carte parle deja a
 * l'ecran. La surface le recoit en parametre - c'est ainsi que la vraie s'y branche -, donc l'espion le
 * capture sans que l'ecran ait a l'exposer. Declencher `onLongPressEmpty` ici est exactement ce que fait
 * MapLibre sur un appui long.
 *
 * **Ce qui n'est pas teste** se dit aussi clairement. Le rendu des tuiles et les gestes reels, d'abord.
 * Ensuite tout ce qui s'ANCRE a un point de carte - les infobulles d'un marqueur, d'un lieu trouve, d'un
 * point designe : leur position vient de `controller.screenOf`, c'est-a-dire de la projection de MapLibre,
 * qui n'existe pas sans carte. L'appui long est bien recu ici, mais sa bulle n'a aucun endroit ou se
 * poser. Cette frontiere-la est reelle et non contournable : la falsifier reviendrait a tester une
 * projection inventee.
 *
 * Le geocodeur est pointe sur un port ferme pour que rien ne parte sur le reseau : ce qu'on eprouve est
 * le cablage, pas le service.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr", application = TestTunturoApp::class)
class MainScreenUiTest {

    /**
     * Une activite reelle, et non la seule surface de composition : le retour Android passe par son
     * `OnBackPressedDispatcher`, et c'est lui que les `BackHandler` de l'ecran interceptent (cf.
     * `MapBackHandlers`). Sans activite, ce geste-la ne serait pas jouable.
     */
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val app = ApplicationProvider.getApplicationContext<TestTunturoApp>()

    /** Une surface qui ne dessine rien, et retient le controleur que l'ecran lui confie. */
    private class SurfaceEspion : MapSurface {
        var controller: MapController? = null
        @Composable override fun Render(
            modifier: Modifier, controller: MapController,
            styleJson: String?, ambientCacheMb: Int,
            onReady: () -> Unit,
        ) {
            SideEffect { this.controller = controller }
        }
    }

    private val surface = SurfaceEspion()

    /** Le controleur que l'ecran a reellement cable ; c'est par lui que la carte lui parle. */
    private val carte: MapController get() = requireNotNull(surface.controller)

    /**
     * Pose les reglages AVANT la composition, apres avoir laisse le semis finir.
     *
     * Le geocodeur est pointe sur un port ferme : la resolution inverse d'un appui long echoue sur place,
     * aucune requete ne sort de la machine.
     */
    private fun reglages(bloc: (SettingsEntity) -> SettingsEntity = { it }) = runBlocking {
        app.repository.ensureSeed()
        val actuels = app.repository.settings.get() ?: SettingsEntity()
        app.repository.settings.upsert(bloc(actuels).copy(geocodingUrl = "http://127.0.0.1:1"))
    }

    /** Le concentrateur est un objet de processus : chaque test repart de l'etat eteint. */
    @Before fun suiviEteint() {
        LocationHub.stopRequestedByUser()
        // Objet de processus lui aussi : un tableau de bord laisse ouvert par un test ne passe pas au suivant.
        TrackWatch.setDashboard(false)
    }

    /** @param fontScale les polices simulees sont basses : les grossir rend aux panneaux une hauteur reelle. */
    private fun ecran(fontScale: Float = 1f) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                MaterialTheme { MainScreen(onSettings = {}, map = surface) }
            }
        }
        compose.waitForIdle()
    }

    private fun libelle(res: Int) = app.getString(res)

    private fun affiche(res: Int) =
        compose.onAllNodesWithContentDescription(libelle(res)).fetchSemanticsNodes().isNotEmpty()

    private fun texte(res: Int) =
        compose.onAllNodesWithText(libelle(res)).fetchSemanticsNodes().isNotEmpty()

    /** Meme chose sur un texte brut, non tire des ressources - une frappe en cours dans un champ, par
     *  exemple, qui n'a pas de libelle traduit a chercher. */
    private fun texteBrut(s: String) =
        compose.onAllNodesWithText(s).fetchSemanticsNodes().isNotEmpty()

    /**
     * Reellement SOUS LES YEUX, et pas seulement present dans l'arbre.
     *
     * La distinction n'est pas byzantine ici : un tiroir ferme reste compose, pousse hors de l'ecran. Le
     * chercher par son existence le trouverait toujours, ouvert ou non.
     */
    private fun alEcran(res: Int) = runCatching {
        compose.onNodeWithContentDescription(libelle(res)).assertIsDisplayed(); true
    }.getOrDefault(false)

    /** Les reglages arrivent de la base par un Flow : l'ecran se recompose quand ils atterrissent. */
    private fun attend(condition: () -> Boolean) = compose.waitUntil(10_000, condition)

    // ---------- Les reglages commandent les ornements de la carte ----------

    /**
     * Chaque bouton de la carte est cable a SON reglage, et les deux tests qui suivent sont
     * COMPLEMENTAIRES : ce que le premier allume, le second l'eteint, un a un.
     *
     * Le defaut vise est le croisement de fils - la regle qui obeirait au reglage de la retouche, le
     * gestionnaire de fonds a celui de l'echelle. Un tout-allume suivi d'un tout-eteint ne le verrait pas :
     * deux boutons qui echangent leurs reglages apparaissent et disparaissent ensemble, donc toujours au
     * bon moment. Il faut que les voisins different pour que l'echange se voie. Ni l'un ni l'autre des
     * deux tests n'attrape seul le croisement ; ensemble, aucun n'y echappe.
     */
    @Test fun `chaque bouton suit son propre reglage`() {
        reglages {
            it.copy(
                sideMenuMode = "both", geocodingEnabled = false,
                trackMeasureEnabled = true, trackEditEnabled = false, basemapControlMode = BasemapControlMode.BUTTON,
            )
        }
        ecran()
        attend { affiche(R.string.action_menu) }
        assertTrue("le burger", affiche(R.string.action_menu))
        assertTrue("la regle", affiche(R.string.measure_title))
        assertTrue("le gestionnaire de fonds", affiche(R.string.content_desc_basemap_control))
        assertFalse("la recherche de lieu", affiche(R.string.content_desc_geocode_search))
        assertFalse("le crayon de retouche", affiche(R.string.edit_toolbar))
    }

    /** Le complement exact du precedent : chaque reglage y vaut le contraire, chaque bouton aussi. */
    @Test fun `le complement des reglages donne le complement des boutons`() {
        reglages {
            it.copy(
                sideMenuMode = "both", geocodingEnabled = true,
                trackMeasureEnabled = false, trackEditEnabled = true, basemapControlMode = BasemapControlMode.SWIPE,
            )
        }
        ecran()
        attend { affiche(R.string.content_desc_geocode_search) }
        assertTrue("le burger reste : il ne depend d'aucun de ces reglages", affiche(R.string.action_menu))
        assertTrue("le crayon de retouche", affiche(R.string.edit_toolbar))
        assertFalse("la regle", affiche(R.string.measure_title))
        assertFalse("le gestionnaire de fonds", affiche(R.string.content_desc_basemap_control))
    }

    /** Le menu au seul glissement retire son bouton : sinon le burger doublerait un geste qui suffit. */
    @Test fun `le mode glissement retire le burger`() {
        // Le bouton des fonds sert de repere : il faut le mode qui l'affiche, la base etant partagee entre tests.
        reglages { it.copy(sideMenuMode = "swipe", basemapControlMode = BasemapControlMode.BOTH) }
        ecran()
        attend { affiche(R.string.content_desc_basemap_control) }
        assertFalse(affiche(R.string.action_menu))
    }

    private fun present(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    /**
     * Le gestionnaire de fonds au seul glissement : pas de bouton, le bord droit l'ouvre, et le pousser
     * vers la droite le referme - le geste du menu lateral, en miroir.
     */
    @Test fun `en mode glissement, le bord droit ouvre le gestionnaire de fonds et le glissement le ferme`() {
        reglages { it.copy(basemapControlMode = BasemapControlMode.SWIPE) }
        ecran()
        attend { present(BasemapEdgeSwipeTag) }
        assertFalse("pas de bouton", affiche(R.string.content_desc_basemap_control))
        assertFalse(present(BasemapPanelTag))

        compose.onNodeWithTag(BasemapEdgeSwipeTag).performTouchInput { swipeLeft(startX = right - 1f, endX = left - 300f) }
        attend { present(BasemapPanelTag) }
        assertFalse("la bande s'efface, panneau ouvert", present(BasemapEdgeSwipeTag))

        compose.onNodeWithTag(BasemapPanelTag).performTouchInput { swipeRight(startX = left + 10f, endX = right) }
        attend { !present(BasemapPanelTag) }
        attend { present(BasemapEdgeSwipeTag) }
    }

    /** Le panneau s'ouvre des le seuil franchi, doigt encore pose : il n'attend pas qu'on le leve. */
    @Test fun `le bord droit ouvre le gestionnaire de fonds avant le lever du doigt`() {
        reglages { it.copy(basemapControlMode = BasemapControlMode.SWIPE) }
        ecran()
        attend { present(BasemapEdgeSwipeTag) }
        compose.onNodeWithTag(BasemapEdgeSwipeTag).performTouchInput {
            down(centerRight - androidx.compose.ui.geometry.Offset(1f, 0f))
            moveBy(androidx.compose.ui.geometry.Offset(-30f, 0f))
            moveBy(androidx.compose.ui.geometry.Offset(-30f, 0f))
            moveBy(androidx.compose.ui.geometry.Offset(-30f, 0f))
        }
        attend { present(BasemapPanelTag) }
    }

    /** Au seul bouton, le bord droit reste a la carte : aucune bande n'y guette le glissement. */
    @Test fun `en mode bouton, le bord droit n'ouvre rien`() {
        reglages { it.copy(basemapControlMode = BasemapControlMode.BUTTON) }
        ecran()
        attend { affiche(R.string.content_desc_basemap_control) }
        assertFalse(present(BasemapEdgeSwipeTag))
    }

    /** Aux deux gestes : le bouton et la bande, et le bouton ouvre le panneau. */
    @Test fun `aux deux gestes, le bouton et le bord droit sont la`() {
        reglages { it.copy(basemapControlMode = BasemapControlMode.BOTH) }
        ecran()
        attend { affiche(R.string.content_desc_basemap_control) }
        assertTrue(present(BasemapEdgeSwipeTag))
        compose.onNodeWithContentDescription(libelle(R.string.content_desc_basemap_control)).performClick()
        attend { present(BasemapPanelTag) }
    }

    /**
     * Le gestionnaire de fonds ouvert, les boutons du cote droit s'en vont : son fond est transparent, et ils
     * se voyaient au travers. Ils reviennent a sa fermeture.
     */
    @Test fun `le gestionnaire de fonds ouvert retire les boutons du cote droit`() {
        reglages { it.copy(basemapControlMode = BasemapControlMode.BOTH, routePlannerEnabled = true) }
        ecran()
        attend { affiche(R.string.content_desc_basemap_control) }
        assertTrue("le calcul d'itineraire, en bas a droite", affiche(R.string.planner_title))
        compose.onNodeWithContentDescription(libelle(R.string.content_desc_basemap_control)).performClick()
        attend { present(BasemapPanelTag) }
        assertFalse("le bouton des fonds, en haut a droite", affiche(R.string.content_desc_basemap_control))
        assertFalse("le calcul d'itineraire, en bas a droite", affiche(R.string.planner_title))

        compose.onNodeWithTag(BasemapPanelTag).performTouchInput { swipeRight(startX = left + 10f, endX = right) }
        attend { !present(BasemapPanelTag) }
        attend { affiche(R.string.content_desc_basemap_control) }
        assertTrue(affiche(R.string.planner_title))
    }

    // ---------- La carte parle a l'ecran ----------

    /**
     * Hors mode de saisie, la selection habituelle tient les taps.
     *
     * Quatre rappels, et c'est leur REPARTITION qui compte : un tap brut qui resterait pose apres la
     * sortie d'un mode volerait ses taps a la selection, sans que rien ne l'annonce a l'ecran.
     */
    @Test fun `hors mode, la selection habituelle tient les taps`() {
        reglages { it.copy(trackMeasureEnabled = true) }
        ecran()
        attend { surface.controller != null }
        assertNull("aucun tap brut detourne", carte.onRawTap)
        assertNotNull("le tap sur un marqueur", carte.onPickPoint)
        assertNotNull("le tap sur une trace", carte.onPickLine)
        assertNotNull("le tap sur le vide", carte.onTapEmpty)
    }

    /**
     * La mesure sur trace detourne TOUS les taps, y compris ceux qui tomberaient sur un marqueur.
     *
     * C'est la regle des modes exclusifs, et elle ne s'ecrit qu'ici. Un tap qui ouvrirait une infobulle
     * pendant qu'une bande demande un point de depart repondrait a cote de la question posee.
     */
    @Test fun `la mesure detourne tous les taps et la regle reste a sa place`() {
        reglages { it.copy(trackMeasureEnabled = true) }
        ecran()
        attend { affiche(R.string.measure_title) }

        compose.onNodeWithContentDescription(libelle(R.string.measure_title)).performClick()
        attend { texte(R.string.measure_pick_start) }

        assertNotNull("les taps reviennent au mode", carte.onRawTap)
        assertTrue("la regle reste affichee, allumee", affiche(R.string.measure_title))

        // Toucher la bande rend les taps a la selection : le mode se referme entierement. Plus de croix -
        // un bandeau se ferme en le touchant (cf. MapBanner).
        compose.onNodeWithText(libelle(R.string.measure_pick_start)).performClick()
        attend { affiche(R.string.measure_title) }
        assertNull("plus aucun tap detourne", carte.onRawTap)
        assertNotNull("la selection a repris la main", carte.onTapEmpty)
    }

    /** L'appui long est bien cable : le controleur porte le rappel que l'ecran y a pose. Ce que la bulle
     *  DEVIENT ensuite ne se verifie pas ici, faute de projection (voir la note de classe). */
    @Test fun `l'appui long sur le vide revient a l'ecran`() {
        reglages()
        ecran()
        attend { surface.controller != null }
        assertNotNull(carte.onLongPressEmpty)
    }

    // ---------- L'arret subi du suivi de position ----------

    /**
     * Le suivi s'arrete tout seul : la carte le DIT.
     *
     * **Ce test vient du terrain.** Un testeur a fait vingt kilometres dans le mauvais sens parce que son
     * repere avait disparu sans un mot. L'application effacait le repere et se taisait ; la carte
     * continuait de s'afficher exactement comme avant.
     *
     * Aucun test de domaine ne peut voir cela : la regle est bien dans `LocationHub` et s'y teste (cf.
     * `LocationHubTest`), mais que l'ecran la porte SOUS LES YEUX ne se verifie qu'ici.
     */
    @Test fun `un arret subi du suivi s'affiche sur la carte`() {
        ecran()
        attend { affiche(R.string.action_menu) }
        assertFalse("rien tant que rien ne s'est arrete", texte(R.string.location_stopped_system))

        // Ce que fait le service quand il meurt sans que personne ne l'ait demande.
        compose.runOnUiThread {
            LocationHub.wantTracking()
            LocationHub.setTracking(false, LocationHub.StopReason.SYSTEM)
        }
        attend { texte(R.string.location_stopped_system) }
    }

    /** La localisation coupee dans le telephone n'a plus de bandeau sur la carte (cf. mapStopNotice) : le
     *  telephone et la notification du suivi le disent deja. */
    @Test fun `location switched off in the phone shows no banner on the map`() {
        reglages()
        ecran()
        attend { surface.controller != null }
        compose.runOnUiThread {
            LocationHub.wantTracking()
            LocationHub.setTracking(false, LocationHub.StopReason.SENSOR_OFF)
        }
        compose.waitForIdle()
        assertFalse(texte(R.string.location_stopped_sensor))
        assertFalse(texte(R.string.location_stopped_system))
    }

    /**
     * Le suivi qui se TAIT, sans s'arreter : le service tourne, l'abonnement tient, et plus aucune
     * position n'arrive. C'est ce que fait l'economie d'energie qui eteint le GPS avec l'ecran, et
     * c'est la seule panne dont l'application soit le seul temoin possible.
     */
    @Test fun `le suivi qui ne recoit plus rien se dit aussi`() {
        reglages()
        ecran()
        attend { surface.controller != null }
        compose.runOnUiThread {
            LocationHub.wantTracking()
            LocationHub.setTracking(true)
            LocationHub.noticeSilence()
        }
        attend { texte(R.string.location_stopped_silent) }
        assertFalse("la localisation n'est pas coupee pour autant", texte(R.string.location_stopped_sensor))
    }

    /** Un arret DEMANDE ne s'annonce pas : une banniere apres chaque tap sur le bouton apprendrait a
     *  l'ignorer, et c'est la seule chose qu'elle ne doit pas devenir. */
    @Test fun `un arret demande n'affiche rien`() {
        reglages()
        ecran()
        attend { surface.controller != null }
        compose.runOnUiThread {
            LocationHub.wantTracking()
            LocationHub.stopRequestedByUser()
            LocationHub.setTracking(false, LocationHub.StopReason.USER)
        }
        compose.waitForIdle()
        assertFalse(texte(R.string.location_stopped_system))
        assertFalse(texte(R.string.location_stopped_sensor))
    }

    /** Toucher l'annonce la retire : elle a ete lue. Elle n'a plus de croix (cf. MapBanner). */
    @Test fun `toucher la banniere la retire`() {
        reglages()
        ecran()
        attend { surface.controller != null }
        compose.runOnUiThread {
            LocationHub.wantTracking()
            LocationHub.setTracking(false, LocationHub.StopReason.SYSTEM)
        }
        attend { texte(R.string.location_stopped_system) }
        assertFalse("plus de croix", affiche(R.string.action_close))
        compose.onNodeWithText(libelle(R.string.location_stopped_system)).performClick()
        attend { !texte(R.string.location_stopped_system) }
    }

    // ---------- Le bandeau d'etat du recentrage ----------

    /**
     * **Chaque appui sur le bouton de recentrage dit l'etat obtenu**, puis le bandeau s'efface seul.
     *
     * Retour de terrain : un testeur voyait la carte revenir sur lui sans comprendre que le recentrage
     * automatique etait arme. Le bouton passe ici d'eteint a arme ("Recentrage automatique active"),
     * puis, la position n'etant pas encore connue donc pas centree, a un rappel immediat.
     */
    @Test fun `l'appui sur le bouton de recentrage annonce l'etat obtenu`() {
        reglages { it.copy(mapFollowPosition = false) }
        ecran()
        attend { surface.controller != null }
        compose.runOnUiThread { LocationHub.setTracking(true) }
        attend { affiche(R.string.action_follow_position_on) }
        assertFalse("rien avant l'appui", texte(R.string.position_notice_auto_on))

        compose.onNodeWithContentDescription(libelle(R.string.action_follow_position_on)).performClick()
        attend { texte(R.string.position_notice_auto_on) }

        // Arme mais sans position sous la croix : l'appui suivant ramene la carte.
        attend { affiche(R.string.action_center_on_location) }
        compose.onNodeWithContentDescription(libelle(R.string.action_center_on_location)).performClick()
        attend { texte(R.string.position_notice_centered) }
        assertFalse("un seul bandeau a la fois", texte(R.string.position_notice_auto_on))

        attend { !texte(R.string.position_notice_centered) }
    }

    // ---------- L'enregistrement de trace : un seul bouton, deux etats ----------

    /**
     * **Un seul bouton, deux etats.** En enregistrement, l'appui ouvre la bulle "Pause / Terminer" ;
     * "Pause" la referme et eteint le bouton - rien n'est range, le parcours attend. En pause, l'appui
     * ouvre la bulle "Reprendre / Terminer".
     *
     * L'enregistrement est demarre directement sur [TrackRecorder] : le demarrage par le bouton demande
     * l'autorisation de localisation, que le test ne peut pas accorder a l'ecran.
     */
    @Test fun `le bouton d'enregistrement ouvre la bulle, Pause l'eteint, puis Reprendre est propose`() {
        reglages()
        TrackRecorder.resetForTest()
        compose.runOnUiThread { TrackRecorder.start() }
        ecran()
        attend { affiche(R.string.recording_action_pause) }
        assertFalse("un seul bouton", affiche(R.string.recording_action_record))

        compose.onNodeWithContentDescription(libelle(R.string.recording_action_pause)).performClick()
        attend { texte(R.string.recording_action_pause_short) }
        assertTrue(texte(R.string.recording_action_finish))
        // La bulle grandit depuis le bouton : on la touche une fois posee.
        compose.waitForIdle()

        compose.onNodeWithText(libelle(R.string.recording_action_pause_short)).performClick()
        attend { affiche(R.string.recording_action_paused_menu) }
        attend { texte(R.string.recording_notice_paused) }
        assertEquals(RecordingPhase.PAUSED, TrackRecorder.recording.value.phase)

        compose.onNodeWithContentDescription(libelle(R.string.recording_action_paused_menu)).performClick()
        attend { texte(R.string.recording_action_resume_short) }
        assertTrue(texte(R.string.recording_action_finish))
        assertFalse(texte(R.string.recording_action_pause_short))
        TrackRecorder.resetForTest()
    }

    /** "Terminer" ouvre la boite de fin ; ses details se deplient ; l'annuler laisse le parcours en pause. */
    @Test fun `Terminer ouvre la boite de fin, et Continuer laisse en pause`() {
        reglages()
        TrackRecorder.resetForTest()
        compose.runOnUiThread { TrackRecorder.start() }
        ecran()
        attend { affiche(R.string.recording_action_pause) }
        compose.onNodeWithContentDescription(libelle(R.string.recording_action_pause)).performClick()
        attend { texte(R.string.recording_action_finish) }
        compose.waitForIdle()
        compose.onNodeWithText(libelle(R.string.recording_action_finish)).performClick()
        attend { texte(R.string.recording_finish_title) }
        assertEquals(RecordingPhase.PAUSED, TrackRecorder.recording.value.phase)
        assertFalse(texte(R.string.recording_finish_discipline))

        compose.onNodeWithText(libelle(R.string.recording_finish_details)).performClick()
        attend { texte(R.string.recording_finish_folder) }
        assertTrue(texte(R.string.recording_finish_discipline))

        compose.onNodeWithText(libelle(R.string.action_continue)).performClick()
        attend { !texte(R.string.recording_finish_title) }
        assertEquals(RecordingPhase.PAUSED, TrackRecorder.recording.value.phase)
        TrackRecorder.resetForTest()
    }

    // ---------- Le calcul d'itineraire : un seul bouton, et deux appuis pour le perdre ----------

    /** Le geste du retour Android, tel que le systeme le remet a l'activite. */
    private fun retour() = compose.runOnUiThread {
        compose.activity.onBackPressedDispatcher.onBackPressed()
    }

    /**
     * Le calcul d'itineraire, pointe sur un moteur local.
     *
     * Un moteur PUBLIC ferait passer le bouton par sa garde de connexion (cf. ServiceUrl.needsInternet),
     * et le tap ouvrirait la boite "pas de connexion" au lieu de la bande. Une adresse de boucle locale
     * est traitee comme une instance auto-hebergee : le bouton ouvre, et la requete echoue sur place -
     * ce qu'on eprouve ici est le cablage, pas le moteur.
     */
    private fun calculLocal(reglage: SettingsEntity) =
        reglage.copy(routePlannerEnabled = true, routeEngine = "brouter",
            routingUrlBrouter = "http://127.0.0.1:1")

    /**
     * Ouvre le calcul, et attend l'ARRIVEE - jamais le depart.
     *
     * Le capteur est traite comme allume dans cet environnement de test (cf. LocationControls.
     * sensorEnabled), si bien que le depart se pre-remplit de "Position actuelle" des l'ouverture (cf.
     * RoutePlannerState.startFromCurrentPosition) : son placeholder "Depart" ne s'affiche donc jamais ici.
     * L'arrivee, elle, ne se pre-remplit jamais - c'est le seul signal fiable que la bande est deployee.
     */
    private fun ouvreLeCalcul() {
        compose.onNodeWithContentDescription(libelle(R.string.planner_title)).performClick()
        attend { texte(R.string.planner_end) }
    }

    /**
     * **Un seul bouton d'itineraire a l'ecran**, jamais deux.
     *
     * La bande reduite posait auparavant son propre bouton au coin bas-gauche, pendant que le bouton
     * habituel s'effacait au coin bas-droit : un itineraire en cours en affichait donc un a chaque bout de
     * l'ecran, sans que rien ne dise lequel faisait quoi. C'est le meme bouton qui ouvre et qui rouvre, et
     * il ne bouge pas.
     */
    @Test fun `le meme bouton ouvre le calcul et rouvre celui qui est reduit`() {
        reglages { calculLocal(it) }
        ecran()
        attend { affiche(R.string.planner_title) }
        ouvreLeCalcul()
        assertFalse("le bouton s'efface sous sa propre bande", affiche(R.string.planner_title))
        // Un planificateur VIDE se fermerait au lieu de se reduire (cf. RoutePlannerState.isEmpty) : une
        // frappe le rend non vide, et sert ici a verifier que reduire garde bien CE trajet-la, plutot que
        // d'en rouvrir un autre qui se lirait pareil a l'ecran. Sur l'ARRIVEE et non le depart : celui-ci
        // porte deja "Position actuelle" dans cet environnement de test (cf. ouvreLeCalcul).
        compose.onNodeWithText(libelle(R.string.planner_end)).performTextInput("Mire")

        // EN PLEIN MILIEU du bouton, et c'est le point du test : la bande de 24 dp du bord gauche qui
        // ouvre le menu au glissement recouvrait exactement ce centre-la, et prenait le tap.
        compose.onNodeWithContentDescription(libelle(R.string.action_close)).performClick()
        attend { affiche(R.string.planner_title) }
        assertFalse("la bande s'est retiree de l'ecran", texteBrut("Mire"))

        // Et il redeploie le trajet en cours, au lieu d'en commencer un autre : le champ retrouve sa
        // frappe.
        compose.onNodeWithContentDescription(libelle(R.string.planner_title)).performClick()
        attend { texteBrut("Mire") }
    }

    /**
     * Une trace posee en base, avec sa geometrie sur le disque : de quoi faire repondre un tap de carte.
     *
     * Le fichier est ECRIT pour de vrai (le depot le relira), et la couche porte a la fois une ligne et un
     * point : les deux taps du test suivant partent de la meme trace, comme sur le terrain.
     */
    private fun poseUneTrace(): Long = runBlocking {
        val geojson = """{"type":"FeatureCollection","features":[""" +
            """{"type":"Feature","geometry":{"type":"LineString","coordinates":""" +
            """[[1.86,43.09,210],[1.88,43.10,260]]},"properties":{}},""" +
            """{"type":"Feature","geometry":{"type":"Point","coordinates":[1.87,43.095]},""" +
            """"properties":{"name":"Col"}}]}"""
        java.io.File(java.io.File(app.filesDir, "layers").apply { mkdirs() }, "tap.geojson")
            .writeText(geojson)
        app.repository.layers.insert(
            LayerEntity(name = "Trace du tap", folderId = null, geometryFile = "tap.geojson",
                hasLine = true, hasPoints = true)
        )
    }

    /**
     * Un tap sur une trace ou sur l'un de ses marqueurs pendant qu'un trajet se compose : la bande se range.
     *
     * **Le defaut venait du terrain.** La bande deployee occupe jusqu'a 60 % du bas de l'ecran et elle est
     * dessinee APRES : l'infobulle du waypoint s'ouvrait dessous, et le profil de la trace derriere. On
     * avait designe quelque chose du doigt, et rien ne repondait.
     *
     * Trois facons de montrer un ENDROIT rangeaient deja la bande - l'appui long, le point d'interet, le
     * lieu trouve. Ces deux-la manquaient.
     */
    @Test fun `un tap sur une trace range la bande du calcul`() {
        reglages { calculLocal(it) }
        val id = poseUneTrace()
        ecran()
        attend { surface.controller != null }
        ouvreLeCalcul()
        val garde = ViewModelProvider(compose.activity)[MapScreenStates::class.java]
        assertFalse("la bande est deployee avant le tap", garde.planner.collapsed)

        carte.onPickLine?.invoke("ly$id", 1.87, 43.095)
        attend { garde.planner.collapsed }
        assertTrue("le profil a de la place", garde.planner.collapsed)
    }

    @Test fun `un tap sur un marqueur de trace range la bande du calcul`() {
        reglages { calculLocal(it) }
        val id = poseUneTrace()
        ecran()
        attend { surface.controller != null }
        ouvreLeCalcul()
        val garde = ViewModelProvider(compose.activity)[MapScreenStates::class.java]
        assertFalse("la bande est deployee avant le tap", garde.planner.collapsed)

        carte.onPickPoint?.invoke("ly$id", "0", 1.87, 43.095)
        attend { garde.planner.collapsed }
        assertTrue("l'infobulle a de la place", garde.planner.collapsed)
    }

    /**
     * Un planificateur VIDE - rien saisi, rien calcule, la position actuelle mise a part - se ferme sur un
     * seul appui, sans repli intermediaire : il n'y a rien a retrouver en le rangeant (cf.
     * RoutePlannerState.isEmpty), et le bouton de la carte doit rouvrir une feuille vierge, pas un trajet
     * qu'on croirait "en cours".
     */
    @Test fun `le retour sur un calcul vide ferme d'un seul appui`() {
        reglages { calculLocal(it) }
        ecran()
        attend { affiche(R.string.planner_title) }
        ouvreLeCalcul()

        retour()
        attend { affiche(R.string.planner_title) }
        assertFalse("la bande a disparu", texte(R.string.planner_end))

        // Le bouton rouvre une feuille vierge : rien ne distingue plus ce planificateur de celui
        // qu'on ouvrirait pour la premiere fois.
        compose.onNodeWithContentDescription(libelle(R.string.planner_title)).performClick()
        attend { texte(R.string.planner_end) }
    }

    /**
     * Le retour Android RANGE le calcul, et s'arrete la : le trajet en cours ne se perd plus.
     *
     * Il quittait le calcul d'un seul appui, emportant un trajet compose etape par etape - puis il a pose
     * une question, qu'il fallait lire et repousser. C'est le meme geste que celui qui quitte
     * l'application, donc celui qu'on fait sans y penser : il ne detruit plus rien, et le second appui
     * n'a plus rien a demander.
     */
    @Test fun `le retour range le calcul sans le perdre`() {
        reglages { calculLocal(it) }
        ecran()
        attend { affiche(R.string.planner_title) }
        ouvreLeCalcul()
        // Une frappe suffit a rendre le planificateur non vide, avant meme qu'un lieu soit choisi. Sur
        // l'arrivee : le depart porte deja "Position actuelle" (cf. ouvreLeCalcul).
        compose.onNodeWithText(libelle(R.string.planner_end)).performTextInput("Mire")

        retour()
        attend { affiche(R.string.planner_title) }
        assertFalse("la bande s'est rangee", texteBrut("Mire"))

        // Le bouton de la carte redeploie le MEME trajet : la frappe est toujours la.
        compose.onNodeWithContentDescription(libelle(R.string.planner_title)).performClick()
        attend { texteBrut("Mire") }
    }

    /** La croix de l'en-tete range elle aussi, sans rien demander ni rien perdre : c'est le meme geste que
     *  le retour, pose sur un bouton. */
    @Test fun `la croix range le calcul sans le perdre`() {
        reglages { calculLocal(it) }
        ecran()
        attend { affiche(R.string.planner_title) }
        ouvreLeCalcul()
        compose.onNodeWithText(libelle(R.string.planner_end)).performTextInput("Mire")

        compose.onNodeWithContentDescription(libelle(R.string.action_close)).performClick()
        attend { affiche(R.string.planner_title) }
        assertFalse("la bande s'est rangee", texteBrut("Mire"))
        compose.onNodeWithContentDescription(libelle(R.string.planner_title)).performClick()
        attend { texteBrut("Mire") }
    }

    private fun panneauDuTableauDeBord() =
        compose.onAllNodesWithTag("dashboard").fetchSemanticsNodes().isNotEmpty()

    /**
     * **Le bouton du tableau de bord s'efface sous son panneau**, et revient des que le panneau part -
     * range par sa poignee comme ferme par sa croix. Le panneau porte de quoi se ranger et se fermer : le
     * bouton ne ferait que doublon.
     */
    @Test fun `le bouton du tableau de bord s'efface tant que son panneau est la`() {
        // Sans bouton d'enregistrement, le tableau de bord est juste au-dessus du calcul d'itineraire.
        reglages { it.copy(offTrackAlertEnabled = true, recordingButtonEnabled = false) }
        ecran()
        attend { affiche(R.string.content_desc_dashboard) }

        compose.onNodeWithContentDescription(libelle(R.string.content_desc_dashboard)).performClick()
        attend { panneauDuTableauDeBord() }
        compose.waitForIdle()
        assertFalse("le bouton s'efface sous le panneau", affiche(R.string.content_desc_dashboard))

        // Range par sa poignee : le bouton revient, et le ramene.
        compose.onNodeWithTag("dashboard_handle").performClick()
        attend { affiche(R.string.content_desc_dashboard) }
        assertFalse(panneauDuTableauDeBord())
        compose.onNodeWithContentDescription(libelle(R.string.content_desc_dashboard)).performClick()
        attend { panneauDuTableauDeBord() }
        compose.waitForIdle()
        assertFalse(affiche(R.string.content_desc_dashboard))

        // Ferme par sa croix : le bouton revient aussi.
        compose.onNodeWithTag("dashboard_close").performClick()
        attend { affiche(R.string.content_desc_dashboard) }
        assertFalse(panneauDuTableauDeBord())
        assertFalse(TrackWatch.dashboard.value)
    }

    /**
     * **L'enregistrement est juste au-dessus du calcul d'itineraire**, le tableau de bord au-dessus de lui
     * (choix de Luc, 2026-12-10).
     */
    @Test
    @Config(qualifiers = "fr-w360dp-h760dp")
    fun `record button sits right above route planning, under the dashboard`() {
        reglages { it.copy(offTrackAlertEnabled = true, recordingButtonEnabled = true) }
        TrackRecorder.resetForTest()
        ecran()
        compose.runOnUiThread { LocationHub.setTracking(true) }
        attend { affiche(R.string.content_desc_dashboard) && affiche(R.string.recording_action_record) && affiche(R.string.planner_title) }
        fun bounds(res: Int) = compose.onAllNodesWithContentDescription(libelle(res)).fetchSemanticsNodes().first().boundsInRoot
        val dashboard = bounds(R.string.content_desc_dashboard)
        val record = bounds(R.string.recording_action_record)
        val planner = bounds(R.string.planner_title)
        assertTrue("l'enregistrement est sous le tableau de bord", dashboard.bottom <= record.top)
        assertTrue("l'enregistrement est au-dessus du calcul d'itineraire", record.bottom <= planner.top)
        // Aucun bouton entre les deux : l'ecart est celui de la colonne.
        assertTrue("l'enregistrement touche le calcul d'itineraire", planner.top - record.bottom < record.height)
    }

    /**
     * **Le bouton d'enregistrement ne bouge pas quand le tableau de bord se ferme** : decouvert par le panneau
     * qui descend, il est deja a sa place, et ne disparait plus. Par la croix comme par la poignee.
     */
    @Test
    @Config(qualifiers = "fr-w360dp-h760dp")
    fun `the record button is uncovered once, already in place`() {
        reglages { it.copy(offTrackAlertEnabled = true, recordingButtonEnabled = true) }
        TrackRecorder.resetForTest()
        ecran(fontScale = 6f)
        compose.runOnUiThread { LocationHub.setTracking(true) }
        attend { affiche(R.string.content_desc_dashboard) && affiche(R.string.recording_action_record) }
        fun recordTop(): Float? = compose.onAllNodesWithContentDescription(libelle(R.string.recording_action_record))
            .fetchSemanticsNodes().firstOrNull()?.boundsInRoot?.top
        val restingTop = recordTop()

        for (closingTag in listOf("dashboard_handle", "dashboard_close")) {
            compose.onNodeWithContentDescription(libelle(R.string.content_desc_dashboard)).performClick()
            attend { panneauDuTableauDeBord() && recordTop() == null }
            compose.waitForIdle()
            compose.mainClock.autoAdvance = false
            compose.onNodeWithTag(closingTag).performClick()
            val tops = List(40) { compose.mainClock.advanceTimeByFrame(); compose.waitForIdle(); recordTop() }
            compose.mainClock.autoAdvance = true
            compose.waitForIdle()
            val afterUncovering = tops.dropWhile { it == null }
            assertTrue("$closingTag: covered first, then shown: $tops", tops.first() == null && afterUncovering.isNotEmpty())
            assertEquals("$closingTag: $tops", setOf(restingTop), afterUncovering.toSet())
        }
    }

    /** Le bouton de suivi, remonte seul au-dessus du tableau de bord, hors de sa colonne, repond au doigt. */
    @Test
    @Config(qualifiers = "fr-w360dp-h760dp")
    fun `the follow button lifted above the dashboard still answers`() {
        reglages { it.copy(offTrackAlertEnabled = true, mapFollowPosition = false) }
        ecran(fontScale = 6f)
        compose.runOnUiThread { LocationHub.setTracking(true) }
        attend { affiche(R.string.content_desc_dashboard) && affiche(R.string.action_follow_position_on) }
        fun followTop() = compose.onNodeWithContentDescription(libelle(R.string.action_follow_position_on))
            .fetchSemanticsNode().boundsInRoot.top
        val restingTop = followTop()
        compose.onNodeWithContentDescription(libelle(R.string.content_desc_dashboard)).performClick()
        attend { panneauDuTableauDeBord() }
        compose.waitForIdle()
        assertTrue("lifted: ${followTop()} above $restingTop", followTop() < restingTop)

        compose.onNodeWithContentDescription(libelle(R.string.action_follow_position_on)).performClick()
        attend { texte(R.string.position_notice_auto_on) }
    }

    /**
     * **La bulle des points d'interet passe au-dessus des boutons de la carte** : la ou elle recouvre le
     * bouton du tableau de bord, c'est elle qui recoit le doigt.
     */
    @Test
    @Config(qualifiers = "fr-w360dp-h480dp")
    fun `the points of interest bubble covers the map buttons`() {
        reglages { it.copy(offTrackAlertEnabled = true, poiEnabled = true) }
        ecran()
        attend { affiche(R.string.content_desc_dashboard) && affiche(R.string.poi_layer_title) }
        val buttonCenter = compose.onNodeWithContentDescription(libelle(R.string.content_desc_dashboard))
            .fetchSemanticsNode().boundsInRoot.center
        compose.onNodeWithContentDescription(libelle(R.string.poi_layer_title)).performClick()
        attend { present("poi_filter_bubble") }
        compose.waitForIdle()
        val bubbleBounds = compose.onNodeWithTag("poi_filter_bubble").fetchSemanticsNode().boundsInRoot
        assertTrue("bubble $bubbleBounds over button $buttonCenter", bubbleBounds.contains(buttonCenter))

        compose.onNodeWithTag("poi_filter_bubble").performTouchInput { click(buttonCenter - bubbleBounds.topLeft) }
        compose.waitForIdle()
        assertFalse("the covered button must not react", panneauDuTableauDeBord())
    }

    /** "Reinitialiser" est le seul geste qui efface : la feuille redevient vierge, et la bande reste
     *  sous les yeux pour le trajet suivant. */
    @Test fun `reinitialiser vide le calcul et garde la bande`() {
        reglages { calculLocal(it) }
        ecran()
        attend { affiche(R.string.planner_title) }
        ouvreLeCalcul()
        compose.onNodeWithText(libelle(R.string.planner_end)).performTextInput("Mire")
        // Reinitialiser n'apparait qu'une fois un parcours calcule : on en pose un, le moteur local ne
        // repondant pas.
        val garde = ViewModelProvider(compose.activity)[MapScreenStates::class.java]
        compose.runOnUiThread {
            val points = List(10) { com.tunturo.app.domain.model.TrackPoint(5.72 + it * 0.001, 45.18, 200.0, null) }
            garde.planner.publish(com.tunturo.app.ui.planner.RouteState.Done(
                1000.0, 300.0, com.tunturo.app.domain.geo.TrackMath.compute(points)))
        }
        attend { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("planner_more")).fetchSemanticsNodes().isNotEmpty() }

        // Le menu de l'en-tete, Reinitialiser, puis la confirmation : effacer ce qu'on a compose se demande
        // deux fois. Les deux portent le meme mot ; la confirmation est celui de la boite de dialogue.
        compose.onNodeWithTag("planner_more").performClick()
        attend { texte(R.string.planner_reset) }
        compose.onNodeWithText(libelle(R.string.planner_reset)).performClick()
        attend { texte(R.string.planner_reset_confirm_title) }
        compose.onNode(hasText(libelle(R.string.planner_reset)) and hasAnyAncestor(isDialog())).performClick()
        attend { !texteBrut("Mire") }
        assertTrue("la bande est toujours deployee", texte(R.string.planner_end))
    }

    /**
     * Le depart se pre-remplit de la position actuelle des que le CAPTEUR est allume - pas besoin que le
     * suivi de la carte (le bouton "Localisation GPS") tourne pour autant.
     *
     * `suiviEteint()` coupe le suivi avant chaque test (cf. `@Before`) : `gpsActive` vaut donc deja faux
     * ici, sans qu'aucun geste de ce test ne l'allume. Seul `sensorEnabled` - la localisation allumee dans
     * le telephone, que cet environnement de test traite comme telle par defaut - explique le
     * pre-remplissage qui suit.
     */
    @Test fun `le depart part de la position sans que le suivi tourne`() {
        reglages { calculLocal(it) }
        ecran()
        attend { affiche(R.string.planner_title) }
        ouvreLeCalcul()

        val garde = ViewModelProvider(compose.activity)[MapScreenStates::class.java]
        assertEquals("le depart part d'ou l'on est, sans que le suivi ait ete allume",
            StepTarget.CurrentPosition, garde.planner.steps.first().target)
    }

    /**
     * Le travail en cours vit dans le VIEWMODEL DE L'ACTIVITE, et non dans la composition.
     *
     * C'est ce qui le fait survivre a une rotation : `MainActivity` n'annonce aucun `configChanges`, un
     * quart de tour la recree, et un `remember` repartait de zero - l'itineraire compose etape par etape
     * s'en allait sans un mot, la ou le retour Android, lui, demande avant de le perdre.
     *
     * On ne tourne pas l'ecran ici : `setContent` pose le contenu sur l'activite du test, et le recreer
     * l'emporterait avec. Ce qui se verifie est la propriete qui compte et qui, elle, est a portee - que
     * l'etat que l'ecran vient de modifier soit bien celui du magasin de l'activite, seul endroit qui
     * traverse une recreation.
     */
    @Test fun `le trajet en cours vit dans le magasin de l'activite`() {
        reglages { calculLocal(it) }
        ecran()
        attend { affiche(R.string.planner_title) }
        ouvreLeCalcul()

        val garde = ViewModelProvider(compose.activity)[MapScreenStates::class.java]
        assertTrue("le planificateur ouvert par l'ecran est celui du magasin", garde.planner.open)
        assertFalse("et il est bien deploye", garde.planner.collapsed)
    }

    // ---------- Le menu lateral ----------

    /**
     * Le burger ouvre le menu, et le menu se compose.
     *
     * Le tiroir porte l'arborescence des couches, ses recherches et ses statistiques - plusieurs centaines
     * de lignes qui ne sont montees que depuis ici. Qu'il s'ouvre sans rien lever est deja ce qu'aucun
     * test ne disait.
     */
    @Test fun `le burger ouvre le menu lateral`() {
        reglages { it.copy(sideMenuMode = "both") }
        ecran()
        attend { affiche(R.string.action_menu) }
        assertFalse("ferme au depart", alEcran(R.string.search_placeholder))

        compose.onNodeWithContentDescription(libelle(R.string.action_menu)).performClick()
        attend { alEcran(R.string.search_placeholder) }
    }

    /**
     * La barre du bas du menu porte "Importer" en toutes lettres ; le bouton carre du nouveau dossier n'a
     * qu'une icone, et son nom complet pour la lecture d'ecran (maquette du 2026-11-29). Et un dossier se
     * lit tel qu'on l'a nomme : les capitales qui l'affichaient autrefois sont tombees.
     */
    @Test fun `un dossier cree depuis le menu garde son nom tel qu'on l'a tape`() {
        reglages { it.copy(sideMenuMode = "both") }
        // La longue bibliotheque qui faisait echouer ce test une passe sur deux.
        repeat(30) { insertLibraryLayer("Trace $it", folderId = null) }
        ecran()
        attend { affiche(R.string.action_menu) }
        compose.onNodeWithContentDescription(libelle(R.string.action_menu)).performClick()
        attend { alEcran(R.string.search_placeholder) }
        assertTrue("Importer", texte(R.string.action_import))
        assertTrue("Parametres", alEcran(R.string.settings_title))

        compose.onNodeWithContentDescription(libelle(R.string.label_new_folder)).performClick()
        attend { texte(R.string.action_create) }
        val nameField = compose.onNode(hasSetTextAction() and hasAnyAncestor(isDialog()))
        nameField.performTextInput("Alpes du Nord")
        // La frappe arrivee dans le champ avant de valider : sans quoi "Creer" prend le nom par defaut.
        attend { texteBrut("Alpes du Nord") }
        compose.onNodeWithText(libelle(R.string.action_create)).performClick()
        // Une longue bibliotheque pousse la ligne hors de l'ecran, et la liste ne compose que ce qui se voit :
        // on fait defiler jusqu'au dossier, sans quoi l'attente n'aboutirait jamais.
        attend {
            compose.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() && runCatching {
                compose.onNodeWithTag("drawer_list").performScrollToNode(hasText("Alpes du Nord"))
            }.isSuccess
        }
        assertFalse("plus de capitales", texteBrut("ALPES DU NORD"))
    }

    // ---------- Le menu lateral refait (maquette validee le 2026-11-29) ----------

    private fun openDrawer() {
        reglages { it.copy(sideMenuMode = "both") }
        ecran()
        attend { affiche(R.string.action_menu) }
        compose.onNodeWithContentDescription(libelle(R.string.action_menu)).performClick()
        attend { alEcran(R.string.search_placeholder) }
    }

    private fun insertFolder(name: String): Long = runBlocking { app.repository.folders.insert(FolderEntity(name = name)) }

    private fun insertLibraryLayer(name: String, folderId: Long?, visible: Boolean = true): Long = runBlocking {
        val fileName = "drawer-${name.hashCode()}.geojson"
        java.io.File(java.io.File(app.filesDir, "layers").apply { mkdirs() }, fileName)
            .writeText("""{"type":"FeatureCollection","features":[]}""")
        app.repository.layers.insert(LayerEntity(name = name, folderId = folderId, geometryFile = fileName, visible = visible))
    }

    /**
     * Fait venir une ligne du menu a l'ecran. La liste est virtualisee : une ligne hors de l'ecran n'est
     * pas composee, et les tests precedents de la classe peuvent avoir allonge la bibliotheque.
     */
    private fun waitForTag(tag: String) {
        attend {
            runCatching { compose.onNodeWithTag("drawer_list").performScrollToNode(hasTestTag(tag)) }.isSuccess
        }
        compose.waitForIdle()
    }

    /** La recherche met la liste a plat, chaque resultat avec son dossier ; sa croix la referme et l'efface. */
    @Test fun `drawer search lists hits flat with their folder and closes on its cross`() {
        val folderId = insertFolder("Alpes")
        insertLibraryLayer("Col du Galibier", folderId)
        insertLibraryLayer("Mont Ventoux", null)
        val ventouxId = runBlocking { app.repository.layers.all().first() }.first { it.name == "Mont Ventoux" }.id
        openDrawer()
        waitForTag("layer_row_$ventouxId")

        compose.onNodeWithTag("drawer_search").performClick()
        compose.onNodeWithTag("drawer_search_field").performTextInput("galibier")
        attend { texteBrut(app.resources.getQuantityString(R.plurals.search_result_count, 1, 1)) }
        assertTrue("le dossier parent dans la ligne secondaire", texteBrut("Alpes"))
        assertFalse("ce qui ne repond pas sort de la liste", texteBrut("Mont Ventoux"))

        compose.onNodeWithTag("drawer_search_field").performTextInput("zzz")
        attend { texte(R.string.search_no_result) }

        compose.onNodeWithTag("drawer_search_close").performClick()
        waitForTag("layer_row_$ventouxId")
        assertTrue("le champ est referme", compose.onAllNodesWithTag("drawer_search_field").fetchSemanticsNodes().isEmpty())
    }

    /** L'interrupteur d'un dossier est allume des qu'une couche l'est, et l'eteindre les masque toutes. */
    @Test fun `folder switch hides every layer under it`() {
        val folderId = insertFolder("Raids")
        val shown = insertLibraryLayer("Larzac", folderId, visible = true)
        val hidden = insertLibraryLayer("Aubrac", folderId, visible = false)
        openDrawer()
        waitForTag("folder_visible_$folderId")

        compose.onNodeWithTag("folder_visible_$folderId").assertIsOn().performClick()
        // L'interrupteur se relit de la base : eteint, c'est que l'ecriture est faite.
        attend { runCatching { compose.onNodeWithTag("folder_visible_$folderId").assertIsOff(); true }.getOrDefault(false) }
        assertEquals(false, runBlocking { app.repository.layers.byId(shown)?.visible })
        assertEquals(false, runBlocking { app.repository.layers.byId(hidden)?.visible })
    }

    /** Toucher un itineraire le cadre sur la carte : le menu se referme pour la montrer. */
    @Test fun `tapping a route closes the drawer to show it`() {
        val id = insertLibraryLayer("Boucle du Plantaurel", null)
        openDrawer()
        waitForTag("layer_row_$id")
        compose.onNodeWithTag("layer_row_$id").performClick()
        attend { !alEcran(R.string.search_placeholder) }
    }

    /** "Supprimer" demande confirmation : rien ne part avant le second appui. */
    @Test fun `deleting a route asks for confirmation first`() {
        val id = insertLibraryLayer("Sortie du dimanche", null)
        openDrawer()
        waitForTag("layer_menu_$id")
        compose.onNodeWithTag("layer_menu_$id").performClick()
        compose.onNode(hasText(libelle(R.string.action_delete)) and hasAnyAncestor(isPopup())).performClick()
        attend { texte(R.string.dialog_delete_layer_title) }
        assertNotNull("pas encore supprime", runBlocking { app.repository.layers.byId(id) })

        compose.onNodeWithTag("delete_layer_confirm").performClick()
        attend { runBlocking { app.repository.layers.byId(id) } == null }
    }

    /** "Deplacer..." est de retour dans le menu d'un itineraire, alternative au glisser-deposer. */
    @Test fun `route menu offers move to a folder`() {
        val folderId = insertFolder("Projets")
        val id = insertLibraryLayer("Valence - Madrid", null)
        openDrawer()
        waitForTag("layer_menu_$id")
        compose.onNodeWithTag("layer_menu_$id").performClick()
        compose.onNode(hasText(libelle(R.string.action_move)) and hasAnyAncestor(isPopup())).performClick()
        attend { texte(R.string.dialog_move_to_title) }
        compose.onNode(hasText("Projets") and hasAnyAncestor(isDialog())).performClick()
        attend { runBlocking { app.repository.layers.byId(id)?.folderId } == folderId }
    }
}
