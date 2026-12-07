package com.nathargo.suivi.domain.results

import com.nathargo.suivi.domain.history.StatsProvenance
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
    /** Distance hors sessions sportives (mesurée sinon estimée par la foulée). */
    val walkingDistanceKm: Double,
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

    /**
     * Badge de provenance principal pour l'affichage compact (CDC §0.4 :
     * libellé lisible) — les noms d'énumération persistés en base (PHONE,
     * HEALTH_CONNECT…) sont traduits en libellés ; les dataOrigin bruts
     * (paquets) restent tels quels, la traduction en nom d'app relevant de l'UI.
     */
    val provenanceLabel: String
        get() = when {
            provenances.isEmpty() -> "Pas de donnée"
            else -> provenances.sorted().joinToString(" + ") { it.displayLabel() }
        }

    private fun String.displayLabel(): String =
        runCatching { StatsProvenance.valueOf(this).label }.getOrDefault(this)
}
