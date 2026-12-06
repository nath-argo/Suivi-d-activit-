package com.nathargo.suivi.data.session

import android.location.Location
import android.os.SystemClock
import com.nathargo.suivi.data.location.LocationDataSource
import com.nathargo.suivi.data.location.LocationPoint
import com.nathargo.suivi.data.steps.StepCounterDataSource
import com.nathargo.suivi.data.steps.StepSensorState
import com.nathargo.suivi.di.ApplicationScope
import com.nathargo.suivi.domain.calories.Bmr
import com.nathargo.suivi.domain.calories.WalkingCalories
import com.nathargo.suivi.domain.model.Profile
import com.nathargo.suivi.domain.model.WalkSegment
import com.nathargo.suivi.domain.steps.ActivityKind
import com.nathargo.suivi.domain.steps.StepMetrics
import com.nathargo.suivi.domain.steps.StepSample
import com.nathargo.suivi.domain.steps.WalkSegmentFactory
import com.nathargo.suivi.log.SuiviLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

/** Provenance de la distance d'une sortie : jamais de chiffre sans origine (CDC §0.4). */
enum class DistanceSource(val label: String) {
    GPS("GPS du téléphone"),
    TELEPHONE("Estimation téléphone (pas × foulée)"),
    NONE("Aucune"),
}

data class WalkSummary(
    val durationMinutes: Double,
    val steps: Int,
    val distanceKm: Double,
    val grossKcal: Double,
    val netKcal: Double,
    val distanceSource: DistanceSource,
    val segmentCount: Int,
    val topSpeedKmh: Double,
    val kind: ActivityKind,
)

sealed interface WalkSessionState {
    data object Idle : WalkSessionState
    data class Recording(
        val elapsedMinutes: Double,
        val steps: Int,
        val currentSpeedKmh: Double,
        val kind: ActivityKind,
        val gpsActive: Boolean,
    ) : WalkSessionState

    data class Finished(val summary: WalkSummary) : WalkSessionState
}

/**
 * Session de marche enregistrée par le téléphone (V0, CDC §3.1). Un seul enregistrement
 * à la fois ; l'arrêt calcule le résumé via les fonctions pures du domaine :
 * segments (5 min) → MET par vitesse → calories brutes et nettes.
 */
@Singleton
class WalkSessionRepository @Inject constructor(
    private val stepCounterDataSource: StepCounterDataSource,
    private val locationDataSource: LocationDataSource,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<WalkSessionState>(WalkSessionState.Idle)
    val state: StateFlow<WalkSessionState> = _state.asStateFlow()

    private val _todaySummaries = MutableStateFlow<List<WalkSummary>>(emptyList())
    val todaySummaries: StateFlow<List<WalkSummary>> = _todaySummaries.asStateFlow()

    private var recordingJob: Job? = null
    private val samples = mutableListOf<TimedSample>()
    private val gpsPoints = mutableListOf<LocationPoint>()
    private var startElapsedRealtime: Long = 0
    private var strideMeters: Double = 0.0
    private var profileRef: Profile? = null

    private data class TimedSample(val elapsedMillis: Long, val cumulativeSteps: Int)

    fun isRecording(): Boolean = recordingJob?.isActive == true

    fun start(profile: Profile) {
        if (isRecording()) {
            SuiviLog.w(TAG, "démarrage ignoré : une sortie est déjà en cours")
            return
        }
        profileRef = profile
        strideMeters = StepMetrics.strideMeters(profile.heightCm)
        samples.clear()
        gpsPoints.clear()
        startElapsedRealtime = SystemClock.elapsedRealtime()
        _state.value = WalkSessionState.Recording(
            0.0,
            0,
            0.0,
            ActivityKind.IMMOBILE,
            locationDataSource.hasPermission(),
        )
        SuiviLog.i(
            TAG,
            "début de sortie (foulée estimée=%.3f m, gps=%b)".format(strideMeters, locationDataSource.hasPermission()),
        )

        recordingJob = scope.launch {
            val locationJob = if (locationDataSource.hasPermission()) {
                launch {
                    locationDataSource.updates().collect { result ->
                        result.onSuccess { gpsPoints.add(it) }
                            .onFailure { SuiviLog.w(TAG, "point de position ignoré : ${it.message}") }
                    }
                }
            } else {
                null
            }

            stepCounterDataSource.steps().collect { sensorState ->
                when (sensorState) {
                    is StepSensorState.Reading -> onReading(sensorState.cumulativeSteps)
                    is StepSensorState.PermissionDenied ->
                        SuiviLog.w(TAG, "sortie sans podomètre : permission refusée")
                    is StepSensorState.Unavailable ->
                        SuiviLog.w(TAG, "sortie sans podomètre : capteur indisponible")
                }
            }
            locationJob?.cancel()
        }
    }

    fun stop() {
        val job = recordingJob
        if (job == null || !job.isActive) {
            SuiviLog.w(TAG, "arrêt ignoré : aucune sortie en cours")
            return
        }
        job.cancel()
        recordingJob = null
        val profile = profileRef ?: run {
            SuiviLog.e(TAG, "profil absent à l'arrêt, résumé impossible")
            _state.value = WalkSessionState.Idle
            return
        }
        val summary = summarize(profile)
        _state.value = WalkSessionState.Finished(summary)
        _todaySummaries.value = _todaySummaries.value + summary
        SuiviLog.i(
            TAG,
            "sortie terminée : %.1f min, %.3f km (%s), brut %.1f kcal, net %.1f kcal".format(
                summary.durationMinutes,
                summary.distanceKm,
                summary.distanceSource.label,
                summary.grossKcal,
                summary.netKcal,
            ),
        )
    }

    private fun onReading(cumulativeSteps: Int) {
        val elapsedMillis = SystemClock.elapsedRealtime() - startElapsedRealtime
        samples.add(TimedSample(elapsedMillis, cumulativeSteps))

        val previous = samples.getOrNull(samples.size - 2)
        val speedKmh = if (previous != null) {
            val minutes = (elapsedMillis - previous.elapsedMillis) / 60_000.0
            val km = (cumulativeSteps - previous.cumulativeSteps) * strideMeters / 1000.0
            if (minutes > 0.0) km / (minutes / 60.0) else 0.0
        } else {
            0.0
        }
        _state.value = WalkSessionState.Recording(
            elapsedMinutes = elapsedMillis / 60_000.0,
            steps = max(0, cumulativeSteps - samples.first().cumulativeSteps),
            currentSpeedKmh = speedKmh,
            kind = ActivityKind.fromSpeed(speedKmh),
            gpsActive = locationDataSource.hasPermission(),
        )
    }

    private fun summarize(profile: Profile): WalkSummary {
        val durationMinutes =
            (SystemClock.elapsedRealtime() - startElapsedRealtime) / 60_000.0

        val gpsDistanceKm = gpsDistanceKm()
        val strideDistanceKm = if (samples.size >= 2) {
            (samples.last().cumulativeSteps - samples.first().cumulativeSteps) * strideMeters / 1000.0
        } else {
            0.0
        }
        val (distanceKm, source) = when {
            gpsDistanceKm != null && gpsDistanceKm > 0.0 -> gpsDistanceKm to DistanceSource.GPS
            strideDistanceKm > 0.0 -> strideDistanceKm to DistanceSource.TELEPHONE
            else -> 0.0 to DistanceSource.NONE
        }
        val steps = if (samples.size >= 2) {
            max(0, samples.last().cumulativeSteps - samples.first().cumulativeSteps)
        } else {
            0
        }

        val segments = if (samples.isNotEmpty()) {
            WalkSegmentFactory.fromSamples(
                samples.map { StepSample(it.elapsedMillis / 60_000.0, it.cumulativeSteps) },
                strideMeters,
            )
        } else {
            emptyList()
        }
        val activeSegments: List<WalkSegment> = segments.filter { it.distanceKm > 0.0 }
        val totals = if (activeSegments.isNotEmpty()) {
            WalkingCalories.totals(activeSegments, profile.weightKg, Bmr.hourly(profile))
        } else {
            WalkingCalories.Totals(0.0, 0.0)
        }

        val averageSpeed = if (durationMinutes > 0.0) distanceKm / (durationMinutes / 60.0) else 0.0
        return WalkSummary(
            durationMinutes = durationMinutes,
            steps = steps,
            distanceKm = distanceKm,
            grossKcal = totals.grossKcal,
            netKcal = totals.netKcal,
            distanceSource = source,
            segmentCount = activeSegments.size,
            topSpeedKmh = activeSegments.maxOfOrNull { it.averageSpeedKmh } ?: 0.0,
            kind = ActivityKind.fromSpeed(averageSpeed),
        )
    }

    private fun gpsDistanceKm(): Double? {
        if (gpsPoints.size < 2) return null
        var meters = 0f
        val results = FloatArray(1)
        for (i in 1 until gpsPoints.size) {
            Location.distanceBetween(
                gpsPoints[i - 1].latitude,
                gpsPoints[i - 1].longitude,
                gpsPoints[i].latitude,
                gpsPoints[i].longitude,
                results,
            )
            meters += results[0]
        }
        return meters / 1000.0
    }

    private companion object {
        const val TAG = "WalkSession"
    }
}
