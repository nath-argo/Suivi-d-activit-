package com.nathargo.suivi.domain.history

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StatsAggregationTest {

    private val reference = LocalDate.of(2026, 12, 6)

    private fun stats(date: LocalDate, steps: Int, bmr: Double = 1700.0, net: Double = 200.0) =
        DailyStats(
            date = date,
            steps = steps,
            distanceKm = steps * 0.0007,
            grossKcal = net + 80.0,
            netKcal = net,
            bmrKcal = bmr,
        )

    @Test
    fun `barres quotidiennes sur une semaine, jours manquants a zero`() {
        val week = listOf(
            stats(reference.minusDays(6), 5000),
            stats(reference.minusDays(5), 8000),
            stats(reference, 10000),
        )
        val buckets = StatsAggregation.dailyBuckets(week, StatMetric.STEPS, Period.WEEK, reference)
        assertEquals(7, buckets.size)
        assertEquals(5000.0, buckets[0].value, 1e-9)
        assertEquals(0.0, buckets[4].value, 1e-9)
        assertFalse(buckets[4].hasData)
        assertTrue(buckets[0].hasData)
        assertTrue(buckets[6].hasData)
    }

    @Test
    fun `moyenne ponderee sur les jours de la fenetre`() {
        val week = listOf(
            stats(reference.minusDays(6), 7000),
            stats(reference, 14000),
        )
        val buckets = StatsAggregation.dailyBuckets(week, StatMetric.STEPS, Period.WEEK, reference)
        assertEquals(3000.0, StatsAggregation.averagePerDay(buckets), 1e-9)
        assertEquals(21000.0, StatsAggregation.total(buckets), 1e-9)
    }

    @Test
    fun `vue annee = 12 mois civils de l'annee de l'ancre`() {
        val year = listOf(
            stats(LocalDate.of(2026, 1, 10), 1000),
            stats(LocalDate.of(2026, 1, 20), 2000),
            stats(LocalDate.of(2026, 3, 5), 6000),
        )
        val buckets = StatsAggregation.monthlyBuckets(year, StatMetric.STEPS, reference)
        assertEquals(12, buckets.size)
        assertEquals(3000.0, buckets[0].value, 1e-9)
        assertEquals(0.0, buckets[1].value, 1e-9)
        assertEquals(6000.0, buckets[2].value, 1e-9)
        assertTrue(buckets[0].hasData)
        assertFalse(buckets[1].hasData)
        assertEquals(LocalDate.of(2026, 3, 1), buckets[2].anchorDate)
    }

    @Test
    fun `metriques calories total bmr plus activite nette`() {
        val day = stats(reference, steps = 0, bmr = 1700.0, net = 250.0)
        assertEquals(1950.0, StatMetric.CALORIES_TOTAL.valueOf(day), 1e-9)
        assertEquals(1700.0, StatMetric.CALORIES_BMR.valueOf(day), 1e-9)
        assertEquals(250.0, StatMetric.CALORIES_ACTIVE_NET.valueOf(day), 1e-9)
    }

    @Test
    fun `distance metric en km`() {
        val day = stats(reference, steps = 10000)
        assertEquals(7.0, StatMetric.DISTANCE_KM.valueOf(day), 1e-9)
    }

    @Test
    fun `fenetres de periode bornes incluses, toutes periodes`() {
        Period.entries.forEach { period ->
            val days = StatsAggregation.daysOf(period, reference)
            assertEquals(period.name, period.dayCount(reference), days.size)
            assertEquals(period.name, period.range(reference).start, days.first())
            assertEquals(period.name, period.range(reference).endInclusive, days.last())
        }
    }

    @Test
    fun `periode jour, une seule barre avec donnee`() {
        val buckets = StatsAggregation.dailyBuckets(
            listOf(stats(reference, 4200)),
            StatMetric.STEPS,
            Period.DAY,
            reference,
        )
        assertEquals(1, buckets.size)
        assertTrue(buckets[0].hasData)
        assertEquals(4200.0, buckets[0].value, 1e-9)
    }

    @Test
    fun `stats vides, toutes les barres a zero et sans donnee`() {
        Period.entries.forEach { period ->
            if (period == Period.YEAR) return@forEach
            val buckets = StatsAggregation.dailyBuckets(emptyList(), StatMetric.STEPS, period, reference)
            assertEquals(period.name, period.dayCount(reference), buckets.size)
            assertTrue(buckets.all { !it.hasData && it.value == 0.0 })
            assertEquals(0.0, StatsAggregation.total(buckets), 1e-9)
            assertEquals(0.0, StatsAggregation.averagePerDay(buckets), 1e-9)
        }
    }

    @Test
    fun `chaque metrique produit une valeur exploitable pour le graphique`() {
        val day = stats(reference, steps = 10000, bmr = 1600.0, net = 300.0)
        StatMetric.entries.forEach { metric ->
            val buckets = StatsAggregation.dailyBuckets(listOf(day), metric, Period.DAY, reference)
            assertTrue(metric.name, buckets[0].value > 0.0)
        }
    }
}
