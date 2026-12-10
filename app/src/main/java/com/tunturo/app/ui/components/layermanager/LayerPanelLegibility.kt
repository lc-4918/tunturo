package com.tunturo.app.ui.components.layermanager

import android.graphics.BlurMaskFilter
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max

/*
 * La lisibilite du gestionnaire de couches sur la carte, quand son fond laisse passer la carte.
 *
 * Rendu de reference : la page « gestionnaire_couches_reference.html » de Luc (2026-11-29), mode
 * « A - Halo contour net ». Les textes et les icones portent un halo serre autour de leurs traits (jamais de
 * fond rectangulaire), les miniatures une ombre portee qui croit quand l'opacite baisse.
 */

/** Les valeurs validees sur la page de reference. Fixees ici, non exposees dans les reglages. */
internal object LayerPanelLegibility {
    /** Rayon de base du halo des textes, avant le facteur adaptatif. */
    val TextHaloBase = 2.5.dp

    /** Rayon de base du halo des icones, avant le facteur adaptatif. */
    val IconHaloBase = 1.dp

    /** Intensite (alpha du noir), flou et decalage de l'ombre des miniatures a 20 % d'opacite. */
    const val ThumbnailShadowMaxAlpha = 0.55f
    val ThumbnailShadowMaxBlur = 16.dp
    val ThumbnailShadowMaxOffsetY = 5.dp

    /** De 100 % a 80 % d'opacite, l'ombre reste celle de 80 % : elle ne disparait jamais. */
    const val ThumbnailShadowFloor = 0.25f

    /** Titres poses sur les miniatures : rayon et couleur du contour (le vert sombre du panneau), puis ombre. */
    val OverlayTitleOutline = 1.75.dp
    val OverlayTitleOutlineColor = Color(0xFF2F4A12)
    const val OverlayTitleShadowAlpha = 0.5f
    val OverlayTitleShadowBlur = 6.dp
}

/** La transparence du panneau : 0 a 100 % d'opacite, 1 a 20 %. */
internal fun panelTransparency(opacityPct: Int): Float =
    (100 - opacityPct.coerceIn(LayerPanelBounds.OpacityPct)) / 80f

/** Le facteur adaptatif du halo : 0,55 a 100 % d'opacite (discret), 1,45 a 20 % (fort). */
internal fun haloFactor(opacityPct: Int): Float = 0.55f + 0.9f * panelTransparency(opacityPct)

/** La force de l'ombre des miniatures, de 0,25 (100 % a 80 % d'opacite) a 1 (20 %), lineaire. */
internal fun thumbnailShadowProgress(opacityPct: Int): Float =
    max(panelTransparency(opacityPct), LayerPanelLegibility.ThumbnailShadowFloor)

/** Ce que l'opacite du panneau donne aux halos et a l'ombre des miniatures. */
internal data class LayerPanelLook(val textHalo: Dp, val iconHalo: Dp, val thumbnailShadow: Float)

internal fun layerPanelLook(opacityPct: Int): LayerPanelLook {
    val factor = haloFactor(opacityPct)
    return LayerPanelLook(
        textHalo = LayerPanelLegibility.TextHaloBase * factor,
        iconHalo = LayerPanelLegibility.IconHaloBase * factor,
        thumbnailShadow = thumbnailShadowProgress(opacityPct),
    )
}

internal val LocalLayerPanelLook = compositionLocalOf { layerPanelLook(100) }

/**
 * Les couleurs du panneau. En theme clair, celles de la reference ; en theme sombre, celles du theme (halo a
 * la couleur de la surface sombre, autour de traits clairs), la reference ne couvrant que le clair.
 */
internal data class LayerPanelPalette(
    val content: Color,
    val inactiveContent: Color,
    val halo: Color,
    val chipFill: Color,
    val chipBorder: Color,
    /**
     * Le fond de ce qui est choisi : la puce Monde ou Pays retenue et l'onglet actif de la barre du bas, une
     * meme couleur, la secondaire claire du theme (secondaryContainer, la secondaire pleine etait trop sombre,
     * choix de Luc, 2026-12-10), qui est aussi celle de leur onde (cf. [layerPanelRipple]).
     */
    val activeFill: Color = Color.Unspecified,
    /** Le texte et l'icone poses sur [activeFill]. */
    val onActive: Color = Color.Unspecified,
)

internal val LightLayerPanelPalette = LayerPanelPalette(
    content = Color(0xFF2F4A12),
    inactiveContent = Color(0xFF44541F).copy(alpha = 0.9f),
    halo = Color(0xFFFBFAF0),
    chipFill = Color(250, 249, 238).copy(alpha = 0.88f),
    chipBorder = Color(0xFF2F4A12),
)

@Composable
internal fun layerPanelPalette(): LayerPanelPalette {
    val colors = MaterialTheme.colorScheme
    // Le choix et son contour suivent le theme, en clair comme en sombre : la puce retenue, l'onglet actif et
    // le bouton secondaire de l'application parlent la meme langue.
    val base = if (colors.surface.luminance() >= 0.5f) LightLayerPanelPalette else LayerPanelPalette(
        content = colors.onSurface,
        inactiveContent = colors.onSurfaceVariant.copy(alpha = 0.9f),
        halo = colors.surface,
        chipFill = colors.surface.copy(alpha = 0.88f),
        chipBorder = colors.onSurface,
    )
    return base.copy(chipBorder = colors.primary, activeFill = colors.secondaryContainer, onActive = colors.onSecondaryContainer)
}

/** L'onde des puces et des onglets du panneau : la couleur du choix (cf. [LayerPanelPalette.activeFill]). */
@OptIn(ExperimentalMaterial3Api::class)
internal fun layerPanelRipple(palette: LayerPanelPalette) = RippleConfiguration(color = palette.activeFill)

internal val LocalLayerPanelPalette = compositionLocalOf { LightLayerPanelPalette }

/**
 * Un texte cerne d'un halo : le texte redessine en trait arrondi, a la couleur du halo, puis plein par-dessus.
 * Le trait a deux fois le rayon du halo de large. Seul le texte plein compte pour le lecteur d'ecran.
 */
@Composable
internal fun HaloText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = LocalContentColor.current,
    fontWeight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE,
    softWrap: Boolean = true,
    overflow: TextOverflow = TextOverflow.Clip,
    haloRadius: Dp = LocalLayerPanelLook.current.textHalo,
    haloColor: Color = LocalLayerPanelPalette.current.halo,
) {
    val strokeWidthPx = with(LocalDensity.current) { (haloRadius * 2).toPx() }
    val merged = style.merge(TextStyle(fontWeight = fontWeight))
    Box(modifier) {
        if (strokeWidthPx > 0f) {
            Text(
                text, maxLines = maxLines, softWrap = softWrap, overflow = overflow, color = haloColor,
                style = merged.copy(drawStyle = Stroke(width = strokeWidthPx, join = StrokeJoin.Round)),
                modifier = Modifier.clearAndSetSemantics { },
            )
        }
        Text(text, maxLines = maxLines, softWrap = softWrap, overflow = overflow, color = color, style = merged)
    }
}

/** Les quatre decalages du halo d'une icone : haut, bas, gauche, droite. */
private val IconHaloDirections = listOf(0f to -1f, 0f to 1f, -1f to 0f, 1f to 0f)

/**
 * Une icone cernee d'un halo : sa copie a la couleur du halo, decalee vers le haut, le bas, la gauche et la
 * droite, puis l'icone par-dessus. Le [modifier] doit en fixer la taille.
 */
@Composable
internal fun HaloIcon(
    painter: Painter,
    contentDescription: String?,
    modifier: Modifier,
    tint: Color = LocalContentColor.current,
    haloRadius: Dp = LocalLayerPanelLook.current.iconHalo,
    haloColor: Color = LocalLayerPanelPalette.current.halo,
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        if (haloRadius > 0.dp) {
            IconHaloDirections.forEach { (directionX, directionY) ->
                Icon(painter, null, Modifier.matchParentSize().offset(haloRadius * directionX, haloRadius * directionY), tint = haloColor)
            }
        }
        Icon(painter, contentDescription, Modifier.fillMaxSize(), tint = tint)
    }
}

/**
 * L'ombre portee d'une miniature, a poser avant sa decoupe : `0 (5 x force) (16 x force) noir (0,55 x force)`
 * et une ombre de contact `0 1 2 noir (0,55 x force x 0,6)`, en dp.
 *
 * Le flou passe par un BlurMaskFilter, que le rendu materiel n'applique qu'a partir d'Android 9 ; avant,
 * une elevation proportionnelle le remplace.
 */
internal fun Modifier.thumbnailShadow(progress: Float, cornerRadius: Dp): Modifier {
    if (progress <= 0f) return this
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
        return shadow(8.dp * progress, RoundedCornerShape(cornerRadius), clip = false)
    }
    val alpha = LayerPanelLegibility.ThumbnailShadowMaxAlpha * progress
    return drawBehind {
        val radius = cornerRadius.toPx()
        drawIntoCanvas { canvas ->
            fun layer(offsetY: Float, cssBlur: Float, layerAlpha: Float) {
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.Black.copy(alpha = layerAlpha.coerceIn(0f, 1f)).toArgb()
                    blurRadiusForCss(cssBlur)?.let { maskFilter = BlurMaskFilter(it, BlurMaskFilter.Blur.NORMAL) }
                }
                canvas.nativeCanvas.drawRoundRect(0f, offsetY, size.width, size.height + offsetY, radius, radius, paint)
            }
            layer(LayerPanelLegibility.ThumbnailShadowMaxOffsetY.toPx() * progress,
                LayerPanelLegibility.ThumbnailShadowMaxBlur.toPx() * progress, alpha)
            layer(1.dp.toPx(), 2.dp.toPx(), alpha * 0.6f)
        }
    }
}

/**
 * Le rayon d'un BlurMaskFilter qui rend le flou CSS de [cssBlurPx] (ecart type = flou / 2 en CSS ; Android
 * prend un ecart type de 0,57735 x rayon + 0,5). Null quand il n'y a rien a flouter.
 */
internal fun blurRadiusForCss(cssBlurPx: Float): Float? {
    val sigma = cssBlurPx / 2f
    if (sigma <= 0.5f) return null
    return (sigma - 0.5f) / 0.57735f
}

/** L'ombre diffuse des titres poses sur les miniatures, portee par leur contour. */
@Composable
internal fun overlayTitleShadow(): Shadow {
    val density = LocalDensity.current
    val blurPx = with(density) { LayerPanelLegibility.OverlayTitleShadowBlur.toPx() }
    // Le flou d'une ombre de texte suit la meme loi que celui d'un BlurMaskFilter.
    return Shadow(Color.Black.copy(alpha = LayerPanelLegibility.OverlayTitleShadowAlpha),
        Offset(0f, with(density) { 1.dp.toPx() }), blurRadiusForCss(blurPx) ?: 0f)
}
