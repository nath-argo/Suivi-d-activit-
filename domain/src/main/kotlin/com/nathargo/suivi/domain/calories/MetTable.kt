package com.nathargo.suivi.domain.calories

/**
 * Table MET de marche (CDC §3.2, D7) — bornes en km/h, demi-ouvertes [borne ; borne+1[,
 * sauf la dernière tranche [6 ; 6,5] fermée. Vitesse > 6,5 km/h : hors marche
 * (détection course côté app), MET plafonné à 4,8 en attendant les formules course (V1+).
 */
object MetTable {

    const val WALKING_MAX_KMH: Double = 6.5
    const val MET_ABOVE_MAX: Double = 4.8

    fun walking(speedKmh: Double): Double {
        require(speedKmh >= 0.0) { "vitesse doit être >= 0 km/h" }
        return when {
            speedKmh < 3.0 -> 2.4
            speedKmh < 4.0 -> 2.8
            speedKmh < 5.0 -> 3.3
            speedKmh < 6.0 -> 4.0
            else -> 4.8
        }
    }
}
