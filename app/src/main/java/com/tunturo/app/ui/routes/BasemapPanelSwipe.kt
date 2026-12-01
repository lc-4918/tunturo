package com.tunturo.app.ui.routes

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import com.tunturo.app.ui.components.layermanager.LayerPanelMotion

/**
 * Les seuils du glissement qui ouvre et ferme le gestionnaire de fonds, au bord DROIT de l'ecran.
 *
 * Le meme geste que le menu lateral de la bibliotheque, en miroir : un glissement vers la gauche depuis
 * la bande du bord ouvre le panneau des que le seuil est franchi (meme seuil que la bande du bord gauche, cf. MainScreen), un
 * glissement du panneau vers la droite le ferme. Le panneau suit le doigt ; au lacher, il se ferme s'il a
 * ete pousse d'une bonne part de sa largeur, ou lance d'un geste vif, et revient en place sinon - ce que
 * fait le tiroir de Material pour le menu.
 */
internal object BasemapPanelSwipe {
    /** Course minimale, vers la gauche, d'un glissement parti du bord droit pour ouvrir le panneau. */
    const val OPEN_THRESHOLD_PX = 40f

    /** Part de la largeur du panneau au-dela de laquelle un glissement lache le ferme. */
    const val CLOSE_FRACTION = 0.3f

    /** Vitesse (px/s, vers la droite) qui ferme le panneau quelle que soit la course. */
    const val CLOSE_VELOCITY_PX_PER_S = 1000f

    /**
     * Ouverture et fermeture du panneau : la courbe du menu lateral de Material (une interpolation de 256 ms,
     * cf. ModalNavigationDrawer), pour que les deux panneaux reagissent pareil. Le ressort par defaut de
     * slideInHorizontally, plus souple, s'attardait sur la fin de course.
     */
    val slideAnimation: AnimationSpec<Float> = tween(durationMillis = LayerPanelMotion.SLIDE_DURATION_MS, easing = FastOutSlowInEasing)

    /**
     * Un glissement parti du bord droit, de course [totalDragPx] (negative vers la gauche), ouvre-t-il ?
     * Teste a chaque pas du glissement : le panneau s'ouvre des le seuil franchi, doigt encore pose.
     */
    fun edgeSwipeOpens(totalDragPx: Float): Boolean = -totalDragPx > OPEN_THRESHOLD_PX

    /** Le pendant pour le menu, depuis le bord gauche : meme seuil, vers la droite. */
    fun edgeSwipeOpensDrawer(totalDragPx: Float): Boolean = totalDragPx > OPEN_THRESHOLD_PX

    /** Le decalage du panneau pendant le glissement : jamais a gauche de sa place, ni au-dela de sa largeur. */
    fun dragOffset(currentPx: Float, deltaPx: Float, panelWidthPx: Float): Float =
        (currentPx + deltaPx).coerceIn(0f, maxOf(panelWidthPx, 0f))

    /** Au lacher : le panneau decale de [offsetPx], lance a [velocityPxPerS], se ferme-t-il ? */
    fun closesOnRelease(offsetPx: Float, panelWidthPx: Float, velocityPxPerS: Float): Boolean =
        velocityPxPerS > CLOSE_VELOCITY_PX_PER_S ||
            (panelWidthPx > 0f && offsetPx > panelWidthPx * CLOSE_FRACTION && velocityPxPerS > -CLOSE_VELOCITY_PX_PER_S)
}

/** Ou en est le glissement du panneau ouvert : pas encore decide, a lui, ou laisse au contenu. */
internal enum class PanelDragClaim { Pending, Horizontal, Released }

internal object BasemapPanelDragClaim {
    /**
     * Le panneau prend-il le geste ? Le contenu (grille qui defile, rangement a l'appui long) voit les memes
     * evenements : le panneau les reclame des que la course horizontale franchit [slopPx] et domine. Une course
     * d'abord verticale revient au defilement ; un doigt reste pose plus de [longPressMs] sans bouger revient
     * au rangement des vignettes.
     */
    fun claim(totalXPx: Float, totalYPx: Float, elapsedMs: Long, slopPx: Float, longPressMs: Long): PanelDragClaim {
        val horizontal = kotlin.math.abs(totalXPx)
        val vertical = kotlin.math.abs(totalYPx)
        return when {
            horizontal > slopPx && horizontal > vertical -> PanelDragClaim.Horizontal
            vertical > slopPx -> PanelDragClaim.Released
            elapsedMs > longPressMs -> PanelDragClaim.Released
            else -> PanelDragClaim.Pending
        }
    }

    /**
     * Ferme, le panneau glisse-t-il jusqu'a sa place hors de l'ecran, ou y saute-t-il ? Il ne glisse que
     * lorsqu'on vient de le fermer : si seule sa largeur change (reglages lus au demarrage), il saute, sans
     * quoi la difference de largeur apparait au bord de l'ecran le temps de l'animation.
     */
    fun closingSlides(justClosed: Boolean, offsetPx: Float, panelWidthPx: Int): Boolean =
        justClosed && offsetPx < panelWidthPx
}

/** La bande du bord droit qui ouvre le gestionnaire de fonds au glissement (repere des tests d'ecran). */
internal const val BasemapEdgeSwipeTag = "basemap-edge-swipe"

/** Le gestionnaire de fonds ouvert (repere des tests d'ecran). */
internal const val BasemapPanelTag = "basemap-panel"
