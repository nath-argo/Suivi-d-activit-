package com.nathargo.suivi.domain.calories

/**
 * Musculation (CDC §3.2, D6) : brut = MET × poids × durée(h).
 * MET par défaut 3,7, ajustable entre 3,5 et 6,0 (réglage utilisateur, V3 côté publication).
 */
object StrengthCalories {

    const val DEFAULT_MET: Double = 3.7
    const val MIN_MET: Double = 3.5
    const val MAX_MET: Double = 6.0

    fun gross(weightKg: Double, durationMinutes: Double, met: Double = DEFAULT_MET): Double {
        require(weightKg > 0.0) { "poids doit être > 0 kg" }
        require(durationMinutes > 0.0) { "durée doit être > 0 min" }
        require(met in MIN_MET..MAX_MET) { "MET hors plage ajustable [3,5 ; 6,0] : $met" }
        return met * weightKg * (durationMinutes / 60.0)
    }
}
