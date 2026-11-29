package com.tunturo.app.ui.routes

import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/*
 * Le style "relief" des boutons de la carte (cf. MapButtonStyle.RELIEF), d'apres la maquette
 * boutons_carte_uniformises.html : un carre en relief, une face degradee posee 3 dp en retrait, et, quand
 * le bouton est allume, un liseré lumineux qui tourne entre les deux.
 */

/** Rayon des angles, en part du cote : celui de la maquette (28 %). */
internal const val ReliefCornerFraction = 0.28f

/** Retrait de la face dans le carre : la largeur de l'anneau ou tourne le liseré. */
internal val ReliefFaceInset = 3.dp

/** L'opacite du contour d'un bouton en relief, au repos ou allume sans lisere : 75 %. */
internal const val ReliefOutlineOpacity = 0.75f

/**
 * L'opacite du contour, selon que le lisere tourne ou non. Le lisere (bouton de recentrage arme, carte
 * decentree) garde son contour plein : son anneau anime est dessine sur lui, et l'eclaircir changerait
 * l'animation.
 */
internal fun reliefOutlineAlpha(alpha: Float, sweeping: Boolean): Float =
    if (sweeping) alpha else alpha * ReliefOutlineOpacity

/** Cote du pictogramme, en part du cote du bouton (46 % dans la maquette). */
internal const val ReliefGlyphFraction = 0.46f

/** Un tour de liseré. */
private const val SweepTurnMs = 2_600

/**
 * Les couleurs d'un bouton en relief, DEDUITES DU THEME : en clair, les verts de la maquette ; en sombre, le
 * vert clair du theme, comme l'aplat qu'il remplace.
 *
 * **Le pictogramme garde la couleur du theme, allume ou non** (blanc en theme clair) : demande de Luc, le
 * dessin noir d'un bouton allume detonnait dans la colonne.
 *
 * **L'etat allume se dit a la couleur de la face**, comme l'aplat change de fond : demande de Luc, une
 * animation n'est pas un marqueur d'etat. Le liseré qui tourne est reserve au recentrage arme dont la
 * carte n'est pas encore revenue sur la position (cf. MapChrome.buttonBackground).
 */
@Immutable
data class ReliefPalette(
    /** Le carre, au repos. */
    val outer: Color,
    /** Le carre d'un bouton allume, sous le liseré. */
    val outerLit: Color,
    /** La face au repos, en haut puis en bas du degrade. */
    val faceTop: Color,
    val faceBottom: Color,
    /** La face d'un bouton allume. */
    val faceTopLit: Color,
    val faceBottomLit: Color,
    /** Le pictogramme, au repos et allume. */
    val glyph: Color,
    val glyphLit: Color,
) {
    /** L'ombre du pictogramme : sombre sous un dessin clair, claire sous un dessin sombre (cf. la maquette). */
    fun glyphShadow(lit: Boolean): Color = glyphShadowFor(if (lit) glyphLit else glyph)

    companion object {
        fun from(scheme: ColorScheme): ReliefPalette =
            from(scheme.primary, scheme.onPrimary, scheme.primaryContainer)

        /**
         * La palette a partir des roles du theme que l'aplat utilise deja.
         *
         * **Au repos, la couleur du theme** : le contour est la primaire elle-meme, et la face un degrade
         * centre sur elle (15 % vers le blanc en haut, 15 % vers le noir en bas) - la teinte de l'aplat.
         *
         * **Allume, la face s'eclaircit** vers le ton clair du theme : le conteneur quand il est plus clair
         * que la primaire (theme clair), le blanc sinon (theme sombre, ou le conteneur est fonce). Le
         * dessin restant celui du theme dans les deux etats, on eclaircit autant que son contraste le
         * permet (cf. [litFaceShift]).
         */
        fun from(primary: Color, onPrimary: Color, container: Color): ReliefPalette {
            val faceTop = lerp(primary, Color.White, 0.15f)
            val faceBottom = lerp(primary, Color.Black, 0.15f)
            val glyph = lerp(onPrimary, container, 0.12f)
            val lightTone = if (container.luminance() > primary.luminance()) container else Color.White
            val shift = litFaceShift(faceTop, faceBottom, lightTone, glyph)
            return ReliefPalette(
                outer = primary,
                outerLit = lerp(primary, lightTone, 0.45f),
                faceTop = faceTop,
                faceBottom = faceBottom,
                faceTopLit = lerp(faceTop, lightTone, shift),
                faceBottomLit = lerp(faceBottom, lightTone, shift),
                glyph = glyph,
                glyphLit = glyph,
            )
        }
    }
}

/** Eclaircissement maximal de la face allumee, et contraste minimal garde avec le dessin en son milieu. */
private const val MaxLitFaceShift = 0.5f
private const val MinLitGlyphContrast = 3f

/**
 * De combien la face allumee glisse vers [lightTone] : le plus possible, jusqu'a [MaxLitFaceShift], tant que
 * le dessin [glyph] garde un contraste d'au moins 3 au milieu de la face. Par pas de 5 %.
 *
 * Un dessin blanc (theme clair) arrete l'eclaircissement vers 35 % ; un dessin fonce (theme sombre) n'est
 * jamais limite, et la face va jusqu'au plafond.
 */
internal fun litFaceShift(faceTop: Color, faceBottom: Color, lightTone: Color, glyph: Color): Float {
    val middle = lerp(faceTop, faceBottom, 0.5f)
    var shift = MaxLitFaceShift
    while (shift > 0f && contrastRatio(glyph, lerp(middle, lightTone, shift)) < MinLitGlyphContrast) shift -= 0.05f
    return shift.coerceAtLeast(0f)
}

/** Rapport de contraste WCAG entre deux couleurs. */
internal fun contrastRatio(first: Color, second: Color): Float {
    val high = maxOf(first.luminance(), second.luminance())
    val low = minOf(first.luminance(), second.luminance())
    return (high + 0.05f) / (low + 0.05f)
}

/** L'ombre d'un pictogramme de couleur [glyph] : 45 % de noir sous un dessin clair, 70 % de blanc sinon. */
internal fun glyphShadowFor(glyph: Color): Color =
    if (glyph.luminance() > 0.5f) Color.Black.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.7f)

/**
 * Les animations du systeme sont-elles permises : l'echelle d'animation des options pour developpeurs, ou
 * "Supprimer les animations" de l'accessibilite, qui la met a 0 - l'equivalent de prefers-reduced-motion.
 */
@Composable
internal fun rememberAnimationsEnabled(): Boolean {
    val ctx = LocalContext.current
    return remember(ctx) {
        animationsEnabled(
            runCatching {
                Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
            }.getOrDefault(1f),
        )
    }
}

/** Une echelle d'animation nulle coupe le liseré et l'onde : le rendu reste, fige. */
internal fun animationsEnabled(animatorDurationScale: Float): Boolean = animatorDurationScale > 0f

/**
 * Le fond en relief d'un bouton de carte, centre dans sa zone tactile comme l'aplat (cf. mapButtonBackground).
 *
 * Allume, la face s'eclaircit. [sweeping] y ajoute le liseré qui tourne et son contour clair - le seul
 * usage en est le recentrage arme, carte pas encore revenue sur la position (cf. MapChrome.buttonBackground).
 *
 * L'angle du liseré est lu DANS le dessin et non a la composition : il tourne sans recomposer le bouton.
 */
internal fun Modifier.reliefButtonBackground(
    palette: ReliefPalette, square: Dp, alpha: Float, lit: Boolean, sweeping: Boolean = false,
): Modifier = if (!lit || !sweeping) {
    drawBehind { drawReliefButton(palette, square.toPx(), alpha, lit, sweepDegrees = null) }
} else composed {
    val angle = rememberSweepAngle(rememberAnimationsEnabled())
    drawBehind { drawReliefButton(palette, square.toPx(), alpha, lit = true, sweepDegrees = angle?.value ?: 0f) }
}

/** L'angle du liseré qui tourne, ou null quand les animations sont coupees (liseré fige). */
@Composable
private fun rememberSweepAngle(animate: Boolean): State<Float>? {
    if (!animate) return null
    return rememberInfiniteTransition(label = "relief_sweep").animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(SweepTurnMs, easing = LinearEasing), RepeatMode.Restart),
        label = "relief_sweep_angle",
    )
}

/** Le carre de cote [side] centre dans la zone dessinee. */
internal fun DrawScope.centeredSquare(side: Float): Pair<Offset, Float> {
    val clamped = side.coerceAtMost(min(size.width, size.height))
    return Offset((size.width - clamped) / 2, (size.height - clamped) / 2) to clamped
}

/** Le chemin d'un carre arrondi. */
internal fun roundedSquarePath(topLeft: Offset, side: Float, radius: Float): Path = Path().apply {
    addRoundRect(RoundRect(topLeft.x, topLeft.y, topLeft.x + side, topLeft.y + side, CornerRadius(radius, radius)))
}

/** [sweepDegrees] : l'angle du liseré, ou null pour un bouton sans liseré. */
private fun DrawScope.drawReliefButton(
    palette: ReliefPalette, squarePx: Float, alpha: Float, lit: Boolean, sweepDegrees: Float?,
) {
    val (topLeft, side) = centeredSquare(squarePx)
    val radius = side * ReliefCornerFraction
    // Le contour clair va avec le liseré : un bouton allume sans liseré garde le contour de tous les boutons,
    // sa face seule dit l'etat.
    val sweeping = lit && sweepDegrees != null
    val outer = if (sweeping) palette.outerLit else palette.outer
    // L'ombre portee de la maquette (0 4px 10px, noir 30 %), sous le carre. Le contour est a 75 % hors
    // lisere (cf. reliefOutlineAlpha) ; l'ombre, elle, garde sa propre opacite.
    drawShadowedRoundRect(topLeft, side, radius, outer.copy(alpha = reliefOutlineAlpha(alpha, sweeping)),
        Color.Black.copy(alpha = 0.3f * alpha),
        dy = 4.dp.toPx(), blur = 5.dp.toPx())
    val outerPath = roundedSquarePath(topLeft, side, radius)
    if (lit && sweepDegrees != null) {
        // Le liseré : un eventail blanc qui tourne, clippe au carre - la face le recouvre, il ne reste que
        // l'anneau de 3 dp entre les deux.
        clipPath(outerPath) {
            rotate(sweepDegrees, center) {
                drawCircle(
                    Brush.sweepGradient(
                        0f to Color.Transparent, 0.55f to Color.Transparent,
                        0.85f to Color.White.copy(alpha = 0.95f), 1f to Color.Transparent,
                        center = center,
                    ),
                    radius = side, center = center, alpha = alpha,
                )
            }
        }
    }
    val inset = ReliefFaceInset.toPx()
    val faceTopLeft = topLeft + Offset(inset, inset)
    val faceSide = side - 2 * inset
    val faceRadius = (radius - inset).coerceAtLeast(0f)
    // Degrade a 160 degres (CSS : 0 = vers le haut, sens horaire), de la couleur claire a la sombre.
    val direction = Offset(sin(Math.toRadians(160.0)).toFloat(), -cos(Math.toRadians(160.0)).toFloat())
    val faceCenter = faceTopLeft + Offset(faceSide / 2, faceSide / 2)
    val half = direction * (faceSide / 2)
    drawRoundRect(
        Brush.linearGradient(
            listOf(if (lit) palette.faceTopLit else palette.faceTop, if (lit) palette.faceBottomLit else palette.faceBottom),
            start = faceCenter - half, end = faceCenter + half,
        ),
        topLeft = faceTopLeft, size = Size(faceSide, faceSide), cornerRadius = CornerRadius(faceRadius, faceRadius),
        alpha = alpha,
    )
    // Les deux ombres internes : un filet de lumiere en haut, un assombrissement du bas.
    drawRoundRect(
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = if (lit) 0.45f else 0.3f), 0.06f to Color.Transparent,
            0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.28f),
            startY = faceTopLeft.y, endY = faceTopLeft.y + faceSide,
        ),
        topLeft = faceTopLeft, size = Size(faceSide, faceSide), cornerRadius = CornerRadius(faceRadius, faceRadius),
        alpha = alpha,
    )
}

/**
 * Un carre arrondi et son ombre portee floue.
 *
 * L'ombre passe par `setShadowLayer`, que le rendu materiel ne dessine qu'a partir d'Android 9 : en
 * dessous, le carre seul - le relief se lit encore a la face.
 */
internal fun DrawScope.drawShadowedRoundRect(
    topLeft: Offset, side: Float, radius: Float, color: Color, shadow: Color, dy: Float, blur: Float,
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        drawIntoCanvas { canvas ->
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color.toArgb()
                setShadowLayer(blur, 0f, dy, shadow.toArgb())
            }
            canvas.nativeCanvas.drawRoundRect(
                topLeft.x, topLeft.y, topLeft.x + side, topLeft.y + side, radius, radius, paint,
            )
        }
    } else {
        drawRoundRect(color, topLeft, Size(side, side), CornerRadius(radius, radius))
    }
}

/** Un disque et son ombre portee floue (cf. [drawShadowedRoundRect]). */
internal fun DrawScope.drawShadowedCircle(center: Offset, radius: Float, color: Color, shadow: Color, dy: Float, blur: Float) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        drawIntoCanvas { canvas ->
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color.toArgb()
                setShadowLayer(blur, 0f, dy, shadow.toArgb())
            }
            canvas.nativeCanvas.drawCircle(center.x, center.y, radius, paint)
        }
    } else {
        drawCircle(color, radius, center)
    }
}

/** L'onde de l'enregistrement : 1,6 s par battement, ralentie en fin de course (ease-out de la maquette). */
internal const val HaloPulseMs = 1_600

/** Progression de l'onde, adoucie comme en CSS (ease-out), de 0 a 1. */
internal fun haloProgress(linearFraction: Float): Float = EaseOut.transform(linearFraction.coerceIn(0f, 1f))

/** Etalement de l'onde au-dela de la sphere, en part du cote du bouton : 14 px pour 56 dans la maquette. */
internal fun haloSpreadFraction(progress: Float): Float = 0.25f * progress.coerceIn(0f, 1f)

/** Opacite de l'onde : 60 % au depart, rien a la fin. */
internal fun haloAlpha(progress: Float): Float = 0.6f * (1f - progress.coerceIn(0f, 1f))
