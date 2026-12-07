package com.nathargo.suivi.data.stats

import androidx.room.withTransaction
import com.nathargo.suivi.data.db.DailyStatsEntity
import com.nathargo.suivi.data.db.SuiviDatabase
import com.nathargo.suivi.data.healthconnect.HealthConnectRepository
import com.nathargo.suivi.data.profile.ProfileRepository
import com.nathargo.suivi.data.steps.DailyStepsRepository
import com.nathargo.suivi.data.steps.DailyStepsState
import com.nathargo.suivi.data.steps.StepSensorState
import com.nathargo.suivi.di.ApplicationScope
import com.nathargo.suivi.domain.calories.Bmr
import com.nathargo.suivi.domain.calories.ContinuousWalk
import com.nathargo.suivi.domain.history.DailyStats
import com.nathargo.suivi.domain.history.StatsProvenance
import com.nathargo.suivi.domain.model.Profile
import com.nathargo.suivi.domain.results.DayLinePolicy
import com.nathargo.suivi.domain.steps.StepMetrics
import com.nathargo.suivi.log.SuiviLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Statistiques journalières persistées (Room), base des écrans de détail.
 * - Aujourd'hui : recalcul continu depuis le podomètre du téléphone (estimation
 *   continue, fonctions pures du domaine), réécrite à chaque mise à jour des pas.
 * - Jours passés : importés depuis Health Connect (lecture seule), remplaçant
 *   les estimations du téléphone ; l'import n'écrase jamais le jour courant.
 * Idempotent : chaque écriture recalcule la ligne entière depuis les mêmes entrées.
 */
@Singleton
class DailyStatsRepository @Inject constructor(
    private val database: SuiviDatabase,
    private val dailyStepsRepository: DailyStepsRepository,
    private val profileRepository: ProfileRepository,
    private val healthConnectRepository: HealthConnectRepository,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val dao = database.dailyStatsDao()

    fun observeRange(from: LocalDate, to: LocalDate): Flow<List<DailyStats>> =
        dao.observeBetween(from.toString(), to.toString()).map { rows -> rows.map { it.toDomain() } }

    fun observeDay(date: LocalDate): Flow<List<DailyStats>> = observeRange(date, date)

    suspend fun todayStats(): DailyStats? = dao.byDate(LocalDate.now().toString())?.toDomain()

    /**
     * Flux de recalcul du jour courant : collecté au niveau application,
     * il maintient la ligne du jour à jour dès qu'un pas ou le profil change.
     */
    fun todayPhoneUpdates(): Flow<Unit> = combine(
        dailyStepsRepository.observe(),
        profileRepository.profile,
    ) { stepsState, profile ->
        recomputeToday(stepsState, profile)
        Unit
    }

    private suspend fun recomputeToday(stepsState: DailyStepsState, profile: Profile?) {
        if (stepsState.sensorState !is StepSensorState.Reading) return
        // Priorité à l'import filtré (une seule source de référence, D10) : si
        // la journée est couverte par Santé Connect ET que sa ligne est fraîche
        // (réécrite par le rafraîchissement périodique), le téléphone ne la
        // réécrit pas. Une ligne HC qui n'est plus mise à jour pendant la
        // fenêtre de fraîcheur signifie que Santé Connect n'a rien de plus
        // récent : le podomètre reprend le comptage, sinon les indicateurs du
        // jour resteraient figés sur la valeur du matin toute la journée.
        val existing = dao.byDate(LocalDate.now().toString())
        if (existing != null && existing.provenance == StatsProvenance.HEALTH_CONNECT.name &&
            (existing.steps > 0 || existing.netKcal > 0.0) &&
            DayLinePolicy.healthConnectLineIsFresh(
                updatedAtMillis = existing.updatedAtMillis,
                nowMillis = System.currentTimeMillis(),
                freshWindowMillis = HC_LINE_FRESH_WINDOW_MS,
            )
        ) {
            return
        }
        val today = LocalDate.now()
        val steps = stepsState.steps

        val estimate = if (profile != null && steps > 0) {
            ContinuousWalk.estimate(
                steps = steps,
                strideMeters = StepMetrics.strideMeters(profile.heightCm),
                weightKg = profile.weightKg,
                bmrPerHour = Bmr.hourly(profile),
            )
        } else {
            ContinuousWalk.Estimate(0.0, 0.0, 0.0, 0.0)
        }

        dao.upsert(
            DailyStatsEntity(
                date = today.toString(),
                steps = steps,
                distanceKm = estimate.distanceKm,
                grossKcal = estimate.grossKcal,
                netKcal = estimate.netKcal,
                bmrKcal = profile?.let { Bmr.daily(it) } ?: 0.0,
                provenance = StatsProvenance.PHONE.name,
                updatedAtMillis = System.currentTimeMillis(),
            ),
        )
    }

    /**
     * Jour courant depuis Health Connect (source de référence filtrée, idem
     * Google Health) : la donnée importée remplace l'estimation téléphone dès
     * qu'elle existe — c'est la même donnée que les graphiques et les bulles.
     * Idempotent : réécrit toujours depuis les mêmes entrées (CDC §0).
     */
    suspend fun refreshTodayFromHealthConnect() {
        val today = LocalDate.now()
        val todayStats = healthConnectRepository.readDailyAggregates(today, today).firstOrNull() ?: return
        // Un agrégat vide (0 pas, 0 km, 0 kcal) ne doit jamais écraser une ligne
        // existante : les sources publient le jour courant avec du retard, et
        // l'écrasement provoquait une remise à zéro visible du compteur.
        val hasData = todayStats.steps > 0 || todayStats.distanceKm > 0.0 ||
            todayStats.netKcal > 0.0 || todayStats.grossKcal > 0.0
        if (!hasData) {
            SuiviLog.i(TAG, "agrégat du jour vide côté Health Connect : ligne conservée")
            return
        }
        dao.upsert(todayStats.toEntity())
        SuiviLog.i(TAG, "jour courant récupéré depuis Health Connect : ${todayStats.steps} pas")
    }

    /**
     * Import de l'historique Health Connect (lecture seule) : [days] jours passés,
     * sans jamais toucher la ligne du jour (calculée par le téléphone).
     * @return les jours importés (pour le journal de synchro)
     */
    suspend fun importHealthConnectHistory(days: Int): List<DailyStats> {
        require(days in 1..365) { "import Health Connect : nombre de jours hors plage [1 ; 365] : $days" }
        val end = LocalDate.now().minusDays(1)
        val start = end.minusDays(days.toLong() - 1)
        val stats = healthConnectRepository.readDailyAggregates(start, end)
        val importedDates = stats.map { it.date.toString() }.toSet()
        database.withTransaction {
            // Purge des anciennes lignes importées hors source de référence
            // (ex. valeurs gonflées par l'ancien double comptage) : un jour
            // sans source de référence redevient « pas de donnée », jamais une somme.
            dao.between(start.toString(), end.toString())
                .filter { it.provenance != StatsProvenance.PHONE.name && it.date !in importedDates }
                .forEach { dao.deleteByDate(it.date) }
            dao.upsertAll(stats.map { it.toEntity() })
        }
        SuiviLog.i(TAG, "import Health Connect terminé : ${stats.size} jours")
        return stats
    }

    private fun DailyStatsEntity.toDomain() = DailyStats(
        date = LocalDate.parse(date),
        steps = steps,
        distanceKm = distanceKm,
        grossKcal = grossKcal,
        netKcal = netKcal,
        bmrKcal = bmrKcal,
        provenance = runCatching { StatsProvenance.valueOf(provenance) }.getOrDefault(StatsProvenance.PHONE),
    )

    private fun DailyStats.toEntity() = DailyStatsEntity(
        date = date.toString(),
        steps = steps,
        distanceKm = distanceKm,
        grossKcal = grossKcal,
        netKcal = netKcal,
        bmrKcal = bmrKcal,
        provenance = provenance.name,
        updatedAtMillis = System.currentTimeMillis(),
    )

    private companion object {
        const val TAG = "DailyStats"

        /** Fenêtre de fraîcheur d'une ligne du jour d'origine Santé Connect : 3 ticks
         * du rafraîchissement (3 min) + marge. Au-delà, le téléphone reprend le jour. */
        const val HC_LINE_FRESH_WINDOW_MS = 10 * 60_000L
    }
}
