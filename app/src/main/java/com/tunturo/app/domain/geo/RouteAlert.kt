package com.tunturo.app.domain.geo

import kotlin.math.abs

/**
 * L'alerte d'eloignement de l'itineraire calcule, qui s'arme TOUTE SEULE : quand elle le peut, et quand
 * quitter le trajet n'est pas un ecart mais une arrivee.
 *
 * Une trace de la bibliotheque, elle, s'arme a la main, depuis la cloche du tableau de bord.
 */
object RouteAlert {

    /** Aussi pres d'un bout, on part ou l'on arrive ; aussi loin parcouru, on suit vraiment le trajet. */
    const val COMMIT_M = 100.0

    /**
     * L'alerte peut s'armer. Au depart, tout de suite : se tromper de chemin des les premiers metres est le
     * cas le plus utile. Accroche en plein milieu, seulement apres [COMMIT_M] le long du trajet : le
     * traverser n'est pas le suivre, et sonner au croisement serait une fausse alerte.
     *
     * Le depart d'une boucle ([loop]) se lit aussi bien a son bout. Trajet deja fait ([finished]), repasser
     * pres d'un bout ne dit plus qu'on part : il faut l'avoir repris sur [COMMIT_M].
     */
    fun arms(entryAlongM: Double, alongM: Double, totalM: Double, loop: Boolean, finished: Boolean): Boolean {
        val atStart = alongM <= COMMIT_M || (loop && totalM - alongM <= COMMIT_M)
        return (atStart && !finished) || abs(alongM - entryAlongM) >= COMMIT_M
    }

    /** Le milieu du trajet : y etre passe distingue l'arrivee d'une boucle de son depart. */
    fun inMiddle(alongM: Double, totalM: Double): Boolean = alongM in totalM * 0.25..totalM * 0.75

    /**
     * On quitte le trajet par un de ses bouts, apres l'avoir fait : on est arrive, rien ne doit sonner.
     * [marginM] est l'ecart regle. Un trajet rejoint sur sa fin n'a pas de milieu a montrer : y etre entre
     * loin des bouts, et le finir dans son sens, suffit.
     */
    fun arrived(
        entryAlongM: Double, alongM: Double, totalM: Double, direction: Int, passedMiddle: Boolean, marginM: Double,
    ): Boolean {
        val nearEnd = totalM - alongM <= marginM
        if (passedMiddle) return nearEnd || alongM <= marginM
        val joinedOnTheWay = entryAlongM >= COMMIT_M && totalM - entryAlongM >= COMMIT_M
        return joinedOnTheWay && nearEnd && direction > 0
    }
}
