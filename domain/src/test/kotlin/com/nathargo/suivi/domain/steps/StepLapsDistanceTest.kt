package com.nathargo.suivi.domain.steps

import com.nathargo.suivi.domain.history.TimedValue
import org.junit.Assert.assertEquals
import org.junit.Test

class StepLapsDistanceTest {

    @Test
    fun `distance mesurée sommee pour un lap unique`() {
        val laps = StepLaps.usefulLaps(
            stepSpans = listOf(TimedValue(0, 10 * 60_000L, 800.0)),
            distanceSpans = listOf(TimedValue(60_000L, 9 * 60_000L, 0.6)),
        )
        assertEquals(1, laps.size)
        assertEquals(0.6, laps[0].distanceKm, 1e-9)
    }

    @Test
    fun `plusieurs enregistrements de distance chevauchants additionnés`() {
        val laps = StepLaps.usefulLaps(
            stepSpans = listOf(
                TimedValue(0, 5 * 60_000L, 300.0),
                TimedValue(9 * 60_000L, 15 * 60_000L, 700.0),
            ),
            distanceSpans = listOf(
                TimedValue(0, 4 * 60_000L, 0.3),
                TimedValue(10 * 60_000L, 14 * 60_000L, 0.5),
            ),
        )
        assertEquals(1, laps.size)
        assertEquals(0.8, laps[0].distanceKm, 1e-9)
    }

    @Test
    fun `distance hors lap ignorée`() {
        val laps = StepLaps.usefulLaps(
            stepSpans = listOf(TimedValue(0, 5 * 60_000L, 300.0)),
            distanceSpans = listOf(TimedValue(60 * 60_000L, 70 * 60_000L, 2.0)),
        )
        assertEquals(0.0, laps[0].distanceKm, 1e-9)
    }

    @Test
    fun `chevauchement partiel compte la valeur entière du span`() {
        val laps = StepLaps.usefulLaps(
            stepSpans = listOf(TimedValue(0, 10 * 60_000L, 800.0)),
            distanceSpans = listOf(TimedValue(9 * 60_000L, 20 * 60_000L, 1.0)),
        )
        assertEquals(1.0, laps[0].distanceKm, 1e-9)
    }

    @Test
    fun `sans distance fournie le lap garde zero par défaut`() {
        val laps = StepLaps.usefulLaps(listOf(TimedValue(0, 60_000L, 100.0)))
        assertEquals(0.0, laps[0].distanceKm, 1e-9)
    }
}
