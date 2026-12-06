package com.nathargo.suivi.domain.calories

/**
 * Estimation continue de l'activité de la journée à partir des pas du téléphone
 * (V0, hors sorties enregistrées) : on suppose une marche à 4,5 km/h, cœur de la
 * tranche MET 3,3 (D7). Estimation affichée avec provenance « téléphone » :
 * recalculée à chaque ouverture depuis le compteur de pas, jamais additionnée
 * aux pas des sorties enregistrées (soustraits au préalable).
 */
object ContinuousWalk {

    const val ASSUMED_SPEED_KMH: Double = 4.5

    data class Estimate(
        val distanceKm: Double,
        val durationMinutes: Double,
        val grossKcal: Double,
        val netKcal: Double,
    )

    fun estimate(steps: Int, strideMeters: Double, weightKg: Double, bmrPerHour: Double): Estimate {
        require(steps >= 0) { "pas doit être >= 0" }
        require(strideMeters > 0.0) { "foulée doit être > 0 m" }
        require(weightKg > 0.0) { "poids doit être > 0 kg" }

        val distanceKm = steps * strideMeters / 1000.0
        val hours = distanceKm / ASSUMED_SPEED_KMH
        val met = MetTable.walking(ASSUMED_SPEED_KMH)
        val gross = met * weightKg * hours
        val net = (gross - bmrPerHour * hours).coerceAtLeast(0.0)
        return Estimate(
            distanceKm = distanceKm,
            durationMinutes = hours * 60.0,
            grossKcal = gross,
            netKcal = net,
        )
    }
}
