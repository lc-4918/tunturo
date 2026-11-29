package com.tunturo.app.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * "Reglages" est devenu "Parametres" partout (refonte du menu lateral, 2026-11-29) : le titre, les
 * messages qui y renvoient, et le reste des ressources francaises. Un texte qui dirait encore "Reglages"
 * enverrait vers un menu qui ne porte plus ce nom.
 *
 * Le singulier "reglage" reste permis : il designe un reglage d'Android ou un curseur, pas le menu.
 */
class SettingsWordingTest {

    @Test fun `french resources no longer say reglages`() {
        val strings = File("src/main/res/values/strings.xml")
        assertTrue("ressources introuvables depuis ${File(".").absolutePath}", strings.exists())
        val offending = strings.readLines().filter { Regex("[Rr][ée]glages").containsMatchIn(it) }
        assertTrue("encore present : $offending", offending.isEmpty())
    }
}
