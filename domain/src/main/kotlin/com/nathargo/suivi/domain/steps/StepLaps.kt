package com.nathargo.suivi.domain.steps

import com.nathargo.suivi.domain.history.TimedValue

/**
 * Regroupement des enregistrements de pas en « laps utiles » (vue Jour) :
 * les enregistrements séparés de moins de [MAX_GAP_MINUTES] minutes sont fusionnés
 * en une seule période active, pour une lecture lisible des périodes de marche.
 */
object StepLaps {

    const val MAX_GAP_MINUTES = 10L

    data class Lap(
        val startMillis: Long,
        val endMillis: Long,
        val steps: Int,
        val origin: String,
        /** Distance mesurée des enregistrements chevauchant le laps (km, 0 si inconnue). */
        val distanceKm: Double = 0.0,
    )

    fun usefulLaps(stepSpans: List<TimedValue>): List<Lap> = usefulLaps(stepSpans, emptyList())

    /**
     * Laps enrichis de la distance mesurée : pour chaque laps, somme des
     * enregistrements de distance chevauchant sa fenêtre temporelle
     * (chevauchement partiel accepté : la distance est un flux continu).
     */
    fun usefulLaps(stepSpans: List<TimedValue>, distanceSpans: List<TimedValue>): List<Lap> {
        val sorted = stepSpans
            .filter { it.value > 0.0 && it.endMillis >= it.startMillis }
            .sortedBy { it.startMillis }
        val laps = mutableListOf<Lap>()
        for (span in sorted) {
            val last = laps.lastOrNull()
            val gapMillis = MAX_GAP_MINUTES * 60 * 1000
            if (last != null && span.startMillis - last.endMillis <= gapMillis) {
                laps[laps.lastIndex] = last.copy(
                    endMillis = maxOf(last.endMillis, span.endMillis),
                    steps = last.steps + span.value.toInt(),
                )
            } else {
                laps.add(
                    Lap(
                        startMillis = span.startMillis,
                        endMillis = span.endMillis,
                        steps = span.value.toInt(),
                        origin = span.origin,
                    ),
                )
            }
        }
        return laps.map { lap ->
            lap.copy(
                distanceKm = distanceSpans
                    .filter {
                        it.value > 0.0 &&
                            it.endMillis >= it.startMillis &&
                            it.startMillis <= lap.endMillis &&
                            it.endMillis >= lap.startMillis
                    }
                    .sumOf { it.value },
            )
        }
    }
}
