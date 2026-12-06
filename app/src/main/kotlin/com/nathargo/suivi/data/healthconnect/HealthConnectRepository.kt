package com.nathargo.suivi.data.healthconnect

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BasalMetabolicRateRecord
import androidx.health.connect.client.records.BloodGlucoseRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.BodyTemperatureRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeightRecord
import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.PowerRecord
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.SpeedRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.nathargo.suivi.domain.history.DailyStats
import com.nathargo.suivi.domain.history.StatsProvenance
import com.nathargo.suivi.log.SuiviLog
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Mesures corporelles les plus récentes de Health Connect (poids, taille, masse grasse). */
data class BodyMeasurements(
    val weightKg: Double?,
    val heightCm: Double?,
    val bodyFatPercent: Double?,
)

/**
 * Lecture seule Health Connect (V0.2, CDC §4.1) : historique pas / distance /
 * calories des autres apps du téléphone. Aucune écriture, aucune position GPS :
 * les données passées remplacent les estimations du téléphone sur les jours importés.
 */
@Singleton
class HealthConnectRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    /**
     * Périmètre de lecture validé par l'utilisateur (Activité, Constantes,
     * Données corporelles, Nutrition). Lecture seule ; les types non encore
     * exploités en V0.2 servent à la cartographie des sources (V1, CDC §4.6).
     */
    val requiredPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(PowerRecord::class),
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(SpeedRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(RespiratoryRateRecord::class),
        HealthPermission.getReadPermission(BloodGlucoseRecord::class),
        HealthPermission.getReadPermission(OxygenSaturationRecord::class),
        HealthPermission.getReadPermission(BodyTemperatureRecord::class),
        HealthPermission.getReadPermission(BodyFatRecord::class),
        HealthPermission.getReadPermission(BasalMetabolicRateRecord::class),
        HealthPermission.getReadPermission(WeightRecord::class),
        HealthPermission.getReadPermission(HeightRecord::class),
        HealthPermission.getReadPermission(HydrationRecord::class),
    )

    fun isAvailable(): Boolean =
        HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

    suspend fun hasAllPermissions(): Boolean {
        if (!isAvailable()) return false
        return runCatching {
            HealthConnectClient.getOrCreate(context)
                .permissionController
                .getGrantedPermissions()
                .containsAll(requiredPermissions)
        }.onFailure {
            SuiviLog.e(TAG, "lecture des permissions Health Connect impossible", it)
        }.getOrDefault(false)
    }

    /** Agrégats journaliers [from ; to] (inclus). Les erreurs par jour sont journalisées, jamais fatales. */
    suspend fun readDailyAggregates(from: LocalDate, to: LocalDate): List<DailyStats> {
        val client = HealthConnectClient.getOrCreate(context)
        val result = mutableListOf<DailyStats>()
        var date = from
        while (!date.isAfter(to)) {
            val aggregate = runCatching {
                client.aggregate(
                    AggregateRequest(
                        metrics = setOf(
                            StepsRecord.COUNT_TOTAL,
                            DistanceRecord.DISTANCE_TOTAL,
                            ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL,
                            TotalCaloriesBurnedRecord.ENERGY_TOTAL,
                            BasalMetabolicRateRecord.BASAL_CALORIES_TOTAL,
                        ),
                        timeRangeFilter = TimeRangeFilter.between(
                            date.atStartOfDay(),
                            date.plusDays(1).atStartOfDay(),
                        ),
                    ),
                )
            }.onFailure {
                SuiviLog.w(TAG, "agrégat Health Connect impossible pour $date : ${it.message}")
            }.getOrNull()

            if (aggregate != null) {
                val steps = (aggregate[StepsRecord.COUNT_TOTAL] ?: 0L).toInt()
                val distanceKm = aggregate[DistanceRecord.DISTANCE_TOTAL]?.inKilometers ?: 0.0
                val activeKcal = aggregate[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories ?: 0.0
                val totalKcal = aggregate[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories
                val basalKcal = aggregate[BasalMetabolicRateRecord.BASAL_CALORIES_TOTAL]?.inKilocalories ?: 0.0
                if (steps > 0 || distanceKm > 0.0 || activeKcal > 0.0 || basalKcal > 0.0) {
                    result.add(
                        DailyStats(
                            date = date,
                            steps = steps,
                            distanceKm = distanceKm,
                            grossKcal = totalKcal ?: (activeKcal + basalKcal),
                            netKcal = activeKcal,
                            bmrKcal = basalKcal,
                            provenance = StatsProvenance.HEALTH_CONNECT,
                        ),
                    )
                }
            }
            date = date.plusDays(1)
        }
        SuiviLog.i(TAG, "agrégats Health Connect lus : ${result.size} jours entre $from et $to")
        return result
    }

    /**
     * Dernières mesures corporelles (poids, taille, masse grasse) sur 1 an.
     * Chaque type est lu indépendamment : un échec ne bloque pas les autres.
     */
    suspend fun readLatestBodyMeasurements(): BodyMeasurements? {
        return runCatching {
            val client = HealthConnectClient.getOrCreate(context)
            val end = Instant.now()
            val filter = TimeRangeFilter.between(end.minus(365, ChronoUnit.DAYS), end)
            val weight = runCatching {
                client.readRecords(ReadRecordsRequest(WeightRecord::class, timeRangeFilter = filter))
                    .records.maxByOrNull { it.time }
            }.onFailure { SuiviLog.w(TAG, "lecture poids impossible : ${it.message}") }.getOrNull()
            val height = runCatching {
                client.readRecords(ReadRecordsRequest(HeightRecord::class, timeRangeFilter = filter))
                    .records.maxByOrNull { it.time }
            }.onFailure { SuiviLog.w(TAG, "lecture taille impossible : ${it.message}") }.getOrNull()
            val bodyFat = runCatching {
                client.readRecords(ReadRecordsRequest(BodyFatRecord::class, timeRangeFilter = filter))
                    .records.maxByOrNull { it.time }
            }.onFailure { SuiviLog.w(TAG, "lecture masse grasse impossible : ${it.message}") }.getOrNull()
            BodyMeasurements(
                weightKg = weight?.weight?.inKilograms,
                heightCm = height?.height?.inMeters?.times(100.0),
                bodyFatPercent = bodyFat?.percentage?.value,
            )
        }.onFailure {
            SuiviLog.e(TAG, "lecture des mesures corporelles Health Connect impossible", it)
        }.getOrNull()
    }

    private companion object {
        const val TAG = "HealthConnect"
    }
}
