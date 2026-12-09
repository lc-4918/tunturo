package com.tunturo.app.ui.routes

import com.tunturo.app.domain.geo.RecordingPhase
import com.tunturo.app.domain.geo.ResumeMode
import com.tunturo.app.ui.recording.RecordButtonIcon
import com.tunturo.app.ui.recording.RecordingMenuBubble
import com.tunturo.app.ui.recording.recordButtonShown
import com.tunturo.app.ui.recording.RecordingControls
import com.tunturo.app.ui.recording.recordingNoticeText
import androidx.compose.material3.MaterialTheme
import com.tunturo.app.data.db.BasemapControlMode
import com.tunturo.app.ui.offline.RoutingDownloadIndicator
import com.tunturo.app.ui.offline.routingDownloadIndicatorShown
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.filled.LocationSearching
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.tunturo.app.domain.model.RoutingProfile
import com.tunturo.app.geocode.NetworkStatus
import com.tunturo.app.net.ServiceUrl
import com.tunturo.app.routing.BrouterLocal
import com.tunturo.app.domain.model.PoiFilters
import com.tunturo.app.ui.poi.PoiFilterBubbleAnchored
import com.tunturo.app.ui.poi.PoiState
import kotlin.math.hypot
import kotlinx.coroutines.delay
import com.tunturo.app.ui.components.MapPromptBar
import com.tunturo.app.location.LocationHub
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.tunturo.app.R
import com.tunturo.app.data.db.SettingsEntity
import com.tunturo.app.map.offline.OfflineDownloadState
import com.tunturo.app.ui.components.MapController
import com.tunturo.app.ui.edit.TrackEditState
import com.tunturo.app.ui.geocode.GeocodeSearchBar
import com.tunturo.app.ui.geocode.GeocodeSearchState
import com.tunturo.app.ui.location.LocationControls
import com.tunturo.app.ui.measure.TrackMeasureState
import com.tunturo.app.ui.offline.OfflineMinimizedButton
import com.tunturo.app.ui.planner.RoutePlannerState
import kotlin.math.roundToInt

/**
 * Les deux barres de boutons du haut de la carte, et ce qu'elles ouvrent.
 *
 * **Pourquoi deux composables et non un.** Les deux coins ne parlent pas de la meme chose. Celui de
 * gauche porte les FONCTIONS - le menu, la position, la recherche, la mesure, la retouche : de quoi
 * ouvrir un mode qui va occuper l'ecran. Celui de droite porte ce qui regarde la CARTE elle-meme -
 * remettre le nord en haut, lire la legende du fond, changer de fond. Les separer leur donne a chacun la
 * demi-douzaine de parametres qui les concerne, la ou un composable unique en aurait pris dix-sept.
 */

/**
 * Ce que les commandes du haut ouvrent : la legende d'un fond, et le gestionnaire de couches.
 *
 * Deux panneaux qui ne s'ouvrent que d'ici, et dont rien d'autre dans l'ecran ne decide. [legendAnchor]
 * est le coin haut-gauche du bouton "info", releve a la pose : la legende s'y adosse sans avoir a
 * supposer une largeur de barre, qui varie avec les boutons affiches.
 */
@Stable
class MapChromeState {
    var basemapControlOpen by mutableStateOf(false)
    var legendOpen by mutableStateOf(false)
    var legendAnchor by mutableStateOf(IntOffset.Zero)
}

/**
 * La colonne de gauche, de haut en bas : menu, recherche de lieu, points d'interet, mesure, retouche. Un
 * bouton masque dans les reglages ne laisse pas de place vide, le burger compris.
 *
 * @param burgerVisible le bouton de menu s'affiche : faux quand le menu ne s'ouvre qu'au balayage du bord.
 */
@Composable
internal fun BoxScope.MapTopLeftControls(
    settings: SettingsEntity,
    chrome: MapChrome,
    insets: MapInsetsState,
    controller: MapController,
    location: LocationControls,
    geo: GeocodeSearchState,
    measure: TrackMeasureState,
    planner: RoutePlannerState,
    edit: TrackEditState,
    vm: MainViewModel,
    offlineDownload: OfflineDownloadState?,
    burgerVisible: Boolean,
    poi: PoiState,
    /** Les categories de points d'interet retenues, et de quoi les changer : la bulle du bouton POI. */
    poiFilters: PoiFilters,
    onPoiFilters: (PoiFilters) -> Unit,
    /** La mise de cote de la couche, a enregistrer (cf. MainViewModel.savePoiMasked). */
    onPoiMasked: (Boolean) -> Unit,
    onMenu: () -> Unit,
    onGeocodeTap: () -> Unit,
) {
    val density = LocalDensity.current
    // Ou se trouve le bouton des points d'interet, en pixels de la racine (cf. le bouton, plus bas).
    var poiButtonRightPx by remember { mutableIntStateOf(0) }
    var poiButtonTopPx by remember { mutableIntStateOf(0) }
    var poiButtonHeightPx by remember { mutableIntStateOf(0) }
    // Colonne des boutons du coin haut-gauche : la barre habituelle, puis le bouton de recherche
    // de lieu juste dessous, à l'écart vertical qui sépare déjà le burger du bouton GPS.
    //
    // Les icones sont toutes AU TRAIT. Ce n'est pas une preference de style : le menu, la
    // loupe et la regle le sont deja dans le jeu plein de Material - ce sont des dessins
    // lineaires par nature -, tandis que l'epingle, le marteau et le panneau de direction y
    // sont des aplats. Melangees, trois taches pleines cotoyaient quatre traits dans la meme
    // colonne. Leurs variantes "Outlined" remettent tout le monde au meme poids.
    Column(
        Modifier.align(Alignment.TopStart).statusBarsPadding().padding(8.dp)
            .onGloballyPositioned { insets.topControlsPx = it.size.height },
        verticalArrangement = Arrangement.spacedBy(MapControlSpacing),
    ) {
        /*
         * La rangee du burger n'est posee que si elle porte quelque chose : vide, elle gardait sa place dans
         * la colonne (l'ecart de l'arrangement s'ajoute meme apres un enfant de hauteur nulle), et la
         * recherche commencait plus bas que le bouton des couches, en face.
         */
        val offlineMinimized = offlineDownload?.minimized == true
        if (topLeftRowShown(burgerVisible, offlineMinimized, routingDownloadIndicatorShown())) Row(
            horizontalArrangement = Arrangement.spacedBy(MapControlSpacing),
        ) {
            if (burgerVisible) {
                IconButton(onClick = onMenu, modifier = chrome.buttonBackground) {
                    MapButtonIcon(chrome, Icons.Filled.Menu, MapGlyphs.Menu, stringResource(R.string.action_menu))
                }
            }
            /*
             * Une lecture nue, sans defaut recopie ici : les reglages ne sont plus nullables
             * (cf. MainViewModel.settings), et une ligne pas encore lue rend les defauts de
             * l'entite - donc "oui" pour ce bouton.
             *
             * Ce chemin-la a coute cher. Les reglages valaient null le temps que Room reponde,
             * et trois lectures traitaient l'inconnu comme un "non" alors que le defaut du
             * reglage est "oui". Un testeur l'a decrit sans le savoir : plus de repere, et "le
             * bouton a disparu". Le processus tue en cours de sortie, l'ecran rallume,
             * l'activite recreee - et la carte ne portait plus QUE le burger. Le type ne peut
             * plus dire "je ne sais pas", et la faute ne peut plus s'ecrire.
             */
            // Popup de progression réduite : un bouton de la carte, à anneau de progression, à droite de
            // l'emplacement du bouton GPS, dans la même barre (donc même espacement latéral de 4.dp).
            offlineDownload?.takeIf { it.minimized }?.let { dl ->
                OfflineMinimizedButton(state = dl, fg = chrome.fg, onClick = { vm.setOfflineDownloadMinimized(false) },
                    modifier = chrome.buttonBackground)
            }
            // Les donnees d'itineraire hors ligne, telechargees depuis les reglages : meme bouton, juste
            // apres - les deux transferts peuvent courir en meme temps.
            RoutingDownloadIndicator(fg = chrome.fg, background = chrome.buttonBackground)
        }
        // La recherche de lieu ouvre sa barre de saisie juste dessous : elle reste donc dans la
        // colonne du haut, là où la barre a la place de se déplier.
        if (settings.geocodingEnabled) {
            IconButton(onClick = onGeocodeTap, modifier = chrome.buttonBackground) {
                // Loupe posée sur un globe, et non la cible de visée d'avant : celle-ci disait
                // "se repérer", quand ce bouton cherche un lieu par son nom. Le globe distingue
                // au passage cette recherche-là d'une recherche de texte dans l'application.
                MapButtonIcon(chrome, Icons.Filled.Search, MapGlyphs.Search, stringResource(R.string.content_desc_geocode_search))
            }
        }
        /*
         * Points d'interet : le bouton OUVRE LA BULLE ou l'on choisit ce qu'on veut voir.
         *
         * Il allumait la couche, et les vingt-sept categories se cochaient dans Reglages >
         * Trajets - c'est-a-dire a quatre gestes de la carte, dans un ecran qui recouvre
         * justement ce qu'on essaie de regarder. Or choisir ses points d'interet est un geste
         * de terrain : on cherche un camping en fin d'apres-midi, un point d'eau a la montee.
         *
         * Il n'allume donc plus rien : la couche suit le filtre, et tout masquer l'eteint (cf.
         * PoiFilters). La pastille reste bleue tant que la couche est affichee, comme le suivi
         * de position et l'alerte d'eloignement le font pour la leur - et la bulle ouverte le
         * dit aussi, le bouton restant visible dessous.
         *
         * Un marque-page, et non l'epingle : celle-ci est deja le dessin des marqueurs que ce
         * bouton COMMANDE, et celui du bouton GPS juste a cote - trois epingles pour trois
         * choses differentes. Le marque-page dit ce qu'on cherche ici, des endroits qu'on
         * retient le long du parcours.
         *
         * Dans la colonne de gauche, entre la recherche de lieu et la mesure, avec ou sans burger : il
         * etait dans le coin bas-droit, avec les commandes du suivi.
         */
        if (settings.poiEnabled) {
            /*
             * Le bouton DIT OU IL EST, et la bulle se pose a cote depuis la racine de l'ecran
             * (cf. plus bas). Posee DANS le bouton, elle elargissait la colonne entiere.
             *
             * Trois mesures suffisent a la reposer : le bord DROIT du bouton, ou vient s'appuyer
             * le bord gauche de la bulle, son bord HAUT, que la bulle epouse, et sa hauteur, pour
             * que la pointe vise son centre.
             */
            IconButton(
                onClick = { poi.toggleBubble() },
                modifier = chrome.buttonBackground(poi.visible || poi.bubbleOpen).onGloballyPositioned {
                    val p = it.positionInRoot()
                    poiButtonRightPx = p.x.toInt() + it.size.width
                    poiButtonTopPx = p.y.toInt()
                    poiButtonHeightPx = it.size.height
                },
            ) {
                val teinte = chrome.buttonForeground(poi.visible || poi.bubbleOpen)
                /*
                 * L'attente prend la place du pictogramme, DANS le bouton.
                 *
                 * Le chargement ne se voyait nulle part : on deplacait la carte et les
                 * marqueurs arrivaient une seconde ou deux plus tard, sans que rien n'ait dit
                 * qu'on les cherchait. Ici, la ou l'on vient de taper.
                 *
                 * Exactement la taille du pictogramme qu'il remplace (24 dp, la taille par
                 * defaut d'une icone Material) : un rond plus petit ferait sauter le bouton a
                 * chaque requete, et c'est le genre de tressautement qu'on remarque bien plus
                 * que l'attente elle-meme.
                 */
                if (poi.loading) {
                    CircularProgressIndicator(
                        Modifier.size(PoiButtonIconSize), color = teinte, strokeWidth = 2.dp,
                    )
                } else {
                    MapButtonIcon(
                        chrome, Icons.Outlined.BookmarkBorder, MapGlyphs.Bookmark, stringResource(R.string.poi_layer_title),
                        lit = poi.visible || poi.bubbleOpen, tint = teinte,
                    )
                }
            }
        }
        // Sous les points d'interet, et a leur place quand ils sont masques : la colonne se resserre
        // d'elle-meme, aucun bouton ne reserve son rang.
        // Reste a sa place pendant le choix des points, et s'y allume en bleu comme le GPS : il disparaissait,
        // et l'on ne savait plus ni que la mesure etait en cours, ni comment l'arreter autrement que par la
        // croix de la bande. Un second appui l'arrete, comme cette croix.
        if (settings.trackMeasureEnabled) {
            IconButton(onClick = {
                if (measure.picking) {
                    measure.closeBand()
                } else {
                    // Le bas de l'écran revient à la bande de consigne : le profil se ferme, le
                    // planificateur se replie dans son coin (son trajet, lui, est conservé).
                    vm.closeProfile()
                    if (planner.open) planner.collapseOrClose()
                    measure.open()
                }
            }, modifier = chrome.buttonBackground(measure.picking)) {
                MapButtonIcon(chrome, Icons.Filled.Straighten, MapGlyphs.Ruler, stringResource(R.string.measure_title),
                    lit = measure.picking)
            }
        }
        // Retouche des traces : un bouton, et non une barre permanente. Ouvrir le mode est un
        // geste conscient - il detourne les taps de la carte, qui n'ouvrent plus de profil tant
        // qu'un outil attend son point. Dans la colonne de gauche, sous le burger, avec les
        // deux autres fonctions qui s'ouvrent en mode.
        if (settings.trackEditEnabled) {
            IconButton(onClick = { edit.toggleBar() }, modifier = chrome.buttonBackground(edit.open)) {
                MapButtonIcon(
                    // Un crayon plutot qu'un marteau : deux traits contre une silhouette
                    // pleine d'outils croises, illisible a 22 dp au-dessus d'une carte.
                    chrome, Icons.Outlined.Edit, MapGlyphs.Pencil, stringResource(R.string.edit_toolbar),
                    lit = edit.open,
                )
            }
        }
        if (geo.searchOpen) {
            GeocodeSearchBar(
                query = geo.query, results = geo.results, searching = geo.searching,
                onQueryChange = { geo.query = it },
                onPick = { place ->
                    geo.select(place)
                    // Un lieu cherche par son nom alimente l'historique du planificateur : le
                    // chercher est deja dire qu'il nous interesse, et le retaper demain dans un
                    // champ d'etape serait refaire le meme travail (cf. PlannerHistory).
                    vm.rememberPlannerPlace(place)
                    controller.centerOnAtLeast(place.lat, place.lon, GeocodeMinZoom)
                },
                onClose = { geo.closeSearch() },
            )
        }
    }

    /*
     * La bulle des points d'interet, SOEUR de la colonne et non son enfant : posee sur la racine de
     * l'ecran, elle s'etend a droite du bouton sans elargir la colonne, et le doigt l'atteint - un contenu
     * dessine hors des limites de son parent ne recoit pas les touchers.
     *
     * Deux marges la posent : son bord gauche contre le bord droit du bouton, son haut contre celui du
     * bouton.
     *
     * Au premier plan de la carte (demande de Luc) : le coin bas-droit, le tableau de bord, le profil et la
     * bande du calcul sont declares apres elle et la recouvraient. Le gestionnaire de couches, pose hors de
     * la carte, passe toujours au-dessus.
     */
    if (settings.poiEnabled && poiButtonHeightPx > 0) {
        Box(
            Modifier.align(Alignment.TopStart).zIndex(PoiFilterBubbleZIndex).padding(
                start = with(density) { poiButtonRightPx.toDp() },
                top = with(density) { poiButtonTopPx.toDp() },
            ),
        ) {
            PoiFilterBubbleAnchored(
                open = poi.bubbleOpen,
                filters = poiFilters,
                onFilters = onPoiFilters,
                onClose = { poi.closeBubble() },
                masked = poi.masked,
                onToggleMask = { onPoiMasked(poi.toggleMask()) },
                // Le centre du bouton, mesure depuis son haut : la pointe le vise.
                tailFromTop = with(density) { (poiButtonHeightPx / 2).toDp() },
            )
        }
    }
}

/** Au-dessus de tout ce que la carte porte, reste a zero. */
private const val PoiFilterBubbleZIndex = 1f

/**
 * La rangee du haut de la colonne de gauche est-elle posee : seulement si elle porte le burger ou un
 * temoin de telechargement. Vide, elle laisserait un trou au-dessus de la recherche.
 */
internal fun topLeftRowShown(burgerVisible: Boolean, offlineMinimized: Boolean, routingIndicatorShown: Boolean): Boolean =
    burgerVisible || offlineMinimized || routingIndicatorShown

/**
 * La rangee de droite : remise du nord en haut, legende du fond, gestionnaire de couches.
 *
 * @param bearing l'orientation de la carte en degres ; le bouton du nord n'apparait qu'une fois tournee.
 */
@Composable
internal fun BoxScope.MapTopRightControls(
    settings: SettingsEntity,
    chrome: MapChrome,
    chromeState: MapChromeState,
    controller: MapController,
    bearing: Double,
    activeLegends: List<String>,
) {
    // réinitialisation de l'orientation (visible seulement si la carte est tournée) + Basemap Control
    Row(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(MapControlSpacing)) {
        if (kotlin.math.abs(bearing) > 0.5) {
            IconButton(onClick = { controller.resetNorth() }, modifier = chrome.buttonBackground) {
                MapButtonIcon(chrome, Icons.Filled.ArrowUpward, MapGlyphs.North, stringResource(R.string.action_reset_north),
                    modifier = Modifier.graphicsLayer { rotationZ = -bearing.toFloat() })
            }
        }
        // Légende du fond affiché, s'il en fournit une (cf. ProviderEntity.legendAsset) : à
        // gauche du gestionnaire de couches, l'image se déployant vers la gauche depuis ici.
        // Le bouton reporte sa position : la légende s'y adosse sans supposer de largeur de
        // barre, celle-ci variant selon les boutons affichés (nord, gestionnaire de couches).
        if (activeLegends.isNotEmpty()) {
            IconButton(
                onClick = { chromeState.legendOpen = !chromeState.legendOpen },
                modifier = Modifier.onGloballyPositioned {
                    val p = it.positionInRoot()          // coin haut-gauche du bouton
                    chromeState.legendAnchor = IntOffset(p.x.roundToInt(), p.y.roundToInt())
                },
            ) {
                MapButtonIcon(chrome, Icons.Outlined.Info, MapGlyphs.Info, stringResource(R.string.content_desc_basemap_legend))
            }
        }
        if (BasemapControlMode.buttonVisible(settings.basemapControlMode)) {
            IconButton(onClick = { chromeState.basemapControlOpen = true }, modifier = chrome.buttonBackground) {
                // Outlined plutôt que Filled : la version pleine a sa couche du haut remplie
                // en noir, ce qui contraste avec les autres boutons de la carte (tous en contour).
                MapButtonIcon(chrome, Icons.Outlined.Layers, MapGlyphs.Layers, stringResource(R.string.content_desc_basemap_control))
            }
        }
    }
}

/** Zoom minimal garanti sur le lieu trouvé, un zoom plus serré étant conservé. À 12, la ville et ses
 *  abords tiennent à l'écran : de quoi situer l'épingle, sans plonger sur une adresse à la parcelle. */
internal const val GeocodeMinZoom = 12.0

/**
 * Les commandes du coin bas-droit, a portee du pouce : recentrage, enregistrement, tableau de bord,
 * planificateur. Les points d'interet sont passes dans la colonne de gauche (cf. MapTopLeftControls).
 *
 * **Position FIXE**, a la seule barre de navigation pres : contrairement a l'echelle graphique, elles ne
 * se rangent pas au-dessus de ce qui occupe le bas. Un bouton qui saute de trois cents pixels a
 * l'ouverture d'un panneau se cherche a chaque fois ; il vaut mieux qu'il attende sous lui, la ou la main
 * l'a laisse. C'est la difference entre une lecture, qui doit rester lisible, et une cible, qui doit
 * rester ou on l'a laissee.
 *
 * Posees AVANT ce qui occupe le bas, donc DESSOUS : la bande du planificateur, les consignes de saisie et
 * le profil les recouvrent au lieu de les pousser.
 *
 * Aucun bouton ne quitte la colonne pendant qu'un panneau est la : elle changerait de hauteur, et les boutons
 * sauteraient d'un cran au moment ou le panneau les decouvre.
 *
 * @param dashboardOpen le tableau de bord est ouvert, et sa croix n'a pas ete touchee : son bouton est allume.
 * @param alerting la trace suivie est perdue de vue : le bouton passe au rouge.
 * @param dashboardPx la hauteur du tableau de bord affiche. Seul le bouton de suivi remonte, de quoi rester
 *   au-dessus de lui (cf. [followLiftPx]) ; les autres s'effacent dessous, sans bouger.
 */
@Composable
internal fun BoxScope.MapBottomRightControls(
    settings: SettingsEntity,
    chrome: MapChrome,
    controller: MapController,
    location: LocationControls,
    planner: RoutePlannerState,
    vm: MainViewModel,
    routingUrl: String,
    dashboardEnabled: Boolean,
    dashboardOpen: Boolean,
    alerting: Boolean,
    dashboardPx: Int,
    /** L'enregistrement de trace : son bouton, et le bandeau qui dit ce qu'il vient de faire. */
    recording: RecordingControls,
    moveTick: Int,
    idleTick: Int,
    maxWidthPx: Int,
    maxHeightPx: Int,
    onDashboardTap: () -> Unit,
    onNoRouteData: () -> Unit,
    /** Un panneau occupe le bas de l'ecran (cf. LayerWaysViewerLayer) : la colonne s'efface, comme
     *  devant la bande deployee du planificateur. */
    bottomPanelOpen: Boolean = false,
    /** Le haut de ce qui recouvre le coin - profil ou infos du point, bande du planificateur, tableau de
     *  bord (cf. MapInsetsState.bottomRightCoverPx) : les boutons qui passent dessous s'effacent un a un,
     *  et reparaissent un a un quand il se retire. Null si rien ne le recouvre. */
    coverTopPx: Int? = null,
    /** Ce qui recouvre le bouton de suivi : [coverTopPx] sans le tableau de bord, au-dessus duquel il
     *  reste toujours (cf. MapInsetsState.followCoverPx). */
    followCoverTopPx: Int? = coverTopPx,
    /** La bande rangee va se redeployer : fermer ce qu'elle recouvrirait (cf. closeUnderPlanner). */
    onReopenPlanner: () -> Unit = { vm.closeProfile() },
) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    /*
     * Arme le recentrage auto et ramene la carte sur la position : l'appui sur le bouton de suivi eteint,
     * et le demarrage ou la reprise d'un enregistrement - on enregistre pour avancer, la carte doit suivre.
     *
     * Le silence d'apres-geste est leve : le geste, c'est cet appui, et faire attendre cinq secondes celui
     * qui vient de demander a etre suivi laisserait croire que l'appui n'a rien fait. Sans position encore
     * recue (capteur qu'on vient d'allumer), le suivi continu centre a la premiere.
     */
    val followAndRecenter: () -> Unit = {
        vm.setMapFollowPosition(true)
        location.clearUserGesture()
        location.recenterOnGps()
    }
    /*
     * Ou se trouve le bouton d'enregistrement, en pixels de la racine : son bord gauche et son bord bas. Sa
     * bulle "Pause / Terminer" s'y accroche sans etre son enfant - la mettre dedans elargissait la colonne.
     */
    var recordButtonLeftPx by remember { mutableIntStateOf(0) }
    var recordButtonBottomPx by remember { mutableIntStateOf(0) }
    // Position hors du centre de la carte : c'est ce qui distingue les deux etats ALLUMES du bouton
    // de suivi - la position est-elle deja revenue sous la croix, ou le silence d'apres-geste
    // court-il encore (cf. MapFollow.tapAction).
    //
    // Mesuré à l'écran plutôt que sur les coordonnées : la question est "la position est-elle
    // au milieu de ce que je vois", et sa réponse doit valoir à tout zoom. Suivie à chaque
    // image du déplacement (moveTick), comme les infobulles.
    val centerTolPx = with(density) { 16.dp.toPx() }
    val viewCenterX = maxWidthPx / 2f
    // Le centre de l'espace laisse au-dessus du tableau de bord : c'est la que le recentrage pose la
    // position (cf. MapController.centerOn).
    val viewCenterY = MapFollow.visibleCenterY(maxHeightPx, dashboardPx)
    val positionCentered = remember(location.lastUserLocation, moveTick, idleTick, viewCenterX, viewCenterY) {
        location.lastUserLocation?.let { (la, lo) -> controller.screenOf(lo, la) }?.let { p ->
            hypot(p.x - viewCenterX, p.y - viewCenterY) <= centerTolPx
        } ?: false
    }
    // Commandes du coin bas-droit, à portée du pouce : le suivi de la position, puis le
    // planificateur au plus près du coin - c'est celui qui reste, l'autre n'apparaissant que le
    // capteur allumé, et un bouton qui change de place au gré du GPS se chercherait à chaque fois.
    //
    // Position FIXE, à la seule barre de navigation près : elles ne se rangent pas au-dessus de
    // ce qui occupe le bas (profil, bande du planificateur), contrairement à l'échelle. Un
    // bouton qui saute de trois cents pixels à l'ouverture d'un panneau se cherche à chaque
    // fois ; il vaut mieux qu'il attende sous lui, là où la main l'a laissé.
    //
    // Posées AVANT tout ce qui occupe le bas, donc DESSOUS : la bande du planificateur, les
    // consignes de saisie et le profil les recouvrent au lieu de les pousser. Elles restent
    // au-dessus des infobulles, elles, qui ne doivent pas rendre un bouton intouchable.
    // Meme ecart sous le dernier bouton qu'entre les deux : la colonne se lit alors d'un
    // bloc, sans que le bas de l'ecran serre plus que ses propres intervalles. La barre de
    // navigation l'emporte si elle est plus haute - un bouton ne se glisse pas dessous.
    val navBottomDp = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    /*
     * La colonne ne s'efface en bloc que devant le panneau d'un affichage VIEWER du planificateur et devant
     * celui des voies d'une couche. Sous la bande du planificateur et sous le tableau de bord, chaque
     * bouton s'efface quand le panneau le recouvre et reparait des que le panneau le degage (cf.
     * CoverableButton) : effacee en bloc, la colonne reapparaissait d'un coup, une fois la bande rangee,
     * sur une carte deja degagee depuis longtemps sous les boutons du haut.
     */
    val columnBottomPadding = maxOf(MapControlSpacing, navBottomDp)
    // Le bas du bouton de suivi a sa place habituelle, mesure depuis le bas de la colonne : ce dont il doit
    // remonter pour se poser au-dessus du tableau de bord ne depend pas du decalage deja applique.
    var followFromColumnBottomPx by remember { mutableIntStateOf(0) }
    var columnCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val followLift = if (!location.gpsActive) 0 else with(density) {
        followLiftPx(
            dashboardPx = dashboardPx,
            gapPx = MapControlSpacing.roundToPx(),
            columnBottomPaddingPx = columnBottomPadding.roundToPx(),
            followFromColumnBottomPx = followFromColumnBottomPx,
        )
    }
    if (!(planner.expanded && planner.viewer != null) && !bottomPanelOpen) Column(
        Modifier.align(Alignment.BottomEnd)
            /*
             * A sa place, que le tableau de bord soit la ou non : il ne pousse plus les boutons, qui se
             * cherchaient a chaque ouverture. Ceux qu'il recouvre s'effacent, sauf le suivi de la position
             * - c'est lui qui ramene la carte au-dessus du panneau -, qui remonte seul, juste ce qu'il faut.
             */
            .padding(end = 8.dp, bottom = columnBottomPadding)
            .onGloballyPositioned { columnCoordinates = it },
        verticalArrangement = Arrangement.spacedBy(MapControlSpacing),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        /*
         * Le suivi de la carte, allume et eteint DEPUIS LA CARTE.
         *
         * **Un interrupteur, la ou il n'y avait qu'un recentrage.** Le bouton ne paraissait que la
         * position sortie du centre, et ne savait faire qu'une chose : y revenir. Couper le suivi, lui,
         * demandait d'ouvrir le menu, les reglages, l'onglet Carte - pour un geste qu'on fait chaque fois
         * qu'on veut lire la carte ailleurs qu'a l'endroit ou l'on se tient, c'est-a-dire tout le temps.
         * Un testeur l'a dit sans detour : "c'est pas bien pratique".
         *
         * **Present des que le capteur tourne**, et non plus seulement hors centre : un interrupteur qui
         * disparait quand il est "au repos" ne s'eteint jamais, puisqu'il n'y a rien a toucher au moment
         * precis ou la carte est centree sur soi.
         *
         * **Il DIT l'etat**, au trait bleu du suivi comme les autres commandes de la carte. C'est la
         * seconde moitie du meme retour de terrain : le suivi se suspendait tout seul - bande du
         * planificateur, profil d'une trace, infobulle ouverte, silence d'apres-geste - sans que rien a
         * l'ecran ne le dise, et un suivi qu'on croit allume alors qu'il est en pause se raconte
         * exactement comme une panne.
         *
         * **Trois etats, un seul bouton** (cf. MapFollow.tapAction, qui porte la regle et sa raison) : il
         * allume et recentre, il ramene la position sans toucher au reglage tant qu'elle n'est pas
         * revenue, il eteint une fois qu'elle est centree. Le recentrage seul - ce que ce bouton savait
         * faire avant - garde ainsi sa place, la ou il sert : pendant le silence d'apres-geste.
         *
         * Rallumer et ramener levent tous deux ce silence, le geste en question etant ce bouton-ci (cf.
         * LocationControls.clearUserGesture). Eteindre ne deplace rien - la carte reste ou elle est,
         * c'est bien pour la lire la qu'on vient de couper.
         *
         * Le planificateur, lui, ne bouge pas pour autant : la colonne est alignee en bas, et c'est ce
         * bouton-ci qui s'ajoute ou se retire par le haut.
         *
         * Il dit l'etat reel des le retour de la colonne (bande reduite ou fermee) - inactif si le suivi
         * ne l'etait pas deja, actif mais decentre si le capteur a tourne sans que la camera n'ait pu
         * suivre, la bande deployee lui en ayant empeche l'occasion (cf. LocationControls.startGps).
         */
        if (location.gpsActive) CoverableButton(
            followCoverTopPx,
            Modifier.onGloballyPositioned { follow ->
                val column = columnCoordinates?.takeIf { it.isAttached } ?: return@onGloballyPositioned
                followFromColumnBottomPx =
                    (column.size.height - column.localBoundingBoxOf(follow, clipBounds = false).bottom).roundToInt()
            }
                // Apres la mesure, qui reste celle de sa place habituelle. Un decalage de placement : il suit
                // le panneau a chaque image sans remettre la colonne en page.
                .offset { IntOffset(0, -followLift) },
        ) {
            val suit = settings.mapFollowPosition
            val geste = MapFollow.tapAction(following = suit, positionCentered = positionCentered)
            IconButton(
                onClick = {
                    // L'etat obtenu est annonce en bas de l'ecran : la teinte du bouton seule ne
                    // suffisait pas a dire que la carte reviendrait d'elle-meme (cf. PositionNotice).
                    location.showPositionNotice(MapFollow.tapNotice(geste))
                    when (geste) {
                        MapFollow.FollowTap.ARM -> followAndRecenter()
                        MapFollow.FollowTap.RECENTER -> {
                            location.clearUserGesture()
                            location.recenterOnGps()
                        }
                        // Eteindre ne deplace rien : la carte reste ou elle est, c'est bien pour la
                        // lire la qu'on vient de couper.
                        MapFollow.FollowTap.DISARM -> vm.setMapFollowPosition(false)
                    }
                },
                // Le liseré ne tourne que tant que la carte doit revenir sur la position : suivi arme ET
                // position hors du centre. Recentree, le bouton reste allume, immobile.
                modifier = chrome.buttonBackground(suit, sweeping = suit && !positionCentered),
            ) {
                if (chrome.raised) {
                    // En relief, la cible au trait dit les memes trois etats : vide ou pleine selon que la
                    // position est sous la croix, face claire et liseré quand le suivi est arme.
                    MapButtonIcon(
                        chrome, Icons.Filled.LocationSearching,
                        if (suit && positionCentered) MapGlyphs.LocateCentered else MapGlyphs.Locate,
                        stringResource(
                            when (geste) {
                                MapFollow.FollowTap.ARM -> R.string.action_follow_position_on
                                MapFollow.FollowTap.RECENTER -> R.string.action_center_on_location
                                MapFollow.FollowTap.DISARM -> R.string.action_follow_position_off
                            },
                        ),
                        lit = suit,
                    )
                } else Box(contentAlignment = Alignment.Center) {
                    Icon(
                        // DEUX axes, chacun deja significatif dans cette colonne : la TEINTE dit si le
                        // suivi est arme - bleu comme la cloche, les points d'interet et le
                        // planificateur -, et le DESSIN dit si la position est sous la croix. La croix
                        // pleine est celle du repere qu'elle tient au centre ; vide, elle dit que la
                        // position est ailleurs et que l'appui va l'y ramener.
                        if (suit && positionCentered) Icons.Filled.MyLocation
                        else Icons.Filled.LocationSearching,
                        stringResource(
                            when (geste) {
                                MapFollow.FollowTap.ARM -> R.string.action_follow_position_on
                                MapFollow.FollowTap.RECENTER -> R.string.action_center_on_location
                                MapFollow.FollowTap.DISARM -> R.string.action_follow_position_off
                            },
                        ),
                        tint = chrome.buttonForeground(suit),
                    )
                    // Disque central en primary, la couleur des boutons : la carte tient le repere au centre
                    // de l'ecran, et le bouton le porte. Le seul des trois etats ou il y a un point
                    // sous la croix - les deux autres portent la croix vide.
                    if (suit && positionCentered) {
                        val dotColor = MaterialTheme.colorScheme.primary
                        Canvas(Modifier.size(MyLocationDotSize)) { drawCircle(color = dotColor) }
                    }
                }
            }
        }
        /*
         * Le tableau de bord, au-dessus de l'enregistrement : il sert PENDANT la sortie, et le pouce
         * le trouve au même endroit que le reste.
         *
         * **Le dessin est celui d'un compteur** : le bouton ouvre les chiffres de la sortie - vitesse,
         * distance, dénivelé -, et le suivi d'une trace n'en est plus qu'une partie, qui se fait seule.
         *
         * Il se lit à la couleur de son dessin, comme les autres commandes de la carte : gris fermé, bleu
         * ouvert, rouge quand on s'est écarté de la trace suivie, cloche armée - la bannière du haut dit
         * alors de combien, mais le bouton l'annonce déjà à qui regarde la carte.
         */
        if (dashboardEnabled) CoverableButton(coverTopPx) {
            IconButton(onClick = { onDashboardTap() }, modifier = chrome.buttonBackground(dashboardOpen)) {
                MapButtonIcon(
                    chrome, Icons.Filled.Speed, MapGlyphs.Gauge,
                    stringResource(R.string.content_desc_dashboard),
                    lit = dashboardOpen,
                    tint = when {
                        alerting -> OffTrackAlertColor
                        dashboardOpen -> chrome.active
                        else -> chrome.fg
                    },
                )
            }
        }
        /*
         * L'enregistrement de la trace : un seul bouton, deux etats. Fond allume : les positions
         * s'enregistrent, et l'appui ouvre la bulle "Pause / Terminer". Fond eteint : l'appui demarre, ou
         * en pause ouvre la bulle "Reprendre / Terminer" (cf. RecordingControls).
         *
         * Juste au-dessus du planificateur, sous le tableau de bord (choix de Luc, 2026-12-10) : les deux
         * servent pendant la sortie, et l'enregistrement, qu'on lance a chaque depart, est le plus pres
         * du pouce.
         */
        if (recordButtonShown(settings.recordingButtonEnabled, recording.phase)) CoverableButton(coverTopPx) {
            IconButton(
                // Demarrer un enregistrement arme le recentrage auto : on enregistre pour avancer.
                onClick = { recording.onTap(location, onRecordingStarts = followAndRecenter) },
                modifier = chrome.buttonBackground(recording.recording).onGloballyPositioned {
                    val p = it.positionInRoot()
                    recordButtonLeftPx = p.x.toInt()
                    recordButtonBottomPx = p.y.toInt() + it.size.height
                },
            ) { RecordButtonIcon(recording.phase, chrome) }
        }
        // Réduite, il reparaît et redéploie le trajet en cours : c'est le MÊME bouton qui ouvre
        // et qui rouvre. La bande réduite posait auparavant son propre bouton au coin bas-gauche,
        // si bien qu'un itinéraire en cours en affichait un à chaque bout de l'écran - deux
        // cibles pour une seule fonction, et rien pour dire laquelle faisait quoi.
        if (settings.routePlannerEnabled) CoverableButton(coverTopPx) {
            IconButton(onClick = {
                when {
                    // Trajet en cours, simplement rangé : on le redéploie tel quel. Aucune
                    // requête à faire, donc rien à demander au réseau - le parcours est déjà
                    // calculé, et le sortir de sa réduction ne le recalcule pas.
                    planner.open -> { onReopenPlanner(); planner.collapse(false) }
                    ServiceUrl.routingBlocked(routingUrl, NetworkStatus.hasInternet(ctx), BrouterLocal.hasZones(ctx)) -> onNoRouteData()
                    else -> {
                        vm.closeProfile()          // les deux occupent le bas de l'écran
                        // Le CAPTEUR allumé suffit : on part d'où l'on est. Pas le suivi
                        // (gpsActive), qui ne dit que si le repère est posé sur la carte - ce
                        // départ-ci se CALCULE à partir de la position, comme une mesure de
                        // distance, et ne demande rien de plus (cf. LocationControls.sensorEnabled).
                        // Le départ seulement, et sur ce bouton seulement : les infobulles, elles,
                        // posent le lieu qu'on vient de toucher à l'un des deux bouts et
                        // complètent l'AUTRE (cf. RoutePlannerState.setStart) ; leur "Étape", qui
                        // remplit la première ligne vierge, ne pré-remplit rien.
                        planner.openPlanner(fromCurrentPosition = location.sensorEnabled)
                        planner.chooseProfile(RoutingProfile.of(settings.routingProfile))
                    }
                }
            }, modifier = chrome.buttonBackground(planner.hasTripInProgress)) {
                // Bleu tant qu'un trajet est en cours, comme le suivi de position et la couche
                // des points d'intérêt : le bouton ne dit plus seulement "calculer un
                // itinéraire", il dit aussi "il y en a un rangé là-dessous".
                MapButtonIcon(
                    chrome, Icons.Outlined.Directions, MapGlyphs.Route, stringResource(R.string.planner_title),
                    lit = planner.hasTripInProgress,
                )
            }
        }
    }

    // La bulle de l'enregistrement : contre le bord gauche du
    // bouton, son bas contre le sien. Elle se referme d'elle-meme si l'enregistrement s'arrete ailleurs
    // (notification, arriere-plan), et a chaque changement de phase.
    if (recordButtonBottomPx > 0) {
        LaunchedEffect(recording.phase) { recording.closeMenu() }
        Box(
            Modifier.align(Alignment.BottomEnd).padding(
                end = with(density) { (maxWidthPx - recordButtonLeftPx).toDp() },
                bottom = with(density) { (maxHeightPx - recordButtonBottomPx).toDp() },
            ),
        ) {
            RecordingMenuBubble(
                open = recording.menuOpen && recording.phase != RecordingPhase.IDLE,
                paused = recording.phase == RecordingPhase.PAUSED,
                tailFromBottom = PoiBubbleAnchorWidth / 2,
                onPause = { recording.onPause() },
                onResume = {
                    // Reprendre arme le recentrage auto, comme demarrer.
                    recording.onResume(location, ResumeMode.of(settings.recordingResumeMode), followAndRecenter)
                },
                onFinish = { recording.onFinish() },
            )
        }
    }

    /*
     * Le bandeau d'etat du recentrage (cf. MapFollow.PositionNotice) : bref, en bas de l'ecran, A GAUCHE
     * de la colonne - le bouton doit rester touchable dessous, pour passer d'un etat au suivant sans
     * attendre que le message s'efface. Il ne s'empile pas sur le bandeau d'arret de la localisation, ni
     * sur ce qui occupe deja le bas (bande deployee, panneau).
     */
    val positionNotice = location.positionNotice
    LaunchedEffect(location.positionNoticeStamp) {
        if (positionNotice == null) return@LaunchedEffect
        delay(MapFollow.NoticeMs)
        location.dismissPositionNotice()
    }
    // Seul le bandeau d'arret REELLEMENT affiche retient les autres (cf. mapStopNotice).
    val stopNotice = mapStopNotice(LocationHub.stopNotice.collectAsState().value)
    // Le bandeau de l'enregistrement, a la meme place : il l'emporte sur celui du recentrage - un parcours
    // range dans la bibliotheque se dit plus qu'un recentrage, qui se voit sur la carte.
    val recordingNotice = recording.notice
    LaunchedEffect(recording.noticeStamp) {
        if (recordingNotice == null) return@LaunchedEffect
        delay(RecordingControls.NoticeMs)
        recording.dismissNotice()
    }
    if (recordingNotice != null && stopNotice == null && !planner.expanded && !bottomPanelOpen) {
        MapPromptBar(
            text = recordingNoticeText(recordingNotice),
            onClose = { recording.dismissNotice() },
            modifier = Modifier.align(Alignment.BottomStart)
                .padding(
                    end = PositionNoticeEndGap,
                    bottom = if (dashboardPx > 0) with(density) { dashboardPx.toDp() } + MapControlSpacing
                        else maxOf(MapControlSpacing, navBottomDp),
                )
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    } else if (positionNotice != null && stopNotice == null && !planner.expanded && !bottomPanelOpen) {
        MapPromptBar(
            text = stringResource(
                when (positionNotice) {
                    MapFollow.PositionNotice.AUTO_ON -> R.string.position_notice_auto_on
                    MapFollow.PositionNotice.CENTERED -> R.string.position_notice_centered
                    MapFollow.PositionNotice.AUTO_OFF -> R.string.position_notice_auto_off
                    MapFollow.PositionNotice.AUTO_RETURN -> R.string.position_notice_auto_return
                },
            ),
            onClose = { location.dismissPositionNotice() },
            modifier = Modifier.align(Alignment.BottomStart)
                .padding(
                    end = PositionNoticeEndGap,
                    bottom = if (dashboardPx > 0) with(density) { dashboardPx.toDp() } + MapControlSpacing
                        else maxOf(MapControlSpacing, navBottomDp),
                )
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/** Ecart a droite du bandeau d'etat du recentrage : la colonne de boutons (8 dp de marge, 48 dp de
 *  bouton) reste libre, le bandeau ajoutant lui-meme son air. */
private val PositionNoticeEndGap = 56.dp

/**
 * Le bouton du coin passe-t-il sous ce qui recouvre le coin, meme en partie ? Son bas plus bas que le haut
 * de la couverture suffit : un bouton a moitie cache se touche mal et se lit mal.
 */
internal fun coveredBy(buttonBottomPx: Float, coverTopPx: Int?): Boolean =
    coverTopPx != null && buttonBottomPx > coverTopPx

/**
 * De combien le bouton de suivi - celui du haut de la colonne - doit remonter pour rester au-dessus du tableau de
 * bord, a l'ecart habituel des boutons. Zero tant qu'il y est deja : il ne bouge que si le panneau monte
 * jusqu'a lui.
 *
 * @param dashboardPx la hauteur montree du tableau de bord, barre de navigation comprise ; 0 sans lui.
 * @param columnBottomPaddingPx la marge sous la colonne, a sa place habituelle.
 * @param followFromColumnBottomPx du bas du bouton de suivi au bas de la colonne.
 */
internal fun followLiftPx(dashboardPx: Int, gapPx: Int, columnBottomPaddingPx: Int, followFromColumnBottomPx: Int): Int =
    if (dashboardPx <= 0) 0 else maxOf(0, dashboardPx + gapPx - columnBottomPaddingPx - followFromColumnBottomPx)

/**
 * Un bouton du coin bas-droit qui s'efface quand un panneau le recouvre - profil, bande du planificateur,
 * tableau de bord (cf. [coveredBy]) : invisible, absent de la lecture d'ecran, et
 * intouchable - sa partie encore degagee ne doit pas repondre a un doigt qui ne la voit plus.
 *
 * Efface et non retire : la colonne garde sa hauteur, et les boutons au-dessus ne descendent pas se glisser
 * a leur tour sous le panneau.
 */
@Composable
private fun CoverableButton(coverTopPx: Int?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var basPx by remember { mutableStateOf(0f) }
    val cache = coveredBy(basPx, coverTopPx)
    Box(
        modifier.onGloballyPositioned { basPx = it.boundsInRoot().bottom }
            .graphicsLayer { alpha = if (cache) 0f else 1f }
            .then(if (cache) Modifier.pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            }
                // Ni lu ni atteint par la lecture d'ecran : un bouton qu'on ne voit pas n'existe pas.
                .clearAndSetSemantics { } else Modifier),
    ) { content() }
}
