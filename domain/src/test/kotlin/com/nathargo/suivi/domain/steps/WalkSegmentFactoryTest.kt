package com.nathargo.suivi.domain.steps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class WalkSegmentFactoryTest {

    private val stride = 0.7

    @Test
    fun `quinzaine de minutes = 3 segments de 5 min`() {
        val samples = listOf(
            StepSample(0.0, 1000),
            StepSample(5.0, 1100),
            StepSample(10.0, 1200),
            StepSample(15.0, 1300),
        )
        val segments = WalkSegmentFactory.fromSamples(samples, stride)
        assertEquals(3, segments.size)
        for (segment in segments) {
            assertEquals(5.0, segment.durationMinutes, 1e-9)
            assertEquals(100 * 0.7 / 1000.0, segment.distanceKm, 1e-9)
        }
    }

    @Test
    fun `vitesse de segment = distance divisee par duree`() {
        val samples = listOf(
            StepSample(0.0, 0),
            StepSample(5.0, 100),
        )
        val segment = WalkSegmentFactory.fromSamples(samples, stride).single()
        val expectedSpeed = (100 * 0.7 / 1000.0) / (5.0 / 60.0)
        assertEquals(expectedSpeed, segment.averageSpeedKmh, 1e-9)
    }

    @Test
    fun `dernier segment incomplet utilise sa duree reelle`() {
        val samples = listOf(
            StepSample(0.0, 0),
            StepSample(5.0, 100),
            StepSample(8.0, 140),
        )
        val segments = WalkSegmentFactory.fromSamples(samples, stride)
        assertEquals(2, segments.size)
        assertEquals(3.0, segments[1].durationMinutes, 1e-9)
        assertEquals(40 * 0.7 / 1000.0, segments[1].distanceKm, 1e-9)
    }

    @Test
    fun `echantillons non tries remis en ordre`() {
        val samples = listOf(
            StepSample(10.0, 200),
            StepSample(0.0, 0),
            StepSample(5.0, 100),
        )
        val segments = WalkSegmentFactory.fromSamples(samples, stride)
        assertEquals(2, segments.size)
    }

    @Test
    fun `entrees invalides rejetees`() {
        assertThrows(IllegalArgumentException::class.java) {
            WalkSegmentFactory.fromSamples(emptyList(), stride)
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalkSegmentFactory.fromSamples(listOf(StepSample(0.0, 0)), 0.0)
        }
    }
}
