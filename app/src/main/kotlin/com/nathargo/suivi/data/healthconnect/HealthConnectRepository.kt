package com.nathargo.suivi.data.healthconnect

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BasalMetabolicRateRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.nathargo.suivi.domain.history.DailyStats
import com.nathargo.suivi.domain.history.StatsProvenance
import com.nathargo.suivi.log.SuiviLog
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lecture seule Health Connect (V0.2, CDC §4.1) : historique pas / distance /
 * calories des autres apps du téléphone. Aucune écriture, aucune position GPS :
 * les données passées remplacent les estimations du téléphone sur les jours importés.
 */
@Singleton
class HealthConnectRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val requiredPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(BasalMetabolicRateRecord::class),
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

    private companion object {
        const val TAG = "HealthConnect"
    }
}
