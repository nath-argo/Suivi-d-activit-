package com.nathargo.suivi.domain.calories

/**
 * Bornes de découpage d'une sortie en segments (CDC §3.2) :
 * - 5 minutes par défaut ;
 * - 500 m quand la distance est fiable (GPS) ;
 * - 250 m si la vitesse varie fortement (écart-type > 30 %).
 */
object Segmentation {

    enum class Mode(val segmentKm: Double?) {
        TIME_5MIN(null),
        DISTANCE_500M(0.5),
        DISTANCE_250M(0.25),
    }

    const val DEFAULT_SEGMENT_MINUTES: Double = 5.0

    /** Bornes temporelles (minutes) pour le mode 5 minutes, dernière borne = fin de sortie. */
    fun timeBoundaries(totalMinutes: Double): List<Double> {
        require(totalMinutes > 0.0) { "durée doit être > 0 min" }
        val bounds = mutableListOf<Double>()
        var t = DEFAULT_SEGMENT_MINUTES
        while (t < totalMinutes) {
            bounds.add(t)
            t += DEFAULT_SEGMENT_MINUTES
        }
        bounds.add(totalMinutes)
        return bounds
    }

    /** Bornes de distance (km) pour les modes 500 m / 250 m, dernière borne = fin de sortie. */
    fun distanceBoundaries(totalKm: Double, mode: Mode): List<Double> {
        val segmentKm = requireNotNull(mode.segmentKm) { "mode non distance : $mode" }
        require(totalKm > 0.0) { "distance doit être > 0 km" }
        val bounds = mutableListOf<Double>()
        var d = segmentKm
        while (d < totalKm) {
            bounds.add(d)
            d += segmentKm
        }
        bounds.add(totalKm)
        return bounds
    }

    /** Choix du mode selon la fiabilité distance et la variabilité de vitesse (CDC §3.2). */
    fun chooseMode(gpsReliable: Boolean, speedStdDevPercent: Double): Mode = when {
        speedStdDevPercent > 30.0 -> Mode.DISTANCE_250M
        gpsReliable -> Mode.DISTANCE_500M
        else -> Mode.TIME_5MIN
    }
}
