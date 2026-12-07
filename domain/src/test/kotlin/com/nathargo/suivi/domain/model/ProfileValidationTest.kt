package com.nathargo.suivi.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ProfileValidationTest {

    @Test
    fun `composition optionnelle acceptee dans les plages`() {
        val profil = Profile(
            weightKg = 80.0,
            heightCm = 180.0,
            ageYears = 40,
            sex = Sex.MALE,
            bodyFatPercent = 20.0,
            musclePercent = 45.0,
            boneMassKg = 3.2,
            waterPercent = 55.0,
        )
        assertEquals(64.0, profil.leanBodyMassKg!!, 1e-9)
    }

    @Test
    fun `masse musculaire hors plage rejetee`() {
        assertThrows(IllegalArgumentException::class.java) {
            Profile(80.0, 180.0, 40, Sex.MALE, musclePercent = 5.0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            Profile(80.0, 180.0, 40, Sex.MALE, musclePercent = 80.0)
        }
    }

    @Test
    fun `masse osseuse hors plage rejetee`() {
        assertThrows(IllegalArgumentException::class.java) {
            Profile(80.0, 180.0, 40, Sex.MALE, boneMassKg = 0.5)
        }
        assertThrows(IllegalArgumentException::class.java) {
            Profile(80.0, 180.0, 40, Sex.MALE, boneMassKg = 7.0)
        }
    }

    @Test
    fun `eau hors plage rejetee`() {
        assertThrows(IllegalArgumentException::class.java) {
            Profile(80.0, 180.0, 40, Sex.MALE, waterPercent = 20.0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            Profile(80.0, 180.0, 40, Sex.MALE, waterPercent = 90.0)
        }
    }
}
