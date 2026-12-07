package com.nathargo.suivi.domain.steps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class StepMetricsTest {

    @Test
    fun `foulee heuristique 0_413 fois taille`() {
        assertEquals(175.0 / 100.0 * 0.413, StepMetrics.strideMeters(175.0), 1e-9)
        assertEquals(0.72275, StepMetrics.strideMeters(175.0), 1e-9)
    }

    @Test
    fun `10 000 pas a 175 cm = 7_2275 km`() {
        assertEquals(7.2275, StepMetrics.distanceKm(10_000, 175.0), 1e-9)
    }

    @Test
    fun `zero pas = zero km`() {
        assertEquals(0.0, StepMetrics.distanceKm(0, 175.0), 1e-9)
    }

    @Test
    fun `entrees invalides rejetees`() {
        assertThrows(IllegalArgumentException::class.java) { StepMetrics.strideMeters(0.0) }
        assertThrows(IllegalArgumentException::class.java) { StepMetrics.distanceKm(-1, 175.0) }
    }
}
