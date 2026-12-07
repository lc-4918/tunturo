package com.tunturo.app.ui.routes

import androidx.lifecycle.ViewModelProvider
import com.tunturo.app.TunturoApp
import com.tunturo.app.data.db.AppDatabase

/**
 * La vraie application, moins les trois choses qu'un test JVM ne peut pas subir.
 *
 * Le moteur natif de la carte, qui ne se charge pas sur la JVM. Et le demarrage en tache de fond, dont
 * le semis ecrit les reglages a un moment qu'on ne choisit pas : le test appelle `ensureSeed` lui-meme,
 * puis pose les siens, sans course. Et la verification des zones d'itineraire, qui interroge le serveur.
 *
 * Tout le reste est de production : le depot, la base, les DAO, les reglages.
 *
 * **Une base neuve a chaque test.** Robolectric cree l'application avant chaque methode, mais la base est un
 * singleton : elle passait d'une classe a l'autre, au gre de leur repartition entre les JVM de test. Les
 * traces et les reglages laisses par d'autres classes faisaient echouer un test une passe sur deux.
 *
 * **Et des ViewModel branches sur CETTE application.** La fabrique d'AndroidX garde en statique la premiere
 * application vue : tous les ViewModel suivants de la JVM lisaient les reglages d'un test precedent.
 */
class TestTunturoApp : TunturoApp() {
    override fun onCreate() {
        AppDatabase.forgetInstanceForTest()
        forgetViewModelFactory()
        super.onCreate()
    }

    /** Le champ est prive : s'il change de nom dans une version d'AndroidX, l'echec se dit ici. */
    private fun forgetViewModelFactory() {
        ViewModelProvider.AndroidViewModelFactory::class.java.getDeclaredField("_instance")
            .apply { isAccessible = true }
            .set(null, null)
    }

    override fun initMapEngine() { /* pas de bibliotheques natives sur la JVM */ }
    override fun startBackgroundWork() { /* le test decide quand semer */ }
    override fun checkZoneUpdates() { /* pas de serveur sous test */ }
}
