package com.tunturo.app.ui.routes

import com.tunturo.app.data.db.LayerEntity
import com.tunturo.app.data.db.SettingsEntity
import com.tunturo.app.domain.geo.Format
import org.junit.Assert.assertEquals
import org.junit.Test

/** Les statistiques sous le nom d'une trace, dans le menu lateral (cf. drawerTrackInfos). */
class DrawerTrackInfosTest {

    private val labels = DrawerInfoLabels(ascent = "D+", descent = "D-", altitudeMin = "Alt min", altitudeMax = "Alt max")

    private fun track(hasZ: Boolean = true, hasTime: Boolean = true, hasLine: Boolean = true) = LayerEntity(
        name = "t", folderId = null, geometryFile = "t", hasLine = hasLine, hasZ = hasZ, hasTime = hasTime,
        distance = 12_345.0, ascent = 678.0, descent = 650.0, minEle = 210.0, maxEle = 880.0, movingTime = 5_400.0,
    )

    @Test fun `par defaut, distance et D+ comme avant`() {
        assertEquals(DefaultDrawerTrackInfos, SettingsEntity().drawerTrackInfos)
        assertEquals(
            listOf(Format.shortDistance(12_345.0, false), "D+ ${Format.elevation(678.0, false)}"),
            drawerTrackInfos(track(), DefaultDrawerTrackInfos, false, labels),
        )
    }

    @Test fun `toutes les infos, dans l'ordre du reglage`() {
        val all = drawerTrackInfos(track(), "dist,asc,desc,dur,min,max", false, labels)
        assertEquals(6, all.size)
        assertEquals("D- ${Format.elevation(650.0, false)}", all[2])
        assertEquals(Format.duration(5_400.0), all[3])
        assertEquals("Alt min ${Format.elevation(210.0, false)}", all[4])
        assertEquals("Alt max ${Format.elevation(880.0, false)}", all[5])
    }

    @Test fun `sans altitudes, les infos d'altitude sont sautees`() {
        assertEquals(
            listOf(Format.shortDistance(12_345.0, false)),
            drawerTrackInfos(track(hasZ = false), "dist,asc,desc,min,max", false, labels),
        )
    }

    @Test fun `sans horodatage, pas de duree`() {
        assertEquals(emptyList<String>(), drawerTrackInfos(track(hasTime = false), "dur", false, labels))
    }

    @Test fun `aucune info choisie, ligne vide`() {
        assertEquals(emptyList<String>(), drawerTrackInfos(track(), "", false, labels))
    }

    @Test fun `une couche de points n'a pas de statistiques`() {
        assertEquals(emptyList<String>(), drawerTrackInfos(track(hasLine = false), "dist,asc", false, labels))
    }
}
