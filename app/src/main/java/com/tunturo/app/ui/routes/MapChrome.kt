package com.tunturo.app.ui.routes

import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.Canvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import coil3.compose.AsyncImage
import com.tunturo.app.R
import androidx.compose.material3.LocalContentColor
import com.tunturo.app.ui.profile.SlopeLegend
import com.tunturo.app.ui.profile.SlopeRamp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.platform.testTag
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import com.tunturo.app.data.db.DefaultMapButtonSizeDp
import com.tunturo.app.data.db.MinMapButtonSizeDp
import com.tunturo.app.domain.model.MapButtonStyle
import com.tunturo.app.data.db.SettingsEntity
import com.tunturo.app.domain.model.GpsMarkerStyle
import com.tunturo.app.map.legendAssetModel
import com.tunturo.app.ui.components.MapController
import com.tunturo.app.ui.theme.isDarkTheme
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/**
 * Les commandes posees SUR la carte : leurs couleurs, leur fond, leur taille, et l'echelle graphique.
 *
 * Un fichier a part parce que ces valeurs se lisent ensemble - un bouton de carte doit s'accorder aux
 * autres - et qu'elles etaient dispersees sur trois cents lignes en bas de `MainScreen`, entre deux
 * composables sans rapport. La legende d'un fond y a rejoint son bouton, pour la meme raison.
 */

/**
 * L'apparence commune de tout ce qui se pose sur la carte : les deux couleurs, le fond des boutons, et la
 * taille du carre qu'il dessine.
 *
 * **Pourquoi les reunir.** Les quatre valeurs se deduisent des memes deux reglages - le theme et la taille
 * des boutons - et n'ont de sens qu'ensemble : un bouton dont le fond viendrait d'un theme et le dessin
 * d'un autre serait illisible. Elles circulaient separement dans l'ecran, quatre parametres de plus a
 * chaque composable extrait, et la moindre coupe supplementaire en rallongeait toutes les signatures.
 *
 * [buttonBackground] est vide quand le reglage ne demande pas de fond : c'est le meme modificateur dans
 * les deux cas, et l'appelant n'a pas a savoir lequel des deux il tient.
 */
@Stable
data class MapChrome(
    /** Theme sombre : le fond et le dessin s'echangent. */
    val dark: Boolean,
    /** Le fond des ornements - aplat des boutons, des bulles, de l'echelle. */
    val bg: Color,
    /** Le dessin pose dessus : pictogrammes, chiffres de l'echelle. */
    val fg: Color,
    /**
     * Le fond des boutons, quand le reglage le demande.
     *
     * Sa taille est reglee et ne touche QUE le carre dessine : la zone tactile reste aux 48 dp de Material,
     * quel que soit le curseur.
     */
    val buttonBackground: Modifier,
    /** Le fond d'un bouton allume (suivi, mesure, panneau ouvert). */
    val activeButtonBackground: Modifier = buttonBackground,
    /** Le fond d'un bouton allume AVEC le liseré qui tourne, en relief (cf. [buttonBackground]). */
    val sweepingButtonBackground: Modifier = activeButtonBackground,
    /** Le dessin d'un bouton allume. */
    val active: Color = MapChromeActive,
    /** L'aspect des boutons : l'aplat, ou le relief uniforme (cf. MapButtonStyle). */
    val style: MapButtonStyle = MapButtonStyle.FLAT,
    /** Le cote du carre dessine derriere un bouton : le pictogramme et la sphere d'enregistrement s'y mesurent. */
    val buttonSize: Dp = DefaultMapButtonSizeDp.dp,
    /** Les couleurs du relief - celles du theme, utilisees seulement par ce style. */
    val relief: ReliefPalette? = null,
) {
    /** Les boutons sont en relief. */
    val raised: Boolean get() = style == MapButtonStyle.RELIEF


    /**
     * Le fond d'un bouton, selon qu'il est allume ou non.
     *
     * L'etat se dit a la couleur du fond, dans les deux styles. [sweeping] ne compte qu'en relief, et n'a
     * qu'un appelant : le recentrage arme dont la carte n'est pas encore centree sur la position - le liseré
     * qui tourne dit "la carte va revenir", et s'arrete une fois qu'elle est revenue.
     */
    fun buttonBackground(lit: Boolean, sweeping: Boolean = false): Modifier = when {
        !lit -> buttonBackground
        sweeping -> sweepingButtonBackground
        else -> activeButtonBackground
    }

    /** Le dessin d'un bouton, selon qu'il est allume ou non. */
    fun buttonForeground(lit: Boolean): Color = if (lit) active else fg
}

/**
 * L'opacite du fond d'un bouton plat, celle du reglage sans plancher : il valait 90 % au moins, si bien que
 * le curseur ne changeait rien sous cette valeur.
 */
internal fun flatButtonAlpha(opacityPct: Int): Float = opacityPct.coerceIn(0, 100) / 100f

/** Les ornements de la carte, tels que les reglages les decident. */
@Composable
internal fun rememberMapChrome(settings: SettingsEntity): MapChrome {
    val dark = isDarkTheme(settings.theme)
    val size = settings.mapButtonSizeDp.dp
    val opacityPct = settings.controlButtonsOpacityPct
    // Les boutons de la carte sont ceux du bouton "Calculer" de la planche des palettes (TM-3) : aplat
    // primary, dessin onPrimary. Allume, un bouton passe en primaryContainer et onPrimaryContainer.
    // L'aplat suit le reglage tel quel, de 0 a 100 % (cf. flatButtonAlpha).
    val scheme = MaterialTheme.colorScheme
    val bg = scheme.primary
    val fg = scheme.onPrimary
    val activeBg = scheme.primaryContainer
    val active = scheme.onPrimaryContainer
    val alphaPct = opacityPct.coerceIn(0, 100)
    val style = MapButtonStyle.of(settings.mapButtonStyle)
    return remember(dark, size, alphaPct, bg, fg, activeBg, active, style, scheme) {
        if (style == MapButtonStyle.RELIEF) {
            // Le relief remplace l'aplat ET le bleu des commandes en marche : c'est la face qui s'eclaircit
            // qui dit l'etat, le dessin gardant la couleur du theme (cf. ReliefPalette).
            val palette = ReliefPalette.from(scheme)
            // Toujours plein : le reglage d'opacite ne vaut que pour l'aplat, et disparait des reglages en
            // relief - ses couches semi-transparentes s'additionnaient, et le curseur ne changeait presque rien.
            val alpha = 1f
            return@remember MapChrome(
                dark = dark,
                bg = bg,
                fg = palette.glyph,
                buttonBackground = Modifier.reliefButtonBackground(palette, size, alpha, lit = false),
                activeButtonBackground = Modifier.reliefButtonBackground(palette, size, alpha, lit = true),
                sweepingButtonBackground =
                    Modifier.reliefButtonBackground(palette, size, alpha, lit = true, sweeping = true),
                active = palette.glyphLit,
                style = style,
                buttonSize = size,
                relief = palette,
            )
        }
        val buttonBackground = Modifier.mapButtonBackground(bg.copy(alpha = flatButtonAlpha(alphaPct)), size)
        MapChrome(
            dark = dark,
            bg = bg,
            fg = fg,
            buttonBackground = buttonBackground,
            activeButtonBackground = Modifier.mapButtonBackground(activeBg.copy(alpha = flatButtonAlpha(alphaPct)), size),
            active = active,
            style = style,
            buttonSize = size,
        )
    }
}

/**
 * Un bouton d'une barre de consigne : le choix principal se distingue par son fond.
 *
 * Ses couleurs suivent celles de la barre, et non un blanc ecrit en dur : la barre prend le fond INVERSE
 * du theme (cf. MapBannerTone), sombre en clair mais clair en sombre, ou un texte blanc disparaissait. Le
 * choix principal prend l'accent inverse, celui que le theme prevoit sur ce fond.
 */
@Composable
internal fun MapBarAction(label: String, primary: Boolean = false, onClick: () -> Unit) {
    val fg = LocalContentColor.current
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Medium,
        color = if (primary) MaterialTheme.colorScheme.inverseSurface else fg,
        modifier = Modifier.clip(CircleShape)
            .background(if (primary) MaterialTheme.colorScheme.inversePrimary else fg.copy(alpha = 0.15f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

/** Opacite du fond de la barre de retouche des traces (cf. TrackEditToolbar) - la seule commande de carte
 *  qui ne suit pas le curseur des reglages, celui-ci s'appliquant a un aplat toujours visible pendant la
 *  retouche, pas a un bouton qu'on choisit d'habiller. Deux crans au-dessus de l'echelle graphique (0,7) :
 *  elle ne porte qu'un trait et deux chiffres, la ou cette barre doit rester lisible sur une orthophoto ou
 *  un fond satellite. */
internal const val ControlButtonBgAlpha = 0.9f

/**
 * Le dessin d'un bouton de carte ALLUME.
 *
 * Le bleu de la puce de position, et non l'accent du theme : celui-ci est un vert sombre, qui allume un
 * trait de 2 dp sans qu'on le remarque au-dessus d'une carte - or c'est le seul signe qui distingue un
 * bouton actif d'un bouton au repos. Le bleu du repere GPS, lui, ne se confond avec aucun fond
 * topographique, et l'ecran gagne au passage une couleur d'etat unique : ce qui est en marche est bleu.
 */
internal val MapChromeActive = Color(GpsMarkerStyle.DOT.defaultColor.toColorInt())

/**
 * Cloche allumee ET en alerte : le rouge de la banniere du bas, pas le bleu des commandes en marche.
 *
 * C'est la seule entorse a la couleur d'etat unique, et elle se justifie : suivre une trace est un etat
 * comme un autre (bleu), s'en etre ecarte est un evenement, et les deux doivent se distinguer sur le meme
 * bouton. La cloche est d'ailleurs souvent le seul signe visible quand la banniere vient d'etre tue.
 */
internal val OffTrackAlertColor = Color(0xFFB3261E)

/**
 * Fond d'un bouton pose sur la carte : un carre a peine adouci, resserre autour de l'icone.
 *
 * Dessine SOUS le contenu plutot que pose sur toute la surface : un IconButton mesure 48 dp pour la zone
 * tactile, l'icone n'en occupe que 24. Un fond plein donnerait une pastille deux fois plus large que ce
 * qu'elle habille, et se superposerait a l'ondulation que l'IconButton peint lui-meme.
 */
internal fun Modifier.mapButtonBackground(color: Color, square: Dp): Modifier = drawBehind {
    // Le carre est CENTRE dans le bouton, et borne a sa taille : la zone tactile ne bouge pas, seul le
    // fond grandit ou se resserre en son milieu (cf. SettingsEntity.mapButtonSizeDp).
    val side = square.toPx().coerceAtMost(minOf(size.width, size.height))
    val r = ControlButtonRadius.toPx().coerceAtMost(side / 2)
    drawRoundRect(
        color = color,
        topLeft = Offset((size.width - side) / 2, (size.height - side) / 2),
        size = Size(side, side),
        cornerRadius = CornerRadius(r, r),
    )
}

/** Angles du fond : ceux du bouton d'itineraire de Google Maps, borne a la moitie du cote pour qu'un
 *  petit bouton s'arrondisse sans jamais depasser le cercle. */
internal val ControlButtonRadius = 16.dp

/**
 * Le "i" de la legende des pentes, au bout de la ligne de titre du profil : il montre la palette dans une
 * fenetre, qui se referme d'un OK.
 *
 * Il ne parait que quand la couche est coloriee selon la pente (cf. LayerEntity.slopeColored) : c'est
 * alors que ses couleurs demandent a etre lues. La legende ne se deplie plus DANS le panneau, sous les
 * totaux : elle y prenait la hauteur du profil, pour une echelle de couleurs qu'on ne consulte qu'une fois.
 */
@Composable
internal fun SlopeLegendInfo(settings: SettingsEntity, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val titre = stringResource(R.string.settings_profile_slope_legend)
    Box(
        modifier.size(SlopeLegendButtonSize).clip(CircleShape).clickable { open = true }.testTag("slope_legend_info"),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.Info, titre, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(titre) },
            text = {
                SlopeLegend(SlopeRamp.DefaultClassTenths, settings.profLegendFont, Modifier.fillMaxWidth(),
                    bold = settings.profLegendBold)
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.action_ok)) } },
        )
    }
}

/** Cible du "i" de la legende des pentes. */
internal val SlopeLegendButtonSize = 32.dp

/** Largeur que le titre du profil laisse au "i" : le bouton, et l'air qui l'ecarte du texte. C'est cette
 *  gouttiere qui empeche un titre long de passer dessous. */
internal val SlopeLegendGutter = SlopeLegendButtonSize + 4.dp

/**
 * Cote du pictogramme du bouton des points d'interet, et de l'attente qui le remplace pendant un
 * chargement.
 *
 * 24 dp : la taille par defaut d'une icone Material, celle que le bouton affiche deja. Le rond d'attente
 * doit la reprendre au pixel pres - un rond plus petit ferait sauter le bouton a chaque requete.
 */
internal val PoiButtonIconSize = 24.dp

/**
 * Largeur du bouton des points d'interet, telle que la bulle s'y accroche.
 *
 * La cible tactile de Material (48 dp) et non la taille reglee du fond : c'est la place que le bouton
 * OCCUPE dans la colonne, et c'est d'elle que la bulle doit se decaler pour venir se poser a sa gauche.
 * Sa moitie donne la hauteur de la pointe, qui vise alors le centre du bouton quel que soit le reglage.
 */
internal val PoiBubbleAnchorWidth = 48.dp

/** Ecart entre deux boutons poses sur la carte. Le triple de ce qu'il etait : les fonds arrondis se
 *  touchaient presque, et la colonne se lisait comme un seul bloc. */
internal val MapControlSpacing = 24.dp

/**
 * Diametre du disque repeint au centre de l'icone "centrer sur ma position".
 *
 * Le trace Material `my_location` porte ce disque a un rayon de 4 sur une grille de 24, soit 8 dp pour
 * une icone de 24 : un poil plus large pour couvrir son bord lisse, et toujours en deca de l'anneau qui
 * l'entoure (rayon 5, soit 10 dp).
 */
internal val MyLocationDotSize = 9.dp

/**
 * L'encre de la barre d'echelle, posee sans fond sur la carte : noire cernee d'un halo blanc opaque en theme
 * clair ; blanche en theme sombre, sur un leger cerne noir et une ombre noire decalee vers le bas a droite.
 * [outlineWidth] nul = pas de cerne ; [shadowOffset] nul = pas d'ombre (decalage en x comme en y).
 * Premiere version (halo 1,5 dp a 85 %, ombre seule 1 dp a 60 %) jugee pas assez lisible par Luc ; la
 * seconde (trait 2,5 dp, texte gras 12 sp) jugee moche : on garde le trait fin et l'opacite renforcee.
 */
internal data class ScaleBarInk(
    val ink: Color, val outline: Color, val outlineWidth: Dp, val shadow: Color, val shadowOffset: Dp,
)

internal fun scaleBarInk(dark: Boolean): ScaleBarInk =
    if (dark) ScaleBarInk(ink = Color.White, outline = Color.Black.copy(alpha = 0.55f), outlineWidth = 1.dp,
        shadow = Color.Black.copy(alpha = 0.9f), shadowOffset = 1.5.dp)
    else ScaleBarInk(ink = Color.Black, outline = Color.White, outlineWidth = 1.5.dp,
        shadow = Color.Transparent, shadowOffset = 0.dp)

@SuppressLint("DefaultLocale")
@Composable
internal fun ScaleBar(
    controller: MapController, tick: Int, maxWidthPx: Float,
    dark: Boolean, modifier: Modifier = Modifier,
) {
    if (maxWidthPx <= 0f) return
    val cam = remember(tick) { controller.cameraState() }
    val mpp = remember(tick) { cam?.let { controller.metersPerPixel(it.first) } ?: 0.0 }
    if (mpp <= 0.0) return
    val nice = niceDistance(maxWidthPx * mpp)
    val barPx = (nice / mpp).toFloat()
    val density = LocalDensity.current
    val barDp = with(density) { barPx.toDp() }
    val fontSizeSp = 11f
    val tickHeightDp = with(density) { (fontSizeSp * 0.5f * 1.5f).sp.toDp() }
    val label = if (nice >= 1000) {
        val km = nice / 1000.0; (if (km % 1.0 == 0.0) "${km.toInt()}" else String.format("%.1f", km)) + " km"
    } else "${nice.toInt()} m"
    val look = scaleBarInk(dark)
    val strokeWidth = 2.dp
    Column(
        // Plus de fond : le halo (ou l'ombre) suffit a detacher le trait de la carte. Le padding garde la
        // place du halo pour qu'il ne soit pas rogne au bord.
        modifier.padding(horizontal = 3.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // lineHeight réduit sous fontSize : resserre vraiment la boîte du texte (hauteur réservée), au lieu
        // de juste déplacer son rendu. Décalé vers le bas de la moitié de la hauteur des ticks pour que le
        // texte descende plus bas que leur extrémité haute (sans quoi il reste entièrement au-dessus).
        // Fusionne avec le style courant : un TextStyle neuf perdrait la police de l'interface (Outfit).
        val textStyle = LocalTextStyle.current.merge(TextStyle(
            fontSize = fontSizeSp.sp, lineHeight = (fontSizeSp * 0.8f).sp, fontWeight = FontWeight.Medium,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        ))
        Box(Modifier.offset(y = tickHeightDp / 2)) {
            if (look.shadowOffset > 0.dp) {
                Text(label, color = look.shadow, style = textStyle,
                    modifier = Modifier.offset(look.shadowOffset, look.shadowOffset))
            }
            if (look.outlineWidth > 0.dp) {
                val outlinePx = with(density) { (look.outlineWidth * 2).toPx() }
                Text(label, color = look.outline,
                    style = textStyle.copy(drawStyle = Stroke(width = outlinePx, join = StrokeJoin.Round)))
            }
            Text(label, color = look.ink, style = textStyle)
        }
        Canvas(Modifier.width(barDp).height(tickHeightDp)) {
            // trait horizontal en bas, traits verticaux qui ne remontent qu'au-dessus (jamais sous la ligne)
            val half = strokeWidth.toPx() / 2
            val bracket = Path().apply {
                moveTo(half, 0f); lineTo(half, size.height - half)
                lineTo(size.width - half, size.height - half); lineTo(size.width - half, 0f)
            }
            if (look.shadowOffset > 0.dp) {
                val shift = look.shadowOffset.toPx()
                translate(shift, shift) {
                    drawPath(bracket, look.shadow, style = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Square))
                }
            }
            if (look.outlineWidth > 0.dp) {
                // Bouts et angles nets, comme le trait : un halo arrondi empatait la barre.
                drawPath(bracket, look.outline, style = Stroke(
                    width = (strokeWidth + look.outlineWidth * 2).toPx(), cap = StrokeCap.Square, join = StrokeJoin.Miter))
            }
            drawPath(bracket, look.ink, style = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Square))
        }
    }
}

internal fun niceDistance(max: Double): Double {
    if (max <= 0) return 1.0
    val pow = 10.0.pow(floor(log10(max)))
    return when { max / pow >= 5 -> 5 * pow; max / pow >= 2 -> 2 * pow; else -> pow }
}

/** Au-delà, la légende ne gagne plus en lisibilité : l'image ne ferait que s'étirer (500 px de large). */
internal val LegendMaxWidth = 260.dp

/**
 * Légende du fond de plan affiché, dépliée depuis le bouton "info" auquel elle s'adosse : [anchor] est le
 * coin haut-gauche de ce bouton, en px fenêtre. L'image occupe donc au plus la place entre le bord gauche
 * de l'écran et le bouton, ce qui la garde entière quels que soient les autres boutons de la barre.
 * Un tap n'importe où ailleurs la referme, via un voile transparent posé sur la carte le temps qu'elle
 * s'affiche. Plusieurs légendes s'empilent : un composite peut afficher deux fonds qui en ont chacun une.
 */
@Composable
internal fun BasemapLegend(legends: List<String>, visible: Boolean, anchor: IntOffset, onDismiss: () -> Unit) {
    val density = LocalDensity.current
    Box(Modifier.fillMaxSize()) {
        if (visible) {
            Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onDismiss() } })
        }
        AnimatedVisibility(
            visible = visible,
            // Depliement vers la gauche depuis le bouton : le mouvement dit d'ou vient l'image.
            enter = fadeIn() + expandHorizontally(expandFrom = Alignment.End),
            exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.End),
            modifier = Modifier.offset { IntOffset(0, anchor.y) }
                .width(with(density) { anchor.x.toDp() }),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Column(
                    Modifier.padding(start = 8.dp).widthIn(max = LegendMaxWidth)
                        .background(Color.White.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                        .padding(6.dp),
                ) {
                    legends.forEach { asset ->
                        AsyncImage(model = legendAssetModel(asset), contentDescription = null,
                            contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

/**
 * Le pictogramme d'un bouton de carte, selon le style : [flat] (Material) a plat, [relief] au trait en relief.
 *
 * En relief il se mesure au bouton (46 % du cote, cf. la maquette) et porte l'ombre de la maquette : le
 * meme dessin decale d'un point, sombre sous un dessin clair, clair sous un dessin sombre.
 *
 * [tint] est la couleur de l'etat ([MapChrome.buttonForeground] par defaut) ; [lit] decide seulement de
 * l'ombre, et un appelant peut teinter autrement - le rouge du compteur en alerte.
 */
@Composable
internal fun MapButtonIcon(
    chrome: MapChrome,
    flat: androidx.compose.ui.graphics.vector.ImageVector,
    relief: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String?,
    lit: Boolean = false,
    tint: Color = chrome.buttonForeground(lit),
    modifier: Modifier = Modifier,
) {
    val palette = chrome.relief
    if (!chrome.raised || palette == null) {
        Icon(flat, contentDescription, modifier, tint = tint)
        return
    }
    Box(modifier.size(chrome.buttonSize * ReliefGlyphFraction)) {
        Icon(relief, null, Modifier.matchParentSize().offset(y = 1.dp), tint = palette.glyphShadow(lit))
        Icon(relief, contentDescription, Modifier.matchParentSize(), tint = tint)
    }
}
