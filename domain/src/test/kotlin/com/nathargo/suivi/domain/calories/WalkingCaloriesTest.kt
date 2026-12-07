package com.nathargo.suivi.domain.calories

import com.nathargo.suivi.domain.model.WalkSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WalkingCaloriesTest {

    private val bmrHoraire = 1698.75 / 24.0
    private val poids = 75.0

    @Test
    fun `brut segment 4_5 kmh pendant 1 h a 75 kg = MET 3_3`() {
        val segment = WalkSegment(60.0, 4.5, averageSpeedKmh = 4.5)
        assertEquals(3.3 * 75.0, WalkingCalories.grossSegment(segment, poids), 1e-9)
        assertEquals(247.5, WalkingCalories.grossSegment(segment, poids), 1e-9)
    }

    @Test
    fun `brut segment 5 kmh exact = MET 4_0 borne demi-ouverte`() {
        val segment = WalkSegment(60.0, 5.0, averageSpeedKmh = 5.0)
        assertEquals(300.0, WalkingCalories.grossSegment(segment, poids), 1e-9)
    }

    @Test
    fun `net segment = brut moins bmr horaire fois duree`() {
        val segment = WalkSegment(60.0, 4.5, averageSpeedKmh = 4.5)
        val net = WalkingCalories.netSegment(segment, poids, bmrHoraire)
        assertEquals(247.5 - bmrHoraire, net, 1e-9)
    }

    @Test
    fun `net jamais negatif pour marche tres lente courte`() {
        val segment = WalkSegment(5.0, 0.05, averageSpeedKmh = 0.6)
        val net = WalkingCalories.netSegment(segment, poids, bmrHoraire)
        assertTrue(net >= 0.0)
    }

    @Test
    fun `somme des segments = total de la sortie`() {
        val segments = listOf(
            WalkSegment(10.0, 0.7, 4.2),
            WalkSegment(10.0, 0.9, 5.4),
            WalkSegment(10.0, 0.6, 3.6),
        )
        val totals = WalkingCalories.totals(segments, poids, bmrHoraire)

        var brutAttendu = 0.0
        var netAttendu = 0.0
        for (s in segments) {
            brutAttendu += WalkingCalories.grossSegment(s, poids)
            netAttendu += WalkingCalories.netSegment(s, poids, bmrHoraire)
        }
        assertEquals(brutAttendu, totals.grossKcal, 1e-9)
        assertEquals(netAttendu, totals.netKcal, 1e-9)
    }

    @Test
    fun `repere CDC 0_5 kcal par km et kg respecte a 4_5 kmh coeur de tranche MET 3_3`() {
        val segment = WalkSegment(60.0, 4.5, 4.5)
        val totals = WalkingCalories.totals(listOf(segment), poids, bmrHoraire)
        val ratio = WalkingCalories.netKcalPerKmPerKg(totals, distanceKm = 4.5, weightKg = poids)
        assertTrue(WalkingCalories.matchesReference(ratio))
        assertEquals(0.52, ratio, 0.01)
    }

    @Test
    fun `ratio eloigne du repere detecte hors tolerance`() {
        val segment = WalkSegment(60.0, 5.0, 6.2)
        val totals = WalkingCalories.totals(listOf(segment), poids, bmrHoraire)
        val ratio = WalkingCalories.netKcalPerKmPerKg(totals, distanceKm = 6.2, weightKg = poids)
        assertFalse(WalkingCalories.matchesReference(ratio))
    }

    @Test
    fun `liste vide rejetee`() {
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            WalkingCalories.totals(emptyList(), poids, bmrHoraire)
        }
    }
}
