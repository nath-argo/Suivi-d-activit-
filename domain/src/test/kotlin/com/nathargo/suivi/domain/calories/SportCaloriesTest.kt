package com.nathargo.suivi.domain.calories

import com.nathargo.suivi.domain.activity.ActivityType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SportCaloriesTest {

    @Test
    fun `MET course - environ 10 MET à 10 km par heure, borné`() {
        assertEquals(10.2, SportCalories.met(ActivityType.RUNNING, 10.0), 0.01)
        assertEquals(3.0, SportCalories.met(ActivityType.RUNNING, 0.0), 0.01)
        assertTrue(SportCalories.met(ActivityType.RUNNING, 30.0) <= 23.0)
    }

    @Test
    fun `MET vélo - paliers compendium`() {
        assertEquals(5.8, SportCalories.met(ActivityType.BIKING, 15.0), 0.001)
        assertEquals(6.8, SportCalories.met(ActivityType.BIKING, 17.0), 0.001)
        assertEquals(8.0, SportCalories.met(ActivityType.BIKING, 20.0), 0.001)
        assertEquals(10.0, SportCalories.met(ActivityType.BIKING, 24.0), 0.001)
        assertEquals(12.0, SportCalories.met(ActivityType.BIKING, 30.0), 0.001)
    }

    @Test
    fun `MET types fixes`() {
        assertEquals(7.0, SportCalories.met(ActivityType.SWIMMING, 0.0), 0.001)
        assertEquals(6.0, SportCalories.met(ActivityType.HIKING, 0.0), 0.001)
        assertEquals(4.5, SportCalories.met(ActivityType.STRENGTH_TRAINING, 0.0), 0.001)
        assertEquals(5.0, SportCalories.met(ActivityType.OTHER_SPORT, 0.0), 0.001)
    }

    @Test
    fun `brut = MET x poids x durée, net = brut - BMR x durée jamais négatif`() {
        assertEquals(675.0, SportCalories.grossKcal(9.0, 75.0, 60), 0.001)
        assertEquals(605.0, SportCalories.netKcal(675.0, 70.0, 60), 0.001)
        assertEquals(0.0, SportCalories.netKcal(10.0, 300.0, 60), 0.001)
    }

    @Test
    fun `D5 - source conservée dans la tolérance ±20 %, recalculée sinon`() {
        assertEquals(105.0, SportCalories.adoptSourceOrRecalculated(105.0, 100.0), 0.001)
        assertEquals(120.0, SportCalories.adoptSourceOrRecalculated(120.0, 100.0), 0.001)
        assertEquals(100.0, SportCalories.adoptSourceOrRecalculated(200.0, 100.0), 0.001)
        assertEquals(100.0, SportCalories.adoptSourceOrRecalculated(0.0, 100.0), 0.001)
        assertEquals(50.0, SportCalories.adoptSourceOrRecalculated(50.0, 0.0), 0.001)
    }
}
