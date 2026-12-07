package com.nathargo.suivi.domain.history

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests de la répartition temporelle des enregistrements longs (bug calories). */
class TimelineDistributedTest {

    private val zone = ZoneId.of("Europe/Paris")
    private val day = LocalDate.of(2026, 12, 7)
    private val dayStart = day.atStartOfDay(zone).toInstant().toEpochMilli()

    private fun hourMs(h: Int) = dayStart + h * 3_600_000L

    @Test
    fun `un enregistrement long de 4 h est réparti sur les créneaux couverts`() {
        val slots = Timeline.timeBucketsDistributed(
            records = listOf(TimedValue(hourMs(0), hourMs(4), 400.0)),
            day = day,
            zone = zone,
            slotMinutes = 30,
        )
        // 8 créneaux de 30 min couverts, 50 kcal chacun, rien ailleurs.
        assertEquals(50.0, slots[0].value, 0.001)
        assertEquals(50.0, slots[7].value, 0.001)
        assertEquals(0.0, slots[8].value, 0.001)
        assertEquals(8, slots.count { it.hasData })
        assertEquals(400.0, slots.sumOf { it.value }, 0.001)
    }

    @Test
    fun `un enregistrement long à cheval sur la mi-journée est réparti partiellement`() {
        val slots = Timeline.timeBucketsDistributed(
            records = listOf(TimedValue(hourMs(5), hourMs(7), 120.0)),
            day = day,
            zone = zone,
            slotMinutes = 30,
        )
        // 4 créneaux (10:00 → 12:00 → slots 10..13) de 30 kcal chacun.
        assertEquals(30.0, slots[10].value, 0.001)
        assertEquals(30.0, slots[13].value, 0.001)
        assertEquals(4, slots.count { it.hasData })
        assertEquals(120.0, slots.sumOf { it.value }, 0.001)
    }

    @Test
    fun `un enregistrement débordant du jour n'est compté que sur sa part du jour`() {
        // De 23 h à 1 h du lendemain : seule la part 23 h → 24 h compte.
        val nextDay = dayStart + 24 * 3_600_000L
        val slots = Timeline.timeBucketsDistributed(
            records = listOf(TimedValue(hourMs(23), nextDay + 3_600_000L, 120.0)),
            day = day,
            zone = zone,
            slotMinutes = 30,
        )
        // 2 créneaux (23:00, 23:30) : 60 kcal/h × 30 min = 30 kcal chacun,
        // soit 60 kcal sur le jour (la moitié 0 h → 1 h appartient au lendemain).
        assertEquals(2, slots.count { it.hasData })
        assertEquals(30.0, slots[46].value, 0.001)
        assertEquals(30.0, slots[47].value, 0.001)
        assertEquals(60.0, slots.sumOf { it.value }, 0.001)
        assertEquals(0.0, slots[0].value, 0.001)
    }

    @Test
    fun `les enregistrements courts gardent le comportement du créneau de début`() {
        val slots = Timeline.timeBucketsDistributed(
            records = listOf(TimedValue(hourMs(2), hourMs(2) + 60_000L, 300.0)),
            day = day,
            zone = zone,
            slotMinutes = 30,
        )
        assertEquals(300.0, slots[4].value, 0.001)
        assertEquals(1, slots.count { it.hasData })
    }

    @Test
    fun `plusieurs enregistrements longs qui se recouvrent s'additionnent par créneau`() {
        val slots = Timeline.timeBucketsDistributed(
            records = listOf(
                TimedValue(hourMs(0), hourMs(2), 100.0),
                TimedValue(hourMs(1), hourMs(3), 100.0),
            ),
            day = day,
            zone = zone,
            slotMinutes = 60,
        )
        // Slot 0 : 50 ; slot 1 : 50 + 50 = 100 ; slot 2 : 50.
        assertEquals(50.0, slots[0].value, 0.001)
        assertEquals(100.0, slots[1].value, 0.001)
        assertEquals(50.0, slots[2].value, 0.001)
        assertEquals(200.0, slots.sumOf { it.value }, 0.001)
    }
}
