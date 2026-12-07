package com.nathargo.suivi.domain.activity

import com.nathargo.suivi.domain.history.TimedValue

/**
 * Métriques de terrain d'une session (dénivelé) à partir des enregistrements
 * « ElevationGained » importés (valeur = dénivelé positif de l'intervalle).
 *
 * Limite SDK 1.1.0 : Santé Connect n'expose pas de profil d'altitude continu
 * (AltitudeRecord absent) — le D+ est disponible par tranches, pas la courbe
 * d'altitude. Fonctions pures, testées.
 */
object Terrain {

    /**
     * Dénivelé positif total (m) : somme des tranches positives, avec seuil
     * anti-bruit — les tranches de moins de [noiseThresholdM] sont ignorées
     * (les sources publient parfois des micro-oscillations).
     */
    fun elevationGainMeters(
        slices: List<TimedValue>,
        noiseThresholdM: Double = 0.5,
    ): Double = slices.sumOf { slice ->
        if (slice.value >= noiseThresholdM) slice.value else 0.0
    }

    /** Tranches utiles (≥ seuil), triées par heure — pour l'affichage. */
    fun usefulSlices(
        slices: List<TimedValue>,
        noiseThresholdM: Double = 0.5,
    ): List<TimedValue> = slices
        .filter { it.value >= noiseThresholdM }
        .sortedBy { it.startMillis }

    /** Vitesse max (km/h) d'une série d'échantillons horodatés. */
    fun maxSpeedKmh(series: List<TimedValue>): Double =
        series.maxOfOrNull { it.value } ?: 0.0

    /** Vitesse moyenne (km/h) des échantillons — simple moyenne arithmétique. */
    fun avgSpeedKmh(series: List<TimedValue>): Double =
        if (series.isEmpty()) 0.0 else series.sumOf { it.value } / series.size
}
