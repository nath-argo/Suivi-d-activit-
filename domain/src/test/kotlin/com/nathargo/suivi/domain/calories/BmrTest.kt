package com.nathargo.suivi.domain.calories

import com.nathargo.suivi.domain.model.Profile
import com.nathargo.suivi.domain.model.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BmrTest {

    private val homme = Profile(weightKg = 75.0, heightCm = 175.0, ageYears = 30, sex = Sex.MALE)
    private val femme = Profile(weightKg = 75.0, heightCm = 175.0, ageYears = 30, sex = Sex.FEMALE)

    @Test
    fun `mifflin st jeor homme 75kg 175cm 30 ans`() {
        val expected = 10.0 * 75 + 6.25 * 175 - 5.0 * 30 + 5.0
        assertEquals(expected, Bmr.mifflinStJeor(75.0, 175.0, 30, male = true), 1e-9)
        assertEquals(1698.75, Bmr.daily(homme), 1e-9)
    }

    @Test
    fun `mifflin st jeor femme 75kg 175cm 30 ans`() {
        val expected = 10.0 * 75 + 6.25 * 175 - 5.0 * 30 - 161.0
        assertEquals(expected, Bmr.mifflinStJeor(75.0, 175.0, 30, male = false), 1e-9)
        assertEquals(1532.75, Bmr.daily(femme), 1e-9)
    }

    @Test
    fun `katch mcardle 80 kg avec 20 pourcent de masse grasse`() {
        val lean = 80.0 * (1.0 - 0.20)
        assertEquals(370.0 + 21.6 * 64.0, Bmr.katchMcArdle(lean), 1e-9)
        assertEquals(1752.4, Bmr.katchMcArdle(64.0), 1e-9)
    }

    @Test
    fun `katch mcardle prioritaire quand masse grasse connue`() {
        val profil = Profile(80.0, 180.0, 40, Sex.MALE, bodyFatPercent = 20.0)
        assertEquals(1752.4, Bmr.daily(profil), 1e-9)
    }

    @Test
    fun `bmr horaire = journalier divisé par 24`() {
        assertEquals(1698.75 / 24.0, Bmr.hourly(homme), 1e-9)
    }

    @Test
    fun `masse maigre derivée du pourcent de masse grasse`() {
        val profil = Profile(80.0, 180.0, 40, Sex.MALE, bodyFatPercent = 25.0)
        assertEquals(60.0, profil.leanBodyMassKg!!, 1e-9)
    }

    @Test
    fun `composition absente ignorée silencieusement`() {
        val profil = Profile(80.0, 180.0, 40, Sex.MALE, bodyFatPercent = null)
        assertEquals(null, profil.leanBodyMassKg)
        assertEquals(Bmr.mifflinStJeor(80.0, 180.0, 40, male = true), Bmr.daily(profil), 1e-9)
    }

    @Test
    fun `masse grasse hors plage rejetee`() {
        assertThrows(IllegalArgumentException::class.java) {
            Profile(80.0, 180.0, 40, Sex.MALE, bodyFatPercent = 65.0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            Profile(80.0, 180.0, 40, Sex.MALE, bodyFatPercent = 1.0)
        }
    }

    @Test
    fun `bmr ecoule nul a minuit`() {
        assertEquals(0.0, Bmr.elapsedKcal(2000.0, 0), 1e-9)
    }

    @Test
    fun `bmr ecoule complet a minuit suivant`() {
        assertEquals(2000.0, Bmr.elapsedKcal(2000.0, 1440), 1e-9)
    }

    @Test
    fun `bmr ecoule moitie a midi`() {
        assertEquals(1000.0, Bmr.elapsedKcal(2000.0, 12 * 60), 1e-9)
    }

    @Test
    fun `bmr ecoule par creneau de demi-heure`() {
        assertEquals(0.0, Bmr.elapsedKcal(2000.0, 29), 1e-9)
        assertEquals(2000.0 / 48, Bmr.elapsedKcal(2000.0, 30), 1e-9)
        assertEquals(2000.0 / 48, Bmr.elapsedKcal(2000.0, 59), 1e-9)
        assertEquals(2000.0 * 2 / 48, Bmr.elapsedKcal(2000.0, 60), 1e-9)
    }
}
