package com.nathargo.suivi.domain.results

import java.time.LocalDate

/**
 * Résultat consolidé d'une journée (couche résultat, CDC D2 « B + publication ») :
 * produit des données importées (agrégats Health Connect, sessions) et du
 * comptage téléphone par les règles de nettoyage/consolidation (Consolidation).
 * Toute valeur affichée (stats, graphiques, tuiles) vient de cette couche —
 * jamais directement des données brutes importées.
 */
data class DailyResult(
    val date: LocalDate,
    /** Pas totaux du jour, toutes sources consolidées. */
    val steps: Int,
    /** Pas hors sessions sportives (D4 : les pas d'une session sortent de la marche). */
    val walkingSteps: Int,
    val distanceKm: Double,
    val netKcal: Double,
    val grossKcal: Double,
    val bmrKcal: Double,
    /** Nombre de sessions sportives (hors marche / randonnée) du jour. */
    val sportSessions: Int,
    val sportKcal: Double,
    val sportMinutes: Long,
    /** Provenances contributrices, conservées (CDC §0.1). */
    val provenances: Set<String>,
    /** Vrai si au moins une source couvre la journée (sinon « pas de donnée »). */
    val hasData: Boolean,
) {
    val totalKcal: Double get() = bmrKcal + netKcal

    /** Badge de provenance principal pour l'affichage compact. */
    val provenanceLabel: String
        get() = when {
            provenances.isEmpty() -> "Pas de donnée"
            provenances.size == 1 -> provenances.first()
            else -> provenances.sorted().joinToString(" + ")
        }
}
