package com.tunturo.app.domain.model

/**
 * L'aspect des boutons poses sur la carte (reglage expert Systeme > Affichage > Boutons de la carte).
 *
 * [FLAT] est l'aplat historique : un carre de la couleur du theme, le pictogramme Material par-dessus, et
 * le bleu des commandes en marche pour dire l'etat.
 *
 * [RELIEF] habille tous les boutons a l'identique, en "gemme" : carre en relief (degrade, ombres interne
 * et portee), pictogrammes au trait, et un liseré lumineux qui tourne autour d'un bouton allume. C'est ce
 * liseré, et la face qui s'eclaircit, qui disent l'etat a la place du bleu.
 *
 * Le bouton d'enregistrement porte sa sphere rouge dans les deux styles : c'est le seul etat de l'ecran
 * qui doit se voir de loin, telephone sur le guidon.
 */
enum class MapButtonStyle(val key: String) {
    FLAT("flat"),
    RELIEF("relief");

    companion object {
        /** Le repli est le defaut du reglage, le relief : une valeur inconnue donne ce qu'on voit d'office. */
        fun of(key: String?): MapButtonStyle = entries.firstOrNull { it.key == key } ?: RELIEF
    }
}
