package com.nathargo.suivi.domain.calories

import com.nathargo.suivi.domain.activity.ActivityType

/**
 * Calories des activités sportives (CDC D5 + D7, proposition V0.2.6 à valider).
 *
 * Brut : MET × poids (kg) × durée (h) — MET selon le type et la vitesse
 * (Compendium of Physical Activities 2011, valeurs arrondies conservatrices :
 * en cas de doute, légère sous-estimation préférée, CDC §4.3).
 * Net  : brut − BMR horaire × durée (h), jamais négatif (règle D7).
 *
 * Règle D5 (données GPS / coach) : la valeur de la source (Decathlon Coach,
 * Google Fit…) est conservée si elle reste dans ±20 % du recalcul MET ;
 * au-delà, le recalcul maison remplace la valeur source.
 */
object SportCalories {

    /** Tolérance D5 : écart maximal entre valeur source et recalcul (±20 %). */
    const val SOURCE_TOLERANCE: Double = 0.20

    /**
     * MET d'une séance selon son type et sa vitesse moyenne (km/h).
     * Course : ≈ 1,0 × vitesse (repère compendium : 8 km/h ≈ 8,3 MET, 10 ≈ 9,8).
     * Vélo : paliers 5,8 / 6,8 / 8,0 / 10,0 / 12,0 selon la vitesse.
     * Autres types : valeur fixe conservatrice.
     */
    fun met(type: ActivityType, speedKmh: Double): Double {
        require(speedKmh >= 0.0) { "vitesse doit être >= 0 km/h" }
        return when (type) {
            ActivityType.RUNNING -> (0.97 * speedKmh + 0.5).coerceIn(3.0, 23.0)
            ActivityType.BIKING -> when {
                speedKmh < 16.0 -> 5.8
                speedKmh < 19.0 -> 6.8
                speedKmh < 22.4 -> 8.0
                speedKmh < 25.6 -> 10.0
                else -> 12.0
            }
            ActivityType.SWIMMING -> 7.0
            ActivityType.HIKING -> 6.0
            ActivityType.STRENGTH_TRAINING -> 4.5
            ActivityType.WALKING -> MetTable.walking(speedKmh)
            ActivityType.OTHER_SPORT, ActivityType.OTHER -> 5.0
        }
    }

    /** Brut d'une séance : MET × poids × durée, en kcal. */
    fun grossKcal(met: Double, weightKg: Double, durationMinutes: Long): Double {
        require(weightKg > 0.0) { "poids doit être > 0 kg" }
        require(durationMinutes >= 0) { "durée doit être >= 0 min" }
        return met * weightKg * (durationMinutes / 60.0)
    }

    /** Net d'une séance : brut − BMR horaire × durée, jamais négatif (D7). */
    fun netKcal(grossKcal: Double, bmrPerHour: Double, durationMinutes: Long): Double =
        (grossKcal - bmrPerHour * (durationMinutes / 60.0)).coerceAtLeast(0.0)

    /** Net recalculé d'une séance : MET × poids × durée − BMR × durée. */
    fun netKcal(
        type: ActivityType,
        speedKmh: Double,
        weightKg: Double,
        bmrPerHour: Double,
        durationMinutes: Long,
    ): Double {
        val met = met(type, speedKmh)
        return netKcal(grossKcal(met, weightKg, durationMinutes), bmrPerHour, durationMinutes)
    }

    /**
     * Règle D5 : conserve la valeur de la source si l'écart avec le recalcul
     * reste dans ±20 % du recalcul, sinon retient le recalcul maison.
     */
    fun adoptSourceOrRecalculated(sourceKcal: Double, recalculatedKcal: Double): Double {
        if (sourceKcal <= 0.0) return recalculatedKcal
        if (recalculatedKcal <= 0.0) return sourceKcal
        val deviation = kotlin.math.abs(sourceKcal - recalculatedKcal) / recalculatedKcal
        return if (deviation <= SOURCE_TOLERANCE) sourceKcal else recalculatedKcal
    }
}
