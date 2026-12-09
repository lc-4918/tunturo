package com.tunturo.app.ui.routes

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import com.tunturo.app.ui.planner.WaysShareContent
import com.tunturo.app.ui.planner.ViewerSelect
import com.tunturo.app.ui.planner.PlannerViewer
import com.tunturo.app.ui.profile.profileChartHeight
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunturo.app.R
import androidx.compose.foundation.layout.offset
import com.tunturo.app.ui.theme.Spacing
import androidx.compose.ui.draw.shadow
import com.tunturo.app.data.db.SettingsEntity
import com.tunturo.app.domain.geo.TrackMath
import com.tunturo.app.domain.model.ComputedTrack
import com.tunturo.app.ui.geocode.GeocodeBubble
import com.tunturo.app.ui.profile.ElevationProfile
import com.tunturo.app.ui.profile.profileLabelMaxWidth
import com.tunturo.app.ui.profile.profileLabelStripHeight
import com.tunturo.app.ui.profile.SlopeLegend
import com.tunturo.app.ui.profile.TrackInfoColumns
import com.tunturo.app.ui.profile.cursorInfos
import com.tunturo.app.ui.profile.titleInfos
import com.tunturo.app.ui.components.DetentSheet
import com.tunturo.app.ui.components.DetentSheetState
import com.tunturo.app.ui.components.detentAnchor
import com.tunturo.app.ui.components.SheetDetentMargin
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt

/**
 * Le profil altimetrique tel qu'il se pose dans l'ecran principal : le panneau de la trace active et
 * celui d'un parcours calcule, leur bouton de zoom, la ligne du restant, le bandeau d'altitude manquante.
 *
 * Le DESSIN du profil vit ailleurs (`ui/profile`, un Canvas qui ne connait que des echantillons) ; ici se
 * decide ce qui l'entoure a l'ecran, et ou tout cela se pose.
 */

/** Les statistiques generales du panneau, sous son titre : propres au profil, absentes des surfaces et des voies. */
internal const val PROFILE_TITLE_INFOS_TAG = "profile_title_infos"

/** La place du graphique (ou de l'attente) dans le panneau. */
internal const val TRACK_PANEL_CHART_BOX_TAG = "track_panel_chart_box"

/** Petit bouton carré (24 dp) des contrôles de zoom du profil (début/fin/expand). Contrairement à
 *  IconButton, sa couche d'état (ripple + fond bleu de sélection) est bornée à sa propre taille via clip :
 *  IconButton force une couche d'état de 40 dp qui déborderait de ce bouton réduit. */
@Composable
internal fun ProfileZoomButton(
    @androidx.annotation.DrawableRes iconRes: Int, contentDesc: String, active: Boolean, onClick: () -> Unit,
) {
    Box(
        Modifier.size(32.dp).clip(MaterialTheme.shapes.small)
            .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(iconRes), contentDesc, modifier = Modifier.size(20.dp),
            tint = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/* ----------------------- Légende ----------------------- */

/** Air autour du titre du bandeau de profil : au-dessus comme au-dessous, dans tous les cas. */
internal val ProfileTitleGap = 4.dp

/**
 * Air entre les infos de la trace et ce qui tient lieu de graphique : les surfaces, les voies, l'attente.
 * Au-dessus du graphique, c'est la place de la pastille (cf. profileLabelStripHeight).
 */
internal val ProfileGraphGap = 18.dp

/** Avertissement affiché à la place du tracé quand la trace n'a aucune altitude : 80 % de la largeur et
 *  50 % de la hauteur de la zone de dessin, centré dedans. */
@Composable
internal fun NoElevationBanner(modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxWidth(0.8f).fillMaxHeight(0.5f)
                // L'orange d'avertissement du theme : le panneau suit le theme, l'avertissement aussi.
                .background(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.shapes.medium)
                .border(1.dp, MaterialTheme.colorScheme.tertiary, MaterialTheme.shapes.medium),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.profile_no_elevation), color = MaterialTheme.colorScheme.onTertiaryContainer,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 12.dp))
        }
    }
}

/**
 * Le profil de la trace active, et les deux blocs qui l'accompagnent au bas de la carte.
 *
 * Trois choses posees dans la meme boite, parce qu'elles se lisent ensemble et se calent les unes sur les
 * autres : les infos du point courant en bas a droite, le bouton de retour a la vue complete en bas a
 * gauche, et le panneau lui-meme en bas au centre. Les deux premieres se decalent de la hauteur du
 * troisieme, qu'elles ne connaissent que parce qu'il la mesure et la rend (cf. [onHeightChange] : cette
 * hauteur sert aussi ailleurs, aux infobulles de la retouche et de la mesure).
 *
 * Le panneau est SUPERPOSE a la carte, qui garde toujours sa taille pleine : ne jamais la redimensionner
 * ici, une AndroidView de type SurfaceView flashe en noir le temps de son prochain frame quand elle est
 * redimensionnee pendant une animation.
 *
 * [computed] est le calcul courant et [lastComputed] le dernier connu : le second tient l'affichage
 * pendant l'animation de fermeture, quand le premier est deja retombe a null.
 */
@Composable
internal fun BoxScope.TrackProfileLayer(
    activeLayerId: Long?,
    computed: ComputedTrack?,
    lastComputed: ComputedTrack?,
    loading: Boolean,
    zoom: IntRange?,
    cursor: Double?,
    title: String,
    lineColor: Color,
    settings: SettingsEntity,
    imperial: Boolean,
    onHeightChange: (Int) -> Unit,
    onExpandZoom: () -> Unit,
    /** La couche est coloriee selon la pente : le titre porte alors le "i" de la legende. */
    slopeColored: Boolean,
    onScrub: (Double) -> Unit,
    onZoom: (scale: Float, fraction: Float) -> Unit,
    onDoubleTapZoom: (fraction: Float) -> Unit,
    /** Ce que montre le panneau : le profil, ou les surfaces ou les types de voies (cf. TrackPanelView). */
    panel: TrackPanelView = TrackPanelView.Initial,
    /** Les voies de la couche, null tant qu'on ne les a pas demandees. */
    ways: WaysLoad? = null,
    /** La ligne de la couche montree : ses voies seules comptent ici. */
    trackIndex: Int = 0,
    onViewer: (PlannerViewer) -> Unit = {},
    onSelect: (Any?) -> Unit = {},
    onRetryWays: () -> Unit = {},
    /** Le haut de ce que le profil recouvre dans le coin bas-droit - panneau ou infos du point -, en pixels
     *  de la racine ; null une fois le profil ferme (cf. MapInsetsState.bottomRightCoverTopPx). */
    onRightCoverTop: (Int?) -> Unit = {},
    /** Le panneau tire franchement sous son cran le plus bas : la trace est deselectionnee. */
    onCollapse: () -> Unit = {},
) {
    ProfilePanelLayer(
        visible = activeLayerId != null,
        contentKey = activeLayerId,
        onCollapse = onCollapse,
        computed = computed, lastComputed = lastComputed, loading = loading,
        zoom = zoom, cursor = cursor, title = title, lineColor = lineColor,
        settings = settings, imperial = imperial,
        viewer = panel.viewer, offeredViewers = PlannerViewer.entries, onViewer = onViewer,
        slopeLegend = slopeColored, slopeArea = slopeColored,
        titleInfos = { stats, samples ->
            // Temps de marche estime, pour une trace qui n'a pas d'horodatage : calcule sur les
            // echantillons affiches, il suit donc le zoom du profil comme les autres totaux. Retenu tant
            // qu'ils ne changent pas - une recomposition ne doit pas relancer un balayage de deux mille
            // points.
            val tobler = remember(samples) { samples?.let { TrackMath.toblerSeconds(it) } }
            titleInfos(stats, settings.titleInfos, imperial, tobler)
        },
        pointInfos = { point -> cursorInfos(point, settings.cursorInfos, imperial) },
        waysContent = { kindModifier ->
            // Le rond du curseur des parts prend la couleur de la trace, comme celui du profil.
            val cursorColor = if (lineColor != Color.Unspecified) lineColor else MaterialTheme.colorScheme.primary
            PanelWays(panel, ways, trackIndex, imperial, cursorColor, kindModifier, onSelect, onRetryWays)
        },
        onHeightChange = onHeightChange, onExpandZoom = onExpandZoom,
        onScrub = onScrub, onZoom = onZoom, onDoubleTapZoom = onDoubleTapZoom,
        onRightCoverTop = onRightCoverTop,
    )
}

/**
 * Le panneau d'un profil au bas de la carte, quel que soit le trace : celui d'une trace de la bibliotheque
 * (cf. [TrackProfileLayer]) et celui du parcours calcule (cf. PlannerViewerPanel) sont le MEME panneau -
 * meme largeur, meme en-tete, la pastille du point courant sur le graphique, le retour a la vue complete a gauche. Ils ne
 * different que par ce qu'ils disent : leurs chiffres ([titleInfos], [pointInfos]), les surfaces et les
 * voies ([waysContent]), et pour le calcul la fleche qui rend la bande ([leading]).
 *
 * [visible] l'ouvre et le ferme ; [computed] est le trace courant et [lastComputed] le dernier connu, qui
 * tient l'affichage pendant l'animation de fermeture.
 *
 * C'est une feuille a crans, comme le tableau de bord et le calcul d'itineraire (cf. DetentSheet) : elle
 * s'ouvre depliee, se tire de n'importe ou sauf du graphique, et se pose sous le titre, sous les
 * statistiques (profil) ou sous le choix de la categorie (surfaces, voies). Tiree franchement sous le titre,
 * elle descend puis se ferme ([onCollapse]). Le choix de la vue, a droite du titre, ne se voit que depliee ;
 * la fleche [leading], a toutes les hauteurs. Ni croix ni poignee.
 */
@Composable
internal fun BoxScope.ProfilePanelLayer(
    visible: Boolean,
    computed: ComputedTrack?,
    lastComputed: ComputedTrack?,
    loading: Boolean,
    zoom: IntRange?,
    cursor: Double?,
    title: String,
    lineColor: Color,
    settings: SettingsEntity,
    imperial: Boolean,
    viewer: PlannerViewer,
    offeredViewers: List<PlannerViewer>,
    onViewer: (PlannerViewer) -> Unit,
    /** Le "i" de la legende des pentes au bout du titre (profil seulement). */
    slopeLegend: Boolean,
    /** L'aire du profil coloriee selon la pente. */
    slopeArea: Boolean,
    /** Les totaux de la portion affichee : la trace entiere, ou sa fenetre zoomee. */
    titleInfos: @Composable (stats: com.tunturo.app.domain.model.TrackStats, samples: List<com.tunturo.app.domain.model.Sample>?) -> List<com.tunturo.app.ui.profile.TitleInfo>,
    /** Ce que dit le point courant, dans la pastille du graphique (reglage "Statistiques du point courant"). */
    pointInfos: @Composable (com.tunturo.app.domain.model.Sample) -> List<com.tunturo.app.ui.profile.TitleInfo>,
    /**
     * Les surfaces ou les types de voies, a la place du graphique. [kindModifier] se pose sur la ligne du
     * choix de la categorie : un cran du panneau s'arrete juste sous elle.
     */
    waysContent: @Composable (kindModifier: Modifier) -> Unit,
    onHeightChange: (Int) -> Unit,
    onExpandZoom: () -> Unit,
    onScrub: (Double) -> Unit,
    onZoom: (scale: Float, fraction: Float) -> Unit,
    onDoubleTapZoom: (fraction: Float) -> Unit,
    onRightCoverTop: (Int?) -> Unit = {},
    /** Devant le titre : la fleche du calcul d'itineraire, qui rend la bande. Visible a toutes les hauteurs. */
    leading: (@Composable () -> Unit)? = null,
    /** Le panneau tire franchement sous son cran le plus bas : il est descendu, on le ferme. */
    onCollapse: () -> Unit = {},
    /**
     * Ce qu'il montre : une autre valeur, panneau ouvert (une autre trace touchee), le remet a sa hauteur
     * pleine, celle ou se voit le choix de la vue.
     */
    contentKey: Any? = null,
    panelTestTag: String? = null,
    chartTestTag: String? = null,
) {
    val density = LocalDensity.current
    val view = LocalView.current

    /*
     * La feuille a crans (cf. DetentSheet), la meme que celles du tableau de bord et du calcul d'itineraire :
     * elle se tire de n'importe ou - sauf du graphique, qui garde ses gestes -, se pose sous le titre, sous
     * les statistiques (profil) ou sous le choix de la categorie (surfaces, voies), ou depliee en entier.
     *
     * Fermee hors geste (carte touchee, retour), elle se replie comme avant (cf. ProfilePanelExitMs). Une
     * feuille neuve ([session]) est preparee une fois repliee : la prochaine ouverture monte du bas de
     * l'ecran. Rouverte pendant le repli, elle reste la meme.
     */
    var session by remember { mutableIntStateOf(0) }
    val sheet = remember(session) { DetentSheetState(pinned = false) }
    val currentOnHeightChange by rememberUpdatedState(onHeightChange)
    val currentOnRightCoverTop by rememberUpdatedState(onRightCoverTop)
    val currentVisible by rememberUpdatedState(visible)
    LaunchedEffect(visible) {
        if (visible) return@LaunchedEffect
        currentOnHeightChange(0)
        currentOnRightCoverTop(null)
        kotlinx.coroutines.delay(ProfilePanelExitMs.toLong())
        session++
    }

    // Décalage du dernier label de l'axe X pour dégager l'angle arrondi bas-droit de l'écran. On calcule
    // l'intrusion réelle de l'arc À LA HAUTEUR du label (et non le rayon plein, qui n'est atteint que tout
    // en bas) : le label est remonté par la barre de navigation, l'angle y mord donc bien moins.
    //   - r = rayon de l'angle (px, API 31+, sinon 0 = écran plat)
    //   - dy = distance verticale du label au bord bas de l'écran (barre de nav + ~6 px entre la
    //     ligne de base du label et le bas du tracé)
    //   - intrusion = r - sqrt(r^2 - (r - dy)^2) tant que dy < r, sinon 0
    //   - on retranche le dégagement déjà présent (~10 dp : padding + marge interne)
    val navBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val lastLabelInsetPx = remember(view, navBottomPx) {
        val r = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            view.rootWindowInsets?.getRoundedCorner(android.view.RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius ?: 0
        else 0).toFloat()
        if (r <= 0f) 0f else {
            val dy = navBottomPx + 6f
            val intrusion = if (dy >= r) 0f else r - kotlin.math.sqrt(r * r - (r - dy) * (r - dy))
            (intrusion - with(density) { 10.dp.toPx() }).coerceAtLeast(0f)
        }
    }
    // profil à afficher : le calcul courant sinon le dernier connu (animation de fermeture) ; pendant un
    // chargement (tap/changement de trace) on n'affiche aucun graphique -> spinner.
    val shown = computed ?: if (!loading) lastComputed else null
    // Portion actuellement affichée (zoom A/B) : sous-liste de shown.samples, ou la trace complète si aucun
    // zoom. Le kilométrage (Sample.x) n'est jamais remis à zéro (cumulé depuis le début de la trace) ;
    // seules les infos (distance/D+/D- du bandeau titre) sont recalculées pour la seule portion visible
    // (cf. TrackMath.statsOf, réutilisable sur une sous-plage).
    //
    // Mémorisé sur (shown, zoom) : sinon subList()/statsOf() recréaient une liste d'identité différente à
    // CHAQUE recomposition (déplacement du curseur, etc.), invalidant le cache de rendu de ElevationProfile
    // (comparaison par référence) -> reconstruction de tous les chemins à chaque frame pendant un zoom
    // (jusqu'à ~2000 points), d'où une surcharge CPU.
    val windowSamples = remember(shown, zoom) {
        shown?.samples?.let { s ->
            if (zoom != null && zoom.last < s.size) s.subList(zoom.first, zoom.last + 1) else s
        }
    }
    val windowStats = remember(shown, zoom, windowSamples) {
        if (zoom != null && windowSamples != null) TrackMath.statsOf(windowSamples) else shown?.stats
    }
    // Le curseur est une abscisse absolue : la fenetre zoomee n'a plus rien a lui retrancher, et
    // l'echantillon qu'il designe s'obtient par interpolation (cf. TrackMath.sampleAt).
    val cursorSample = remember(cursor, windowSamples) {
        if (cursor == null || windowSamples == null) null
        else TrackMath.sampleAt(windowSamples, cursor)
            ?.takeIf { cursor >= windowSamples.first().x && cursor <= windowSamples.last().x }
    }
    // La hauteur montree du panneau : le bouton de la vue complete s'en decale a chaque image, et
    // [onHeightChange] la rend, une fois posee, a l'ecran (cadrage de la carte, infobulles).

    // Les infos du point courant ne flottent plus au-dessus du panneau : elles sont dans la pastille du
    // graphique, pres du curseur (cf. ElevationProfile, cursorLabel), comme sur les autres profils.
    val pastille = if (cursorSample != null && viewer == PlannerViewer.PROFILE) {
        pointInfos(cursorSample).map { it.value }
    } else null
    // Bouton de zoom du profil : même hauteur que les infos du point ci-dessus, mais à gauche - elles
    // occupent désormais la droite.
    if (visible && shown != null && viewer == PlannerViewer.PROFILE) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.align(Alignment.BottomStart)
                // Lu au placement : le panneau qui glisse ne recompose pas le bouton.
                .offset { IntOffset(0, -sheet.visible().roundToInt()) }
                .padding(start = 8.dp, bottom = 4.dp)
                .shadow(3.dp, MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.small),
        ) {
            // Seul bouton restant : le retour a la vue complete. Le zoom lui-meme se fait aux doigts sur le
            // graphique (ecartement ou double-tap), comme dans le planificateur.
            if (zoom != null) {
                ProfileZoomButton(R.drawable.ic_profile_zoom_expand,
                    stringResource(R.string.content_desc_profile_zoom_expand), active = false, onClick = onExpandZoom)
            }
        }
    }
    // Le panneau apparaît immédiatement (titre + spinner) ; le graphique le remplace une fois calculé.
    val navigationBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val maxHeight = (LocalConfiguration.current.screenHeightDp * ProfilePanelMaxHeightFraction).dp
    val detentMarginPx = with(density) { SheetDetentMargin.toPx() }
    /*
     * Le cran ou le DOIGT a pose le panneau, par son nom : une autre trace s'ouvre sur le meme cran, a la
     * hauteur qu'il a pour elle. Rien d'autre que le doigt ne le change - ni l'ouverture, ni un contenu qui
     * arrive.
     */
    var restingDetent by remember(sheet) { mutableStateOf(ProfileDetent.FULL) }
    // Un geste est en cours, ou le panneau va se poser apres lui.
    var afterDrag by remember(sheet) { mutableStateOf(false) }
    val below by remember(sheet) {
        derivedStateOf { sheet.fullPx > 0 && sheet.visible() < sheet.fullPx - FullHeightTolerancePx }
    }
    fun detentHeights(): Map<ProfileDetent, Float> {
        val bottoms = sheet.anchorBottoms()
        return ProfileDetents.heights(
            titleBottomPx = bottoms[AnchorTitle],
            bodyBottomPx = bottoms[AnchorStats] ?: bottoms[AnchorKind],
            marginPx = detentMarginPx, extraPx = navigationBottomPx, fullPx = sheet.basePx,
        )
    }
    LaunchedEffect(sheet) {
        snapshotFlow { sheet.dragging to sheet.settled }.collect { (dragging, settled) ->
            if (dragging) afterDrag = true
            else if (settled && afterDrag) {
                restingDetent = ProfileDetents.recognize(detentHeights(), sheet.visible())
                afterDrag = false
            }
        }
    }
    /*
     * Au cran plein, le panneau reste deplie : une grosse trace finit de se calculer pendant l'ouverture,
     * et son profil arrive quand la feuille s'est deja posee a la hauteur de l'attente.
     */
    LaunchedEffect(sheet) {
        snapshotFlow {
            restingDetent == ProfileDetent.FULL && !afterDrag && sheet.settled && !sheet.pinned &&
                sheet.heightPx > 0f && below
        }.collect { if (it) sheet.animateTo(sheet.fullPx.toFloat()) }
    }
    // Une autre trace, ou une autre vue : une fois chargee et posee, le panneau prend le meme cran pour elle.
    var detentContent by remember(sheet) { mutableStateOf(contentKey to viewer) }
    LaunchedEffect(sheet, contentKey, viewer, loading) {
        if (loading || detentContent == (contentKey to viewer)) return@LaunchedEffect
        // Une image, pour que les reperes du nouveau contenu soient poses.
        androidx.compose.runtime.withFrameNanos { }
        detentContent = contentKey to viewer
        if (restingDetent == ProfileDetent.FULL || sheet.heightPx <= 0f) return@LaunchedEffect
        sheet.animateTo(ProfileDetents.heightOf(restingDetent, detentHeights()))
    }
    /*
     * Le choix de la vue, a droite du titre, ne se voit qu'au cran plein : plus bas, le titre prend sa
     * place. Pendant un geste, il suit le doigt.
     */
    val selectShown = if (afterDrag) !below else restingDetent == ProfileDetent.FULL
    AnimatedVisibility(
        visible = visible,
        enter = EnterTransition.None,
        exit = shrinkVertically(animationSpec = tween(ProfilePanelExitMs, easing = FastOutSlowInEasing)),
        modifier = Modifier.align(Alignment.BottomCenter),
    ) {
    DetentSheet(
        state = sheet,
        maxHeight = maxHeight,
        /*
         * Le cran du titre se pose au ras de sa ligne, qui a deja son air sous le texte : la marge commune
         * des crans laisserait voir le haut des statistiques, coupe.
         */
        marks = { bottoms ->
            listOfNotNull(bottoms[AnchorTitle]?.minus(detentMarginPx), bottoms[AnchorStats], bottoms[AnchorKind])
        },
        onCollapse = onCollapse,
        backgroundAlpha = 0.96f,
        // Depliee en entier, elle suit son contenu (le graphique qui remplace l'attente) ; posee sur un cran,
        // elle y reste, et s'y recale par son nom quand le contenu change (cf. restingDetent).
        followContentGrowth = true,
        openTarget = { detents -> detents.last() },
        reportWhileMoving = false,
        // Fermee, elle ne couvre plus rien, meme pendant son repli : les boutons du coin reviennent aussitot.
        onVisibleHeight = { if (currentVisible) currentOnHeightChange(it) },
        onTopInRoot = { if (currentVisible) currentOnRightCoverTop(it) },
        extraDetentPx = navigationBottomPx,
        innerModifier = Modifier
            .then(if (panelTestTag != null) Modifier.testTag(panelTestTag) else Modifier)
            .navigationBarsPadding()
            .padding(start = Spacing.m, end = Spacing.m, top = 10.dp),
    ) {
            // Le titre a sa ligne, les infos la leur : elles s'etalent alors sur toute la largeur, en
            // colonnes libellees, la ou les serrer a la suite du titre les reduisait a une file de valeurs
            // sans nom.
            //
            /*
             * Le "i" de la legende des pentes, au bout de la premiere ligne du titre, qui lui reserve sa
             * place : il ne parait que si la couche est coloriee selon la pente, et montre la palette dans
             * une fenetre (cf. SlopeLegendInfo).
             */
            /*
             * A droite du titre, le choix de ce qu'on regarde : le profil, les surfaces, les types de voies
             * - le meme choix que dans les VIEWER. Le "i" des pentes ne vaut que pour le profil.
             */
            val legende = slopeLegend && viewer == PlannerViewer.PROFILE
            /*
             * La ligne du titre garde, choix de la vue masque, la hauteur qu'elle avait avec lui : un titre qui
             * passe de deux lignes a une ne fait pas bouger les crans poses sous lui.
             */
            var titleRowWithSelectPx by remember(title, viewer) { mutableIntStateOf(0) }
            Row(
                Modifier.fillMaxWidth()
                    .detentAnchor(sheet, AnchorTitle)
                    .heightIn(min = if (selectShown) 0.dp else with(density) { titleRowWithSelectPx.toDp() })
                    .onSizeChanged { if (selectShown) titleRowWithSelectPx = it.height }
                    .padding(vertical = ProfileTitleGap),
                verticalAlignment = Alignment.Top,
            ) {
                leading?.invoke()
                Text(title, fontSize = (settings.profTitleFont).sp,
                    fontWeight = if (settings.profTitleBold) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = Spacing.xs, end = Spacing.s))
                if (selectShown) {
                    ViewerSelect(viewer, offeredViewers, onPick = onViewer)
                    if (legende) {
                        // En haut, non centre : sur un titre de deux lignes, un "i" centre tomberait entre les deux.
                        SlopeLegendInfo(settings, Modifier.offset(y = (-6).dp))
                    }
                }
            }
            // Les statistiques de la trace ne valent que pour le profil : les surfaces et les voies ont
            // deja leurs distances par type, les chiffres generaux n'y feraient que prendre de la place.
            if (windowStats != null && viewer == PlannerViewer.PROFILE) {
                TrackInfoColumns(
                    titleInfos(windowStats, windowSamples),
                    fontSp = settings.profBarFont,
                    bold = settings.profBarBold,
                    modifier = Modifier.fillMaxWidth().detentAnchor(sheet, AnchorStats).testTag(PROFILE_TITLE_INFOS_TAG),
                )
            }
            if (viewer != PlannerViewer.PROFILE) {
                Spacer(Modifier.height(ProfileGraphGap))
                waysContent(Modifier.detentAnchor(sheet, AnchorKind))
                Spacer(Modifier.height(Spacing.m))
            } else
            BoxWithConstraints(Modifier.fillMaxWidth()) {
            val hauteurGraphe = if (windowSamples != null && windowStats != null && windowSamples.size >= 2) {
                profileChartHeight(
                    settings.profileVerticalScale, windowStats.min, windowStats.max,
                    windowSamples.last().x - windowSamples.first().x,
                    constraints.maxWidth, ProfileChartMaxHeight, settings.profAxisFont,
                )
            } else ProfileChartMaxHeight
            // La place de la pastille, au-dessus du graphique : reservee curseur pose ou non.
            val labelStrip = windowSamples?.lastOrNull()?.let { last ->
                profileLabelStripHeight(pointInfos(last).map { it.value }, pastille,
                    profileLabelMaxWidth(constraints.maxWidth, settings.profAxisFont))
            } ?: ProfileGraphGap
            Box(Modifier.fillMaxWidth().padding(top = labelStrip).height(hauteurGraphe).testTag(TRACK_PANEL_CHART_BOX_TAG),
                contentAlignment = Alignment.Center) {
                // Trace sans altitude : le profil serait une ligne plate et muette. On le remplace par un
                // avertissement, plutôt que de laisser croire à un parcours plat.
                if (shown != null && !shown.hasZ && !loading) {
                    NoElevationBanner(Modifier.fillMaxSize())
                } else if (windowSamples != null && windowStats != null && !loading) {
                    ElevationProfile(
                        samples = windowSamples, stats = windowStats,
                        grid = settings.profileGrid,
                        // L'aire suit le trait : coloriee par pente des que la couche l'est.
                        slope = slopeArea,
                        lineColor = if (lineColor != Color.Unspecified) lineColor else MaterialTheme.colorScheme.primary,
                        axisFontSp = settings.profAxisFont,
                        axisBold = settings.profAxisBold,
                        cursorX = cursor, onScrub = onScrub,
                        cursorLabel = pastille,
                        onZoom = onZoom,
                        onDoubleTap = onDoubleTapZoom,
                        lastLabelInsetPx = lastLabelInsetPx,
                        verticalScale = settings.profileVerticalScale,
                        modifier = Modifier.fillMaxWidth().fillMaxHeight()
                            .then(if (chartTestTag != null) Modifier.testTag(chartTestTag) else Modifier),
                    )
                } else {
                    CircularProgressIndicator()
                }
            }
            }
    }
    }
}

/**
 * Les surfaces ou les types de voies de la ligne montree, a la place du graphique : la categorie mise en
 * evidence et la barre des parts. Pendant la recherche des voies, un indicateur ; en cas d'echec, pourquoi -
 * et de quoi reessayer quand c'est le reseau.
 */
@Composable
private fun PanelWays(
    view: TrackPanelView, ways: WaysLoad?, trackIndex: Int, imperial: Boolean, cursorColor: Color,
    kindModifier: Modifier, onSelect: (Any?) -> Unit, onRetry: () -> Unit,
) {
    val sub = MaterialTheme.colorScheme.onSurfaceVariant
    Box(Modifier.fillMaxWidth().heightIn(min = 72.dp).testTag("track_panel_ways"), contentAlignment = Alignment.CenterStart) {
        when (ways) {
            is WaysLoad.Done -> {
                val segments = remember(ways, trackIndex) { lineWays(ways.ways, trackIndex) }
                if (segments.isEmpty()) Text(stringResource(R.string.stats_ways_no_match), color = sub,
                    style = MaterialTheme.typography.bodyMedium)
                else Column { WaysShareContent(view.viewer, segments, view.highlight, imperial, cursorColor, kindModifier, onSelect) }
            }
            WaysLoad.NoMatch -> Text(stringResource(R.string.stats_ways_no_match), color = sub,
                style = MaterialTheme.typography.bodyMedium)
            WaysLoad.Unreachable -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.stats_ways_unreachable), color = sub,
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                androidx.compose.material3.TextButton(onClick = onRetry, modifier = Modifier.testTag("track_panel_retry")) {
                    Text(stringResource(R.string.planner_retry))
                }
            }
            else -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Text(stringResource(R.string.stats_ways_analyzing), color = sub, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** Hauteur maximale du graphe d'un profil : ce qu'il prend quand il remplit le cadre. */
private val ProfileChartMaxHeight = 120.dp

/** Duree du repli du panneau ferme hors geste (carte touchee, retour), en ms : celle d'avant les crans. */
private const val ProfilePanelExitMs = 150

/** Les crans du panneau, par leur nom : sous le titre, sous les statistiques ou la categorie, deplie. */
internal enum class ProfileDetent { TITLE, BODY, FULL }

/**
 * Les hauteurs des crans nommes du panneau, pour son contenu du moment, et le cran ou il est pose. Sans
 * Android : les bas des reperes arrivent en pixels, dans la feuille.
 */
internal object ProfileDetents {

    /**
     * La hauteur de chaque cran present. Le cran du titre se pose au ras de sa ligne, les autres a
     * [marginPx] sous leur repere ; tous montent de [extraPx] (la barre de navigation) et aucun ne depasse
     * la hauteur pleine [fullPx].
     */
    fun heights(titleBottomPx: Float?, bodyBottomPx: Float?, marginPx: Float, extraPx: Float, fullPx: Float): Map<ProfileDetent, Float> =
        buildMap {
            titleBottomPx?.let { put(ProfileDetent.TITLE, (it + extraPx).coerceAtMost(fullPx)) }
            bodyBottomPx?.let { put(ProfileDetent.BODY, (it + marginPx + extraPx).coerceAtMost(fullPx)) }
            put(ProfileDetent.FULL, fullPx)
        }

    /** Le cran le plus proche de [visiblePx]. A egalite (crans confondus), le plus haut. */
    fun recognize(heights: Map<ProfileDetent, Float>, visiblePx: Float): ProfileDetent =
        heights.entries.sortedByDescending { it.key.ordinal }
            .minByOrNull { kotlin.math.abs(it.value - visiblePx) }?.key ?: ProfileDetent.FULL

    /** La hauteur du cran [detent] ; sans lui (pas de statistiques, pas de categorie), celui du titre. */
    fun heightOf(detent: ProfileDetent, heights: Map<ProfileDetent, Float>): Float =
        heights[detent] ?: heights[ProfileDetent.TITLE] ?: heights.getValue(ProfileDetent.FULL)
}

/** Le panneau ne monte pas au-dela de cette part de l'ecran, comme le tableau de bord. */
private const val ProfilePanelMaxHeightFraction = 0.7f

/** Ecart sous la hauteur pleine ou le panneau compte encore comme deplie : le choix de la vue reste. */
private const val FullHeightTolerancePx = 2f

/** Les reperes des crans : sous le titre, sous les statistiques (profil), sous le choix de la categorie. */
private const val AnchorTitle = "profile_title"
private const val AnchorStats = "profile_stats"
private const val AnchorKind = "profile_kind"
