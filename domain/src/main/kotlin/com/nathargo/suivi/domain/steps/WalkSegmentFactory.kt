package com.nathargo.suivi.domain.steps

import com.nathargo.suivi.domain.calories.Segmentation
import com.nathargo.suivi.domain.model.WalkSegment

/**
 * Construit les segments d'une sortie à partir des échantillons du podomètre,
 * en mode durée (5 min par défaut, V0 sans GPS de session). La distance de chaque
 * segment est une estimation : pas × foulée (provenance « téléphone »).
 *
 * Les pas d'un segment = cumul à la dernière mesure du segment − cumul porté
 * du segment précédent : un échantillon situé exactement sur une borne clôt
 * son segment et sert de référence au suivant (aucun pas perdu ni doublé).
 */
object WalkSegmentFactory {

    private const val EPS = 1e-9

    fun fromSamples(
        samples: List<StepSample>,
        strideMeters: Double,
        segmentMinutes: Double = Segmentation.DEFAULT_SEGMENT_MINUTES,
    ): List<WalkSegment> {
        require(samples.isNotEmpty()) { "au moins un échantillon requis" }
        require(strideMeters > 0.0) { "foulée doit être > 0 m" }
        require(segmentMinutes > 0.0) { "durée de segment doit être > 0 min" }

        val sorted = samples.sortedBy { it.elapsedMinutes }
        val segments = mutableListOf<WalkSegment>()
        var index = 0
        var bucketStart = 0.0
        var carriedCumulative = sorted.first().cumulativeSteps

        while (index < sorted.size) {
            val bucketEnd = bucketStart + segmentMinutes
            if (sorted[index].elapsedMinutes > bucketEnd + EPS) {
                bucketStart = bucketEnd
                continue
            }
            var lastInBucket = sorted[index]
            while (index < sorted.size && sorted[index].elapsedMinutes <= bucketEnd + EPS) {
                lastInBucket = sorted[index]
                index++
            }

            val durationMinutes = (minOf(lastInBucket.elapsedMinutes, bucketEnd) - bucketStart).coerceAtLeast(0.1)
            val stepsInBucket = lastInBucket.cumulativeSteps - carriedCumulative
            carriedCumulative = lastInBucket.cumulativeSteps
            val distanceKm = stepsInBucket * strideMeters / 1000.0
            val speedKmh = distanceKm / (durationMinutes / 60.0)

            segments.add(WalkSegment(durationMinutes, distanceKm, speedKmh))
            bucketStart = bucketEnd
        }
        return segments
    }
}
