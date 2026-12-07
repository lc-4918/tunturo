package com.tunturo.app.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.MutatorMutex
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlin.math.roundToInt

/** Duree des mouvements d'une feuille : crans, ouverture, blocs qui s'ouvrent. */
const val SheetAnimationMs = 380

/** La feuille lachee glisse vers son cran vite, puis se pose en douceur. */
val SheetEasing = CubicBezierEasing(0.2f, 0.85f, 0.25f, 1f)

/** Marge entre le bas d'un element et le bord de l'ecran, quand la feuille s'arrete sous lui. */
val SheetDetentMargin = 8.dp

/** Deux crans plus proches n'en font qu'un. */
val SheetDetentMinGap = 24.dp

/** Glissement qui suffit a passer au cran voisin, si loin soit-il. */
val SheetStepDistance = 48.dp

/** Glissement sous le cran le plus bas au-dela duquel la feuille se range. */
val SheetCollapseDistance = 24.dp

/**
 * La hauteur montree d'une feuille a crans, ses crans, et ce qui les mesure.
 *
 * La feuille est toujours mise en page a sa hauteur pleine [fullPx] (son contenu, plafonne), puis
 * repoussee vers le bas pour n'en laisser voir que [visible] : c'est ce qui la fait glisser sans
 * remettre son contenu en page a chaque image.
 *
 * [pinned] : la feuille est depliee en entier, et le reste quand son contenu grandit. Une feuille qui ne
 * doit jamais monter seule (cf. `followContentGrowth` de [DetentSheet]) ne l'est jamais.
 */
@Stable
class DetentSheetState(pinned: Boolean = true) {
    var fullPx by mutableIntStateOf(0)
    var pinned by mutableStateOf(pinned)
    var heightPx by mutableFloatStateOf(0f)
    /** Un doigt tire la feuille. */
    var dragging by mutableStateOf(false)
    /** La feuille glisse vers une hauteur demandee (cran, ouverture, revelation). */
    var animating by mutableStateOf(false)
    internal var rawPx = 0f
    /** La hauteur montree au debut du geste. */
    internal var dragStartPx = 0f
    /** Un doigt est pose sur la feuille : seul un vrai geste la tire depuis une liste, pas un defilement demande. */
    internal var touched = false
    /** Le geste en cours est parti d'une zone qui defile, arrivee au bout de son defilement. */
    internal var draggedFromScroll = false
    /** Un seul mouvement a la fois : le dernier demande interrompt le precedent, et le doigt les interrompt tous. */
    private val motion = MutatorMutex()
    var panel: LayoutCoordinates? = null
    val anchors = HashMap<String, LayoutCoordinates>()

    /** Ni geste ni mouvement : la hauteur montree est celle ou la feuille s'est posee. */
    val settled: Boolean get() = !dragging && !animating

    fun visible(): Float = if (pinned) fullPx.toFloat() else heightPx.coerceAtMost(fullPx.toFloat())

    /** Le bas de chaque repere, dans la feuille (un contenu defilant compte a sa place defilee). */
    fun anchorBottoms(): Map<String, Float> {
        val panelCoordinates = panel?.takeIf { it.isAttached } ?: return emptyMap()
        return anchors.mapNotNull { (key, coordinates) ->
            if (!coordinates.isAttached) null
            else key to panelCoordinates.localBoundingBoxOf(coordinates, clipBounds = false).bottom
        }.toMap()
    }

    /** Le haut d'un repere dans la feuille, ou null s'il n'est pas a l'ecran. */
    fun anchorTop(key: String): Float? {
        val panelCoordinates = panel?.takeIf { it.isAttached } ?: return null
        val coordinates = anchors[key]?.takeIf { it.isAttached } ?: return null
        return panelCoordinates.localBoundingBoxOf(coordinates, clipBounds = false).top
    }

    /**
     * Les crans, en hauteur montree : les reperes que [marks] retient (en bas de repere, dans la feuille),
     * plus [extraPx] (la marge, et la barre de navigation), puis la hauteur pleine.
     */
    fun detents(marks: (Map<String, Float>) -> List<Float>, extraPx: Float, minGapPx: Float): List<Float> {
        val full = fullPx.toFloat()
        if (panel?.isAttached != true) return listOf(full)
        return SheetDetents.of(marks(anchorBottoms()).map { it + extraPx }, full, minGapPx)
    }

    /** Fait glisser la feuille jusqu'a [target], au rythme des crans. */
    suspend fun animateTo(target: Float, followContentGrowth: Boolean = true, durationMs: Int = SheetAnimationMs) {
        motion.mutate {
            val start = visible()
            pinned = false
            heightPx = start
            animating = true
            try {
                animate(start, target, animationSpec = tween(durationMs, easing = SheetEasing)) { value, _ -> heightPx = value }
            } finally {
                animating = false
            }
            pinned = followContentGrowth && target >= fullPx - 1f
        }
    }

    /**
     * Le doigt prend la feuille la ou elle est. Sans effet si le geste est deja commence (cf. [dragBy]).
     */
    internal fun startDrag() {
        if (dragging) return
        dragging = true
        dragStartPx = visible()
        rawPx = dragStartPx
        heightPx = dragStartPx
        pinned = false
    }

    /** Arrete le mouvement en cours : sans cela il disputait la feuille au doigt. */
    internal suspend fun stopMotion() = motion.mutate { animating = false }

    /**
     * Le doigt a bouge de [delta]. Le PREMIER deplacement d'un geste peut arriver avant `onDragStarted`, que
     * draggable lance a part : compte depuis la hauteur d'un geste precedent - zero a l'ouverture -, il
     * rangeait la feuille des qu'on la touchait. C'est donc lui qui commence le geste, au besoin.
     */
    internal fun dragBy(delta: Float) {
        startDrag()
        rawPx -= delta
        heightPx = SheetDetents.rubber(rawPx, fullPx.toFloat())
    }
}

/** Retient l'element comme repere de cran. */
fun Modifier.detentAnchor(sheet: DetentSheetState, key: String): Modifier =
    onGloballyPositioned { sheet.anchors[key] = it }

/**
 * Une feuille a crans posee au bas de la carte : coins hauts arrondis, fond du theme presque opaque.
 *
 * Elle se tire de n'importe ou (sauf de ce qui garde ses propres gestes : un profil qui zoome) ; une liste
 * defile d'abord, et tire la feuille une fois au bout, ou si elle n'a rien a defiler. Elle se pose sur les
 * crans que [marks] tire de ses reperes (cf. [detentAnchor]), et deplie en entier. Lachee franchement sous
 * le cran le plus bas, elle se range : [onCollapse].
 *
 * @param maxHeight le plafond de la feuille.
 * @param followContentGrowth depliee en entier, la feuille suit son contenu qui grandit (tableau de bord) ;
 *   faux, elle ne monte jamais seule (calcul d'itineraire).
 * @param resnapKey un contenu qui change sous cette cle recale la feuille sur le cran le plus proche,
 *   une fois les blocs poses ; null : jamais.
 * @param openTarget la hauteur d'ouverture, tiree des crans : la feuille y monte depuis le bas de l'ecran
 *   a sa premiere mise en page ; null : elle apparait depliee.
 * @param reportWhileMoving la hauteur montree est rapportee a chaque image ; faux, seulement posee (pour
 *   qui recadre la carte a chaque changement).
 * @param onVisibleHeight la hauteur montree, en pixels.
 * @param onTopInRoot le haut de la feuille, en pixels de la racine, a chaque image de ses mouvements : ce
 *   qu'elle recouvre en dessous (les boutons du coin bas-droit s'effacent un a un, cf. MapBottomRightControls).
 */
@Composable
fun DetentSheet(
    state: DetentSheetState,
    maxHeight: Dp,
    marks: (Map<String, Float>) -> List<Float>,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
    backgroundAlpha: Float = 0.96f,
    followContentGrowth: Boolean = true,
    resnapKey: Any? = null,
    openTarget: ((List<Float>) -> Float)? = null,
    reportWhileMoving: Boolean = true,
    onVisibleHeight: (Int) -> Unit = {},
    onTopInRoot: (Int) -> Unit = {},
    extraDetentPx: Float = 0f,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    /** Pose apres le geste : marges du contenu, barre de navigation, etiquette de test. */
    innerModifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val density = LocalDensity.current
    val extraPx = with(density) { SheetDetentMargin.toPx() } + extraDetentPx
    val minGapPx = with(density) { SheetDetentMinGap.toPx() }
    val collapsePx = with(density) { SheetCollapseDistance.toPx() }
    val stepPx = with(density) { SheetStepDistance.toPx() }
    val currentOnCollapse by rememberUpdatedState(onCollapse)
    val currentOnVisibleHeight by rememberUpdatedState(onVisibleHeight)
    val currentOnTopInRoot by rememberUpdatedState(onTopInRoot)
    val currentMarks by rememberUpdatedState(marks)
    val currentOpenTarget by rememberUpdatedState(openTarget)
    val scope = rememberCoroutineScope()

    LaunchedEffect(state, reportWhileMoving) {
        snapshotFlow { if (reportWhileMoving || state.settled) state.visible().roundToInt() else null }
            .filterNotNull().distinctUntilChanged().collect { currentOnVisibleHeight(it) }
    }
    // Ouverture : a la premiere mise en page, la feuille monte du bas de l'ecran jusqu'a son cran.
    LaunchedEffect(state, state.fullPx > 0) {
        if (state.fullPx == 0 || openTarget == null) return@LaunchedEffect
        if (state.heightPx > 0f) return@LaunchedEffect
        state.pinned = false
        state.heightPx = 0f
        // Une image pour que les reperes soient poses avant d'en tirer le cran d'ouverture.
        androidx.compose.runtime.withFrameNanos { }
        val target = currentOpenTarget?.invoke(state.detents(currentMarks, extraPx, minGapPx)) ?: state.fullPx.toFloat()
        state.animateTo(target, followContentGrowth)
    }
    if (resnapKey != null) {
        // Le contenu a change, la feuille posee sur un cran : une fois les blocs poses, elle se recale sur
        // le cran le plus proche. Depliee en entier, elle le reste.
        LaunchedEffect(state.fullPx, resnapKey) {
            if (state.pinned || !state.settled) return@LaunchedEffect
            kotlinx.coroutines.delay(SheetAnimationMs + 80L)
            // Pendant l'attente, le doigt ou une fermeture a pu prendre la feuille : ne pas la lui reprendre.
            if (state.pinned || !state.settled) return@LaunchedEffect
            val full = state.fullPx.toFloat()
            val target = SheetDetents.nearest(state.detents(currentMarks, extraPx, minGapPx), state.heightPx.coerceAtMost(full))
            state.animateTo(target, followContentGrowth)
        }
    }

    // Le doigt quitte la feuille : elle se range, ou se pose sur un cran.
    val release: suspend (Float) -> Unit = { velocity ->
        val detents = state.detents(currentMarks, extraPx, minGapPx)
        val shown = state.heightPx.coerceAtMost(state.fullPx.toFloat())
        if (SheetDetents.collapses(detents, shown, velocity, collapsePx)) {
            state.dragging = false
            // Rangee : elle reviendra par son ouverture.
            state.pinned = currentOpenTarget == null
            state.heightPx = 0f
            currentOnCollapse()
        } else {
            state.animating = true
            state.dragging = false
            state.animateTo(SheetDetents.settleFrom(detents, state.dragStartPx, shown, velocity, stepPx), followContentGrowth)
        }
    }
    val currentRelease by rememberUpdatedState(release)
    val dragState = rememberDraggableState { delta -> state.dragBy(delta) }
    // Ce qu'une liste n'a pas defile tire la feuille ; une fois prise, elle garde le geste jusqu'au lacher.
    val scrollConnection = remember(state) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!state.draggedFromScroll || !state.touched) return Offset.Zero
                state.dragBy(available.y)
                return Offset(0f, available.y)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y == 0f || !state.touched || source != NestedScrollSource.UserInput) return Offset.Zero
                if (!state.draggedFromScroll) {
                    state.draggedFromScroll = true
                    state.startDrag()
                    scope.launch(start = CoroutineStart.UNDISPATCHED) { state.stopMotion() }
                }
                state.dragBy(available.y)
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!state.draggedFromScroll) return Velocity.Zero
                state.draggedFromScroll = false
                // Hors du geste de la liste : elle peut quitter la composition si la feuille se range.
                scope.launch { currentRelease(available.y) }
                return available
            }
        }
    }
    val shape = MaterialTheme.shapes.extraLarge.copy(bottomStart = CornerSize(0), bottomEnd = CornerSize(0))
    Column(
        modifier
            .offset { IntOffset(0, (state.fullPx - state.visible()).roundToInt().coerceAtLeast(0)) }
            .onSizeChanged { state.fullPx = it.height }
            // Pose apres le decalage : la position relevee est celle du haut REELLEMENT montre.
            .onGloballyPositioned {
                state.panel = it
                currentOnTopInRoot(it.positionInRoot().y.roundToInt())
            }
            .fillMaxWidth()
            .heightIn(max = maxHeight)
            .shadow(8.dp, shape, clip = false)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = backgroundAlpha), shape)
            .pointerInput(state) {
                awaitPointerEventScope {
                    while (true) {
                        state.touched = awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }
                    }
                }
            }
            .nestedScroll(scrollConnection)
            .draggable(
                dragState, Orientation.Vertical,
                onDragStarted = {
                    state.startDrag()
                    state.stopMotion()
                },
                onDragStopped = { velocity -> currentRelease(velocity) },
            )
            .then(innerModifier),
        verticalArrangement = verticalArrangement,
        content = content,
    )
}
