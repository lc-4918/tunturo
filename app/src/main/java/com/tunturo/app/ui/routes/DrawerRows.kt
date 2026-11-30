package com.tunturo.app.ui.routes

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.ripple
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import com.tunturo.app.R
import com.tunturo.app.data.db.LayerEntity
import com.tunturo.app.ui.settings.routingProfileIcon

/*
 * Les lignes du menu lateral, d'apres la maquette validee le 2026-11-29 (tunturo_menu_lateral_rendu.html) :
 * des lignes de 48 dp, un interrupteur de visibilite, le menu a trois points au bout. Un dossier se lit a
 * son bandeau teinte, un niveau a son retrait de 20 dp ; ni filet vertical ni carte autour des enfants.
 *
 * Le glisser-deposer n'est plus porte par chaque ligne mais par la liste entiere (cf. [longPressDrag]) :
 * une ligne qui defile hors de l'ecran pendant qu'on la deplace sort de la LazyColumn, et son geste serait
 * parti avec elle.
 */

/** Hauteur d'une ligne de l'arbre, et cible tactile minimale de ce qu'elle porte. */
internal val DrawerRowHeight = 48.dp

/** Retrait de chaque niveau d'imbrication. */
internal val DrawerIndent = 20.dp

/** Marge de bord d'une ligne, a gauche comme a droite : le bandeau d'un dossier ne touche pas le bord. */
internal val DrawerRowPadH = 6.dp

/** Taille du dessin des icones d'une ligne. */
internal val DrawerIconSize = 22.dp

/** Cible tactile des boutons d'une ligne (interrupteur, symbole, menu). */
internal val DrawerHitSize = 48.dp

/** Arrondi du bandeau d'un dossier et du fond d'une ligne choisie ou survolee. */
internal val DrawerRowShape = RoundedCornerShape(14.dp)

/** Zone de depose visee dans la ligne survolee. */
internal enum class HoverZone { BEFORE, INTO, AFTER }

/** Ce qu'un glisser-deposer en cours fait a l'aspect d'une ligne. */
internal enum class RowLook {
    NORMAL,
    /** La ligne qu'on deplace, restee a sa place : palie, sa copie suit le doigt. */
    DRAG_SOURCE,
    /** Dossier qui recevra la ligne lachee. */
    DROP_INTO,
    /** Trait d'insertion au-dessus de la ligne. */
    DROP_BEFORE,
    /** Trait d'insertion au-dessous de la ligne. */
    DROP_AFTER,
}

/** L'aspect d'une ligne selon la cible de depose du moment. */
internal fun rowLook(itemKey: String, draggedKey: String?, hoverKey: String?, hoverZone: HoverZone?): RowLook = when {
    itemKey == draggedKey -> RowLook.DRAG_SOURCE
    itemKey != hoverKey || hoverZone == null -> RowLook.NORMAL
    hoverZone == HoverZone.INTO -> RowLook.DROP_INTO
    hoverZone == HoverZone.BEFORE -> RowLook.DROP_BEFORE
    else -> RowLook.DROP_AFTER
}

/**
 * Le cadre commun a toutes les lignes : retrait, fond, arrondi, et ce que le glisser-deposer y dessine.
 *
 * [rowModifier] porte le clic et la semantique de la ligne ; il est pose apres l'arrondi, pour que l'onde
 * du toucher ne deborde pas du bandeau.
 */
@Composable
private fun DrawerRowFrame(
    depth: Int,
    look: RowLook,
    background: Color,
    rowModifier: Modifier,
    /** Copie soulevee qui suit le doigt : son cadre (retrait, ombre) est pose par la liste. */
    lifted: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dropInto = look == RowLook.DROP_INTO
    Box(
        if (lifted) Modifier.fillMaxWidth()
        else Modifier.fillMaxWidth()
            .padding(start = DrawerRowPadH + DrawerIndent * depth, end = DrawerRowPadH, top = 1.dp, bottom = 1.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().height(DrawerRowHeight)
                .alpha(if (look == RowLook.DRAG_SOURCE) 0.35f else 1f)
                .clip(DrawerRowShape)
                .background(if (dropInto) scheme.primaryContainer else background)
                .then(if (dropInto) Modifier.border(2.dp, scheme.primary, DrawerRowShape) else Modifier)
                .then(rowModifier),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
        if (look == RowLook.DROP_BEFORE) DropIndicatorLine(Alignment.TopCenter)
        if (look == RowLook.DROP_AFTER) DropIndicatorLine(Alignment.BottomCenter)
    }
}

/** Trait d'insertion couleur accent, pose sur le bord de la ligne survolee. */
@Composable
private fun BoxScope.DropIndicatorLine(alignment: Alignment) {
    Box(
        Modifier.align(alignment).fillMaxWidth().padding(horizontal = 8.dp).height(3.dp)
            .background(MaterialTheme.colorScheme.primary, CircleShape)
            .testTag("drop_indicator"),
    )
}

/**
 * L'interrupteur de visibilite d'une ligne.
 *
 * La cible est la case de 48 dp entiere, pas le seul dessin de l'interrupteur : celui-ci est reduit pour
 * tenir dans une ligne qui porte aussi un nom et un menu, et l'on ne doit pas avoir a le viser.
 */
@Composable
internal fun VisibilitySwitch(checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit, testTag: String) {
    val label = stringResource(R.string.label_visible_on_map)
    Box(
        Modifier.size(DrawerHitSize)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .semantics { contentDescription = label }
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Switch(checked = checked, onCheckedChange = null, enabled = enabled, modifier = Modifier.scale(0.72f))
    }
}

/** Le bouton a trois points d'une ligne, sans son menu (cf. RowMenu, qui le pose). */
@Composable
internal fun RowMenuButton(onClick: (() -> Unit)?, testTag: String? = null) {
    val label = stringResource(R.string.action_more)
    Box(
        Modifier.size(DrawerHitSize).clip(CircleShape)
            .then(if (onClick != null) Modifier.clickable(onClickLabel = label, onClick = onClick) else Modifier)
            .semantics { contentDescription = label }
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.MoreVert, null, Modifier.size(DrawerIconSize), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Ligne d'un dossier : chevron qui tourne a l'ouverture, icone, nom en gras, badge du nombre de couches
 * (sous-dossiers compris), interrupteur, menu. Tout appui hors des boutons ouvre ou ferme le dossier.
 */
@Composable
internal fun FolderRow(
    item: DrawerItem.Folder,
    look: RowLook,
    lifted: Boolean = false,
    onToggleExpanded: () -> Unit,
    onVisibleChange: (Boolean) -> Unit,
    onAccessibleMove: () -> Unit,
    menu: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val chevronAngle by animateFloatAsState(if (item.expanded) 90f else 0f, label = "folder_chevron")
    val toggleLabel = stringResource(if (item.expanded) R.string.action_collapse else R.string.action_expand)
    val moveLabel = stringResource(R.string.action_move)
    val nameAlpha = if (item.anyVisible || item.layerCount == 0) 1f else 0.5f
    DrawerRowFrame(
        depth = item.depth, look = look, background = scheme.surfaceContainerHigh, lifted = lifted,
        rowModifier = Modifier
            .clickable(onClickLabel = toggleLabel, onClick = onToggleExpanded)
            .semantics { customActions = listOf(CustomAccessibilityAction(moveLabel) { onAccessibleMove(); true }) }
            .testTag("folder_toggle_${item.folder.id}")
            .padding(start = 8.dp),
    ) {
        Icon(Icons.Filled.ChevronRight, null, Modifier.size(20.dp).rotate(chevronAngle), tint = scheme.onSurfaceVariant)
        Spacer(Modifier.width(4.dp))
        Icon(Icons.Outlined.Folder, null, Modifier.size(DrawerIconSize).alpha(nameAlpha), tint = scheme.primary)
        Spacer(Modifier.width(10.dp))
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                item.folder.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).alpha(nameAlpha),
            )
            if (item.layerCount > 0) {
                Text(
                    "${item.layerCount}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold, color = scheme.onSurfaceVariant,
                    modifier = Modifier.background(scheme.surfaceContainerHighest, CircleShape)
                        .padding(horizontal = 8.dp, vertical = 1.dp),
                )
            }
        }
        VisibilitySwitch(
            checked = item.anyVisible, enabled = item.layerCount > 0, onChange = onVisibleChange,
            testTag = "folder_visible_${item.folder.id}",
        )
        menu()
    }
}

/**
 * Ligne d'un itineraire : symbole de sa discipline a la couleur de son trace, nom, distance et D+,
 * interrupteur, menu. L'appui sur la ligne cadre la carte dessus ; l'appui sur le symbole ouvre le choix
 * de sa couleur (decision de Luc, 2026-11-29 : pas d'entree de couleur dans le menu).
 *
 * Cadrer n'est pas choisir : la ligne ne garde aucune trace de l'appui, seule l'onde du toucher le dit, dans
 * le vert clair de l'accent (primaryContainer). Il n'y a pas de notion de selection dans le menu (Luc,
 * 2026-11-29).
 *
 * Masquee, la ligne palit d'un bout a l'autre (nom et symbole a 50 %) ; l'interrupteur, lui, reste
 * lisible : c'est par lui qu'on la rallume.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LayerRow(
    item: DrawerItem.Layer,
    look: RowLook,
    lifted: Boolean = false,
    imperial: Boolean,
    onZoom: () -> Unit,
    onVisibleChange: (Boolean) -> Unit,
    onColor: () -> Unit,
    onAccessibleMove: () -> Unit,
    menu: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val layer = item.layer
    val contentAlpha = if (layer.visible) 1f else 0.5f
    val zoomLabel = stringResource(R.string.action_zoom_to_layer)
    val moveLabel = stringResource(R.string.action_move)
    val colorLabel = stringResource(R.string.action_color)
    val details = layerDetails(item, imperial)
    // L'onde de la ligne, en vert clair franc : a l'intensite par defaut de Material (10 %), ce vert sur le
    // fond creme ne se verrait pas. Les boutons de la ligne retrouvent l'onde ordinaire (cf. plus bas).
    val defaultRipple = LocalRippleConfiguration.current
    CompositionLocalProvider(LocalRippleConfiguration provides LayerRowRipple(scheme.primaryContainer)) {
    DrawerRowFrame(
        depth = item.depth, look = look, lifted = lifted,
        background = Color.Transparent,
        rowModifier = Modifier
            .clickable(
                interactionSource = null,
                indication = ripple(),
                onClickLabel = zoomLabel, onClick = onZoom,
            )
            .semantics { customActions = listOf(CustomAccessibilityAction(moveLabel) { onAccessibleMove(); true }) }
            .testTag("layer_row_${layer.id}"),
    ) {
        CompositionLocalProvider(LocalRippleConfiguration provides defaultRipple) {
        Box(
            Modifier.size(DrawerHitSize).clip(CircleShape).clickable(onClickLabel = colorLabel, onClick = onColor)
                .semantics { contentDescription = colorLabel }
                .testTag("layer_color_${layer.id}"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(layerIcon(layer), null, Modifier.size(DrawerIconSize),
                tint = layerColor(layer.color, scheme.primary).copy(alpha = contentAlpha))
        }
        }
        Column(Modifier.weight(1f).alpha(contentAlpha)) {
            Text(layer.name, fontSize = 14.sp, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (details.isNotEmpty()) {
                Text(details, fontSize = 11.5.sp, lineHeight = 14.sp, color = scheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        CompositionLocalProvider(LocalRippleConfiguration provides defaultRipple) {
            VisibilitySwitch(checked = layer.visible, onChange = onVisibleChange, testTag = "layer_visible_${layer.id}")
            menu()
        }
    }
    }
}

/** L'onde d'une ligne d'itineraire : la couleur donnee, a 60 % quand le doigt est pose. */
@OptIn(ExperimentalMaterial3Api::class)
private fun LayerRowRipple(color: Color) =
    RippleConfiguration(color = color, rippleAlpha = RippleAlpha(0.6f, 0.6f, 0.6f, 0.6f))

/**
 * La ligne secondaire d'un itineraire : "163,4 km · D+ 3 121 m" par defaut, les statistiques choisies dans
 * les reglages (cf. [drawerTrackInfos]) ; rien du tout pour une couche de points. Un resultat de recherche
 * y ajoute son dossier.
 */
@Composable
private fun layerDetails(item: DrawerItem.Layer, imperial: Boolean): String {
    val labels = DrawerInfoLabels(
        ascent = stringResource(R.string.chip_ascent),
        descent = stringResource(R.string.chip_descent),
        altitudeMin = stringResource(R.string.chip_alt_min),
        altitudeMax = stringResource(R.string.chip_alt_max),
    )
    val rootLabel = stringResource(R.string.search_parent_root)
    return buildList {
        addAll(drawerTrackInfos(item.layer, LocalDrawerTrackInfos.current, imperial, labels))
        if (item.searchHit) add(item.parentFolderName ?: rootLabel)
    }.joinToString(" · ")
}

/** Icone de la discipline si la couche porte une trace (cf. layerDiscipline), sinon repere de point. */
@Composable
private fun layerIcon(layer: LayerEntity): Painter =
    layerDiscipline(layer, LocalDefaultDiscipline.current)
        ?.let { rememberVectorPainter(routingProfileIcon(it)) }
        ?: painterResource(R.drawable.ic_layer_place)

/** La couleur d'une couche ; celle de l'accent si la valeur en base ne se lit pas. */
private fun layerColor(value: String, fallback: Color): Color =
    runCatching { Color(value.toColorInt()) }.getOrDefault(fallback)

/** Ligne "import en cours" : petit spinner, indente comme les couches du dossier. */
@Composable
internal fun ImportSpinnerRow(depth: Int, elevation: Boolean) {
    Row(
        Modifier.fillMaxWidth().height(DrawerRowHeight)
            .padding(start = DrawerRowPadH + DrawerIndent * depth + 15.dp, end = DrawerRowPadH),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(14.dp))
        // Le libelle dit CE QU'ON ATTEND, et non ce qu'on a demande : l'altimetrie interroge deux services
        // distants et peut durer, la ou le reste de l'import ne tient qu'a la machine. Sans cette
        // distinction, un import qui semble bloque n'est qu'un import qui attend le reseau.
        Text(
            stringResource(if (elevation) R.string.elevation_in_progress else R.string.import_in_progress),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Glisser-deposer pris par un appui long, pose sur la LISTE et non sur chaque ligne.
 *
 * Le geste se lit sur la passe INITIALE, avant les cibles des lignes (nom, interrupteur, chevron) et avant
 * le defilement de la liste :
 * - tant que l'appui long n'est pas acquis, rien n'est consomme : un appui bref reste un clic sur ce qu'il
 *   touche, et un doigt qui bouge au-dela du seuil fait defiler la liste, comme avant ;
 * - une fois l'appui long acquis, [onStart] dit s'il y a quelque chose a deplacer sous le doigt. Si oui,
 *   tout est consomme jusqu'au lever du doigt : le relacher n'ouvre ni ne ferme le dossier, et la liste ne
 *   defile pas d'elle-meme sous la ligne qu'on deplace (le defilement aux bords est fait a part).
 *
 * Les positions sont celles du doigt dans le repere de l'element qui porte le geste.
 */
@Composable
internal fun Modifier.longPressDrag(
    enabled: Boolean = true,
    onStart: (Offset) -> Boolean,
    onDrag: (Offset) -> Unit,
    onEnd: () -> Unit,
): Modifier {
    // pointerInput ne relance son bloc qu'au changement de cle : sans rememberUpdatedState, la coroutine
    // du geste resterait figee sur les rappels de la premiere composition.
    val currentOnStart by rememberUpdatedState(onStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnEnd by rememberUpdatedState(onEnd)
    if (!enabled) return this
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            // Null : le delai d'appui long s'est ecoule, doigt pose et immobile. Faux : geste ordinaire.
            val ordinaryGesture = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                var ordinary = false
                while (!ordinary) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes
                        .firstOrNull { it.id == down.id }
                    ordinary = change == null || !change.pressed || change.isConsumed ||
                        (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                }
                ordinary
            }
            if (ordinaryGesture != null) return@awaitEachGesture
            if (!currentOnStart(down.position)) return@awaitEachGesture
            var pointerHeld = true
            while (pointerHeld) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes
                    .firstOrNull { it.id == down.id }
                    ?: break
                pointerHeld = change.pressed
                if (pointerHeld) currentOnDrag(change.position)
                change.consume()
            }
            currentOnEnd()
        }
    }
}
