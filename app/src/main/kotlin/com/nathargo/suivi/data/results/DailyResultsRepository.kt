package com.nathargo.suivi.data.results

import com.nathargo.suivi.data.db.SuiviDatabase
import com.nathargo.suivi.data.sync.ActivitySessionRepository
import com.nathargo.suivi.domain.activity.ActivityType
import com.nathargo.suivi.domain.results.Consolidation
import com.nathargo.suivi.domain.results.DailyResult
import com.nathargo.suivi.log.SuiviLog
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * Couche résultat (CDC D2) : lit les données brutes importées (agrégats
 * journaliers + sessions) et produit les [DailyResult] consolidés, seuls
 * utilisés par les analyses, stats et affichages. La consolidation est une
 * fonction pure du domaine — ce dépôt ne fait qu'alimenter et diffuser.
 */
@Singleton
class DailyResultsRepository @Inject constructor(
    database: SuiviDatabase,
    activitySessionRepository: ActivitySessionRepository,
) {
    private val dailyStatsDao = database.dailyStatsDao()
    private val sessionDao = activitySessionRepository

    /** Résultats consolidés sur une plage de jours [from ; to] inclus. */
    fun observeRange(from: LocalDate, to: LocalDate): Flow<List<DailyResult>> {
        val days = dailyStatsDao.observeBetween(from.toString(), to.toString())
        val sessions = sessionDao.observeBetweenDays(from, to)
        return combine(days, sessions) { statRows, sessionRows ->
            val byDay = sessionRows.groupBy { it.day }
            statRows.map { row ->
                consolidate(row, byDay[row.date].orEmpty())
            }
        }
    }

    fun observeDay(day: LocalDate): Flow<DailyResult?> =
        observeRange(day, day).map { it.firstOrNull() }

    private fun consolidate(
        row: com.nathargo.suivi.data.db.DailyStatsEntity,
        sessions: List<com.nathargo.suivi.data.db.ActivitySessionEntity>,
    ): DailyResult {
        val importedDay = Consolidation.ImportedDay(
            date = runCatching { LocalDate.parse(row.date) }.getOrElse { d ->
                SuiviLog.w("DailyResults", "date invalide « ${row.date} » : $d")
                LocalDate.MIN
            },
            steps = row.steps,
            distanceKm = row.distanceKm,
            netKcal = row.netKcal,
            grossKcal = row.grossKcal,
            bmrKcal = row.bmrKcal,
            provenanceLabel = row.provenance,
        )
        val sessionInfos = sessions.map { entity ->
            Consolidation.SessionInfo(
                startMillis = entity.startMillis,
                endMillis = entity.endMillis,
                type = runCatching { ActivityType.valueOf(entity.typeName) }
                    .getOrElse { ActivityType.OTHER },
                steps = entity.steps,
                distanceKm = entity.distanceKm,
                activeKcal = entity.activeKcal,
                totalKcal = entity.totalKcal,
                origin = entity.dataOrigin,
            )
        }
        return Consolidation.consolidate(importedDay, sessionInfos)
    }

    companion object {
        private const val TAG = "DailyResults"
    }
}
