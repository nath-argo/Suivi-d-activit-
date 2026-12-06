package com.nathargo.suivi.domain.model

/**
 * Segment d'une sortie de marche (CDC §3.2) : borne par durée (5 min par défaut)
 * ou par distance (500 m si distance fiable, 250 m si la vitesse varie fortement).
 */
data class WalkSegment(
    val durationMinutes: Double,
    val distanceKm: Double,
    val averageSpeedKmh: Double,
    val maxSpeedKmh: Double? = null,
) {
    init {
        require(durationMinutes > 0.0) { "durée du segment doit être > 0" }
        require(distanceKm >= 0.0) { "distance du segment doit être >= 0" }
    }
}
