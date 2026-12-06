package com.nathargo.suivi.domain.calories

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ContinuousWalkTest {

    private val bmrHoraire = 1698.75 / 24.0

    @Test
    fun `10 000 pas a 175 cm = 7 km, MET 3_3 suppose`() {
        val estimate = ContinuousWalk.estimate(10_000, 0.72275, 75.0, bmrHoraire)
        assertEquals(7.2275, estimate.distanceKm, 1e-9)
        assertEquals(7.2275 / 4.5 * 60.0, estimate.durationMinutes, 1e-9)
        assertEquals(3.3 * 75.0 * (7.2275 / 4.5), estimate.grossKcal, 1e-9)
        assertEquals(3.3 * 75.0 * (7.2275 / 4.5) - bmrHoraire * (7.2275 / 4.5), estimate.netKcal, 1e-9)
    }

    @Test
    fun `net proportionnel et positif pour quelques pas`() {
        val estimate = ContinuousWalk.estimate(20, 0.72275, 75.0, bmrHoraire)
        val hours = 20 * 0.72275 / 1000.0 / 4.5
        assertEquals(0.567, estimate.netKcal, 0.01)
        assertEquals((3.3 * 75.0 - bmrHoraire) * hours, estimate.netKcal, 1e-9)
    }

    @Test
    fun `zero pas = estimation nulle`() {
        val estimate = ContinuousWalk.estimate(0, 0.72275, 75.0, bmrHoraire)
        assertEquals(0.0, estimate.distanceKm, 1e-9)
        assertEquals(0.0, estimate.grossKcal, 1e-9)
        assertEquals(0.0, estimate.netKcal, 1e-9)
    }

    @Test
    fun `entrees invalides rejetees`() {
        assertThrows(IllegalArgumentException::class.java) {
            ContinuousWalk.estimate(-1, 0.7, 75.0, bmrHoraire)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ContinuousWalk.estimate(100, 0.0, 75.0, bmrHoraire)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ContinuousWalk.estimate(100, 0.7, 0.0, bmrHoraire)
        }
    }
}
