package com.tunturo.app.ui.alert

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.tunturo.app.R
import com.tunturo.app.domain.geo.Format
import com.tunturo.app.domain.geo.Trip
import com.tunturo.app.domain.model.Sample
import com.tunturo.app.ui.components.SheetRoundButton
import com.tunturo.app.ui.components.SheetTop
import com.tunturo.app.ui.routes.MapChromeActive
import com.tunturo.app.ui.theme.Spacing
import kotlin.math.roundToInt

/**
 * Un champ du tableau de bord : sa cle en base, son nom court (sur la carte) et son nom long (dans les
 * reglages).
 *
 * [onTrack] : le champ ne dit quelque chose que sur une trace suivie - ce qu'il en reste. Hors trace, il
 * n'a pas de valeur, et il ne s'affiche pas plutot que d'afficher un tiret. Ces champs-la ont leur
 * propre rangee, sous le nom de la trace.
 */
enum class DashboardField(
    val key: String,
    @StringRes val shortLabel: Int,
    @StringRes val settingsLabel: Int,
    val onTrack: Boolean = false,
) {
    SPEED("speed", R.string.dash_speed, R.string.dash_set_speed),
    DISTANCE("distance", R.string.dash_distance, R.string.dash_set_distance),
    DURATION("duration", R.string.dash_duration, R.string.dash_set_duration),
    ASCENT("ascent", R.string.dash_ascent, R.string.dash_set_ascent),
    DESCENT("descent", R.string.dash_descent, R.string.dash_set_descent),
    REMAINING("remaining", R.string.dash_remaining, R.string.follow_remaining, onTrack = true),
    REMAINING_TIME("remainingTime", R.string.dash_eta, R.string.dash_set_eta, onTrack = true),
    REMAINING_ASCENT("remainingAscent", R.string.dash_ascent_remaining, R.string.follow_ascent_remaining, onTrack = true),
    REMAINING_DESCENT("remainingDescent", R.string.dash_descent_remaining, R.string.follow_descent_remaining, onTrack = true);

    companion object {
        /** Les champs masques, lus de la colonne `dashboardHidden` : une cle inconnue s'ignore. */
        fun hidden(csv: String): Set<DashboardField> {
            val keys = csv.split(',').map { it.trim() }.toSet()
            return entries.filterTo(LinkedHashSet()) { it.key in keys }
        }

        /** La colonne apres avoir masque ou montre [field], dans l'ordre des champs. */
        fun withHidden(csv: String, field: DashboardField, hide: Boolean): String =
            withHiddenKey(csv, field.key, hide)

        /**
         * Les tailles reglees, par champ : `"speed:22,ascent:14"`. Un champ absent garde la taille par
         * defaut, une cle inconnue s'ignore, une valeur aberrante se ramene dans ses bornes.
         *
         * Les REGLEES plutot que toutes, comme les champs masques : un champ ajoute plus tard n'a pas
         * besoin d'une entree pour s'afficher correctement, et une base ancienne reste lisible.
         */
        fun fontSizes(csv: String): Map<DashboardField, Int> {
            val parCle = entries.associateBy { it.key }
            return csv.split(',').mapNotNull { part ->
                val i = part.indexOf(':')
                if (i <= 0) return@mapNotNull null
                val f = parCle[part.take(i).trim()] ?: return@mapNotNull null
                val sp = part.substring(i + 1).trim().toIntOrNull() ?: return@mapNotNull null
                f to sp.coerceIn(DashboardFontMinSp, DashboardFontMaxSp)
            }.toMap()
        }

        /** La taille de [field] apres l'avoir mise a [sp], dans l'ordre des champs. */
        fun withFontSize(csv: String, field: DashboardField, sp: Int): String {
            val tailles = fontSizes(csv).toMutableMap()
            if (sp == DashboardFontDefaultSp) tailles -= field else tailles[field] = sp
            return entries.filter { it in tailles }.joinToString(",") { "${it.key}:${tailles[it]}" }
        }

        /** Les champs a afficher de la rangee [onTrack], dans leur ordre. */
        fun shown(hidden: Set<DashboardField>, onTrack: Boolean): List<DashboardField> =
            entries.filter { it !in hidden && it.onTrack == onTrack }
    }
}

/**
 * Un profil altimetrique du tableau de bord, qu'on peut masquer dans les reglages. Sa cle s'ecrit dans la
 * meme colonne que les champs masques (`dashboardHidden`) : un profil de plus ne demande pas de migration,
 * et une base ancienne, qui ne connait pas ces cles, les montre tous les deux.
 */
enum class DashboardProfileKind(val key: String, @StringRes val settingsLabel: Int) {
    /** Le profil de la sortie, sous le compteur. */
    TRIP("tripProfile", R.string.dash_set_trip_profile),

    /** Le profil de la trace suivie, sous le suivi. */
    TRACK("trackProfile", R.string.dash_set_track_profile);

    companion object {
        /** Les profils masques, lus de la colonne `dashboardHidden`. */
        fun hidden(csv: String): Set<DashboardProfileKind> {
            val keys = csv.split(',').map { it.trim() }.toSet()
            return entries.filterTo(LinkedHashSet()) { it.key in keys }
        }

        /** La colonne apres avoir masque ou montre [kind]. */
        fun withHidden(csv: String, kind: DashboardProfileKind, hide: Boolean): String =
            withHiddenKey(csv, kind.key, hide)
    }
}

/**
 * La colonne des elements masques apres avoir masque ou montre la cle [key] : les champs d'abord, puis les
 * profils, chacun dans son ordre. Une cle inconnue s'en va ; celles des autres elements restent.
 */
internal fun withHiddenKey(csv: String, key: String, hide: Boolean): String {
    val keys = csv.split(',').map { it.trim() }.toMutableSet()
    if (hide) keys += key else keys -= key
    val order = DashboardField.entries.map { it.key } + DashboardProfileKind.entries.map { it.key }
    return order.filter { it in keys }.joinToString(",")
}

/**
 * Les calculs du tableau de bord qui ne sont pas de simple mise en forme.
 */
object DashboardMath {

    /**
     * Une position plus vieille que cela ne dit plus la vitesse du moment : le capteur en rend une toutes
     * les deux secondes, et deux absences de suite veulent dire qu'il ne sait plus - on ne fige pas la
     * derniere vitesse de marche sous les yeux de quelqu'un qui s'est arrete.
     */
    const val STALE_FIX_MS = 5_000L

    /** Temps en mouvement en deca duquel la moyenne ne vaut rien pour extrapoler. */
    const val MIN_MOVING_FOR_ETA_MS = 60_000L

    /**
     * Sans deplacement compte depuis ce temps (cf. TripStats.MIN_STEP_M), on n'avance pas : cinq metres en
     * vingt secondes, c'est moins de 1 km/h.
     */
    const val STILL_MS = 20_000L

    /**
     * La vitesse affichee : celle du capteur - a pied, un 1 km/h dit quelque chose -, sauf quand elle
     * n'est que du bruit. Zero :
     * - quand la position a vieilli : a l'arret prolonge, le service n'en demande plus (cf.
     *   LocationService.pace) ;
     * - quand elle ne depasse pas sa propre incertitude, telle que le capteur la donne ;
     * - quand la position n'a pas bouge depuis [STILL_MS] : telephone pose sur une table, le capteur
     *   annonce parfois quelques km/h, mais la distance, elle, ne ment pas.
     * Null tant qu'aucune position n'est arrivee.
     */
    fun speed(speedMps: Float?, speedAccuracyMps: Float?, fixAgeMs: Long?, stillMs: Long?): Float? {
        if (fixAgeMs == null) return null
        if (fixAgeMs > STALE_FIX_MS) return 0f
        val v = speedMps ?: return null
        if (speedAccuracyMps != null && v <= speedAccuracyMps) return 0f
        if (stillMs != null && stillMs > STILL_MS) return 0f
        return v
    }

    /**
     * Le temps restant estime : le restant, a la vitesse moyenne EN MOUVEMENT de la sortie. Les arrets ne
     * la tirent pas vers le bas - on ne sait pas s'il y en aura d'autres - et une moyenne de moins d'une
     * minute ne dit encore rien.
     */
    fun etaMs(trip: Trip, remainingM: Double): Long? {
        if (trip.movingMs < MIN_MOVING_FOR_ETA_MS || trip.distanceM <= 0.0) return null
        val mps = trip.distanceM / (trip.movingMs / 1000.0)
        return (remainingM / mps * 1000.0).toLong()
    }
}

/** Largeur relative du champ de la vitesse : "12,3 km/h" est la plus longue des valeurs de la rangee. */
private const val SpeedWeight = 1.25f

/**
 * Le corps d'un compteur, en points, quand rien n'est regle : celui qu'ils ont toujours eu.
 *
 * Il se regle desormais, **champ par champ** (cf. [DashboardField.fontSizes]) : ce qu'on veut lire d'un
 * coup d'oeil sur un guidon n'est pas la meme chose pour tout le monde ni pour toutes les sorties - la
 * vitesse en grand et le reste en petit, ou l'inverse -, et un corps unique obligeait a choisir pour tous.
 */
const val DashboardFontDefaultSp = 16

/** Les bornes du reglage : en deca on ne lit plus, au-dela un seul champ prend la carte. */
const val DashboardFontMinSp = 10
const val DashboardFontMaxSp = 40

/**
 * Le libelle par rapport a la valeur : onze points pour seize, et cette proportion se garde.
 *
 * Grossir la valeur sans grossir son libelle finirait par nommer en petites lettres un chiffre enorme ;
 * les grossir pareil ferait crier "Distance" aussi fort que la distance. C'est un rapport, pas deux
 * reglages : personne n'a envie d'en regler deux.
 */
private const val LabelRatio = 11f / 16f

/** Fond du panneau. Presque opaque, comme la bande du calcul d'itineraire : la carte transparait a peine. */
private const val PanelAlpha = 0.96f

/** Le panneau ne monte pas plus haut que cette part de l'ecran. */
private const val MaxHeightFraction = 0.7f

/** Duree des animations du panneau : crans, blocs et profils qui s'ouvrent ou se masquent. */
private const val AnimationMs = 380

/** Le panneau lache glisse vers son cran vite, puis se pose en douceur. */
private val SheetEasing = CubicBezierEasing(0.2f, 0.85f, 0.25f, 1f)

/** Marge entre le bas d'un element et le bord de l'ecran, quand le panneau s'arrete sous lui. */
private val DetentMargin = 8.dp

/** Deux crans plus proches n'en font qu'un. */
private val DetentMinGap = 24.dp

/** Glissement sous le cran le plus bas au-dela duquel le panneau se range. */
private val CollapseDistance = 24.dp

/** Les reperes des crans : les tuiles de chaque bloc, et les boutons de profil. */
private const val AnchorTripTile = "trip#"
private const val AnchorTrackTile = "track#"
private const val AnchorTripButton = "tripButton"
private const val AnchorTrackButton = "trackButton"

/**
 * "Inverser" (retourner le sens de suivi) n'est plus montre : Luc l'a retire le 2026-12-01. Tout son code
 * reste en place - le bouton, [OutlinedPill], `onReverse`, `TrackWatch.reverse()` - au cas ou les essais
 * des jours suivants releveraient des retournements de sens a l'arret : il suffira de repasser a vrai.
 */
private const val ReverseButtonShown = false

/** Le profil ouvert : un seul a la fois, et l'autre bloc s'efface (mode exclusif). */
enum class DashboardOpenProfile { NONE, TRIP, TRACK }

/**
 * Ce que le tableau de bord montre, selon le profil ouvert : c'est cette regle que suit l'ecran.
 *
 * - le profil du compteur ouvert, le suivi s'efface ;
 * - le profil du suivi ouvert, le compteur s'efface, et le titre "Trace suivie :" monte dans l'en-tete,
 *   le bouton "Inverser" passant sur la ligne de position.
 *
 * Un profil qui n'a rien a montrer ne peut pas etre ouvert : la regle le compte ferme.
 */
data class DashboardLayout(
    val open: DashboardOpenProfile,
    val counterShown: Boolean,
    val followShown: Boolean,
    /** Le titre "Trace suivie :" est celui de l'en-tete. */
    val followTitleInHeader: Boolean,
) {
    companion object {
        fun of(requested: DashboardOpenProfile, following: Boolean, tripProfile: Boolean, trackProfile: Boolean): DashboardLayout {
            val open = when (requested) {
                DashboardOpenProfile.TRIP -> if (tripProfile) DashboardOpenProfile.TRIP else DashboardOpenProfile.NONE
                DashboardOpenProfile.TRACK ->
                    if (following && trackProfile) DashboardOpenProfile.TRACK else DashboardOpenProfile.NONE
                DashboardOpenProfile.NONE -> DashboardOpenProfile.NONE
            }
            val counter = open != DashboardOpenProfile.TRACK
            return DashboardLayout(
                open = open,
                counterShown = counter,
                followShown = following && open != DashboardOpenProfile.TRIP,
                followTitleInHeader = !counter,
            )
        }

        /** Le profil demande apres un appui sur le bouton de [kind] : il s'ouvre, ou se ferme s'il l'etait. */
        fun toggle(current: DashboardOpenProfile, kind: DashboardOpenProfile): DashboardOpenProfile =
            if (current == kind) DashboardOpenProfile.NONE else kind
    }
}

/**
 * La hauteur montree du panneau, ses crans, et ce qui les mesure.
 *
 * [pinned] : le panneau est deplie en entier, et le reste quand son contenu change - un profil qui
 * s'ouvre le fait grandir. Pose sur un cran plus bas, il garde sa hauteur, puis se recale sur le cran
 * le plus proche une fois le contenu pose.
 */
@Stable
private class DashboardSheetState {
    var fullPx by mutableIntStateOf(0)
    var pinned by mutableStateOf(true)
    var heightPx by mutableFloatStateOf(0f)
    var dragging = false
    var rawPx = 0f
    var panel: LayoutCoordinates? = null
    val anchors = HashMap<String, LayoutCoordinates>()

    fun visible(): Float = if (pinned) fullPx.toFloat() else heightPx.coerceAtMost(fullPx.toFloat())

    /** Les crans, en hauteur montree : sous chaque repere, plus la marge et la barre de navigation. */
    fun detents(extraPx: Float, minGapPx: Float): List<Float> {
        val full = fullPx.toFloat()
        val panelCoordinates = panel?.takeIf { it.isAttached } ?: return listOf(full)
        val bottoms = anchors.mapNotNull { (key, coordinates) ->
            if (!coordinates.isAttached) null
            else key to panelCoordinates.localBoundingBoxOf(coordinates, clipBounds = false).bottom
        }
        fun tiles(prefix: String) = DashboardDetents.rowBottoms(bottoms.filter { it.first.startsWith(prefix) }.map { it.second })
        fun button(key: String) = bottoms.filter { it.first == key }.map { it.second }
        val marks = tiles(AnchorTripTile).take(2) + button(AnchorTripButton) +
            tiles(AnchorTrackTile).take(1) + button(AnchorTrackButton)
        return DashboardDetents.of(marks.map { it + extraPx }, full, minGapPx)
    }
}

/** Retient l'element comme repere de cran. */
private fun Modifier.detentAnchor(sheet: DashboardSheetState, key: String): Modifier =
    onGloballyPositioned { sheet.anchors[key] = it }

/**
 * Le tableau de bord de la sortie, en bas de la carte.
 *
 * Une bande aux couleurs du theme, coins hauts arrondis et fond presque opaque, en deux blocs :
 *
 * - **le compteur** : en tete, son titre et "Reinitialiser" (une icone a gauche de la croix), qui remet
 *   la sortie a zero apres confirmation ; ses tuiles, puis "Afficher le profil" et le profil de la sortie ;
 * - **le suivi**, sur une trace reconnue (cf. `AutoFollow`) : sous un filet, "Trace suivie :" et
 *   "Inverser", qui retourne le sens de suivi (masque, cf. [ReverseButtonShown]) ; la cloche, le nom de la trace et son avancement ; les
 *   tuiles de ce qu'il en reste ; puis "Afficher le profil" et le profil de la trace.
 *
 * Un seul profil s'ouvre a la fois, et l'autre bloc s'efface (cf. [DashboardLayout]). Le panneau ne
 * monte pas au-dela de 70 % de l'ecran.
 *
 * Il se tire de n'importe ou - sauf d'un profil, qui garde ses gestes de zoom - et se pose sur des crans
 * (cf. [DashboardDetents]) : sous la premiere et la deuxieme ligne du compteur, sous son bouton de
 * profil, sous la premiere ligne du suivi, sous son bouton de profil, et deplie en entier. Tire sous le
 * cran le plus bas, il se range ; la poignee touchee le range aussi. La croix ferme le tableau de bord.
 *
 * @param progress l'avancement sur la trace suivie, null hors trace.
 * @param trackName le nom de la trace suivie, null hors trace.
 * @param fontSizes le corps de chaque compteur (cf. [DashboardField.fontSizes]) ; les libelles suivent.
 * @param tripProfile le profil de la sortie (cf. `TripProfile`).
 * @param trackSamples la trace suivie, dans son sens d'enregistrement.
 * @param trackPositionM la position sur la trace suivie, en metres depuis son debut.
 * @param direction le sens de suivi : +1, ou -1 a l'envers - le profil se retourne alors.
 * @param trackColor la couleur de la trace suivie : celle de son profil.
 * @param onReverse "Inverser" : retourne le sens de suivi.
 * @param onVisibleHeight la hauteur montree du panneau, en pixels, a chaque changement.
 * @param onCollapse la poignee, ou le panneau tire vers le bas : range le panneau sans fermer le tableau de bord.
 * @param onClose la croix : ferme le tableau de bord.
 */
@Composable
fun Dashboard(
    trip: Trip,
    speedMps: Float?,
    progress: FollowProgress?,
    trackName: String?,
    armed: Boolean,
    alerting: Boolean,
    hidden: Set<DashboardField>,
    /** L'alerte d'eloignement est allumee dans les reglages : sans elle, la cloche n'a rien a armer. */
    bellShown: Boolean = true,
    fontSizes: Map<DashboardField, Int> = emptyMap(),
    imperial: Boolean,
    onBell: () -> Unit,
    onReset: () -> Unit,
    onCollapse: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    tripProfile: List<Sample> = emptyList(),
    trackSamples: List<Sample> = emptyList(),
    trackPositionM: Double? = null,
    direction: Int = 1,
    trackColor: Color = Color.Unspecified,
    profilesHidden: Set<DashboardProfileKind> = emptySet(),
    onReverse: () -> Unit = {},
    onVisibleHeight: (Int) -> Unit = {},
    /** Le reglage "Grille" des profils. */
    profileGrid: Boolean = true,
    /** Le reglage "Statistiques du point courant" : la pastille du profil du suivi. */
    cursorInfosCsv: String = "dist,ele,slope",
) {
    var confirmReset by remember { mutableStateOf(false) }
    val following = trackName != null && progress != null
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current

    var requested by rememberSaveable { mutableStateOf(DashboardOpenProfile.NONE) }
    val tripProfileShown = DashboardProfileKind.TRIP !in profilesHidden && tripProfile.size >= 2
    val trackProfileShown = DashboardProfileKind.TRACK !in profilesHidden && trackSamples.size >= 2
    val layout = DashboardLayout.of(requested, following, tripProfileShown, trackProfileShown)

    // Le profil du suivi se lit dans le sens de la marche : a l'envers, il se retourne.
    val shownTrack = remember(trackSamples, direction) {
        if (direction < 0) DashboardProfileMath.mirrored(trackSamples) else trackSamples
    }
    val shownPosition = trackPositionM?.let { if (direction < 0) DashboardProfileMath.mirroredX(trackSamples, it) else it }
    // Le zoom et le curseur de chaque profil, partages par le graphique et ses boutons.
    // Celui du compteur garde son zoom quand la sortie s'allonge : un point de plus tous les 25 m.
    val tripProfileState = rememberDashboardProfileState(Unit)
    val trackProfileState = rememberDashboardProfileState(shownTrack)

    val sheet = remember { DashboardSheetState() }
    val maxHeight = (LocalConfiguration.current.screenHeightDp * MaxHeightFraction).dp
    val navigationBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val extraPx = with(density) { DetentMargin.toPx() } + navigationBottomPx
    val minGapPx = with(density) { DetentMinGap.toPx() }
    val collapsePx = with(density) { CollapseDistance.toPx() }
    val currentOnCollapse by rememberUpdatedState(onCollapse)
    val currentOnVisibleHeight by rememberUpdatedState(onVisibleHeight)
    val sheetSpec = tween<Float>(AnimationMs, easing = SheetEasing)

    LaunchedEffect(sheet) {
        snapshotFlow { sheet.visible().roundToInt() }.collect { currentOnVisibleHeight(it) }
    }
    // Le contenu a change, le panneau pose sur un cran : une fois les blocs poses, il se recale sur le
    // cran le plus proche. Deplie en entier, il le reste.
    LaunchedEffect(sheet.fullPx, layout) {
        if (sheet.pinned || sheet.dragging) return@LaunchedEffect
        kotlinx.coroutines.delay(AnimationMs + 80L)
        val full = sheet.fullPx.toFloat()
        val target = DashboardDetents.nearest(sheet.detents(extraPx, minGapPx), sheet.heightPx.coerceAtMost(full))
        animate(sheet.heightPx.coerceAtMost(full), target, animationSpec = sheetSpec) { value, _ -> sheet.heightPx = value }
        sheet.pinned = target >= full - 1f
    }

    val dragState = rememberDraggableState { delta ->
        sheet.rawPx -= delta
        sheet.heightPx = DashboardDetents.rubber(sheet.rawPx, sheet.fullPx.toFloat())
    }
    val shape = MaterialTheme.shapes.extraLarge.copy(bottomStart = CornerSize(0), bottomEnd = CornerSize(0))
    val blockEnter = expandVertically(tween(AnimationMs, easing = FastOutSlowInEasing)) + fadeIn(tween(AnimationMs))
    val blockExit = shrinkVertically(tween(AnimationMs, easing = FastOutSlowInEasing)) + fadeOut(tween(AnimationMs * 6 / 10))

    CompositionLocalProvider(LocalContentColor provides scheme.onSurface) {
        Column(
            modifier
                .offset { IntOffset(0, (sheet.fullPx - sheet.visible()).roundToInt().coerceAtLeast(0)) }
                .onSizeChanged { sheet.fullPx = it.height }
                .onGloballyPositioned { sheet.panel = it }
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .shadow(8.dp, shape, clip = false)
                .background(scheme.surface.copy(alpha = PanelAlpha), shape)
                .draggable(
                    dragState, Orientation.Vertical,
                    onDragStarted = {
                        sheet.dragging = true
                        sheet.rawPx = sheet.visible()
                        sheet.heightPx = sheet.rawPx
                        sheet.pinned = false
                    },
                    onDragStopped = { velocity ->
                        sheet.dragging = false
                        val detents = sheet.detents(extraPx, minGapPx)
                        val shown = sheet.heightPx.coerceAtMost(sheet.fullPx.toFloat())
                        if (DashboardDetents.collapses(detents, shown, velocity, collapsePx)) {
                            // Range : il reviendra deplie, comme avant les crans.
                            sheet.pinned = true
                            currentOnCollapse()
                        } else {
                            val target = DashboardDetents.settle(detents, shown, velocity)
                            animate(shown, target, animationSpec = sheetSpec) { value, _ -> sheet.heightPx = value }
                            sheet.pinned = target >= sheet.fullPx - 1f
                        }
                    },
                )
                .navigationBarsPadding()
                .padding(start = Spacing.m, end = Spacing.m, bottom = Spacing.l)
                .testTag("dashboard"),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            SheetTop(onCollapse = onCollapse, onClose = onClose, edgeGap = Spacing.m,
                handleModifier = Modifier.testTag("dashboard_handle"),
                closeModifier = Modifier.testTag("dashboard_close"),
                // Le panneau entier se tire, poignee comprise : elle ne range plus d'un glisser a elle seule.
                handleSwipe = false,
                // Reinitialiser, en icone seule a gauche de la croix comme les autres boutons de coin.
                extraAction = if (layout.counterShown) { {
                    SheetRoundButton(Icons.Filled.RestartAlt, stringResource(R.string.dash_reset), { confirmReset = true },
                        Modifier.testTag("dashboard_reset"))
                } } else null) {
                // Le titre du premier bloc visible : le style des titres d'ecran.
                Text(
                    stringResource(if (layout.followTitleInHeader) R.string.dash_follow_title else R.string.dash_counter_title),
                    style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = Spacing.xs).testTag("dashboard_title"),
                )
            }
            AnimatedVisibility(layout.counterShown, enter = blockEnter, exit = blockExit) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    FieldRow(DashboardField.shown(hidden, onTrack = false), trip, speedMps, progress, imperial, fontSizes) { i ->
                        Modifier.detentAnchor(sheet, AnchorTripTile + i)
                    }
                    if (tripProfileShown) {
                        ProfileToggleRow(layout.open == DashboardOpenProfile.TRIP,
                            Modifier.detentAnchor(sheet, AnchorTripButton).testTag("dashboard_trip_profile_toggle"),
                            onClick = { requested = DashboardLayout.toggle(layout.open, DashboardOpenProfile.TRIP) }) {
                            DashboardProfileActions(tripProfileState, tripProfile, positionX = null)
                        }
                    }
                    AnimatedVisibility(layout.open == DashboardOpenProfile.TRIP, enter = blockEnter, exit = blockExit) {
                        DashboardProfile(tripProfile, scheme.primary, imperial, tripProfileState,
                            Modifier.padding(vertical = 14.dp).testTag("dashboard_trip_profile"),
                            grid = profileGrid, cursorInfosCsv = cursorInfosCsv)
                    }
                }
            }
            if (following) {
                AnimatedVisibility(layout.followShown, enter = blockEnter, exit = blockExit) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        if (layout.counterShown) {
                            HorizontalDivider(Modifier.padding(start = Spacing.xs, end = Spacing.xs, top = 6.dp),
                                color = scheme.outlineVariant)
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.dash_follow_title), style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = Spacing.xs))
                                if (ReverseButtonShown) {
                                    OutlinedPill(Icons.Filled.SwapHoriz, stringResource(R.string.dash_reverse),
                                        "dashboard_reverse", onReverse)
                                }
                            }
                        }
                        TrackHeader(trackName.orEmpty(), progress!!, armed, alerting, bellShown, onBell,
                            reverseInline = !layout.counterShown, onReverse = onReverse)
                        FieldRow(DashboardField.shown(hidden, onTrack = true), trip, speedMps, progress, imperial, fontSizes) { i ->
                            Modifier.detentAnchor(sheet, AnchorTrackTile + i)
                        }
                        if (trackProfileShown) {
                            ProfileToggleRow(layout.open == DashboardOpenProfile.TRACK,
                                Modifier.detentAnchor(sheet, AnchorTrackButton).testTag("dashboard_track_profile_toggle"),
                                onClick = { requested = DashboardLayout.toggle(layout.open, DashboardOpenProfile.TRACK) }) {
                                DashboardProfileActions(trackProfileState, shownTrack, shownPosition)
                            }
                        }
                        AnimatedVisibility(layout.open == DashboardOpenProfile.TRACK, enter = blockEnter, exit = blockExit) {
                            DashboardProfile(shownTrack, trackColor.takeOrElse(scheme.primary), imperial, trackProfileState,
                                Modifier.padding(vertical = 14.dp).testTag("dashboard_track_profile"),
                                positionX = shownPosition, grid = profileGrid, cursorInfosCsv = cursorInfosCsv)
                        }
                    }
                }
            }
        }
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.dash_reset_title)) },
            text = { Text(stringResource(R.string.dash_reset_text)) },
            confirmButton = {
                TextButton(onClick = { confirmReset = false; onReset() }) { Text(stringResource(R.string.dash_reset)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

private fun Color.takeOrElse(other: Color): Color = if (this == Color.Unspecified) other else this

/**
 * "Inverser" : une pastille a contour de la couleur primaire, icone et libelle. Reinitialiser l'avait
 * aussi ; il est passe en icone seule dans le coin (2026-12-01), et Inverser est masque pour l'heure
 * (cf. [ReverseButtonShown]).
 */
@Composable
private fun OutlinedPill(icon: ImageVector, label: String, tag: String, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Row(
        Modifier.height(32.dp).clip(CircleShape).border(1.dp, primary, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 10.dp, end = Spacing.m).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = primary)
        Text(label, style = MaterialTheme.typography.labelMedium, color = primary, maxLines = 1)
    }
}

/**
 * Le bouton du profil, et a sa droite les boutons du profil ouvert (cf. DashboardProfileActions) : ils se
 * tiennent la, sur une ligne libre, plutot que sur le dessin ou la pastille passait dessous. [modifier]
 * porte le repere de cran et l'etiquette de test du bouton lui-meme.
 */
@Composable
private fun ProfileToggleRow(open: Boolean, modifier: Modifier, onClick: () -> Unit, actions: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ProfileToggle(open, modifier, onClick)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { if (open) actions() }
    }
}

/** "Afficher le profil", ou "Masquer le profil" une fois ouvert : plein ferme, teinte ouvert. */
@Composable
private fun ProfileToggle(open: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier.clip(shape)
            .background(if (open) scheme.secondaryContainer else scheme.primary)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            stringResource(if (open) R.string.dash_hide_profile else R.string.dash_show_profile),
            style = MaterialTheme.typography.labelLarge,
            color = if (open) scheme.primary else scheme.onPrimary,
        )
    }
}

/**
 * La trace suivie : la cloche de l'alerte, son nom, et ou l'on en est - une barre et un pourcentage.
 *
 * La cloche armee est du bleu des commandes de la carte en marche ; en alerte, elle passe au rouge, sur un
 * rond rouge pale, et la barre avec elle : c'est le seul endroit du panneau qui dise qu'on s'est ecarte.
 *
 * [reverseInline] : le titre "Trace suivie :" est monte dans l'en-tete, et "Inverser" le suit ici, a
 * droite du nom.
 */
@Composable
private fun TrackHeader(
    name: String, progress: FollowProgress, armed: Boolean, alerting: Boolean, bellShown: Boolean, onBell: () -> Unit,
    reverseInline: Boolean = false, onReverse: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val fraction = progressFraction(progress)
    Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        if (bellShown) IconButton(
            onClick = onBell,
            modifier = Modifier.size(40.dp).clip(CircleShape)
                .background(if (alerting) scheme.errorContainer else Color.Transparent)
                .testTag("dashboard_bell"),
        ) {
            Icon(
                if (armed) Icons.Filled.NotificationsActive else Icons.Outlined.NotificationsNone,
                stringResource(R.string.content_desc_off_track_alert),
                tint = when {
                    alerting -> scheme.error
                    armed -> MapChromeActive
                    else -> scheme.onSurfaceVariant
                },
                // En alerte, elle sonne (cf. ringing).
                modifier = Modifier.ringing(alerting),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).testTag("dashboard_track"))
                if (reverseInline && ReverseButtonShown) {
                    Box(Modifier.padding(start = Spacing.s)) {
                        OutlinedPill(Icons.Filled.SwapHoriz, stringResource(R.string.dash_reverse), "dashboard_reverse", onReverse)
                    }
                }
                Text("${(fraction * 100).roundToInt()} %",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold, color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = Spacing.s).testTag("dashboard_percent"))
            }
            Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(scheme.surfaceContainerHigh)) {
                Box(Modifier.fillMaxWidth(fraction).height(4.dp).clip(CircleShape)
                    .background(if (alerting) scheme.error else scheme.primary))
            }
        }
    }
}

/** La part de la trace deja parcourue, entre 0 et 1 : zero tant que rien n'est ni fait ni a faire. */
internal fun progressFraction(p: FollowProgress): Float {
    val total = p.doneM + p.remainingM
    if (total <= 0.0) return 0f
    return (p.doneM / total).toFloat().coerceIn(0f, 1f)
}

/**
 * Une rangee de champs sur toute la largeur ; rien du tout quand tous sont masques.
 *
 * **Elle passe a la ligne** plutot que de tout tenir sur une seule : les champs se resserrent deja pour
 * rester lisibles (cf. [FitText]), et sans retour a la ligne un corps regle plus grand serait aussitot
 * repris par ce resserrement - le reglage n'aurait aucun effet visible. Ce qui ne tient pas descend donc,
 * et le panneau grandit d'autant : mieux vaut un tableau de bord haut que des chiffres qu'on ne lit pas.
 *
 * `FlowRow` est encore marque experimental dans cette version de Compose, d'ou l'acceptation explicite :
 * l'API est celle d'une `Row` a un detail pres, et la reecrire a la main ne rendrait pas le code plus sur.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FieldRow(
    fields: List<DashboardField>, trip: Trip, speedMps: Float?, progress: FollowProgress?, imperial: Boolean,
    fontSizes: Map<DashboardField, Int>,
    /** Le modificateur de la tuile d'indice donne : il la retient comme repere de cran. */
    tileModifier: (Int) -> Modifier = { Modifier },
) {
    if (fields.isEmpty()) return
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        fields.forEachIndexed { index, f ->
            Field(
                stringResource(f.shortLabel), value(f, trip, speedMps, progress, imperial),
                fontSizes[f] ?: DashboardFontDefaultSp,
                Modifier.weight(if (f == DashboardField.SPEED) SpeedWeight else 1f).then(tileModifier(index)),
            )
        }
    }
}

/** La valeur d'un champ, mise en forme. Un tiret quand le capteur ne l'a pas donnee. */
internal fun value(
    f: DashboardField, trip: Trip, speedMps: Float?, progress: FollowProgress?, imperial: Boolean,
): String = when (f) {
    DashboardField.SPEED -> speedMps?.let { Format.speedFixed(it.toDouble(), imperial) } ?: "-"
    DashboardField.DISTANCE -> Format.shortDistance(trip.distanceM, imperial)
    DashboardField.DURATION -> Format.chrono(trip.movingMs)
    DashboardField.ASCENT -> Format.elevation(trip.ascentM, imperial)
    DashboardField.DESCENT -> Format.elevation(trip.descentM, imperial)
    DashboardField.REMAINING -> progress?.let { Format.shortDistance(it.remainingM, imperial) } ?: "-"
    DashboardField.REMAINING_TIME ->
        progress?.let { DashboardMath.etaMs(trip, it.remainingM) }?.let { Format.chrono(it) } ?: "-"
    DashboardField.REMAINING_ASCENT -> progress?.let { Format.elevation(it.remainingAscentM, imperial) } ?: "-"
    DashboardField.REMAINING_DESCENT -> progress?.let { Format.elevation(it.remainingDescentM, imperial) } ?: "-"
}

/**
 * Un compteur : une tuile teintee, son libelle en petites capitales grises, sa valeur en demi-gras a
 * chiffres de chasse fixe - un chiffre qui defile ne fait pas danser ses voisins.
 */
@Composable
private fun Field(label: String, value: String, fontSp: Int, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier
            .background(scheme.surfaceContainerLow, MaterialTheme.shapes.medium)
            .padding(start = 10.dp, end = 10.dp, top = 7.dp, bottom = 8.dp),
    ) {
        FitText(
            AnnotatedString(label.uppercase()), color = scheme.onSurfaceVariant,
            fontSize = (fontSp * LabelRatio).sp, weight = FontWeight.SemiBold, letterSpacing = 0.06.em,
        )
        FitText(withSmallUnit(value, scheme.onSurfaceVariant), color = scheme.onSurface, fontSize = fontSp.sp,
            weight = FontWeight.SemiBold, features = "tnum")
    }
}

/** Le nombre en grand, l'unite plus petite et grise : "12,3" se lit d'abord, "km/h" ensuite. */
private fun withSmallUnit(value: String, unitColor: Color): AnnotatedString {
    val i = value.lastIndexOf(' ')
    if (i <= 0) return AnnotatedString(value)
    return buildAnnotatedString {
        append(value.substring(0, i))
        withStyle(SpanStyle(fontSize = 0.7.em, fontWeight = FontWeight.Medium, color = unitColor)) {
            append(value.substring(i))
        }
    }
}

/**
 * Un texte d'une ligne qui se resserre plutot que de se couper : sur un petit ecran, "12,3 km/h" doit
 * rester lisible en entier, quitte a perdre un point de corps. Il se mesure, et se reduit tant qu'il deborde.
 */
@Composable
private fun FitText(
    text: AnnotatedString, color: Color, fontSize: TextUnit, weight: FontWeight,
    letterSpacing: TextUnit = TextUnit.Unspecified, features: String? = null,
) {
    // Repart de la taille pleine quand la LONGUEUR change, pas a chaque valeur : le chiffre qui defile
    // chaque seconde ne doit pas faire clignoter la taille.
    var scale by remember(text.length) { mutableFloatStateOf(1f) }
    var ready by remember(text.length) { mutableStateOf(false) }
    Text(
        text, color = color, fontSize = fontSize * scale, lineHeight = fontSize * 1.2f, fontWeight = weight,
        letterSpacing = letterSpacing, style = LocalTextStyle.current.copy(fontFeatureSettings = features),
        maxLines = 1, softWrap = false,
        onTextLayout = { r ->
            if (r.hasVisualOverflow && scale > MinTextScale) scale = (scale * 0.92f).coerceAtLeast(MinTextScale)
            else ready = true
        },
        modifier = Modifier.drawWithContent { if (ready) drawContent() },
    )
}

/** On ne resserre pas en dessous : au-dela, un chiffre ne se lit plus d'un coup d'oeil. */
private const val MinTextScale = 0.6f
