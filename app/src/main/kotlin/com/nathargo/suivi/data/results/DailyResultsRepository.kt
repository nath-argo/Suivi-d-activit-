package com.nathargo.suivi.data.results

import com.nathargo.suivi.data.db.SuiviDatabase
import com.nathargo.suivi.data.sync.ActivitySessionRepository
import com.nathargo.suivi.domain.activity.ActivityType
import com.nathargo.suivi.domain.results.Consolidation
import com.nathargo.suivi.domain.results.DailyResult
import com.nathargo.suivi.log.SuiviLog
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.firstOrNull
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
    private val profileRepository: com.nathargo.suivi.data.profile.ProfileRepository,
) {
    private val dailyStatsDao = database.dailyStatsDao()
    private val sessionDao = activitySessionRepository

    /** Horloge : re-diffuse l'heure chaque minute (BMR du jour lissé par demi-heure). */
    private val minuteClock = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(60_000L)
        }
    }

    /** Résultats consolidés sur une plage de jours [from ; to] inclus. */
    fun observeRange(from: LocalDate, to: LocalDate): Flow<List<DailyResult>> {
        val days = dailyStatsDao.observeBetween(from.toString(), to.toString())
        val sessions = sessionDao.observeBetweenDays(from, to)
        return combine(days, sessions, minuteClock) { statRows, sessionRows, _ ->
            val today = LocalDate.now()
            val minuteOfDay = LocalTime.now().let { it.hour * 60 + it.minute }
            val byDay = sessionRows.groupBy { it.day }
            statRows.map { row ->
                val result = consolidate(row, byDay[row.date].orEmpty())
                if (row.date == today.toString()) {
                    Consolidation.prorateBmrToDayProgress(result, minuteOfDay)
                } else {
                    result
                }
            }
        }
    }

    fun observeDay(day: LocalDate): Flow<DailyResult?> =
        observeRange(day, day).map { it.firstOrNull() }

    private suspend fun consolidate(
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
                avgSpeedKmh = entity.avgSpeedKmh,
            )
        }
        val profile = profileRepository.profile.firstOrNull()
        val result = Consolidation.consolidate(
            day = importedDay,
            sessions = sessionInfos,
            weightKg = profile?.weightKg,
            bmrPerHour = profile?.let { com.nathargo.suivi.domain.calories.Bmr.hourly(it) } ?: 0.0,
            heightCm = profile?.heightCm,
        )
        // BMR (règle D3) : si l'utilisateur a renseigné sa masse grasse, la
        // formule Katch-McArdle (basée sur la masse maigre) prime — plus juste
        // pour une masse musculaire importante que la valeur des sources.
        // Sinon : valeur publiée par Santé Connect si présente, sinon calcul
        // Mifflin-St Jeor depuis le profil.
        if (profile != null && profile.bodyFatPercent != null && profile.weightKg > 0.0) {
            return result.copy(bmrKcal = com.nathargo.suivi.domain.calories.Bmr.daily(profile))
        }
        if (result.bmrKcal <= 0.0 && profile != null && profile.weightKg > 0.0) {
            SuiviLog.i(TAG, "BMR importé absent pour ${row.date} : calcul depuis le profil")
            return result.copy(bmrKcal = com.nathargo.suivi.domain.calories.Bmr.daily(profile))
        }
        return result
    }

    companion object {
        private const val TAG = "DailyResults"
    }
}
