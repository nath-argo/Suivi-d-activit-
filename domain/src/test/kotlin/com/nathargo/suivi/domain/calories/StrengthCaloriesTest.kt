package com.nathargo.suivi.domain.calories

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class StrengthCaloriesTest {

    @Test
    fun `30 min a 75 kg avec MET par defaut = 138_75 kcal brutes`() {
        assertEquals(138.75, StrengthCalories.gross(75.0, 30.0), 1e-9)
    }

    @Test
    fun `MET ajustable dans la plage 3_5 a 6_0`() {
        assertEquals(3.5 * 75.0 * 0.5, StrengthCalories.gross(75.0, 30.0, met = 3.5), 1e-9)
        assertEquals(6.0 * 75.0 * 0.5, StrengthCalories.gross(75.0, 30.0, met = 6.0), 1e-9)
    }

    @Test
    fun `MET hors plage rejeté`() {
        assertThrows(IllegalArgumentException::class.java) {
            StrengthCalories.gross(75.0, 30.0, met = 3.4)
        }
        assertThrows(IllegalArgumentException::class.java) {
            StrengthCalories.gross(75.0, 30.0, met = 6.1)
        }
    }

    @Test
    fun `entrees invalides rejetees`() {
        assertThrows(IllegalArgumentException::class.java) { StrengthCalories.gross(0.0, 30.0) }
        assertThrows(IllegalArgumentException::class.java) { StrengthCalories.gross(75.0, 0.0) }
    }
}
