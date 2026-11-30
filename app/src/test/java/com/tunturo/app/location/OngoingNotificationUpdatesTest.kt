package com.tunturo.app.location

import org.junit.Assert.assertEquals
import org.junit.Test

class OngoingNotificationUpdatesTest {
    private val mainThreadQueue = ArrayDeque<Runnable>()
    private var foreground = true
    private var notifyCount = 0

    private val updates = OngoingNotificationUpdates(
        postToMainThread = { mainThreadQueue.addLast(it) },
        isForeground = { foreground },
        notify = { notifyCount++ },
    )

    private fun runMainThread() {
        while (mainThreadQueue.isNotEmpty()) mainThreadQueue.removeFirst().run()
    }

    @Test fun `au premier plan, la mise a jour repose la notification`() {
        updates.request()
        runMainThread()
        assertEquals(1, notifyCount)
    }

    @Test fun `rien n'est pose avant que le fil principal ne s'execute`() {
        updates.request()
        assertEquals(0, notifyCount)
    }

    @Test fun `une sortie du premier plan entre la demande et l'execution annule la mise a jour`() {
        // "Terminer" : l'observateur de l'enregistrement demande une mise a jour, et la sortie du
        // premier plan passe avant qu'elle ne s'execute. La notification ne doit pas revenir.
        updates.request()
        foreground = false
        runMainThread()
        assertEquals(0, notifyCount)
    }

    @Test fun `en mode ecran seul, aucune notification n'est posee`() {
        foreground = false
        updates.request()
        runMainThread()
        assertEquals(0, notifyCount)
    }
}
