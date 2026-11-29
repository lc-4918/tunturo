package com.tunturo.app.ui.routes

import androidx.compose.material3.ripple
import androidx.compose.foundation.clickable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.tunturo.app.ui.theme.Spacing

/** Hauteur de la ligne des gestes de l'en-tete, celle des boutons "Importer" et "Dossier" (cf. HeaderButton). */
internal val HeaderActionsHeight = 40.dp

/**
 * L'infobulle ouverte dans le menu, une seule a la fois, et la regle qui la ferme.
 *
 * Tout appui dans le menu la ferme (cf. [closesTooltips]) ; l'appui qui l'a fermee n'en ouvre pas d'autre,
 * meme pose sur un nom - c'etait un appui pour fermer. D'ou [swallow], releve a CHAQUE appui : un appui qui
 * n'a rien ferme ne doit pas avaler le clic suivant.
 */
class TooltipHolder {
    var open by mutableStateOf<Any?>(null)
        private set
    private var swallow = false

    /**
     * Vrai pendant l'appui qui vient de fermer une infobulle, jusqu'au suivant : les noms n'ont alors pas de
     * fond d'appui (cf. [pressFeedback]). Un etat et non un simple drapeau, pour que les noms se recomposent :
     * dans une liste qui defile, le fond d'appui part avec un leger retard, APRES cette recomposition.
     */
    var quiet by mutableStateOf(false)
        private set

    /** Un appui commence, n'importe ou dans le menu. */
    fun onPress() {
        swallow = open != null
        quiet = swallow
        open = null
    }

    /** Les noms portent un fond d'appui seulement quand l'appui peut OUVRIR une infobulle. */
    val pressFeedback: Boolean get() = open == null && !quiet

    /** Un appui simple sur le nom [key] : il l'ouvre, sauf si cet appui vient de fermer une infobulle. */
    fun onLabelClick(key: Any) {
        if (swallow) { swallow = false; return }
        open = key
    }

    fun close() { open = null }
}

internal val LocalTooltipHolder = staticCompositionLocalOf { TooltipHolder() }

/**
 * Observe chaque appui qui commence dans cette zone, sur la passe INITIALE et sans le consommer : la ligne
 * touchee le recoit ensuite normalement, et l'infobulle ouverte se ferme.
 */
internal fun Modifier.closesTooltips(holder: TooltipHolder): Modifier = pointerInput(holder) {
    awaitPointerEventScope {
        while (true) {
            val e = awaitPointerEvent(PointerEventPass.Initial)
            if (e.type == PointerEventType.Press) holder.onPress()
        }
    }
}

/**
 * Le nom d'un dossier ou d'une couche : l'appui simple montre le nom entier dans une infobulle au-dessus -
 * il est souvent coupe - ; sur un dossier, c'est [onClick] qui le remplace : l'appui ouvre ou ferme le
 * dossier, sans infobulle. L'appui long n'est pas d'ici : il prend la ligne entiere pour la deplacer (cf.
 * longPressDrag dans MainDrawer).
 *
 * L'infobulle se referme au second appui, ou a un appui n'importe ou ailleurs - y compris sur le nom d'un
 * autre element, qui ne l'ouvre pas pour autant : c'est un appui pour fermer (cf. [TooltipHolder]).
 *
 * Le fond gris de l'appui ne parait qu'a l'OUVERTURE : un appui qui ferme ne fait rien d'autre que fermer,
 * et un nom qui s'assombrit laissait croire qu'il allait s'ouvrir a son tour.
 */
@Composable
internal fun RowLabel(
    name: String,
    style: TextStyle,
    color: androidx.compose.ui.graphics.Color,
    fontWeight: FontWeight?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val bulles = LocalTooltipHolder.current
    // Une identite propre a CE nom : deux elements peuvent porter le meme.
    val cle = remember { Any() }
    Box(modifier) {
        Text(name, style = style, color = color, fontWeight = fontWeight, maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    // Un nom qui ouvre un dossier n'a pas de ripple : la ligne entiere en porte deja la cible.
                    indication = if (onClick == null && bulles.pressFeedback) ripple() else null,
                    onClick = if (onClick != null) ({ bulles.close(); onClick() }) else ({ bulles.onLabelClick(cle) }),
                )
                .testTag("row_label"))
        if (bulles.open === cle) NameTooltip(name, onDismiss = { bulles.close() })
    }
}

/** L'ecart entre l'infobulle et le nom qu'elle deplie. */
private val TooltipGap = 4.dp

/** L'infobulle du nom entier, posee au-dessus du nom, dans la largeur de l'ecran. */
@Composable
private fun NameTooltip(name: String, onDismiss: () -> Unit) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val ecart = with(density) { TooltipGap.roundToPx() }
    val marge = with(density) { Spacing.s.roundToPx() }
    val position = remember(ecart, marge) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize,
            ): IntOffset {
                val x = anchorBounds.left.coerceAtMost(windowSize.width - popupContentSize.width - marge).coerceAtLeast(marge)
                // Au-dessus du nom ; dessous seulement s'il n'y a pas la place (tout en haut de la liste).
                val dessus = anchorBounds.top - popupContentSize.height - ecart
                val y = if (dessus >= 0) dessus else anchorBounds.bottom + ecart
                return IntOffset(x, y)
            }
        }
    }
    val largeur = LocalConfiguration.current.screenWidthDp.dp - Spacing.s * 2
    // Sans focus ni fermeture a l'appui exterieur : c'est le menu qui ferme la bulle (cf. TooltipHolder).
    // La fenetre surgissante ne garantit pas que l'appui qui la ferme s'arrete la ; le nom d'a cote
    // l'aurait recu, et ouvert sa propre bulle.
    Popup(popupPositionProvider = position, onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false, dismissOnClickOutside = false)) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shadowElevation = 3.dp,
            modifier = Modifier.widthIn(max = largeur).testTag("name_tooltip"),
        ) {
            Text(name, style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = Spacing.m, vertical = Spacing.s))
        }
    }
}
