package com.tunturo.app.location

import com.tunturo.app.domain.geo.RecordingPhase

/**
 * Quand le suivi continue ECRAN ETEINT, avec sa notification "Suivi ecran eteint actif".
 *
 * **Seulement quand il sert a quelque chose hors de l'ecran** : une trace suivie - tableau de bord ou itineraire calcule -
 * (l'alerte d'eloignement doit pouvoir prevenir telephone en poche), ou un enregistrement en cours (chaque
 * point compte). Sinon la position ne sert qu'au repere de la carte, tant que l'application est a l'ecran
 * - mode "ecran seul", sans notification (cf. LocationService).
 *
 * Un enregistrement en PAUSE ne compte pas : il n'ajoute aucun point, et reprend a l'ecran.
 *
 * La notification paraissait des que le GPS s'allumait, sans rien a suivre ni a enregistrer.
 */
object BackgroundTracking {

    fun needed(trackFollowed: Boolean, recordingPhase: RecordingPhase): Boolean =
        trackFollowed || recordingPhase == RecordingPhase.RECORDING

    /** La regle, lue sur l'etat du moment. */
    fun neededNow(): Boolean =
        needed(TrackWatch.followed.value != null, TrackRecorder.recording.value.phase)
}
