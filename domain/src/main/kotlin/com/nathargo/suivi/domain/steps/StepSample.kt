package com.nathargo.suivi.domain.steps

/**
 * Échantillon du podomètre du téléphone : temps écoulé depuis le début de la sortie
 * (minutes) et valeur cumulée du capteur TYPE_STEP_COUNTER (pas depuis le redémarrage).
 */
data class StepSample(val elapsedMinutes: Double, val cumulativeSteps: Int) {
    init {
        require(elapsedMinutes >= 0.0) { "temps écoulé doit être >= 0 min" }
        require(cumulativeSteps >= 0) { "compteur de pas doit être >= 0" }
    }
}
