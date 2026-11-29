package com.tunturo.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import com.tunturo.app.R
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

/**
 * La bulle d'un curseur, ouverte d'un appui sur sa valeur : le libelle, la valeur qui suit le doigt, et la
 * piste. Elle se referme d'un appui a cote.
 *
 * Celle de la taille du symbole de position, et celles de la taille et de l'opacite des boutons de carte :
 * des valeurs qu'on regle rarement, et qui n'ont pas a tenir chacune une ligne.
 */
@Composable
internal fun ValueBubble(
    label: String, value: String, fraction: Float, steps: Int,
    onFraction: (Float) -> Unit, onDismiss: () -> Unit,
    tag: String = "value_bubble",
) {
    Popup(
        alignment = Alignment.BottomEnd,
        offset = IntOffset(0, 0),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Card(
            modifier = Modifier.width(240.dp).testTag(tag),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = settingsPalette.card),
        ) {
            ColumnScopeMarker.SliderRow(label, value, fraction, onFraction, steps = steps)
        }
    }
}

/**
 * Une ligne a valeur dont le curseur s'ouvre dans une bulle : le libelle, la valeur au bout ("70 %"), et
 * un appui sur la valeur qui montre la piste (cf. [ValueBubble]). Pour ce qui se regle une fois et n'a pas
 * a tenir une ligne de curseur entiere.
 *
 * Une taille de police porte en plus sa bascule de graisse ([bold] et [onBold]), devant la valeur.
 *
 * [bubbleLabel] : le libelle du curseur dans la bulle, quand il n'est pas celui de la ligne - la ligne
 * "Attributs" regle une taille de police, et sa bulle le dit.
 */
@Composable
internal fun ColumnScopeMarker.BubbleValueRow(
    label: String, value: String, fraction: Float, onFraction: (Float) -> Unit,
    tag: String, steps: Int = 0, info: String? = null,
    bold: Boolean? = null, onBold: ((Boolean) -> Unit)? = null,
    bubbleLabel: String = label,
) {
    SetRow(label, info = info) {
        if (bold != null && onBold != null) {
            SquareButton(onClick = { onBold(!bold) }, selected = bold, contentDescription = null) {
                Text(
                    stringResource(R.string.settings_bold_abbrev),
                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                )
            }
        }
        BubbleValue(bubbleLabel, value, fraction, onFraction, tag, steps)
    }
}

/**
 * La valeur au bout d'une ligne, et la bulle de son curseur qu'un appui ouvre : ce que [BubbleValueRow]
 * pose a droite de son libelle, et que les champs du tableau de bord posent avant leur interrupteur.
 */
@Composable
internal fun BubbleValue(
    label: String, value: String, fraction: Float, onFraction: (Float) -> Unit,
    tag: String, steps: Int = 0, modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Box(Modifier.clip(MaterialTheme.shapes.small).clickable { open = true }
            .padding(horizontal = 4.dp, vertical = 6.dp).testTag("${tag}_value")) {
            ValueText(value)
        }
        if (open) {
            ValueBubble(label, value, fraction, steps, onFraction, onDismiss = { open = false }, tag = "${tag}_bubble")
        }
    }
}

/**
 * Une taille de police reglee dans une bulle : la valeur entiere au bout de la ligne, comme le pas-a-pas
 * qu'elle remplace, la meme plage [min]..[max] au pas de un, et la bascule de graisse quand il y en a une.
 */
@Composable
internal fun ColumnScopeMarker.FontSizeLine(
    label: String, value: Int, min: Int, max: Int, tag: String,
    bold: Boolean? = null, onBold: ((Boolean) -> Unit)? = null,
    /** Le libelle du curseur dans la bulle, s'il differe de celui de la ligne (cf. [BubbleValueRow]). */
    bubbleLabel: String = label,
    onChange: (Int) -> Unit,
) {
    BubbleValueRow(
        label = label, value = "$value", fraction = fractionOf(value, min, max),
        onFraction = { onChange(valueOf(it, min, max)) },
        tag = tag, steps = unitSteps(min, max), bold = bold, onBold = onBold, bubbleLabel = bubbleLabel,
    )
}

/**
 * Une ligne de champ du tableau de bord : son nom, la taille de son texte reglee dans une bulle, et son
 * interrupteur. La ligne entiere bascule l'interrupteur ; la valeur garde son propre appui.
 */
@Composable
internal fun ColumnScopeMarker.SwitchBubbleValueRow(
    label: String, value: Int, min: Int, max: Int, checked: Boolean, tag: String,
    onValue: (Int) -> Unit, onToggle: (Boolean) -> Unit,
) {
    SetRow(label, onClick = { onToggle(!checked) }, role = Role.Switch) {
        BubbleValue(
            label = label, value = "$value", fraction = fractionOf(value, min, max),
            onFraction = { onValue(valueOf(it, min, max)) }, tag = tag, steps = unitSteps(min, max),
        )
        SettingsSwitch(checked)
    }
}

/** Le nombre de crans intermediaires d'un curseur entier, au pas de un, de [min] a [max]. */
internal fun unitSteps(min: Int, max: Int): Int = (max - min - 1).coerceAtLeast(0)

/** Largeur maximale d'une bulle de ligne : celle de la bulle des points d'interet. */
private val RowBubbleMaxWidth = 320.dp

/** L'ecart entre la ligne et la bulle qu'elle ouvre. */
private val RowBubbleGap = 6.dp

/**
 * Une bulle ouverte depuis une ligne de reglage : sous la ligne si elle y tient, au-dessus sinon (cf.
 * [BubblePlacement]).
 *
 * Le dessin de la bulle des points d'interet (cf. PoiFilterBubble) : une carte en surface, elevee, aux
 * grands arrondis. Elle se ferme comme elle - d'un appui a cote, ou en en ouvrant une autre, puisqu'une
 * seule bulle est tenue a la fois par qui les ouvre.
 */
@Composable
internal fun RowBubble(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val gapPx = with(LocalDensity.current) { RowBubbleGap.roundToPx() }
    val positionProvider = remember(gapPx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize,
            ): IntOffset = IntOffset(
                BubblePlacement.start(anchorBounds.left, anchorBounds.width, windowSize.width, popupContentSize.width),
                BubblePlacement.top(anchorBounds.top, anchorBounds.bottom, windowSize.height, popupContentSize.height, gapPx),
            )
        }
    }
    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Card(
            modifier = modifier.widthIn(max = RowBubbleMaxWidth).fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            content = content,
        )
    }
}

/**
 * Une plage de valeurs reglee dans une bulle : le libelle, la fourchette au bout de la ligne ("0 - 20"), et
 * un appui sur la fourchette qui ouvre le curseur double (cf. [RangeSliderRow]). Les niveaux de zoom d'une
 * carte : reglés une fois, ils n'ont pas a tenir une ligne de curseur entiere.
 */
@Composable
internal fun ColumnScopeMarker.RangeBubbleValueRow(
    label: String, value: String,
    range: ClosedFloatingPointRange<Float>, bounds: ClosedFloatingPointRange<Float>,
    onRange: (ClosedFloatingPointRange<Float>) -> Unit, tag: String, steps: Int = 0,
) {
    var open by remember { mutableStateOf(false) }
    SetRow(label) {
        Box {
            Box(Modifier.clip(MaterialTheme.shapes.small).clickable { open = true }
                .padding(horizontal = 4.dp, vertical = 6.dp).testTag("${tag}_value")) {
                ValueText(value)
            }
            if (open) {
                Popup(
                    alignment = Alignment.BottomEnd,
                    offset = IntOffset(0, 0),
                    onDismissRequest = { open = false },
                    properties = PopupProperties(focusable = true),
                ) {
                    Card(
                        modifier = Modifier.width(260.dp).testTag("${tag}_bubble"),
                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = settingsPalette.card),
                    ) {
                        RangeSliderRow(label, value, range, bounds, onRange, steps)
                    }
                }
            }
        }
    }
}
