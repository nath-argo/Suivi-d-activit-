package com.nathargo.suivi.domain.results

import com.nathargo.suivi.domain.activity.ActivityType
import com.nathargo.suivi.domain.history.StatMetric
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ConsolidationTest {

    private val date = LocalDate.of(2026, 12, 6)

    private fun day(
        steps: Int = 0,
        distanceKm: Double = 0.0,
        net: Double = 0.0,
        gross: Double = 0.0,
        bmr: Double = 0.0,
        provenance: String = "Health Connect",
    ) = Consolidation.ImportedDay(date, steps, distanceKm, net, gross, bmr, provenance)

    private fun session(
        type: ActivityType,
        steps: Int = 0,
        distanceKm: Double = 0.0,
        activeKcal: Double = 0.0,
        totalKcal: Double = 0.0,
        origin: String = "com.decathlon.app",
    ) = Consolidation.SessionInfo(
        startMillis = 0L,
        endMillis = 45 * 60_000L,
        type = type,
        steps = steps,
        distanceKm = distanceKm,
        activeKcal = activeKcal,
        totalKcal = totalKcal,
        origin = origin,
    )

    @Test
    fun `C1 - l'agregat journalier prime sur les sessions`() {
        val result = Consolidation.consolidate(
            day = day(steps = 10000, distanceKm = 7.0, net = 300.0, gross = 380.0, bmr = 1700.0),
            sessions = listOf(session(ActivityType.RUNNING, steps = 5000, distanceKm = 6.0, activeKcal = 500.0)),
        )
        assertEquals(10000, result.steps)
        assertEquals(7.0, result.distanceKm, 1e-9)
        assertEquals(300.0, result.netKcal, 1e-9)
        assertEquals(1700.0, result.bmrKcal, 1e-9)
    }

    @Test
    fun `C2 - les pas des sessions sportives sortent de la marche, ceux des sessions de marche restent`() {
        val result = Consolidation.consolidate(
            day = day(steps = 10000),
            sessions = listOf(
                session(ActivityType.RUNNING, steps = 5000),
                session(ActivityType.WALKING, steps = 1000),
                session(ActivityType.HIKING, steps = 500),
            ),
        )
        assertEquals(10000, result.steps)
        assertEquals(4500, result.walkingSteps)
        assertEquals(2, result.sportSessions)
    }

    @Test
    fun `jour sans agregat - somme des sessions`() {
        val result = Consolidation.consolidate(
            day = null,
            sessions = listOf(
                session(ActivityType.STRENGTH_TRAINING, activeKcal = 150.0, totalKcal = 320.0),
                session(ActivityType.RUNNING, activeKcal = 500.0, totalKcal = 670.0),
            ),
        )
        assertEquals(650.0, result.netKcal, 1e-9)
        assertEquals(990.0, result.grossKcal, 1e-9)
        assertEquals(2, result.sportSessions)
        assertEquals(650.0, result.sportKcal, 1e-9)
        assertEquals(90, result.sportMinutes)
        assertTrue(result.hasData)
    }

    @Test
    fun `C4 - provenances conservees`() {
        val result = Consolidation.consolidate(
            day = day(provenance = "Téléphone"),
            sessions = listOf(session(ActivityType.BIKING, origin = "com.decathlon.app")),
        )
        assertEquals(setOf("Téléphone", "com.decathlon.app"), result.provenances)
    }

    @Test
    fun `C5 - journee sans source = pas de donnee, pas un zero`() {
        val result = Consolidation.consolidate(day = null, sessions = emptyList())
        assertFalse(result.hasData)
        assertEquals(0, result.steps)
        assertEquals("Pas de donnée", result.provenanceLabel)
    }

    @Test
    fun `lecture par metrique`() {
        val result = Consolidation.consolidate(
            day = day(steps = 8000, distanceKm = 5.6, net = 250.0, gross = 330.0, bmr = 1600.0),
            sessions = emptyList(),
        )
        assertEquals(8000.0, StatMetric.STEPS.valueOf(result), 1e-9)
        assertEquals(5.6, StatMetric.DISTANCE_KM.valueOf(result), 1e-9)
        assertEquals(1850.0, StatMetric.CALORIES_TOTAL.valueOf(result), 1e-9)
        assertEquals(1600.0, StatMetric.CALORIES_BMR.valueOf(result), 1e-9)
        assertEquals(250.0, StatMetric.CALORIES_ACTIVE_NET.valueOf(result), 1e-9)
        assertEquals(330.0, StatMetric.CALORIES_ACTIVE_GROSS.valueOf(result), 1e-9)
    }

    @Test
    fun `C6 - bmr prorate par demi-heure sur le jour en cours`() {
        val result = Consolidation.consolidate(
            day(bmr = 2000.0, net = 150.0, steps = 4000),
            emptyList(),
        )
        val prorated = Consolidation.prorateBmrToDayProgress(result, minuteOfDay = 12 * 60)
        assertEquals(1000.0, prorated.bmrKcal, 1e-9)
        assertEquals(result.netKcal, prorated.netKcal, 1e-9)
        assertEquals(result.steps, prorated.steps)
    }

    @Test
    fun `R5 - marche journalière recalculée depuis la distance, valeur importée ignorée`() {
        val poids = 84.4
        val bmrHoraire = 1698.75 / 24.0
        val result = Consolidation.consolidate(
            day = day(steps = 27000, distanceKm = 21.0, net = 192.0, bmr = 1698.75),
            sessions = emptyList(),
            weightKg = poids,
            bmrPerHour = bmrHoraire,
        )
        assertEquals(
            com.nathargo.suivi.domain.calories.WalkingCalories.dayWalk(21.0, poids, bmrHoraire).netKcal,
            result.netKcal,
            1e-9,
        )
        assertTrue("21 km doivent donner ~970 kcal nettes, pas 192", result.netKcal > 800.0)
    }

    @Test
    fun `R5 - la distance d'une session sportive sort de la marche recalculée`() {
        val poids = 84.4
        val bmrHoraire = 1698.75 / 24.0
        val result = Consolidation.consolidate(
            day = day(steps = 27000, distanceKm = 21.0, net = 192.0, bmr = 1698.75),
            sessions = listOf(session(ActivityType.RUNNING, steps = 5000, distanceKm = 6.0)),
            weightKg = poids,
            bmrPerHour = bmrHoraire,
        )
        assertEquals(
            com.nathargo.suivi.domain.calories.WalkingCalories.dayWalk(15.0, poids, bmrHoraire).netKcal,
            result.netKcal - result.sportKcal,
            1e-9,
        )
    }

    @Test
    fun `R5 - sans poids, repli sur la valeur importée`() {
        val result = Consolidation.consolidate(
            day = day(steps = 27000, distanceKm = 21.0, net = 192.0, bmr = 1698.75),
            sessions = emptyList(),
            weightKg = null,
            bmrPerHour = 0.0,
        )
        assertEquals(192.0, result.netKcal, 1e-9)
    }

    @Test
    fun `R5 - pas sans distance mesurée, distance dérivée de la foulée`() {
        val poids = 84.4
        val bmrHoraire = 1698.75 / 24.0
        val result = Consolidation.consolidate(
            day = day(steps = 10000, distanceKm = 0.0, net = 0.0, bmr = 1698.75),
            sessions = emptyList(),
            weightKg = poids,
            bmrPerHour = bmrHoraire,
            heightCm = 191.0,
        )
        val distanceEstimee = com.nathargo.suivi.domain.steps.StepMetrics.distanceKm(10000, 191.0)
        assertEquals(
            com.nathargo.suivi.domain.calories.WalkingCalories.dayWalk(distanceEstimee, poids, bmrHoraire).netKcal,
            result.netKcal,
            1e-9,
        )
    }
}
