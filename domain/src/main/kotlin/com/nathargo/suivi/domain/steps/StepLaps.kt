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
    )

    fun usefulLaps(stepSpans: List<TimedValue>): List<Lap> {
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
        return laps
    }
}
