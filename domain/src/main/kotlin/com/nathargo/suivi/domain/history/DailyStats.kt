package com.nathargo.suivi.domain.history

import java.time.LocalDate

/**
 * Totaux d'une journée, toutes provenances confondues mais traçables :
 * chaque valeur affichée porte le badge de provenance du jour (CDC §0.4).
 */
data class DailyStats(
    val date: LocalDate,
    val steps: Int,
    val distanceKm: Double,
    val grossKcal: Double,
    val netKcal: Double,
    val bmrKcal: Double,
    val provenance: StatsProvenance = StatsProvenance.PHONE,
) {
    val totalKcal: Double get() = bmrKcal + netKcal
}

enum class StatsProvenance(val label: String) {
    PHONE("Téléphone"),
    HEALTH_CONNECT("Health Connect"),
    MIXED("Téléphone + Health Connect"),
}

/** Indicateur affichable sur les graphiques, avec son unité (jamais de chiffre sans unité). */
enum class StatMetric(val unitLabel: String) {
    STEPS("pas"),
    DISTANCE_KM("km"),
    CALORIES_TOTAL("kcal"),
    CALORIES_BMR("kcal"),
    CALORIES_ACTIVE_NET("kcal"),
    CALORIES_ACTIVE_GROSS("kcal");

    fun valueOf(stats: DailyStats): Double = when (this) {
        STEPS -> stats.steps.toDouble()
        DISTANCE_KM -> stats.distanceKm
        CALORIES_TOTAL -> stats.totalKcal
        CALORIES_BMR -> stats.bmrKcal
        CALORIES_ACTIVE_NET -> stats.netKcal
        CALORIES_ACTIVE_GROSS -> stats.grossKcal
    }
}
