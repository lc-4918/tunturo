package com.tunturo.app.ui.routes

import com.tunturo.app.data.db.FolderEntity
import com.tunturo.app.data.db.LayerEntity
import com.tunturo.app.domain.model.RoutingProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** L'icone de discipline d'une couche du menu (cf. layerDiscipline), et les dossiers proposes a l'import. */
class LayerDisciplineTest {

    private fun layer(hasLine: Boolean, hasPoints: Boolean = false, profile: String? = null) = LayerEntity(
        name = "c", folderId = null, geometryFile = "c", hasLine = hasLine, hasPoints = hasPoints, routingProfile = profile,
    )

    @Test fun `une trace porte sa propre discipline`() {
        assertEquals(RoutingProfile.FOOT, layerDiscipline(layer(hasLine = true, profile = "foot"), RoutingProfile.GRAVEL))
    }

    /** Une couche importee avant que l'import ne demande la discipline : celle des reglages. */
    @Test fun `une trace sans discipline prend celle des reglages`() {
        assertEquals(RoutingProfile.GRAVEL, layerDiscipline(layer(hasLine = true), RoutingProfile.GRAVEL))
    }

    /** Trace et points (autrefois le globe) : c'est la trace qui decide, l'icone est celle de la discipline. */
    @Test fun `une trace avec des points prend aussi la discipline`() {
        assertEquals(RoutingProfile.MOUNTAIN_BIKE,
            layerDiscipline(layer(hasLine = true, hasPoints = true, profile = "mtb"), RoutingProfile.FOOT))
    }

    @Test fun `une couche de points seuls n'a pas de discipline`() {
        assertNull(layerDiscipline(layer(hasLine = false, hasPoints = true, profile = "foot"), RoutingProfile.FOOT))
    }

    @Test fun `l'import propose la racine, chaque dossier, puis la creation d'un dossier`() {
        val folders = listOf(FolderEntity(id = 4, name = "Voyages"), FolderEntity(id = 9, name = "Pyrenees", parentId = 4))
        assertEquals(
            listOf(ImportFolderOption.Root, ImportFolderOption.Existing(4), ImportFolderOption.Existing(9),
                ImportFolderOption.New),
            importFolderOptions(folders),
        )
    }
}
