package com.nathargo.suivi.domain.activity

import com.nathargo.suivi.domain.history.TimedValue
import org.junit.Assert.assertEquals
import org.junit.Test

class TerrainTest {

    @Test
    fun `le dénivelé positif somme les tranches utiles et ignore le bruit`() {
        val slices = listOf(
            TimedValue(0, 1, 12.0),
            TimedValue(1, 2, 0.3),
            TimedValue(2, 3, -4.0),
            TimedValue(3, 4, 25.0),
        )
        assertEquals(37.0, Terrain.elevationGainMeters(slices), 0.001)
    }

    @Test
    fun `les tranches utiles sont filtrées et triées par heure`() {
        val slices = listOf(
            TimedValue(100, 2, 12.0),
            TimedValue(50, 1, 0.3),
            TimedValue(200, 3, 25.0),
        )
        val useful = Terrain.usefulSlices(slices)
        assertEquals(listOf(100L, 200L), useful.map { it.startMillis })
    }

    @Test
    fun `vitesse max et moyenne d'une série d'échantillons`() {
        val series = listOf(
            TimedValue(0, 0, 8.0),
            TimedValue(1, 1, 12.5),
            TimedValue(2, 2, 9.0),
        )
        assertEquals(12.5, Terrain.maxSpeedKmh(series), 0.001)
        assertEquals(9.833, Terrain.avgSpeedKmh(series), 0.01)
        assertEquals(0.0, Terrain.maxSpeedKmh(emptyList()), 0.001)
    }
}
