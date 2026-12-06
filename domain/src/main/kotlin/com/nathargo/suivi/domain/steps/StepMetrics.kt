package com.nathargo.suivi.domain.steps

/**
 * Estimation distance à partir du podomètre du téléphone (V0, sans GPS fiable).
 * Longueur de foulée heuristique = 0,413 × taille (marche, littérature podométrique).
 * La distance est une estimation : toujours affichée avec provenance « téléphone ».
 */
object StepMetrics {

    const val STRIDE_FACTOR: Double = 0.413

    /** Longueur de foulée estimée en mètres. */
    fun strideMeters(heightCm: Double): Double {
        require(heightCm > 0.0) { "taille doit être > 0 cm" }
        return heightCm / 100.0 * STRIDE_FACTOR
    }

    /** Distance estimée en km pour un nombre de pas donné. */
    fun distanceKm(steps: Int, heightCm: Double): Double {
        require(steps >= 0) { "pas doit être >= 0" }
        return steps * strideMeters(heightCm) / 1000.0
    }
}
