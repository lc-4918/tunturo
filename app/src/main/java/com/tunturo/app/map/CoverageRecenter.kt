package com.tunturo.app.map

import com.tunturo.app.map.offline.Bbox
import kotlinx.coroutines.delay

/**
 * Le recadrage automatique sur l'emprise d'un fond national qui n'a rien a montrer la ou la carte
 * regarde (cf. [CoverageProbe]), et le rond d'attente qui l'annonce.
 *
 * **Le rond ne s'affiche que si la carte va bouger.** Il dit "la carte va se deplacer, patience" ; montre
 * pour rien, il ferait croire a un travail qui n'a pas lieu. Deux moments le decident :
 *  - des l'activation, quand la vue est hors de l'emprise du fond (Scan 25 choisi en Espagne au zoom
 *    18) : le recadrage est certain, le rond couvre la sonde et le deplacement ;
 *  - sinon, seulement quand la sonde conclut au vide : la vue chevauche l'emprise (l'Espagne au zoom 6
 *    deborde sur la France), la tuile sondee dit seule s'il faut bouger, et le rond n'apparait alors
 *    que le temps du deplacement - ou pas du tout si la tuile porte quelque chose.
 *
 * **Le recadrage coupe le recentrage auto.** Choisir le fond d'un autre pays, c'est vouloir regarder ce
 * pays : la carte recadree sur la Belgique etait aussitot ramenee par le suivi sur la position, en
 * France, ou ce fond n'a rien a montrer (decision de Luc, 2026-12-01). [releaseFollow] est appele AVANT
 * le deplacement, pour qu'aucune position recue entre-temps ne relance le suivi.
 *
 * A part de l'effet Compose qui l'appelle : les dependances a la carte arrivent en fonctions, et la
 * sequence se verifie en temps virtuel, sans carte ni reseau.
 */
object CoverageRecenter {

    /** La duree du deplacement de la camera (easeCamera, 300 ms par defaut dans MapLibre) et une marge :
     *  le rond reste jusqu'a ce que la carte soit posee sur l'emprise. */
    const val EaseMillis = 400L

    /**
     * @param bounds l'emprise du fond qui vient d'etre active.
     * @param visibleBounds la vue de la carte a cet instant, ou null si la carte n'est pas prete.
     * @param probe le verdict de la sonde sur la vue donnee.
     * @param releaseFollow coupe le recentrage auto, juste avant le recadrage et seulement s'il a lieu.
     * @param fitTo recadre la carte sur l'emprise.
     * @param onBusy montre ou cache le rond d'attente ; toujours rappele a faux en sortie, annulation
     *   comprise (un autre fond choisi pendant l'attente relance l'effet appelant).
     */
    suspend fun run(
        bounds: Bbox,
        visibleBounds: () -> Bbox?,
        probe: suspend (Bbox) -> CoverageProbe.Coverage,
        releaseFollow: () -> Unit,
        fitTo: (Bbox) -> Unit,
        onBusy: (Boolean) -> Unit,
    ) {
        try {
            // Sonde sans attendre : elle interroge le service elle-meme, les tuiles de la carte n'y changent
            // rien. Les 2 s qu'on laissait passer avant retardaient d'autant le rond et le recadrage.
            val viewport = visibleBounds() ?: return
            if (!CoverageBounds.intersects(bounds, viewport)) onBusy(true)
            if (probe(viewport) != CoverageProbe.Coverage.EMPTY) return
            onBusy(true)
            releaseFollow()
            fitTo(bounds)
            delay(EaseMillis)
        } finally {
            onBusy(false)
        }
    }
}
