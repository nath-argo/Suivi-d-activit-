package com.nathargo.suivi.domain.calories

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WalkingCaloriesNetLapTest {

    private val poids = 75.0
    private val bmrHoraire = 1698.75 / 24.0

    @Test
    fun `vitesse mesurée 5 kmh pendant 1 h = MET 4_0`() {
        val net = WalkingCalories.netLap(
            steps = 8000,
            distanceKm = 5.0,
            durationMinutes = 60.0,
            weightKg = poids,
            bmrPerHour = bmrHoraire,
        )
        assertEquals(4.0 * poids - bmrHoraire, net, 1e-9)
    }

    @Test
    fun `vitesse mesurée 4_5 kmh = MET 3_3 cohérent segment continu`() {
        val net = WalkingCalories.netLap(
            steps = 7000,
            distanceKm = 4.5,
            durationMinutes = 60.0,
            weightKg = poids,
            bmrPerHour = bmrHoraire,
        )
        assertEquals(3.3 * poids - bmrHoraire, net, 1e-9)
    }

    @Test
    fun `distance inconnue repli vitesse supposée 4_5 kmh`() {
        val net = WalkingCalories.netLap(
            steps = 7000,
            distanceKm = 0.0,
            durationMinutes = 60.0,
            weightKg = poids,
            bmrPerHour = bmrHoraire,
        )
        assertEquals(3.3 * poids - bmrHoraire, net, 1e-9)
    }

    @Test
    fun `durée nulle donne zéro sans exception`() {
        val net = WalkingCalories.netLap(
            steps = 100,
            distanceKm = 0.1,
            durationMinutes = 0.0,
            weightKg = poids,
            bmrPerHour = bmrHoraire,
        )
        assertEquals(0.0, net, 1e-9)
    }

    @Test
    fun `net jamais négatif pour marche très lente`() {
        val net = WalkingCalories.netLap(
            steps = 50,
            distanceKm = 0.03,
            durationMinutes = 30.0,
            weightKg = poids,
            bmrPerHour = bmrHoraire,
        )
        assertTrue(net >= 0.0)
    }

    @Test
    fun `plafond distance actif sur marche lente - 480 m en 30 min`() {
        val net = WalkingCalories.netLap(
            steps = 600,
            distanceKm = 0.48,
            durationMinutes = 30.0,
            weightKg = 84.4,
            bmrPerHour = 80.0,
        )
        assertEquals(WalkingCalories.distanceCapKcal(0.48, 84.4), net, 1e-9)
    }

    @Test
    fun `lapTotals - brut non plafonné, net plafonné par la distance`() {
        val totals = WalkingCalories.lapTotals(
            steps = 600,
            distanceKm = 0.48,
            durationMinutes = 30.0,
            weightKg = 84.4,
            bmrPerHour = 80.0,
        )
        val hours = 0.5
        val met = MetTable.walking(0.48 / hours)
        assertEquals(met * 84.4 * hours, totals.grossKcal, 1e-9)
        assertEquals(WalkingCalories.distanceCapKcal(0.48, 84.4), totals.netKcal, 1e-9)
    }

    @Test
    fun `plafond jamais actif aux vitesses usuelles - 1_5 km en 20 min`() {
        val net = WalkingCalories.netLap(
            steps = 1500,
            distanceKm = 1.5,
            durationMinutes = 20.0,
            weightKg = poids,
            bmrPerHour = bmrHoraire,
        )
        assertTrue(net < WalkingCalories.distanceCapKcal(1.5, poids))
    }

    @Test
    fun `laps 20 min à 4_5 kmh proche du repère 0_5 kcal par km et kg`() {
        val net = WalkingCalories.netLap(
            steps = 1500,
            distanceKm = 1.5,
            durationMinutes = 20.0,
            weightKg = poids,
            bmrPerHour = bmrHoraire,
        )
        val ratio = net / (1.5 * poids)
        assertTrue(WalkingCalories.matchesReference(ratio))
    }
}
