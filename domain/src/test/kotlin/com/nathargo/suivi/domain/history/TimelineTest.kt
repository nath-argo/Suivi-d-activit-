package com.nathargo.suivi.domain.history

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class TimelineTest {

    private val zone = ZoneId.of("Europe/Paris")
    private val day = LocalDate.of(2026, 12, 6)

    private fun millis(hour: Int, minute: Int = 0): Long =
        day.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `valeurs rangees dans l'heure de debut`() {
        val buckets = Timeline.hourlyBuckets(
            records = listOf(
                TimedValue(millis(8, 10), millis(8, 40), 500.0),
                TimedValue(millis(8, 45), millis(9, 5), 300.0),
                TimedValue(millis(18, 0), millis(18, 30), 1200.0),
            ),
            day = day,
            zone = zone,
        )
        assertEquals(24, buckets.size)
        assertEquals(800.0, buckets[8].value, 1e-9)
        assertEquals(0.0, buckets[9].value, 1e-9)
        assertEquals(1200.0, buckets[18].value, 1e-9)
        assertEquals(0.0, buckets[7].value, 1e-9)
        assertTrue(buckets[8].hasData)
        assertFalse(buckets[9].hasData)
    }

    @Test
    fun `heures sans donnee marquees sans donnee`() {
        val buckets = Timeline.hourlyBuckets(emptyList(), day, zone)
        assertEquals(24, buckets.size)
        assertTrue(buckets.all { !it.hasData && it.value == 0.0 })
    }

    @Test
    fun `creneaux de demi-heure`() {
        val buckets = Timeline.timeBuckets(
            records = listOf(
                TimedValue(millis(8, 10), millis(8, 40), 500.0),
                TimedValue(millis(8, 45), millis(9, 5), 300.0),
            ),
            day = day,
            zone = zone,
            slotMinutes = 30,
        )
        assertEquals(48, buckets.size)
        assertEquals(500.0, buckets[16].value, 1e-9)
        assertTrue(buckets[16].hasData)
        assertEquals("8h", buckets[16].label)
        assertEquals(300.0, buckets[17].value, 1e-9)
        assertEquals("8h30", buckets[17].label)
        assertEquals(0.0, buckets[15].value, 1e-9)
    }

    @Test
    fun `enregistrement hors journee ignore sans crash`() {
        val otherDay = day.plusDays(3).atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val buckets = Timeline.hourlyBuckets(
            records = listOf(TimedValue(otherDay, otherDay + 600_000, 42.0)),
            day = day,
            zone = zone,
        )
        assertTrue(buckets.all { it.value == 0.0 })
    }
}
