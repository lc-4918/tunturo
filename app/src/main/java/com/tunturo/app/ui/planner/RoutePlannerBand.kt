package com.tunturo.app.ui.planner

import com.tunturo.app.ui.profile.profileChartHeight
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.platform.LocalContext
import com.tunturo.app.domain.model.Sample
import com.tunturo.app.domain.model.TrackStats
import com.tunturo.app.ui.routes.strongHaptic
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Modifier
import androidx.compose.foundation.border
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MenuDefaults
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import com.tunturo.app.ui.settings.routingProfileIcon
import com.tunturo.app.ui.settings.routingProfileShortLabel
import com.tunturo.app.ui.theme.Spacing
import com.tunturo.app.R
import com.tunturo.app.data.db.SettingsEntity
import com.tunturo.app.domain.model.PlannerHistory
import com.tunturo.app.domain.geo.TrackMath
import com.tunturo.app.domain.model.RoutingProfile
import com.tunturo.app.geocode.GeocodePlace
import com.tunturo.app.geocode.PlaceSearch
import com.tunturo.app.ui.components.CompactOutlinedTextField
import com.tunturo.app.ui.components.SheetRoundButton
import com.tunturo.app.ui.components.SheetTop
import com.tunturo.app.ui.components.swipeDownToCollapse
import com.tunturo.app.ui.components.tintedFieldColors
import com.tunturo.app.ui.profile.ElevationProfile
import com.tunturo.app.ui.routes.SlopeLegendInfo
import com.tunturo.app.ui.routes.SlopeLegendButtonSize
import androidx.compose.material.icons.outlined.Info
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.testTag
import com.tunturo.app.ui.profile.SlopeLegend
import com.tunturo.app.ui.profile.SlopeRamp
import com.tunturo.app.ui.profile.TrackInfoColumns
import com.tunturo.app.ui.profile.routeInfos
import kotlinx.coroutines.delay
import com.tunturo.app.ui.theme.TunturoIcons
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.toSize
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import com.tunturo.app.location.AlertWakeScreen
import com.tunturo.app.ui.alert.AlertBellIcon
import com.tunturo.app.ui.alert.AlertWakeDialog
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import com.tunturo.app.ui.components.DetentSheet
import com.tunturo.app.ui.components.DetentSheetState
import com.tunturo.app.ui.components.SheetAnimationMs
import com.tunturo.app.ui.components.SheetDetentMargin
import com.tunturo.app.ui.components.SheetDetentMinGap
import com.tunturo.app.ui.components.SheetDetents
import com.tunturo.app.ui.components.SheetEasing
import com.tunturo.app.ui.components.detentAnchor
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection

/** Hauteur minimale de la bande : le double de celle des barres de consigne existantes, qui n'affichent
 *  qu'une ligne de texte. Le planificateur porte au moins la discipline et deux champs. */
private val BandMinHeight = 96.dp

/** Fond de la bande. Presque opaque : la carte transparait juste assez pour qu'on garde le sentiment de la
 *  survoler, sans nuire a la lecture des champs. */
private const val BandAlpha = 0.96f

/**
 * Hauteur du champ d'une etape, partagee entre le champ de saisie et l'affichage replie qui le remplace
 * au repos : les deux doivent avoir exactement la meme allure, sans quoi la ligne sauterait au focus.
 *
 * La hauteur est IMPOSEE aux deux, et non laissee a leur contenu : le champ de saisie se mesure sur sa
 * ligne de texte, l'affichage replie sur sa bordure, et les etapes remplies se collaient les unes aux
 * autres la ou les vides gardaient un jour entre elles.
 */
private val FieldHeight = 40.dp
private val FieldTextPadding = 14.dp

/** Marge droite du texte d'une etape : la place de la croix (et du spinner), posee sur le champ. */
private val FieldClearPadding = 36.dp

/** Ce qui separe deux champs : pose au-dessus et au-dessous de chacun, donc compte double entre voisins. */
private val FieldGap = Spacing.xs

/**
 * Le rail, a gauche des champs : un trait qui relie le depart a l'arrivee en passant par chaque etape,
 * avec un repere a hauteur de chaque champ - cercle creux au depart, point aux etapes, rond plein a
 * l'arrivee. Il dit d'un coup d'oeil que les champs sont les etapes d'UN trajet, et dans quel ordre.
 */
private val RailWidth = 24.dp

/** Rayon de la pastille numerotee du rail : elle tient dans [RailWidth], comme celle de la carte. */
private val RailBadgeRadius = 10.dp

/** Epaisseur de l'anneau qui detache la pastille du rail, en part de son rayon (cf. MapLibreView.badgeBitmap). */
private const val RailBadgeRing = 0.08f

/** Corps du libelle d'une pastille du rail, en sp : un caractere (A, B, 1 a 9) plus grand que deux. */
internal fun railLabelTextSp(length: Int): Float = if (length <= 1) 11f else 9f

/**
 * Bande du planificateur d'itineraire, posee au bas de l'ecran.
 *
 * Elle prend le theme de l'application, comme tout ce qui se pose sur la carte : elle a longtemps porte le
 * sien, bascule par un bouton soleil/lune de son en-tete, mais une bande claire devant une carte sombre -
 * ou l'inverse - se lisait comme un morceau d'une autre application, et le bouton occupait la place d'une
 * commande du parcours pour un reglage qui n'en est pas un.
 *
 * **Reduite, elle ne pose plus rien** : la carte redevient entierement visible, ce qui est le geste attendu
 * quand on veut regarder le trace qu'on vient de calculer. Elle laissait auparavant un bouton de
 * reouverture au coin bas-gauche - un second bouton d'itineraire, en face de celui du coin bas-droit qui
 * disparaissait pour lui. Deux boutons pour la meme fonction, chacun a un bout de l'ecran : c'est le bouton
 * habituel qui rouvre desormais le trajet en cours (cf. MapBottomRightControls), et il ne bouge pas.
 *
 * Mise en page : maquette "Trailog - theme et maquettes", ecrans du calcul d'itineraire. De haut en bas,
 * separes par les crans de [Spacing] : l'en-tete, la ligne discipline et actions, les etapes sur leur
 * rail, l'ajout d'une etape, puis les resultats sur une carte a eux.
 */
@Composable
fun RoutePlannerBand(
    state: RoutePlannerState,
    imperial: Boolean,
    settings: SettingsEntity,
    lastLabelInsetPx: Float,
    maxHeight: Dp,
    /** La hauteur que le doigt peut donner a la bande au-dessus de [maxHeight] (cf. DetentSheet). */
    stretchMaxHeight: Dp = maxHeight,
    onPickCurrentPosition: (PlannerStep) -> Unit,
    onPickOnMap: (PlannerStep) -> Unit,
    sensorEnabled: Boolean,
    geocoding: GeocodingParams,
    history: PlannerHistory,
    onPlaceChosen: (GeocodePlace) -> Unit,
    onPlaceForgotten: (GeocodePlace) -> Unit,
    onImport: () -> Unit,
    onDownload: () -> Unit,
    /** Le son de l'alerte d'eloignement, allume ou eteint depuis le menu. */
    onAlertSound: (Boolean) -> Unit = {},
    /** Libelle de la pastille de chaque etape, comme sur la carte (cf. [stepBadgeLabels]). */
    stepLabels: Map<Long, String> = emptyMap(),
    modifier: Modifier = Modifier,
    /** La hauteur montree de la bande, en pixels, une fois posee (fin de geste ou de mouvement) : la carte
     *  se cadre au-dessus d'elle, et la recadrer a chaque image relancerait ses effets. */
    onVisibleHeight: (Int) -> Unit = {},
    /** Le haut de la bande en pixels de la racine, a chaque image de ses mouvements ; null quand elle part.
     *  Les boutons du coin bas-droit s'effacent et reparaissent un a un dessous (cf. MapBottomRightControls). */
    onCoverTop: (Int?) -> Unit = {},
) {
    if (state.collapsed) return
    // Rangee ou fermee, elle ne recouvre plus rien.
    val currentOnCoverTop by rememberUpdatedState(onCoverTop)
    DisposableEffect(Unit) { onDispose { currentOnCoverTop(null) } }
    var confirmerReset by remember { mutableStateOf(false) }
    // Un tap sur la bande, hors de ce qui se touche (champ, bouton, proposition), quitte la saisie : le
    // clavier et les propositions se retirent, comme quand on choisit un lieu.
    val bandFocusManager = LocalFocusManager.current
    val bandKeyboard = LocalSoftwareKeyboardController.current
    val stepFieldAreas = remember { StepFieldAreas() }
    var bandCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    // La bande ne suit pas son contenu qui grandit, et ne monte pas a l'ouverture d'un bloc au-dela de ce
    // qu'il faut pour le voir : c'est l'utilisateur qui choisit son cran. Elle ne bouge seule que pour se
    // caler quand un parcours arrive, et le temps d'une saisie.
    val sheet = remember { DetentSheetState(pinned = false) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val marginPx = with(density) { SheetDetentMargin.toPx() }
    val minGapPx = with(density) { SheetDetentMinGap.toPx() }
    /*
     * UNE SEULE mise en page, quoi qu'il y ait d'ouvert : sous l'en-tete, les totaux, le profil ou les details
     * et les etapes defilent ensemble.
     *
     * La bande passait d'une mise en page a une autre quand le profil ou les details s'ouvraient. Or ils se
     * retirent des qu'un champ prend le focus : le champ touche etait detruit avec sa mise en page, perdait
     * aussitot le focus, et plus aucune etape ne se laissait saisir. Rien ici ne doit donc deplacer les
     * etapes dans l'arbre selon l'etat de la saisie ou du calcul.
     */
    val bodyScroll = rememberScrollState()
    val rowPositions = remember { HashMap<Long, LayoutCoordinates>() }
    var highlight by remember { mutableStateOf<RevealRequest?>(null) }
    // La legende des pentes se lit au bout de la ligne d'ajout tant que le profil est ferme ; ouvert, son
    // "i" passe a cote des segments (cf. ResultsSummary).
    val slopeLegend = settings.takeIf {
        it.routeSlopeLine && state.route is RouteState.Done && !state.profileVisible
    }
    val railLabels = if (settings.plannerStepNumbers) stepLabels else null

    /*
     * Les crans : sous les totaux seuls, sous les segments Profil | Details (l'apercu), sous la ligne des etapes que retient
     * [SheetDetents.stepsDetentRow], sous le profil ouvert, sous les surfaces et sous les details ouverts.
     * Un repere dans un contenu qui defile compte a sa place NON defilee : le cran ne bouge pas avec la liste.
     */
    val marks: (Map<String, Float>) -> List<Float> = { bottoms ->
        val bodyOffset = bodyScroll.value.toFloat()
        listOfNotNull(
            bottoms[AnchorTotals]?.plus(bodyOffset) ?: bottoms[AnchorHeader],
            bottoms[AnchorSummary]?.plus(bodyOffset),
            bottoms[AnchorStepsRow]?.plus(bodyOffset),
            bottoms[AnchorProfile]?.plus(bodyOffset),
            bottoms[AnchorSurfaces]?.plus(bodyOffset),
            bottoms[AnchorDetails]?.plus(bodyOffset),
        )
    }
    val collapseAnimated: () -> Unit = {
        scope.launch {
            sheet.animateTo(0f, followContentGrowth = false)
            state.collapseOrClose()
        }
    }

    // Une etape vient d'etre ajoutee : la bande monte au besoin et fait defiler sa liste pour la poser au
    // milieu, puis l'allume (cf. SheetDetents.planReveal).
    LaunchedEffect(state.revealRequest) {
        val request = state.revealRequest ?: return@LaunchedEffect
        // La bande ouverte et posee, et la nouvelle ligne mise en page.
        snapshotFlow { sheet.fullPx > 0 && sheet.heightPx > 0f && sheet.settled }.first { it }
        withFrameNanos { }
        val panel = sheet.panel?.takeIf { it.isAttached }
        val row = rowPositions[request.stepId]?.takeIf { it.isAttached }
        val scroller = sheet.anchors[AnchorBody]?.takeIf { it.isAttached }
        if (panel != null && row != null && scroller != null) {
            val scrollerTop = panel.localBoundingBoxOf(scroller, clipBounds = false).top
            val rowBox = panel.localBoundingBoxOf(row, clipBounds = false)
            val plan = SheetDetents.planReveal(
                rowTopPx = rowBox.top - scrollerTop + bodyScroll.value,
                rowHeightPx = rowBox.height,
                scrollerTopPx = scrollerTop,
                viewportPx = scroller.size.height.toFloat(),
                maxScrollPx = bodyScroll.maxValue.toFloat(),
                detents = sheet.detents(marks, marginPx, minGapPx),
                currentPx = sheet.visible(),
                rowsWanted = minOf(3, state.steps.size),
            )
            val duration = if (request.quick) QuickRevealMs else SheetAnimationMs
            val sheetMoves = abs(plan.heightPx - sheet.visible()) > 1f
            val listMoves = abs(plan.scrollPx - bodyScroll.value) > 1f
            coroutineScope {
                if (sheetMoves) launch { sheet.animateTo(plan.heightPx, followContentGrowth = false, durationMs = duration) }
                if (listMoves) launch { bodyScroll.animateScrollTo(plan.scrollPx.roundToInt(), tween(duration, easing = SheetEasing)) }
                // Depuis une infobulle, la surbrillance attend que tout soit pose : vue pendant le mouvement,
                // elle serait perdue. Depuis la bande, le regard y est deja : elle part a mi-course.
                if (sheetMoves || listMoves) delay(if (request.quick) duration / 2L else duration.toLong())
                highlight = request
            }
        } else highlight = request
        state.consumeReveal(request)
    }

    // Le temps d'une saisie, la bande est depliee : posee plus bas, elle laissait le champ et ses propositions
    // sous le clavier. Elle revient ensuite ou elle etait, sauf si le doigt l'a deplacee entre-temps.
    var heightBeforeEditing by remember { mutableStateOf<Float?>(null) }
    val editing = state.editingId != null
    LaunchedEffect(editing) {
        if (editing) {
            // Le profil ou les details viennent de se retirer : la hauteur pleine est celle d'apres.
            withFrameNanos { }
            withFrameNanos { }
            if (sheet.heightPx > 0f && sheet.visible() < sheet.fullPx - 1f) {
                if (heightBeforeEditing == null) heightBeforeEditing = sheet.heightPx
                sheet.animateTo(sheet.fullPx.toFloat(), durationMs = QuickRevealMs)
                // Le clavier change la hauteur pleine pendant qu'il monte : la bande la suit.
                sheet.pinned = true
            }
        } else {
            val previousHeight = heightBeforeEditing ?: return@LaunchedEffect
            heightBeforeEditing = null
            if (sheet.pinned || sheet.animating) {
                // Le profil ou les details reviennent, et un parcours a pu arriver : les crans sont ceux d'apres.
                withFrameNanos { }
                withFrameNanos { }
                val target = SheetDetents.atLeast(sheet.detents(marks, marginPx, minGapPx), previousHeight)
                sheet.animateTo(target, followContentGrowth = false)
            }
        }
    }
    // Un parcours arrive, et ses totaux poussent la suite sous le bord : la bande se cale sur le cran qui
    // montre au moins ce qu'elle montrait. Deja sur un cran, elle ne bouge pas.
    val routeDone = state.route is RouteState.Done
    LaunchedEffect(routeDone) {
        if (!routeDone) return@LaunchedEffect
        withFrameNanos { }
        withFrameNanos { }
        snapshotFlow { sheet.heightPx > 0f && sheet.settled }.first { it }
        // En saisie, la bande est depliee : elle se calera en revenant.
        if (sheet.pinned || state.editingId != null) return@LaunchedEffect
        val target = SheetDetents.atLeast(sheet.detents(marks, marginPx, minGapPx), sheet.visible())
        if (abs(target - sheet.visible()) > 1f) sheet.animateTo(target, followContentGrowth = false)
    }

    // Profil ou details ouverts par les segments : la bande monte JUSTE assez pour les voir - le profil
    // entier, les details jusqu'a la fin des surfaces - et jamais plus bas qu'elle n'etait. Au plafond, si la
    // place manque, les totaux sortent entierement de la vue et les segments viennent sous l'en-tete.
    fun revealBlock(wantedKey: String) {
        scope.launch {
            withFrameNanos { }
            withFrameNanos { }
            val bottom = sheet.anchorBottoms()[wantedKey] ?: return@launch
            val tabsTop = sheet.anchorTop(AnchorSummary) ?: return@launch
            val scrollerTop = sheet.anchorTop(AnchorBody) ?: return@launch
            val offset = bodyScroll.value.toFloat()
            val plan = SheetDetents.revealBlock(
                wantedBottomPx = bottom + offset + marginPx, currentPx = sheet.visible(), fullPx = sheet.fullPx.toFloat(),
                // Les totaux finissent une marge au-dessus des segments (cf. ResultsSummary).
                hiddenHeadPx = tabsTop + offset - scrollerTop - with(density) { Spacing.s.toPx() },
                maxScrollPx = bodyScroll.maxValue.toFloat(),
            )
            coroutineScope {
                if (plan.heightPx > sheet.visible() + 1f) launch { sheet.animateTo(plan.heightPx, followContentGrowth = false) }
                if (abs(plan.scrollPx - offset) > 1f) launch {
                    bodyScroll.animateScrollTo(plan.scrollPx.roundToInt(), tween(SheetAnimationMs, easing = SheetEasing))
                }
            }
        }
    }
    fun scrollToTotals() {
        scope.launch { bodyScroll.animateScrollTo(0, tween(SheetAnimationMs, easing = SheetEasing)) }
    }
    // Descendue a l'apercu, la bande montre les totaux : c'est ce cran-la, quel que fut le defilement.
    LaunchedEffect(sheet) {
        snapshotFlow { sheet.settled }.collect { settled ->
            if (!settled || bodyScroll.value == 0) return@collect
            val preview = (sheet.anchorBottoms()[AnchorSummary] ?: return@collect) + bodyScroll.value + marginPx
            if (sheet.visible() <= preview + 1f) scrollToTotals()
        }
    }
    val onProfileTab: () -> Unit = {
        state.toggleProfile()
        if (state.profileVisible) revealBlock(AnchorProfile) else scrollToTotals()
    }
    val onDetailsTab: () -> Unit = {
        state.toggleDetails()
        if (state.detailsVisible) revealBlock(AnchorSurfaces) else scrollToTotals()
    }

    DetentSheet(
        state = sheet,
        maxHeight = maxHeight,
        stretchMaxHeight = stretchMaxHeight,
        hiddenContentPx = { bodyScroll.maxValue },
        marks = marks,
        onCollapse = { state.collapseOrClose() },
        modifier = modifier,
        backgroundAlpha = BandAlpha,
        followContentGrowth = false,
        // A l'ouverture, la bande monte jusqu'au cran des etapes : trois etapes et l'ajout se voient.
        openTarget = { detents ->
            val stepsBottom = sheet.anchorBottoms()[AnchorStepsRow]
            if (stepsBottom == null) detents.last() else SheetDetents.nearest(detents, stepsBottom + marginPx)
        },
        reportWhileMoving = false,
        onVisibleHeight = onVisibleHeight,
        onTopInRoot = { onCoverTop(it) },
        innerModifier = Modifier
            // Un tap hors du champ qui a le focus (et de sa croix) quitte la saisie ; un glissement non.
            // Observe sans rien prendre : le bouton ou la proposition touches font aussi leur office.
            .onGloballyPositioned { bandCoordinates = it; stepFieldAreas.bandBottom = it.boundsInWindow().bottom }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var isTap = true
                    while (true) {
                        val change = awaitPointerEvent(PointerEventPass.Final).changes
                            .firstOrNull { it.id == down.id } ?: break
                        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                            isTap = false
                        }
                        if (!change.pressed) {
                            val inWindow = bandCoordinates?.localToWindow(change.position)
                            val onStepField = inWindow != null && stepFieldAreas.contains(inWindow)
                            if (isTap && !onStepField) {
                                bandKeyboard?.hide()
                                bandFocusManager.clearFocus()
                            }
                            break
                        }
                    }
                }
            }
            .padding(start = Spacing.l, end = Spacing.l, bottom = Spacing.l),
    ) {
        BandHeader(
            state = state,
            // Seulement quand le calcul n'a pu aboutir faute de reseau et de zone hors ligne : c'est la
            // seule panne qu'un nouvel essai peut lever.
            canRefresh = state.route is RouteState.NoNetwork,
            // Un nouvel essai, depuis la position du moment si le parcours en part.
            onRefresh = { if (state.canRefreshPosition) state.refreshCurrentPosition() else state.retryRoute() },
            onCollapse = collapseAnimated,
            onSave = onImport,
            onExport = onDownload,
            // L'alerte eteinte dans les reglages n'a pas de son a regler.
            alertSound = settings.offTrackAlertSound.takeIf { settings.offTrackAlertActive },
            onAlertSound = onAlertSound,
            onReset = { confirmerReset = true },
            modifier = Modifier.detentAnchor(sheet, AnchorHeader),
        )
        Column(Modifier.weight(1f, fill = false).detentAnchor(sheet, AnchorBody).verticalScroll(bodyScroll)) {
            ResultsSummary(state, imperial, settings, sheet, onProfileTab, onDetailsTab)
            ResultsBlock(state, imperial, settings, lastLabelInsetPx, sheet)
            StepList(
                state, onPickCurrentPosition, onPickOnMap, sensorEnabled, geocoding, history, onPlaceChosen,
                onPlaceForgotten, slopeLegend = slopeLegend, stepLabels = railLabels, stepFieldAreas = stepFieldAreas,
                sheet = sheet, rowPositions = rowPositions, highlight = highlight,
                modifier = Modifier.padding(top = Spacing.s),
            )
        }
    }
    if (confirmerReset) {
        AlertDialog(
            onDismissRequest = { confirmerReset = false },
            title = { Text(stringResource(R.string.planner_reset_confirm_title)) },
            text = { Text(stringResource(R.string.planner_reset_confirm_text)) },
            confirmButton = {
                TextButton(onClick = { confirmerReset = false; state.reset() }) {
                    Text(stringResource(R.string.planner_reset))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmerReset = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

/**
 * "Actualiser" (refaire le parcours depuis la position du moment) n'est plus dans le menu : Luc l'a retire le
 * 2026-12-08. Son code reste en place - l'entree du menu, [RoutePlannerState.canRefreshPosition],
 * [RoutePlannerState.refreshCurrentPosition], [PlannerStep.fromCurrentPosition] - au cas ou les testeurs le
 * redemanderaient : il suffira de repasser a vrai.
 *
 * A TRANCHER debut janvier 2027 : le restaurer, ou supprimer ce code.
 */
private const val RefreshMenuShown = false

/** Les reperes des crans de la bande (cf. [detentAnchor]), et les zones qui defilent. */
private const val AnchorHeader = "header"
private const val AnchorTotals = "totals"
private const val AnchorSummary = "summary"
private const val AnchorStepsRow = "stepsRow"
private const val AnchorProfile = "profile"
private const val AnchorSurfaces = "surfaces"
private const val AnchorDetails = "details"
private const val AnchorBody = "body"

/** Une etape ajoutee depuis la bande elle-meme : le regard y est deja, le defilement va plus vite. */
private const val QuickRevealMs = 220

/** Duree de la surbrillance d'une etape ajoutee : depuis une infobulle, puis depuis la bande. */
private const val HighlightMs = 2000
private const val QuickHighlightMs = 1000

/**
 * En-tete : la poignee, le titre et la pastille de la discipline ; puis, une fois le parcours calcule,
 * Enregistrer et le menu des autres gestes (Exporter, Reinitialiser) ; enfin la croix.
 *
 * **La discipline en pastille, et non sur une ligne a elle.** Elle se regle une fois par trajet et se
 * change rarement apres : 60 dp de ligne pleine pour elle repoussaient les etapes. Elle reste visible a
 * cote du titre - elle conditionne tout le calcul.
 *
 * **Enregistrer reste visible**, c'est le geste attendu une fois le parcours calcule ; Actualiser, Exporter, le
 * son de l'alerte et Reinitialiser, plus rares, passent dans le menu. Reinitialiser, seul geste qui efface, demande toujours
 * confirmation.
 *
 * La poignee et la croix rangent la bande (cf. collapseOrClose) : toutes deux gardent le trajet.
 */
@Composable
private fun BandHeader(
    state: RoutePlannerState,
    canRefresh: Boolean,
    onRefresh: () -> Unit,
    onCollapse: () -> Unit,
    onSave: () -> Unit,
    onExport: () -> Unit,
    alertSound: Boolean?,
    onAlertSound: (Boolean) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var askWakeScreen by remember { mutableStateOf(false) }
    val context = LocalContext.current
    if (askWakeScreen) AlertWakeDialog(onDismiss = { askWakeScreen = false })
    val scheme = MaterialTheme.colorScheme
    val done = state.route is RouteState.Done
    SheetTop(onCollapse = onCollapse, onClose = onCollapse, edgeGap = Spacing.l, modifier = modifier,
        handleModifier = Modifier.testTag("planner_handle"),
        // La feuille entiere se tire, poignee comprise : la poignee ne range que d'un toucher.
        handleSwipe = false,
        // Le calcul a echoue faute de reseau et de zone hors ligne : un appui le relance.
        extraAction = if (canRefresh) { {
            SheetRoundButton(Icons.Filled.Refresh, stringResource(R.string.action_refresh), onRefresh,
                Modifier.testTag("planner_refresh"))
        } } else null) {
        // Le style des titres d'ecran, ceux de la bibliotheque et des reglages.
        Text(stringResource(R.string.planner_title), style = MaterialTheme.typography.titleLarge,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        DisciplineChip(state.profile, { state.chooseProfile(it) }, Modifier.padding(start = Spacing.s))
        Spacer(Modifier.weight(1f))
        // Le recalcul se signale ICI, dans une ligne de hauteur fixe : la bande ne saute pas a chaque
        // changement d'etape.
        if (state.recomputing) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        if (done) {
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                IconButton(onClick = onSave, modifier = Modifier.size(40.dp).testTag("planner_save")) {
                    Icon(Icons.Outlined.Folder, stringResource(R.string.planner_action_save), Modifier.size(22.dp),
                        tint = scheme.onSurfaceVariant)
                }
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(40.dp).testTag("planner_more")) {
                        Icon(Icons.Filled.MoreVert, stringResource(R.string.planner_more_actions), Modifier.size(22.dp),
                            tint = scheme.onSurfaceVariant)
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        shape = MaterialTheme.shapes.medium,
                        containerColor = scheme.surfaceContainer,
                    ) {
                        // Le parcours part d'ou l'on etait : le refaire d'ou l'on est ne se fait que d'ici.
                        if (RefreshMenuShown && state.canRefreshPosition) DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_refresh)) },
                            leadingIcon = { Icon(Icons.Filled.Refresh, null, Modifier.size(20.dp)) },
                            onClick = { menuOpen = false; onRefresh() },
                            modifier = Modifier.testTag("planner_menu_refresh"),
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.planner_action_export)) },
                            leadingIcon = { Icon(Icons.Outlined.FileUpload, null, Modifier.size(20.dp)) },
                            onClick = { menuOpen = false; onExport() },
                        )
                        if (alertSound != null) DropdownMenuItem(
                            text = { Text(stringResource(R.string.planner_alert_sound)) },
                            // La cloche du tableau de bord, et non une coche : le menu garde sa largeur.
                            leadingIcon = { AlertBellIcon(alertSound, null, Modifier.size(20.dp)) },
                            // Le menu reste ouvert : l'icone qui change dit ce qu'on vient de regler.
                            onClick = {
                                val turningOn = !alertSound
                                onAlertSound(turningOn)
                                if (AlertWakeScreen.shouldAsk(turningOn, AlertWakeScreen.granted(context))) {
                                    menuOpen = false
                                    askWakeScreen = true
                                }
                            },
                            modifier = Modifier.testTag("planner_alert_sound")
                                .semantics { toggleableState = ToggleableState(alertSound) },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.planner_reset)) },
                            leadingIcon = { Icon(Icons.Filled.RestartAlt, null, Modifier.size(20.dp)) },
                            onClick = { menuOpen = false; onReset() },
                            colors = MenuDefaults.itemColors(textColor = scheme.error, leadingIconColor = scheme.error),
                        )
                    }
                }
            }
        }
    }
}

/**
 * La pastille de la discipline : son icone, son libelle court et le menu des cinq, chacune avec son icone.
 */
@Composable
private fun DisciplineChip(current: RoutingProfile, onSelect: (RoutingProfile) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val label = routingProfileShortLabel(current)
    val description = stringResource(R.string.planner_discipline, label)
    Box(modifier) {
        Row(
            Modifier.height(32.dp).clip(CircleShape)
                .border(1.dp, if (open) scheme.primary else scheme.outlineVariant, CircleShape)
                .clickable { open = true }
                .semantics { contentDescription = description }
                .testTag("planner_discipline")
                .padding(start = Spacing.s, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Icon(routingProfileIcon(current), null, Modifier.size(18.dp), tint = scheme.primary)
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Filled.ExpandMore, null, Modifier.size(16.dp), tint = scheme.onSurfaceVariant)
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = MaterialTheme.shapes.medium,
            containerColor = scheme.surfaceContainer,
            modifier = Modifier.width(212.dp),
        ) {
            RoutingProfile.entries.forEach { p ->
                val retenue = p == current
                DropdownMenuItem(
                    text = {
                        Text(routingProfileShortLabel(p), style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (retenue) FontWeight.SemiBold else FontWeight.Normal)
                    },
                    leadingIcon = { Icon(routingProfileIcon(p), null, Modifier.size(20.dp)) },
                    trailingIcon = if (retenue) { { Icon(Icons.Filled.Check, null, Modifier.size(18.dp)) } } else null,
                    onClick = { open = false; onSelect(p) },
                    colors = MenuDefaults.itemColors(
                        textColor = if (retenue) scheme.onPrimaryContainer else scheme.onSurface,
                        leadingIconColor = if (retenue) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                        trailingIconColor = scheme.onPrimaryContainer,
                    ),
                    modifier = Modifier.padding(horizontal = 6.dp).clip(MaterialTheme.shapes.small)
                        .then(if (retenue) Modifier.background(scheme.primaryContainer) else Modifier),
                )
            }
        }
    }
}

/**
 * Les etapes sur leur rail, puis la ligne fantome qui en ajoute une.
 *
 * La ligne fantome a la forme d'une etape a venir - un rond pointille sur le rail, un champ pointille - :
 * on comprend ce qui va se passer, au meme endroit que le futur champ. Le texte comme le rond ajoutent
 * l'etape, avant l'arrivee (cf. RoutePlannerState.addStep).
 */
@Composable
private fun StepList(
    state: RoutePlannerState,
    onPickCurrentPosition: (PlannerStep) -> Unit,
    onPickOnMap: (PlannerStep) -> Unit,
    sensorEnabled: Boolean,
    geocoding: GeocodingParams,
    history: PlannerHistory,
    onPlaceChosen: (GeocodePlace) -> Unit,
    onPlaceForgotten: (GeocodePlace) -> Unit,
    /** Les reglages de la legende des pentes, quand son "i" doit se poser au bout de la ligne d'ajout. */
    slopeLegend: SettingsEntity? = null,
    /** Libelle des pastilles par etape ; nul quand le reglage les masque. */
    stepLabels: Map<Long, String>? = null,
    stepFieldAreas: StepFieldAreas? = null,
    sheet: DetentSheetState,
    rowPositions: MutableMap<Long, LayoutCoordinates>,
    highlight: RevealRequest? = null,
    modifier: Modifier = Modifier,
) {
    val drag = remember { StepDrag() }
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val dragLabel = stringResource(R.string.planner_drag_step)
    // Le cran des etapes se pose sous la troisieme, ou sous la ligne d'ajout tant qu'il y en a trois ou moins.
    val rowCount = state.steps.size + if (state.canAddStep) 1 else 0
    val anchorRow = SheetDetents.stepsDetentRow(state.steps.size, rowCount)
    Column(modifier) {
        state.steps.forEachIndexed { i, step ->
            // Par identifiant, et non par rang : une ligne deposee ailleurs garde son champ, son focus et
            // ses propositions, au lieu de les laisser a celle qui prend sa place.
            key(step.id) {
                StepRow(
                    state = state, step = step, index = i,
                    railLabel = stepLabels?.get(step.id), stepFieldAreas = stepFieldAreas,
                    placeholder = stringResource(
                        when {
                            i == 0 -> R.string.planner_start
                            i == state.steps.lastIndex -> R.string.planner_end
                            else -> R.string.planner_via
                        }
                    ),
                    onPickCurrentPosition = onPickCurrentPosition,
                    onPickOnMap = onPickOnMap,
                    sensorEnabled = sensorEnabled,
                    geocoding = geocoding,
                    history = history,
                    onPlaceChosen = onPlaceChosen,
                    onPlaceForgotten = onPlaceForgotten,
                    highlight = highlight?.takeIf { it.stepId == step.id },
                    onPositioned = { rowPositions[step.id] = it },
                    modifier = Modifier
                        .then(if (i == anchorRow) Modifier.detentAnchor(sheet, AnchorStepsRow) else Modifier)
                        .onSizeChanged { drag.heights[step.id] = it.height }
                        .zIndex(if (drag.from == i) 1f else 0f)
                        .graphicsLayer { translationY = drag.shift(i, state.steps.map { it.id }) }
                        // La ligne tenue se detache par une TEINTE, et non par une ombre : une ombre tombe
                        // vers le bas, et laissait sous la ligne une marge plus large qu'au-dessus. La teinte
                        // est opaque - les lignes qu'on survole ne doivent pas transparaitre dessous.
                        .then(
                            if (drag.from == i) Modifier.background(
                                MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.extraSmall)
                            else Modifier
                        ),
                    // Le glisser-deposer part de la PASTILLE du rail : plus de poignee, ses 28 dp reviennent aux
                    // libelles. Le geste est celui d'avant : la ligne suit le doigt, ses voisines se decalent,
                    // l'ordre ne change qu'au lacher.
                    handle = Modifier
                        .semantics { contentDescription = dragLabel }
                        .pointerInput(step.id) {
                            detectDragGestures(
                                onDragStart = {
                                    // Le clavier et le focus se retirent : on range des etapes, on n'en saisit plus.
                                    focusManager.clearFocus()
                                    drag.start(state.steps.indexOfFirst { it.id == step.id })
                                    strongHaptic(context)
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    val avant = drag.to
                                    drag.move(amount.y, state.steps.map { it.id })
                                    if (drag.to != avant) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                },
                                onDragEnd = { drag.end()?.let { (a, b) -> state.moveStepTo(a, b) } },
                                onDragCancel = { drag.end() },
                            )
                        },
                )
            }
        }
        var legende by rememberSaveable { mutableStateOf(false) }
        val legendButton: @Composable () -> Unit = {
            if (slopeLegend != null) {
                Box(
                    Modifier.size(SlopeLegendButtonSize).clip(CircleShape)
                        .clickable { legende = !legende }.testTag("planner_slope_legend_info"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Info, stringResource(R.string.settings_profile_slope_legend),
                        Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (state.canAddStep) {
            GhostAddRow(
                onAdd = { state.addStep() },
                modifier = if (anchorRow == state.steps.size) Modifier.detentAnchor(sheet, AnchorStepsRow) else Modifier,
                trailing = legendButton,
            )
        } else if (slopeLegend != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { legendButton() }
        }
        // Sous la ligne, et non dans une fenetre : le trace colorie reste visible au-dessus de la bande,
        // et la legende se lit a cote de lui.
        if (slopeLegend != null && legende) {
            SlopeLegend(SlopeRamp.DefaultClassTenths, slopeLegend.profLegendFont,
                Modifier.fillMaxWidth().padding(vertical = Spacing.xs).testTag("planner_slope_legend"),
                bold = slopeLegend.profLegendBold)
        }
    }
}

/** Largeur du bout de ligne, a droite du champ : celle de la corbeille. */
private val TrashSlotWidth = 36.dp

/**
 * "Ajouter une etape" : une etape a venir. Un rond pointille portant un "+" sur le rail, puis un champ au
 * contour pointille portant le libelle ; l'un et l'autre ajoutent l'etape. A droite, la place de la
 * corbeille des etapes (ou le "i" de la legende des pentes), pour que le champ s'aligne sur les leurs.
 */
@Composable
private fun GhostAddRow(onAdd: () -> Unit, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    val scheme = MaterialTheme.colorScheme
    val primary = scheme.primary
    val dashed = scheme.outline
    val addLabel = stringResource(R.string.planner_add_step)
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.width(RailWidth + Spacing.s).height(FieldHeight + FieldGap * 2)
                .clickable(onClick = onAdd)
                .semantics { contentDescription = addLabel }
                .testTag("planner_add_step_icon"),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(Modifier.width(RailWidth), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(20.dp).drawBehind {
                        val w = 1.5.dp.toPx()
                        drawCircle(primary, radius = (size.minDimension - w) / 2, style = Stroke(
                            width = w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.dp.toPx())),
                        ))
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Add, null, Modifier.size(14.dp), tint = primary)
                }
            }
        }
        Box(
            Modifier.weight(1f).padding(vertical = FieldGap).height(FieldHeight)
                .clip(MaterialTheme.shapes.small)
                .drawBehind {
                    val w = 1.dp.toPx()
                    drawRoundRect(dashed, topLeft = Offset(w / 2, w / 2),
                        size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()),
                        style = Stroke(width = w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
                }
                .clickable(onClick = onAdd)
                .testTag("planner_add_step")
                .padding(start = FieldTextPadding),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(addLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                color = primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.width(TrashSlotWidth).offset(x = Spacing.s), contentAlignment = Alignment.Center) { trailing() }
    }
}

/**
 * Le rail d'une etape : le trait qui la relie a ses voisines, et son repere a hauteur du champ. Chaque
 * ligne dessine sa part - la moitie haute vers la precedente, la moitie basse vers la suivante, jusqu'au
 * bas de ses propositions si elles sont ouvertes - et les parts se rejoignent d'une ligne a l'autre.
 */
private fun Modifier.stepRail(
    index: Int, count: Int, line: Color, mark: Color, hole: Color, via: Color,
    /** Libelle de la pastille, comme sur la carte : nul, le repere d'origine (anneau, cible, point). */
    label: String? = null,
    /** Couleur du libelle, posee sur [mark] : celle du texte sur la couleur primaire du theme. */
    onMark: Color = Color.White,
    /** Echelle du repere : le rebond d'une etape qu'on vient d'ajouter. */
    markScale: Float = 1f,
) = drawWithCache {
    // Le pinceau du libelle, cree une fois pour toutes tant que le libelle et la taille ne changent pas.
    val labelPaint = label?.let {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = onMark.toArgb()
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            textSize = railLabelTextSp(it.length).sp.toPx() * markScale
        }
    }
    onDrawBehind {
        val x = RailWidth.toPx() / 2
        val y = (FieldGap + FieldHeight / 2).toPx()
        val w = 2.dp.toPx()
        if (index > 0) drawLine(line, Offset(x, 0f), Offset(x, y), w)
        if (index < count - 1) drawLine(line, Offset(x, y), Offset(x, size.height), w)
        val c = Offset(x, y)
        if (label != null && labelPaint != null) {
            // Aux couleurs du theme, comme la pastille de la carte : disque primaire detache du rail par un
            // anneau du fond, libelle au centre.
            val radius = RailBadgeRadius.toPx() * markScale
            drawCircle(hole, radius, c)
            drawCircle(mark, radius * (1 - RailBadgeRing), c)
            val baseline = y - (labelPaint.ascent() + labelPaint.descent()) / 2f
            drawContext.canvas.nativeCanvas.drawText(label, x, baseline, labelPaint)
            return@onDrawBehind
        }
        when (index) {
            0 -> {
                drawCircle(hole, 7.dp.toPx(), c)
                drawCircle(mark, 5.5.dp.toPx(), c, style = Stroke(3.dp.toPx()))
            }
            count - 1 -> {
                drawCircle(mark, 9.5.dp.toPx(), c)
                drawCircle(hole, 8.dp.toPx(), c)
                drawCircle(mark, 5.dp.toPx(), c)
            }
            else -> {
                drawCircle(hole, 5.dp.toPx(), c)
                drawCircle(via, 3.dp.toPx(), c)
            }
        }
    }
}

/**
 * Les zones a l'ecran des champs d'etape, croix comprises : un tap sur la bande hors de toutes quitte la
 * saisie (cf. RoutePlannerBand). Tenues en permanence, et non au seul focus : un champ prend le focus au
 * relachement meme du tap, avant toute nouvelle mise en page.
 */
private class StepFieldAreas {
    val bounds = mutableMapOf<Long, Rect>()
    /** Bas de la bande, en coordonnees de fenetre : les propositions flottantes ne descendent pas plus bas. */
    var bandBottom by mutableStateOf<Float?>(null)
    fun contains(point: Offset): Boolean = bounds.values.any { it.contains(point) }
}

/** Une etape : sa pastille (qu'on glisse), son champ, sa suppression, puis ses propositions. */
@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
private fun StepRow(
    state: RoutePlannerState,
    step: PlannerStep,
    index: Int,
    /** Libelle de la pastille du rail (A, 1, 2, B), comme sur la carte ; nul, le repere d'origine. */
    railLabel: String? = null,
    stepFieldAreas: StepFieldAreas? = null,
    placeholder: String,
    onPickCurrentPosition: (PlannerStep) -> Unit,
    onPickOnMap: (PlannerStep) -> Unit,
    sensorEnabled: Boolean,
    geocoding: GeocodingParams,
    history: PlannerHistory,
    onPlaceChosen: (GeocodePlace) -> Unit,
    onPlaceForgotten: (GeocodePlace) -> Unit,
    modifier: Modifier = Modifier,
    /** Le geste de la pastille du rail : le glisser-deposer, pose par la liste qui sait ou deposer (cf. StepDrag). */
    handle: Modifier = Modifier,
    /** L'etape vient d'etre ajoutee : son champ s'allume puis s'eteint, sa pastille rebondit. */
    highlight: RevealRequest? = null,
    /** La ligne a l'ecran : la bande la retrouve pour la montrer (cf. SheetDetents.planReveal). */
    onPositioned: (LayoutCoordinates) -> Unit = {},
) {
    val glow = remember(step.id) { Animatable(0f) }
    val markPop = remember(step.id) { Animatable(1f) }
    LaunchedEffect(highlight) {
        val request = highlight ?: return@LaunchedEffect
        launch {
            markPop.snapTo(0.4f)
            markPop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMediumLow))
        }
        glow.snapTo(1f)
        glow.animateTo(0f, tween(if (request.quick) QuickHighlightMs else HighlightMs, easing = LinearOutSlowInEasing))
    }
    var focused by remember(step.id) { mutableStateOf(false) }
    // Le clic sur l'affichage replie ne peut PAS demander le focus lui-meme : tant qu'il tient la place du
    // champ, celui-ci n'est pas compose et son FocusRequester n'a aucun noeud a saisir - la demande levait
    // une exception, et l'application se fermait des qu'on revenait sur une etape deja remplie. Le clic
    // reclame donc le champ, et le focus lui est donne a la composition suivante, une fois qu'il existe.
    var wantsFocus by remember(step.id) { mutableStateOf(false) }
    // Le texte du champ ET la position du curseur. Une etape remplie s'ouvre sur son libelle, curseur la ou
    // l'on a touche (cf. le cadre replie, plus bas) ; sans lieu retenu, le champ suit la frappe.
    var fieldValue by remember(step.id) { mutableStateOf(TextFieldValue(step.query)) }
    // La frappe changee d'ailleurs - la croix, un choix dans les propositions - se recopie dans le champ.
    LaunchedEffect(step.query, step.target) {
        if (step.target == null && fieldValue.text != step.query) {
            fieldValue = TextFieldValue(step.query, TextRange(step.query.length))
        }
    }
    // Mise en page du libelle replie : elle dit quel caractere se trouve sous le doigt.
    var labelLayout by remember(step.id) { mutableStateOf<TextLayoutResult?>(null) }
    // La ligne de l'etape a l'ecran : les propositions flottent sous elle, a sa largeur.
    var rowBounds by remember(step.id) { mutableStateOf<Rect?>(null) }
    // Une etape retiree ne laisse pas sa zone derriere elle (cf. StepFieldAreas).
    DisposableEffect(step.id) { onDispose { stepFieldAreas?.bounds?.remove(step.id) } }
    // La liste des etapes defile sur elle-meme : un champ situe en bas peut voir ses propositions naitre
    // hors de la zone visible. On les y ramene des qu'elles apparaissent, faute de quoi la premiere ligne
    // - la position actuelle, ou le spinner - resterait invisible sous le bord.
    val bringIntoView = remember(step.id) { BringIntoViewRequester() }
    val focusRequester = remember(step.id) { FocusRequester() }
    // Choisir une proposition termine la saisie : on rend le clavier et on relache le focus, faute de quoi
    // le clavier resterait leve devant une bande dont il n'y a plus rien a lire.
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    fun settle() { keyboard?.hide(); focusManager.clearFocus() }
    // Interrogation du geocodeur, une frappe stabilisee - meme delai et meme seuil que la recherche de
    // lieu de la carte : c'est le meme service, et il refuserait une requete par lettre.
    val ctx = LocalContext.current
    LaunchedEffect(step.query, step.target, step.retry) {
        val q = step.query.trim()
        if (step.target != null || q.length < 3) {
            step.results = emptyList(); step.searching = false; step.failed = false; return@LaunchedEffect
        }
        step.searching = true
        step.failed = false
        delay(350)
        // Une seconde tentative avant d'abandonner : le premier appel paie l'ouverture de la liaison et
        // echoue parfois au delai, la ou le suivant, sur connexion deja etablie, repond aussitot.
        var found = PlaceSearch.search(ctx, geocoding.base, q, geocoding.lang, geocoding.limit, geocoding.center)
        if (found == null) {
            delay(300)
            found = PlaceSearch.search(ctx, geocoding.base, q, geocoding.lang, geocoding.limit, geocoding.center)
        }
        step.results = found ?: emptyList()
        step.failed = found == null
        step.searching = false
    }
    // Ce que l'etape AFFICHE au repos : le lieu retenu s'il y en a un, sinon la frappe en cours. Un lieu
    // retenu n'est pas modifiable en place - on tape par-dessus, ce qui le remplace (cf.
    // RoutePlannerState.type) : le champ de saisie, lui, ne porte donc jamais que [PlannerStep.query].
    val shown = when (val t = step.target) {
        is StepTarget.Place -> t.place.label
        StepTarget.CurrentPosition -> stringResource(R.string.planner_current_position)
        null -> step.query
    }
    // Le champ vient d'apparaitre a la demande d'un clic : il est desormais compose, on peut lui donner le
    // focus. Sous garde malgre tout - un focus refuse doit rendre la main a l'affichage replie, pas fermer
    // l'application.
    LaunchedEffect(wantsFocus) {
        if (wantsFocus) {
            runCatching { focusRequester.requestFocus() }
            wantsFocus = false
        }
    }
    val scheme = MaterialTheme.colorScheme
    val fieldShape = MaterialTheme.shapes.small
    val fieldStyle = MaterialTheme.typography.bodyMedium
    Column(
        modifier.bringIntoViewRequester(bringIntoView).onGloballyPositioned {
            // La place ENTIERE de la ligne, meme en partie defilee hors de la bande : c'est elle que suit la
            // fenetre des propositions.
            rowBounds = Rect(it.positionInWindow(), it.size.toSize())
            onPositioned(it)
        }.stepRail(
            index, state.steps.size,
            line = scheme.outlineVariant, mark = scheme.primary, hole = scheme.surface, via = scheme.onSurfaceVariant,
            label = railLabel, onMark = scheme.onPrimary, markScale = markPop.value,
        )
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // La pastille du rail se tient sous le doigt : on y saisit l'etape pour la glisser ailleurs.
            Box(handle.width(RailWidth + Spacing.s).height(FieldHeight + FieldGap * 2))
            val glowColor = scheme.primary
            Box(
                Modifier.weight(1f).padding(vertical = FieldGap).height(FieldHeight)
                    // La zone du champ, croix comprise (cf. StepFieldAreas).
                    .onGloballyPositioned { coordinates -> stepFieldAreas?.bounds?.put(step.id, coordinates.boundsInWindow()) }
                    // La surbrillance d'une etape ajoutee, posee PAR-DESSUS le champ : son fond est opaque.
                    .drawWithContent {
                        drawContent()
                        val alpha = glow.value
                        if (alpha > 0f) {
                            val radius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx())
                            drawRoundRect(glowColor.copy(alpha = 0.22f * alpha), cornerRadius = radius)
                            drawRoundRect(glowColor.copy(alpha = alpha), cornerRadius = radius, style = Stroke(1.5.dp.toPx()))
                        }
                    },
            ) {
                if (step.target != null && !focused && !wantsFocus) {
                    // Etape choisie et champ au repos : on montre le libelle TRONQUE. Un champ de saisie
                    // ne sait pas abreger - il fait defiler son texte et le coupe net au bord, sans dire
                    // qu'il en reste. Le champ reel reprend sa place des qu'on le touche.
                    // Le tap ouvre le champ SUR le libelle, curseur au caractere touche : on corrige une adresse
                    // sans la retaper. Effacer, c'est la croix.
                    val textStartPx = with(LocalDensity.current) { FieldTextPadding.toPx() }
                    fun openAt(offset: Int) {
                        fieldValue = TextFieldValue(shown, TextRange(offset.coerceIn(0, shown.length)))
                        wantsFocus = true
                    }
                    Box(
                        Modifier.fillMaxSize().clip(fieldShape)
                            .background(scheme.surfaceContainerLow)
                            .border(1.dp, scheme.outlineVariant, fieldShape)
                            .pointerInput(shown) {
                                detectTapGestures { tap ->
                                    val layout = labelLayout
                                    val offset = layout?.getOffsetForPosition(
                                        Offset(tap.x - textStartPx, layout.size.height / 2f),
                                    ) ?: shown.length
                                    openAt(offset)
                                }
                            }
                            // Lecteurs d'ecran : le meme geste, curseur en fin de libelle.
                            .semantics { onClick { openAt(shown.length); true } }
                            // A droite, la place de la croix : le libelle s'abrege avant elle.
                            .padding(start = FieldTextPadding, end = FieldClearPadding),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(shown, maxLines = 1, overflow = TextOverflow.Ellipsis, style = fieldStyle,
                            onTextLayout = { labelLayout = it })
                    }
                } else {
                    // Le champ s'ouvre sur le libelle de l'etape, curseur la ou l'on a touche : la frappe le
                    // corrige EN PLACE, et le texte corrige part au geocodeur. Le lieu reste pose tant qu'on
                    // n'a rien tape, et revient si l'on ressort du champ ; effacer, c'est la croix.
                    CompactOutlinedTextField(
                        value = fieldValue,
                        onValueChange = { next ->
                            val textChanged = next.text != fieldValue.text
                            fieldValue = next
                            // Deplacer le curseur ne change rien a l'etape ; changer le texte remplace le lieu.
                            if (textChanged) state.type(step, next.text)
                        },
                        singleLine = true,
                        shape = fieldShape,
                        colors = tintedFieldColors(),
                        modifier = Modifier.fillMaxSize().focusRequester(focusRequester)
                            .onFocusChanged {
                                focused = it.isFocused
                                state.setEditing(step, it.isFocused)
                                if (it.isFocused) state.focus(step)
                            },
                        textStyle = fieldStyle,
                        placeholder = {
                            Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = fieldStyle, color = scheme.onSurfaceVariant)
                        },
                        // Les marges du libelle au repos : le texte reste a la meme place en ouvrant le champ,
                        // et s'arrete avant la croix au lieu de passer dessous.
                        contentPadding = OutlinedTextFieldDefaults.contentPadding(
                            start = FieldTextPadding, end = FieldClearPadding, top = 8.dp, bottom = 8.dp,
                        ),
                    )
                }
                // Attente et effacement POSES SUR le champ, et non dans son emplacement d'icone de fin :
                // le texte garde ainsi la meme marge a gauche qu'a droite, et court sous eux, que leur
                // transparence laisse lire. Le spinner se tient a gauche de la croix : l'interrogation
                // porte sur ce qu'on vient de taper, elle appartient au champ et non a la liste dessous.
                Row(
                    Modifier.align(Alignment.CenterEnd).padding(end = Spacing.s),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    if (step.searching) {
                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                    }
                    if (shown.isNotEmpty()) {
                        Box(
                            Modifier.size(24.dp).clip(CircleShape).clickable { state.clearStep(step) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.Close, stringResource(R.string.planner_clear_step),
                                Modifier.size(16.dp), tint = scheme.onSurfaceVariant)
                        }
                    }
                }
            }
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                // Le bord droit de la corbeille, et non celui de sa cible, tombe sur le bord de la bande.
                IconButton(onClick = { state.removeStep(index) }, enabled = state.steps.size > 2,
                    modifier = Modifier.offset(x = Spacing.s).size(width = 36.dp, height = 40.dp)) {
                    Icon(TunturoIcons.Trash, stringResource(R.string.planner_remove_step), Modifier.size(20.dp),
                        tint = scheme.onSurfaceVariant.copy(alpha = if (state.steps.size > 2) 1f else 0.38f))
                }
            }
        }
        val vierge = focused && step.untouched
        val rappels = if (vierge) history.places.filter { !state.usesPlace(it.label, step) } else emptyList()
        // Un champ vierge propose TOUJOURS quelque chose - au minimum le point a montrer sur la carte, qui
        // ne depend d'aucun capteur : la zone de propositions se ramene donc dans le champ des qu'il est vierge.
        val suggesting = focused && (step.searching || step.results.isNotEmpty() ||
            step.failed || vierge || rappels.isNotEmpty())
        LaunchedEffect(suggesting, step.results.size, step.searching) {
            if (suggesting) bringIntoView.bringIntoView()
        }
        // Les propositions tiennent dans UNE carte, sous le champ et a l'aplomb de ses bords : elles se
        // lisent comme ce que le champ offre, et non comme des lignes de la bande entre deux etapes.
        //
        // Elles FLOTTENT par-dessus ce qui suit - les autres etapes, les totaux, le profil, les details -
        // au lieu de les repousser : une fenetre sans focus, qui laisse le clavier et le curseur au champ.
        // Elles ne passent jamais sur le clavier : trop pres de lui, elles s'ouvrent au-dessus du champ
        // (cf. suggestionsSpace). Elles defilent au-dela de leur hauteur.
        if (vierge || rappels.isNotEmpty() || step.failed || step.results.isNotEmpty()) {
            val density = LocalDensity.current
            val startPx = with(density) { (RailWidth + Spacing.s).roundToPx() }
            val endPx = with(density) { 64.dp.roundToPx() }
            val widthDp = with(density) { ((rowBounds?.width ?: 0f) - startPx - endPx).coerceAtLeast(0f).toDp() }
            // Tiree vers le bas pendant la saisie, la bande passe derriere le clavier : son bas ne suffit pas.
            val keyboardTop = (LocalView.current.rootView.height - WindowInsets.ime.getBottom(density)).toFloat()
            val statusBottom = WindowInsets.statusBars.getTop(density).toFloat()
            val space = with(density) {
                val row = rowBounds ?: Rect.Zero
                suggestionsSpace(
                    rowTopPx = row.top, rowBottomPx = row.bottom, topLimitPx = statusBottom,
                    bottomLimitPx = minOf(stepFieldAreas?.bandBottom ?: keyboardTop, keyboardTop),
                    gapPx = Spacing.xs.toPx(), enoughPx = SuggestionsEnoughHeight.toPx(),
                    maxAbovePx = SuggestionsMaxHeightAbove.toPx(),
                )
            }
            val maxHeightDp = with(density) { space.maxHeightPx.toDp() }
            Popup(
                popupPositionProvider = remember(startPx, space.above) { FieldSuggestionsPosition(startPx, space.above) },
                properties = PopupProperties(focusable = false),
            ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = scheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, scheme.outlineVariant),
                shadowElevation = 2.dp,
                modifier = Modifier.width(widthDp).heightIn(max = maxHeightDp).testTag("planner_suggestions"),
            ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = Spacing.xs)) {
            // Position actuelle : proposee au focus tant que rien n'a ete tape, et non offerte par un bouton
            // permanent. Elle n'est utile qu'a l'instant ou l'on remplit un champ vide.
            // Seulement si la localisation est allumee dans le telephone : sans position connue, le calcul
            // echouerait sur un "Aucun itineraire" que rien n'expliquerait. Une proposition qu'on ne peut pas
            // honorer ne vaut rien. L'AFFICHAGE du repere sur la carte, lui, n'entre pas en compte - la
            // position se demande au capteur le temps du calcul, sans rien poser sur la carte.
            // Elle peut servir PLUSIEURS fois dans un meme trajet : partir d'ou l'on est, passer par un col et
            // y revenir, c'est la boucle, et c'est le trajet le plus courant a pied comme a velo. Seul le
            // doublon COLLE - deux etapes voisines sur le meme point - reste hors de portee : le troncon entre
            // les deux serait de longueur nulle, et le moteur refuse la requete entiere.
            if (sensorEnabled && vierge && state.canUseCurrentPosition(step)) {
                SuggestionRow(
                    label = stringResource(R.string.planner_current_position),
                    icon = true,
                    onClick = { onPickCurrentPosition(step); settle() },
                )
            }
            /*
             * Un point MONTRE sur la carte, juste apres la position actuelle - et en tete quand celle-ci sert
             * deja ailleurs dans le trajet, la ligne ci-dessus ne s'affichant plus.
             *
             * **Ce qu'aucune frappe ne trouve.** Un depart de sentier, un col, un croisement de pistes, le coin
             * d'un parking : le geocodeur n'a pas de nom pour eux, et les chercher au clavier ne rend rien. Le
             * seul moyen de les designer est de les montrer, et la carte est deja dessous.
             *
             * Offerte sans condition de capteur ni de reseau, a la difference de la position actuelle : montrer
             * un endroit ne demande rien a personne. L'adresse qui suivra, elle, passe par le geocodeur - mais
             * son silence ne coute que le nom (cf. RoutePlannerState.nameMapPoint), jamais l'etape.
             */
            if (vierge) {
                SuggestionRow(
                    label = stringResource(R.string.planner_pick_on_map),
                    icon = true,
                    image = Icons.Filled.Place,
                    onClick = { onPickOnMap(step); settle() },
                )
            }
            /*
             * Historique : les huit derniers lieux retenus, proposes au focus d'un champ vide, comme la
             * position actuelle et au meme moment.
             *
             * Ils s'effacent des la premiere frappe : ce qu'on tape prime toujours sur ce qu'on a fait hier,
             * et deux listes superposees au-dessus d'un clavier ne se lisent pas.
             *
             * Un lieu DEJA POSE ailleurs dans le trajet n'y figure pas : le choisir donnerait deux etapes au
             * meme endroit, donc un troncon de longueur nulle. Celui de l'etape courante, lui, reste offert -
             * c'est elle qu'on est en train de remplacer.
             */
            if (rappels.isNotEmpty()) {
                rappels.forEach { lieu ->
                    SuggestionRow(
                        label = lieu.label,
                        icon = true,
                        image = Icons.Filled.History,
                        onClick = { onPlaceChosen(lieu); state.chooseSuggestion(step, lieu); settle() },
                        onForget = { onPlaceForgotten(lieu) },
                    )
                }
            }
            // Echec du service : on le DIT, avec de quoi reessayer. Le silence laissait croire que le lieu
            // n'existait pas.
            if (step.failed) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable { step.askRetry() }
                        .padding(horizontal = Spacing.m),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.planner_search_failed), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                    // Le style d'un bouton de dialogue (labelLarge) : c'est le meme genre de geste.
                    Text(stringResource(R.string.planner_retry), style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary)
                }
            }
            step.results.forEach { place ->
                SuggestionRow(label = place.label, icon = false,
                    onClick = { onPlaceChosen(place); state.chooseSuggestion(step, place); settle() })
            }
            }
            }
            }
        }
    }
}

/** Place sous le champ a partir de laquelle les propositions s'y tiennent : deux lignes se lisent. */
private val SuggestionsEnoughHeight = 96.dp

/** Au-dessus du champ, les propositions ne montent pas plus haut : la carte reste visible. */
private val SuggestionsMaxHeightAbove = 240.dp

/** Le cote du champ ou s'ouvrent les propositions, et la hauteur dont elles disposent. */
internal data class SuggestionsSpace(val above: Boolean, val maxHeightPx: Float)

/**
 * Ou ouvrir les propositions d'un champ : dessous s'il y reste [enoughPx], sinon du cote le plus large.
 *
 * La place decide, et non le nombre de propositions : la liste ne change pas de cote pendant qu'on tape. Elle
 * ne depasse jamais la place du cote retenu - une hauteur minimale la faisait passer sur le clavier.
 *
 * @param topLimitPx le bas de la barre de statut ; [bottomLimitPx] le bas de la bande, ou le haut du clavier.
 */
internal fun suggestionsSpace(
    rowTopPx: Float, rowBottomPx: Float, topLimitPx: Float, bottomLimitPx: Float,
    gapPx: Float, enoughPx: Float, maxAbovePx: Float,
): SuggestionsSpace {
    val below = (bottomLimitPx - rowBottomPx - gapPx).coerceAtLeast(0f)
    val above = (rowTopPx - topLimitPx - gapPx).coerceIn(0f, maxAbovePx)
    return if (below >= enoughPx || below >= above) SuggestionsSpace(false, below) else SuggestionsSpace(true, above)
}

/** Place les propositions contre la ligne de l'etape, dessous ou dessus, decalees du rail comme le champ. */
private class FieldSuggestionsPosition(private val startPx: Int, private val above: Boolean) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize,
    ): IntOffset = IntOffset(
        anchorBounds.left + startPx,
        if (above) anchorBounds.top - popupContentSize.height else anchorBounds.bottom,
    )
}

/** Une proposition sous un champ : la position actuelle, ou un lieu rendu par le geocodeur. */
@Composable
private fun SuggestionRow(
    label: String,
    icon: Boolean,
    onClick: () -> Unit,
    image: androidx.compose.ui.graphics.vector.ImageVector = Icons.Filled.MyLocation,
    onForget: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(onClick = onClick)
            .padding(start = Spacing.m, end = if (onForget != null) Spacing.xs else Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon) {
            // L'historique en gris : ce n'est qu'un rappel. Les deux gestes - ou je suis, un point de la
            // carte - dans l'accent.
            val teinte = if (onForget != null) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.primary
            Icon(image, null, Modifier.size(18.dp), tint = teinte)
        }
        Text(label, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = if (icon) Spacing.m else 0.dp, top = 6.dp, bottom = 6.dp).weight(1f))
        /*
         * La croix des seules propositions d'HISTORIQUE (cf. [onForget] : les autres ne la passent pas).
         *
         * Visible, et non un appui long : l'historique se remplit tout seul de ce qu'on consulte, il faut
         * donc pouvoir en retirer ce qu'on n'y a pas mis expres - et un geste que rien n'annonce n'existe
         * pas pour qui ne le connait pas deja.
         *
         * Rien a fermer ni a rouvrir : la ligne disparait, les autres remontent, le champ garde le focus.
         */
        if (onForget != null) {
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                IconButton(onClick = onForget, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Filled.Close, stringResource(R.string.planner_forget_place),
                        Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * Le resume du calcul, en tete de la bande : les totaux (Distance, Duree, D+, D-), puis les segments
 * Profil | Details. Ce qu'ils ouvrent vient dessous (cf. [ResultsBlock]).
 *
 * **En tete, et non sous les etapes** : les totaux restent a la meme place quel que soit le nombre
 * d'etapes, et forment a eux seuls le premier cran, l'apercu, qui rend la carte.
 *
 * **Distance puis Duree** : la paire qui dit si le trajet convient, lue d'abord ; l'effort ensuite.
 *
 * Rien tant que le parcours n'a pas deux etapes ; les echecs se disent ici, a la place des totaux.
 */
@Composable
private fun ResultsSummary(
    state: RoutePlannerState,
    imperial: Boolean,
    settings: SettingsEntity,
    sheet: DetentSheetState,
    onProfileTab: () -> Unit,
    onDetailsTab: () -> Unit,
) {
    when (val r = state.route) {
        RouteState.Idle -> Unit
        // Premier calcul : rien a montrer encore, et le spinner de l'en-tete le dit deja.
        RouteState.Loading -> Unit
        // Deux echecs, deux messages : le trajet qu'on ne sait pas relier, et la position qu'on ne sait pas
        // trouver. Le second n'a jamais atteint le moteur.
        RouteState.Failed -> Text(stringResource(R.string.geocode_no_route),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.s))
        RouteState.NoPosition -> Text(stringResource(R.string.planner_no_position),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.s))
        // Le reseau, lui, porte de quoi REDEMANDER : rien n'est a corriger dans le trajet.
        RouteState.NoNetwork -> Row(
            Modifier.padding(top = Spacing.s).fillMaxWidth().heightIn(min = 44.dp)
                .clickable { state.retryRoute() },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.planner_no_network), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.planner_retry), style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary)
        }
        is RouteState.Done -> {
            val (_, stats) = rememberShownPart(r, state.zoomRange)
            // Zoome, la duree est ESTIMEE au prorata de la distance : le moteur ne la rend que pour
            // le trajet entier - d'ou le "~" qui la precede.
            val partSeconds = if (r.track.stats.distance > 0)
                r.seconds * stats.distance / r.track.stats.distance else 0.0
            val blockShown = state.profileShown || state.detailsShown
            Column(
                Modifier.padding(top = Spacing.s).fillMaxWidth()
                    // Un bloc ouvert prolonge la carte : ses coins bas passent au bloc (cf. ResultsBlock).
                    .background(MaterialTheme.colorScheme.surfaceContainerLow,
                        if (blockShown)
                            MaterialTheme.shapes.medium.copy(bottomStart = CornerSize(0), bottomEnd = CornerSize(0))
                        else MaterialTheme.shapes.medium)
                    .padding(start = Spacing.m, end = Spacing.m, top = Spacing.m, bottom = if (blockShown) 0.dp else Spacing.s),
            ) {
                // Memes colonnes, memes tailles et meme reglage que les infos d'une trace sous son profil.
                TrackInfoColumns(
                    routeInfos(stats, if (state.zoomed) partSeconds else r.seconds, state.zoomed, imperial,
                        durationSecond = true),
                    fontSp = settings.profBarFont,
                    bold = settings.profBarBold,
                    modifier = Modifier.fillMaxWidth().detentAnchor(sheet, AnchorTotals).testTag("planner_totals"),
                )
                Row(
                    Modifier.padding(top = Spacing.s).fillMaxWidth().detentAnchor(sheet, AnchorSummary),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    ResultTabs(state.profileVisible, state.detailsVisible, onProfileTab, onDetailsTab, Modifier.weight(1f))
                    // La legende des pentes, derriere un "i", quand le profil est colorie par pente.
                    if (settings.routeSlopeLine && state.profileVisible) SlopeLegendInfo(settings)
                    // Retour a la vue complete du profil zoome.
                    if (state.zoomed) {
                        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                            IconButton(onClick = { state.resetZoom() }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Filled.Fullscreen, stringResource(R.string.planner_zoom_out),
                                    Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Ce qu'ouvrent les segments Profil | Details : il prolonge la carte des totaux, juste au-dessus.
 */
@Composable
private fun ResultsBlock(
    state: RoutePlannerState,
    imperial: Boolean,
    settings: SettingsEntity,
    lastLabelInsetPx: Float,
    sheet: DetentSheetState,
) {
    val r = state.route as? RouteState.Done ?: return
    if (!state.profileShown && !state.detailsShown) return
    val (samples, stats) = rememberShownPart(r, state.zoomRange)
    Column(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow,
                MaterialTheme.shapes.medium.copy(topStart = CornerSize(0), topEnd = CornerSize(0)))
            .padding(start = Spacing.m, end = Spacing.m, top = Spacing.s, bottom = Spacing.s),
    ) {
        if (state.profileShown) {
            BoxWithConstraints(Modifier.fillMaxWidth().detentAnchor(sheet, AnchorProfile)) {
                val hauteurGraphe = profileChartHeight(
                    settings.profileVerticalScale, stats.min, stats.max,
                    samples.last().x - samples.first().x,
                    constraints.maxWidth, PlannerChartMaxHeight, settings.profAxisFont,
                )
                Box(Modifier.fillMaxWidth().height(hauteurGraphe), contentAlignment = Alignment.Center) {
                    ElevationProfile(
                        samples = samples, stats = stats,
                        grid = settings.profileGrid,
                        slope = settings.routeSlopeLine,
                        lineColor = MaterialTheme.colorScheme.primary,
                        axisFontSp = settings.profAxisFont,
                        axisBold = settings.profAxisBold,
                        cursorX = state.cursor,
                        onScrub = { state.tapProfile(it) },
                        // Un appui simple ouvre le profil en grand, le curseur pose ou l'on a touche.
                        onTap = { state.tapProfile(it); state.openViewer(PlannerViewer.PROFILE) },
                        onZoom = { scale, fraction -> state.zoomBy(scale, fraction, r.track.samples.size) },
                        // Double-tap : un grossissement franc au point vise, la ou le pincement dose.
                        onDoubleTap = { fraction -> state.zoomBy(2f, fraction, r.track.samples.size) },
                        lastLabelInsetPx = lastLabelInsetPx,
                        verticalScale = settings.profileVerticalScale,
                        modifier = Modifier.fillMaxWidth().fillMaxHeight().testTag("planner_profile"),
                    )
                }
            }
        }
        if (state.detailsShown) {
            DetailsZone(
                done = r, imperial = imperial,
                onOpen = { v, initial -> state.openViewer(v, initial) },
                modifier = Modifier.padding(bottom = Spacing.xs).detentAnchor(sheet, AnchorDetails),
                // Un cran entre les surfaces et les types de voies.
                surfacesModifier = Modifier.detentAnchor(sheet, AnchorSurfaces),
            )
        }
    }
}

/**
 * La portion affichee du parcours : la plage zoomee du profil, ou tout le parcours. Le kilometrage n'est
 * jamais remis a zero, seules les stats sont recalculees sur la portion visible.
 */
@Composable
private fun rememberShownPart(done: RouteState.Done, zoom: IntRange?): Pair<List<Sample>, TrackStats> =
    remember(done.track, zoom) {
        val all = done.track.samples
        val shown = if (zoom != null && zoom.last < all.size) all.subList(zoom.first, zoom.last + 1) else all
        shown to if (zoom != null) TrackMath.statsOf(shown) else done.track.stats
    }

/**
 * Les segments Profil | Details : un seul ouvert a la fois, toucher celui qui l'est le referme. L'etat
 * ouvert se lit sur le segment, en teinte secondaire, sans ligne de plus.
 */
@Composable
private fun ResultTabs(
    profileOpen: Boolean,
    detailsOpen: Boolean,
    onProfile: () -> Unit,
    onDetails: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.height(36.dp).clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(3.dp),
    ) {
        ResultTab(stringResource(R.string.planner_tab_profile), profileOpen, onProfile,
            Modifier.weight(1f).testTag("planner_tab_profile"))
        ResultTab(stringResource(R.string.planner_tab_details), detailsOpen, onDetails,
            Modifier.weight(1f).testTag("planner_details_toggle"))
    }
}

@Composable
private fun ResultTab(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier.fillMaxHeight().clip(RoundedCornerShape(9.dp))
            .background(if (selected) scheme.secondaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .semantics { this.selected = selected },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Libelle par defaut d'une couche importee : les deux bouts du trajet. */
fun defaultRouteName(steps: List<StepTarget>, currentPositionLabel: String): String {
    fun label(t: StepTarget) = when (t) {
        is StepTarget.Place -> t.place.label.substringBefore(',')
        StepTarget.CurrentPosition -> currentPositionLabel
    }
    val a = steps.firstOrNull()?.let(::label) ?: return ""
    val b = steps.lastOrNull()?.let(::label) ?: return a
    // Une boucle revient a son depart : "Position actuelle - Position actuelle" ne dit rien de plus que
    // "Position actuelle", et fait deux fois plus long dans la bibliotheque.
    return if (steps.size < 2 || a == b) a else "$a - $b"
}

/**
 * De quoi interroger le geocodeur depuis une etape : l'instance reglee, la langue, le nombre de propositions
 * et l'endroit autour duquel chercher. Un porteur de valeurs plutot qu'une fonction de recherche : une
 * lambda `suspend` traversant un composable perd son caractere suspendu a la compilation, et l'appel ne
 * compile plus.
 *
 * [center], en (lon, lat), classe les propositions par proximite sans perdre la notoriete des lieux (cf.
 * Photon.rank). Nul - aucune position connue, aucune carte encore cadree -, le service repond comme avant.
 */
data class GeocodingParams(
    val base: String, val lang: String, val limit: Int, val center: Pair<Double, Double>? = null,
)

/** Discipline retenue au demarrage du planificateur, tiree des reglages. */
fun initialProfile(settings: SettingsEntity): RoutingProfile = RoutingProfile.of(settings.routingProfile)

/**
 * Le glisser-deposer d'une etape, le temps du geste.
 *
 * **L'ordre ne change qu'au lacher.** Pendant le geste, les lignes ne font que se DECALER a l'ecran : la
 * ligne tenue suit le doigt, et ses voisines glissent d'un cran pour lui faire place. Reordonner la liste a
 * chaque ligne franchie aurait relance le calcul de l'itineraire autant de fois, pour des ordres de passage
 * que personne n'a demandes.
 *
 * Hors de la composition, et sans Compose au-dela de l'etat : c'est ici que se decide ou la ligne tombe, et
 * cela se teste (cf. `StepDragTest`).
 */
internal class StepDrag {
    /** La hauteur de chaque ligne, par identifiant d'etape : c'est elle qui dit quand une voisine est franchie. */
    val heights = mutableStateMapOf<Long, Int>()

    /** Le rang de la ligne tenue, ou null hors du geste. */
    var from by mutableStateOf<Int?>(null)
        private set

    /** Le rang ou elle tomberait si l'on lachait maintenant. */
    var to by mutableStateOf<Int?>(null)
        private set

    /** Le chemin parcouru par le doigt depuis le debut du geste, en pixels. */
    var offset by mutableFloatStateOf(0f)
        private set

    fun start(index: Int) {
        if (index < 0) return
        from = index; to = index; offset = 0f
    }

    /**
     * Le doigt a bouge de [dy] : la ligne tombe au-dela de chaque voisine dont elle a franchi la MOITIE,
     * comme on s'y attend d'une liste qu'on range a la main.
     */
    fun move(dy: Float, ids: List<Long>) {
        val f = from ?: return
        offset += dy
        var t = f
        var parcouru = 0f
        if (offset > 0) {
            while (t < ids.lastIndex) {
                val h = heights[ids[t + 1]] ?: break
                if (offset < parcouru + h / 2f) break
                parcouru += h; t++
            }
        } else {
            while (t > 0) {
                val h = heights[ids[t - 1]] ?: break
                if (-offset < parcouru + h / 2f) break
                parcouru += h; t--
            }
        }
        to = t
    }

    /** Le decalage a l'ecran de la ligne [index] : le doigt pour la ligne tenue, un cran pour celles
     *  qu'elle a franchies, rien pour les autres. */
    fun shift(index: Int, ids: List<Long>): Float {
        val f = from ?: return 0f
        val t = to ?: return 0f
        if (index == f) return offset
        val h = heights[ids.getOrNull(f)]?.toFloat() ?: return 0f
        return when {
            index in (f + 1)..t -> -h
            index in t until f -> h
            else -> 0f
        }
    }

    /** Fin du geste : le deplacement a appliquer, ou null si la ligne revient a sa place. */
    fun end(): Pair<Int, Int>? {
        val f = from; val t = to
        from = null; to = null; offset = 0f
        return if (f != null && t != null && f != t) f to t else null
    }
}

/** Hauteur maximale du profil dans la bande du planificateur. */
private val PlannerChartMaxHeight = 110.dp
