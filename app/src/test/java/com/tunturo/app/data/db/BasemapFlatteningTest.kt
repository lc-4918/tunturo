package com.tunturo.app.data.db

import com.tunturo.app.data.db.BasemapFlattening.Kind.COMPOSITE
import com.tunturo.app.data.db.BasemapFlattening.Kind.FOLDER
import com.tunturo.app.data.db.BasemapFlattening.Kind.PROVIDER
import com.tunturo.app.data.db.BasemapFlattening.Node
import org.junit.Assert.assertEquals
import org.junit.Test

/** La mise a plat des dossiers du gestionnaire reprend l'ordre que l'arbre montrait. */
class BasemapFlatteningTest {

    private fun ids(nodes: List<Node>) = BasemapFlattening.flatOrder(nodes).map { "${it.kind.name.lowercase()}:${it.id}" }

    @Test fun `sans dossier, l'ordre est celui des rangs, fonds avant composites a rang egal`() {
        val nodes = listOf(
            Node(COMPOSITE, "1", null, 1), Node(PROVIDER, "osm", null, 1), Node(PROVIDER, "ign", null, 0),
        )
        assertEquals(listOf("provider:ign", "provider:osm", "composite:1"), ids(nodes))
    }

    @Test fun `un dossier deplie ses cartes a sa place, sous-dossiers compris`() {
        val nodes = listOf(
            Node(PROVIDER, "osm", null, 0),
            Node(FOLDER, "10", null, 1),
            Node(PROVIDER, "scan", 10, 1),
            Node(FOLDER, "11", 10, 0),
            Node(COMPOSITE, "5", 11, 0),
            Node(PROVIDER, "google", null, 2),
        )
        assertEquals(listOf("provider:osm", "composite:5", "provider:scan", "provider:google"), ids(nodes))
    }

    @Test fun `une carte rattachee a un dossier disparu n'est pas perdue`() {
        val nodes = listOf(Node(PROVIDER, "osm", null, 0), Node(PROVIDER, "orpheline", 99, 0))
        assertEquals(listOf("provider:osm", "provider:orpheline"), ids(nodes))
    }

    @Test fun `des dossiers en cycle ne bouclent pas et leurs cartes restent`() {
        val nodes = listOf(
            Node(FOLDER, "1", 2, 0), Node(FOLDER, "2", 1, 0),
            Node(PROVIDER, "a", 1, 0), Node(PROVIDER, "b", null, 0),
        )
        assertEquals(listOf("provider:b", "provider:a"), ids(nodes))
    }
}
