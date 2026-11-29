package com.tunturo.app.data.db

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * L'interrupteur d'un dossier : toutes ses couches changent en une seule ecriture, celles des autres dossiers
 * et de la racine ne bougent pas.
 */
@RunWith(RobolectricTestRunner::class)
class LayerVisibilityInFoldersTest {
    private val database = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext(), AppDatabase::class.java,
    ).allowMainThreadQueries().build()

    @After fun closeDatabase() = database.close()

    private suspend fun insertLayer(name: String, folderId: Long?, visible: Boolean = true): Long =
        database.layers().insert(LayerEntity(name = name, folderId = folderId, geometryFile = "$name.geojson", visible = visible))

    private suspend fun visibilityByName(): Map<String, Boolean> =
        database.layers().all().first().associate { it.name to it.visible }

    @Test fun `seules les couches des dossiers donnes changent`() = runTest {
        val demoFolderId = database.folders().insert(FolderEntity(name = "Demo"))
        val subFolderId = database.folders().insert(FolderEntity(name = "Sous-dossier", parentId = demoFolderId))
        val otherFolderId = database.folders().insert(FolderEntity(name = "Autre"))
        insertLayer("demoFirst", demoFolderId)
        insertLayer("demoSecond", demoFolderId, visible = false)
        insertLayer("inSubFolder", subFolderId)
        insertLayer("inOtherFolder", otherFolderId)
        insertLayer("atRoot", null)

        database.layers().setVisibleInFolders(setOf(demoFolderId, subFolderId), false)

        assertEquals(
            mapOf("demoFirst" to false, "demoSecond" to false, "inSubFolder" to false,
                "inOtherFolder" to true, "atRoot" to true),
            visibilityByName(),
        )

        database.layers().setVisibleInFolders(setOf(demoFolderId, subFolderId), true)

        assertEquals(
            mapOf("demoFirst" to true, "demoSecond" to true, "inSubFolder" to true,
                "inOtherFolder" to true, "atRoot" to true),
            visibilityByName(),
        )
    }
}
