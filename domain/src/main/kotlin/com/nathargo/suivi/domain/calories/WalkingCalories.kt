package com.nathargo.suivi.domain.calories

import com.nathargo.suivi.domain.model.WalkSegment
import kotlin.math.abs

/**
 * Calories de marche par segments (CDC §3.2, D7).
 *
 * Brut du segment  = MET × poids × durée(h)
 * Net du segment   = brut − BMR × durée(h)
 * Total de sortie  = somme des segments.
 *
 * Contrôle intégré : à 5 km/h, le total net doit rester proche du repère
 * 0,5 kcal/km/kg (calibration automatique du jeu de MET si écart systématique).
 */
object WalkingCalories {

    /** Repère CDC : kcal nettes par km et par kg de poids corporel à 5 km/h. */
    const val REFERENCE_NET_KCAL_PER_KM_PER_KG: Double = 0.5

    /** Écart toléré entre le repère CDC et le calcul segmenté (±20 %). */
    const val REFERENCE_TOLERANCE: Double = 0.20

    /** Brut d'un segment : MET × poids × durée, en kcal. */
    fun grossSegment(segment: WalkSegment, weightKg: Double): Double {
        require(weightKg > 0.0) { "poids doit être > 0 kg" }
        val met = MetTable.walking(segment.averageSpeedKmh)
        return met * weightKg * (segment.durationMinutes / 60.0)
    }

    /** Net d'un segment : brut − BMR horaire × durée, en kcal (jamais négatif). */
    fun netSegment(segment: WalkSegment, weightKg: Double, bmrPerHour: Double): Double =
        (grossSegment(segment, weightKg) - bmrPerHour * (segment.durationMinutes / 60.0)).coerceAtLeast(0.0)

    /**
     * Net d'un laps de marche (vue Jour) recalculé depuis ses mesures : MET
     * déterminé par la vitesse réelle du laps (distance mesurée / durée),
     * vitesse supposée 4,5 km/h si la distance ou la durée est inconnue.
     * Brut = MET × poids × durée(h) ; net = brut − BMR horaire × durée(h).
     */
    fun netLap(
        steps: Int,
        distanceKm: Double,
        durationMinutes: Double,
        weightKg: Double,
        bmrPerHour: Double,
    ): Double {
        require(steps >= 0) { "pas doit être >= 0" }
        require(durationMinutes >= 0.0) { "durée doit être >= 0 min" }
        require(weightKg > 0.0) { "poids doit être > 0 kg" }
        val hours = durationMinutes / 60.0
        if (hours <= 0.0) return 0.0
        val speedKmh = if (distanceKm > 0.0) distanceKm / hours else ContinuousWalk.ASSUMED_SPEED_KMH
        val met = MetTable.walking(speedKmh)
        val gross = met * weightKg * hours
        return (gross - bmrPerHour * hours).coerceAtLeast(0.0)
    }

    /**
     * Marche d'une journée entière recalculée depuis la distance (R5,
     * regles-calcul-v1 §5.1) : vitesse supposée 4,5 km/h (durée horaire
     * inconnue au niveau agrégat journalier), MET par [MetTable],
     * net = brut − BMR × durée, jamais négatif.
     */
    data class DayWalk(
        val distanceKm: Double,
        val durationMinutes: Double,
        val grossKcal: Double,
        val netKcal: Double,
    )

    fun dayWalk(
        distanceKm: Double,
        weightKg: Double,
        bmrPerHour: Double,
        speedKmh: Double = com.nathargo.suivi.domain.calories.ContinuousWalk.ASSUMED_SPEED_KMH,
    ): DayWalk {
        require(distanceKm >= 0.0) { "distance doit être >= 0 km" }
        require(weightKg > 0.0) { "poids doit être > 0 kg" }
        val hours = if (distanceKm <= 0.0) 0.0 else distanceKm / speedKmh
        val met = MetTable.walking(speedKmh)
        val gross = met * weightKg * hours
        val net = (gross - bmrPerHour * hours).coerceAtLeast(0.0)
        return DayWalk(
            distanceKm = distanceKm,
            durationMinutes = hours * 60.0,
            grossKcal = gross,
            netKcal = net,
        )
    }

    /** Totaux d'une sortie : brut et net, en kcal. */
    data class Totals(val grossKcal: Double, val netKcal: Double)

    fun totals(segments: List<WalkSegment>, weightKg: Double, bmrPerHour: Double): Totals {
        require(segments.isNotEmpty()) { "au moins un segment requis" }
        var gross = 0.0
        var net = 0.0
        for (segment in segments) {
            gross += grossSegment(segment, weightKg)
            net += netSegment(segment, weightKg, bmrPerHour)
        }
        return Totals(grossKcal = gross, netKcal = net)
    }

    /** Ratio de contrôle kcal net/km/kg d'une sortie, à comparer au repère 0,5. */
    fun netKcalPerKmPerKg(totals: Totals, distanceKm: Double, weightKg: Double): Double {
        require(distanceKm > 0.0) { "distance doit être > 0 km" }
        require(weightKg > 0.0) { "poids doit être > 0 kg" }
        return totals.netKcal / (distanceKm * weightKg)
    }

    /** Contrôle du repère CDC : vrai si le ratio reste dans la tolérance (écart non systématique). */
    fun matchesReference(ratio: Double): Boolean =
        abs(ratio - REFERENCE_NET_KCAL_PER_KM_PER_KG) <= REFERENCE_TOLERANCE * REFERENCE_NET_KCAL_PER_KM_PER_KG
}
