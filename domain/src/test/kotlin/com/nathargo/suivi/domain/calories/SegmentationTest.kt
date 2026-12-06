package com.nathargo.suivi.domain.calories

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SegmentationTest {

    @Test
    fun `bornes temporelles 25 minutes = 5 segments de 5 min`() {
        assertEquals(listOf(5.0, 10.0, 15.0, 20.0, 25.0), Segmentation.timeBoundaries(25.0))
    }

    @Test
    fun `derniere borne = fin de sortie meme si segment incomplet`() {
        assertEquals(listOf(5.0, 10.0, 12.5), Segmentation.timeBoundaries(12.5))
    }

    @Test
    fun `bornes distance 500 m avec reliquat final`() {
        val bounds = Segmentation.distanceBoundaries(2.3, Segmentation.Mode.DISTANCE_500M)
        assertEquals(listOf(0.5, 1.0, 1.5, 2.0, 2.3), bounds)
    }

    @Test
    fun `bornes distance 250 m`() {
        val bounds = Segmentation.distanceBoundaries(1.0, Segmentation.Mode.DISTANCE_250M)
        assertEquals(listOf(0.25, 0.5, 0.75, 1.0), bounds)
    }

    @Test
    fun `choix du mode selon fiabilite et variabilite`() {
        assertEquals(Segmentation.Mode.TIME_5MIN, Segmentation.chooseMode(gpsReliable = false, speedStdDevPercent = 5.0))
        assertEquals(Segmentation.Mode.DISTANCE_500M, Segmentation.chooseMode(gpsReliable = true, speedStdDevPercent = 10.0))
        assertEquals(Segmentation.Mode.DISTANCE_250M, Segmentation.chooseMode(gpsReliable = true, speedStdDevPercent = 30.1))
        assertEquals(Segmentation.Mode.DISTANCE_250M, Segmentation.chooseMode(gpsReliable = false, speedStdDevPercent = 45.0))
    }

    @Test
    fun `entrees invalides rejetees`() {
        assertThrows(IllegalArgumentException::class.java) { Segmentation.timeBoundaries(0.0) }
        assertThrows(IllegalArgumentException::class.java) { Segmentation.distanceBoundaries(-1.0, Segmentation.Mode.DISTANCE_500M) }
        assertThrows(IllegalArgumentException::class.java) { Segmentation.distanceBoundaries(1.0, Segmentation.Mode.TIME_5MIN) }
    }
}
