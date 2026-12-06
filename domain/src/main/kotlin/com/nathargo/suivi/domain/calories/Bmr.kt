package com.nathargo.suivi.domain.calories

import com.nathargo.suivi.domain.model.Profile
import kotlin.math.roundToInt

/**
 * Métabolisme de base (BMR), kcal/jour (CDC §3.2, D3).
 *
 * Priorité : Katch-McArdle si % de masse grasse connu, sinon Mifflin-St Jeor.
 * Toutes les valeurs sont en kcal/jour ; convertir en kcal/h pour les calories nettes.
 */
object Bmr {

    /** Katch-McArdle : 370 + 21,6 × masse maigre (kg). */
    fun katchMcArdle(leanBodyMassKg: Double): Double {
        require(leanBodyMassKg > 0.0) { "masse maigre doit être > 0 kg" }
        return 370.0 + 21.6 * leanBodyMassKg
    }

    /** Mifflin-St Jeor : 10·poids + 6,25·taille − 5·âge + 5 (homme) / − 161 (femme). */
    fun mifflinStJeor(
        weightKg: Double,
        heightCm: Double,
        ageYears: Int,
        male: Boolean,
    ): Double {
        val base = 10.0 * weightKg + 6.25 * heightCm - 5.0 * ageYears
        return if (male) base + 5.0 else base - 161.0
    }

    /** BMR journalier du profil, formule priorisée selon la composition connue. */
    fun daily(profile: Profile): Double {
        val lean = profile.leanBodyMassKg
        return if (lean != null) {
            katchMcArdle(lean)
        } else {
            mifflinStJeor(profile.weightKg, profile.heightCm, profile.ageYears, profile.sex == com.nathargo.suivi.domain.model.Sex.MALE)
        }
    }

    /** BMR horaire, utilisé pour soustraire le métabolisme de base des calories d'activité. */
    fun hourly(profile: Profile): Double = daily(profile) / 24.0

    /**
     * BMR consommé depuis minuit, lissé sur 24 h : 1/48 du jour par créneau
     * de 30 min écoulé. À 12 h, la moitié du BMR journalier est comptée.
     */
    fun elapsedKcal(dailyKcal: Double, minuteOfDay: Int): Double {
        require(minuteOfDay in 0..1440) { "minute du jour invalide : $minuteOfDay" }
        return dailyKcal * completedHalfHours(minuteOfDay) / 48.0
    }

    /** Arrondi d'affichage : kcal/jour entier. */
    fun roundedDaily(profile: Profile): Int = daily(profile).roundToInt()
}

/** Nombre de créneaux de 30 min écoulés depuis minuit (0 → 48). */
fun completedHalfHours(minuteOfDay: Int): Int = (minuteOfDay / 30).coerceIn(0, 48)
