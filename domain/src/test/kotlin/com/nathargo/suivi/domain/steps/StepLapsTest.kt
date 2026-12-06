package com.nathargo.suivi.domain.steps

import com.nathargo.suivi.domain.history.TimedValue
import org.junit.Assert.assertEquals
import org.junit.Test

class StepLapsTest {

    @Test
    fun `enregistrements proches fusionnes en un seul lap`() {
        val laps = StepLaps.usefulLaps(
            listOf(
                TimedValue(0, 5 * 60_000L, 300.0),
                TimedValue(9 * 60_000L, 15 * 60_000L, 700.0),
            ),
        )
        assertEquals(1, laps.size)
        assertEquals(15 * 60_000L, laps[0].endMillis)
        assertEquals(1000, laps[0].steps)
    }

    @Test
    fun `trou long separe deux laps`() {
        val laps = StepLaps.usefulLaps(
            listOf(
                TimedValue(0, 5 * 60_000L, 300.0),
                TimedValue(40 * 60_000L, 45 * 60_000L, 500.0),
            ),
        )
        assertEquals(2, laps.size)
        assertEquals(300, laps[0].steps)
        assertEquals(500, laps[1].steps)
    }

    @Test
    fun `enregistrements a zero ignores et desordre trie`() {
        val laps = StepLaps.usefulLaps(
            listOf(
                TimedValue(20 * 60_000L, 25 * 60_000L, 100.0),
                TimedValue(0, 4 * 60_000L, 0.0),
            ),
        )
        assertEquals(1, laps.size)
        assertEquals(100, laps[0].steps)
        assertEquals(20 * 60_000L, laps[0].startMillis)
    }

    @Test
    fun `origine du premier enregistrement conservee`() {
        val laps = StepLaps.usefulLaps(
            listOf(
                TimedValue(0, 60_000L, 50.0, origin = "com.google.android.apps.fitness"),
                TimedValue(2 * 60_000L, 3 * 60_000L, 60.0, origin = "com.other.app"),
            ),
        )
        assertEquals(1, laps.size)
        assertEquals("com.google.android.apps.fitness", laps[0].origin)
    }
}
