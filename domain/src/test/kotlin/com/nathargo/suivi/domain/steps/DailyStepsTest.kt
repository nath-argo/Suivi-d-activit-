package com.nathargo.suivi.domain.steps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class DailyStepsTest {

    private val jour = LocalDate.of(2026, 12, 6)

    @Test
    fun `pas du jour = compteur moins reference du jour`() {
        val (pas, base) = DailySteps.today(cumulativeSinceBoot = 15000, baseline = 12000, baselineDate = jour, today = jour)
        assertEquals(3000, pas)
        assertEquals(12000, base)
    }

    @Test
    fun `changement de jour remet la reference au compteur courant`() {
        val hier = jour.minusDays(1)
        val (pas, base) = DailySteps.today(cumulativeSinceBoot = 15000, baseline = 1000, baselineDate = hier, today = jour)
        assertEquals(0, pas)
        assertEquals(15000, base)
    }

    @Test
    fun `premiere lecture sans reference = zero pas reference posee`() {
        val (pas, base) = DailySteps.today(cumulativeSinceBoot = 15000, baseline = 0, baselineDate = null, today = jour)
        assertEquals(0, pas)
        assertEquals(15000, base)
    }

    @Test
    fun `redemarrage du compteur (valeur inferieure) reinitialise sans pas negatifs`() {
        val (pas, base) = DailySteps.today(cumulativeSinceBoot = 500, baseline = 12000, baselineDate = jour, today = jour)
        assertEquals(0, pas)
        assertEquals(500, base)
    }

    @Test
    fun `compteur negatif rejeté`() {
        assertThrows(IllegalArgumentException::class.java) {
            DailySteps.today(-1, 0, jour, jour)
        }
    }
}
