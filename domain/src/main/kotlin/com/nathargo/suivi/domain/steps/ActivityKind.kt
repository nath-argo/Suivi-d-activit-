package com.nathargo.suivi.domain.steps

/**
 * Détection marche/course (V0, CDC §3.1) par vitesse estimée du téléphone.
 * Le seuil 6,5 km/h est la borne haute de la table MET de marche (D7).
 */
enum class ActivityKind(val label: String) {
    IMMOBILE("Immobile"),
    MARCHE("Marche"),
    COURSE("Course");

    companion object {
        const val WALK_MAX_KMH: Double = 6.5

        fun fromSpeed(speedKmh: Double): ActivityKind = when {
            speedKmh < 0.5 -> IMMOBILE
            speedKmh <= WALK_MAX_KMH -> MARCHE
            else -> COURSE
        }
    }
}
