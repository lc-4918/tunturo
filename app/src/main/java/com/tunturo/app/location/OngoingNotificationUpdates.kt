package com.tunturo.app.location

/**
 * Les mises a jour de la notification permanente "Suivi ecran eteint actif", toutes sur UN SEUL fil.
 *
 * **La course qu'il ferme.** Les observateurs du service (enregistrement, annonce, trace) tournent sur
 * Dispatchers.Default ; la sortie du premier plan (retrait de la notification) se fait sur le fil
 * principal. A "Terminer", les deux partent du meme changement : l'observateur de l'enregistrement lisait
 * "au premier plan", construisait la notification, et la reposait APRES que le fil principal l'avait
 * retiree. Elle restait alors seule, permanente, detachee du service - impossible a balayer, et aucune
 * sortie suivante ne la retirait puisque chacune rejouait la meme course.
 *
 * Desormais chaque mise a jour est confiee au fil principal ([postToMainThread]) et ne relit qu'au moment
 * de s'executer si le service est encore au premier plan ([isForeground]) : une sortie passee entre la
 * demande et l'execution l'annule.
 */
internal class OngoingNotificationUpdates(
    private val postToMainThread: (Runnable) -> Unit,
    private val isForeground: () -> Boolean,
    private val notify: () -> Unit,
) {
    fun request() = postToMainThread(Runnable { if (isForeground()) notify() })
}
