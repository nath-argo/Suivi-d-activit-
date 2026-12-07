package com.nathargo.suivi.data.sync

import androidx.room.withTransaction
import com.nathargo.suivi.data.db.ActivitySessionEntity
import com.nathargo.suivi.data.db.SyncRecordEntity
import com.nathargo.suivi.data.db.SuiviDatabase
import com.nathargo.suivi.data.healthconnect.HealthConnectRepository
import com.nathargo.suivi.data.profile.ProfileRepository
import com.nathargo.suivi.data.stats.DailyStatsRepository
import com.nathargo.suivi.domain.activity.ActivityType
import com.nathargo.suivi.domain.history.DailyStats
import com.nathargo.suivi.log.SuiviLog
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Synchronisation automatique Health Connect (V0.2.3) : agrégats journaliers,
 * sessions d'activité, journal de synchro, pré-remplissage du profil et jour
 * courant. Idempotente (clés upsert), jamais fatale, relançable à la demande.
 */
@Singleton
class SyncManager @Inject constructor(
    private val database: SuiviDatabase,
    private val healthConnectRepository: HealthConnectRepository,
    private val statsRepository: DailyStatsRepository,
    private val activitySessionRepository: ActivitySessionRepository,
    private val syncLogRepository: SyncLogRepository,
    private val profileRepository: ProfileRepository,
) {
    data class SyncState(
        val running: Boolean = false,
        val lastSyncMillis: Long? = null,
        val importedDays: Int? = null,
        val importedSessions: Int? = null,
        val error: String? = null,
        val available: Boolean = true,
        val permissionsGranted: Boolean = false,
    )

    private val stateFlow = MutableStateFlow(SyncState())
    val state: StateFlow<SyncState> = stateFlow.asStateFlow()

    private val mutex = Mutex()

    suspend fun syncNow(days: Int = 60) {
        mutex.withLock {
            val available = healthConnectRepository.isAvailable()
            val granted = if (available) healthConnectRepository.hasEssentialPermissions() else false
            stateFlow.update { it.copy(available = available, permissionsGranted = granted) }
            if (!available || !granted) {
                // Synchro ignorée : la raison est rendue visible partout (bulle,
                // écran synchro) au lieu d'un silence que l'utilisateur lit
                // comme « le bouton ne fonctionne pas ». Seules les permissions
                // essentielles bloquent — exiger les 18 produisait un faux
                // « problème de synchro » quand l'appareil n'expose pas tous
                // les types comme accorderables.
                val reason = if (!available) {
                    "Santé Connect n'est pas disponible sur cet appareil."
                } else {
                    val grantedCount = healthConnectRepository.grantedPermissions()
                        .intersect(healthConnectRepository.essentialPermissions).size
                    val totalCount = healthConnectRepository.essentialPermissions.size
                    "Autorisations Santé Connect essentielles manquantes ($grantedCount/$totalCount) : synchronisation bloquée."
                }
                SuiviLog.i(TAG, "synchro ignorée : disponible=$available, permissions=$granted")
                stateFlow.update { it.copy(running = false, error = reason) }
                return
            }
            stateFlow.update { it.copy(running = true, error = null) }
            try {
                // Délai maximal : un appel Health Connect qui ne répond plus ne
                // doit pas verrouiller le mutex et rendre tous les boutons
                // muets pour le reste de la session.
                val (sessionCount, dayCount) = kotlinx.coroutines.withTimeout(SYNC_TIMEOUT_MS) {
                    val importedStats = statsRepository.importHealthConnectHistory(days)
                    val today = LocalDate.now()
                    val sessions = healthConnectRepository.readSessions(today.minusDays(days.toLong()), today)
                    val sessionEntities = sessions.map { activitySessionRepository.toEntity(it) }
                    val records = buildDailyRecords(importedStats) + buildSessionRecords(sessionEntities)
                    database.withTransaction {
                        activitySessionRepository.upsertAll(sessionEntities)
                        syncLogRepository.upsertAll(records)
                    }
                    prefillProfile()
                    statsRepository.refreshTodayFromHealthConnect()
                    sessions.size to importedStats.size
                }
                stateFlow.update {
                    it.copy(
                        running = false,
                        lastSyncMillis = System.currentTimeMillis(),
                        importedDays = dayCount,
                        importedSessions = sessionCount,
                        error = null,
                    )
                }
                SuiviLog.i(TAG, "synchro terminée : $dayCount jours, $sessionCount sessions")
            } catch (timeout: kotlinx.coroutines.TimeoutCancellationException) {
                SuiviLog.e(TAG, "synchronisation interrompue : délai de ${SYNC_TIMEOUT_MS / 1000} s dépassé", timeout)
                stateFlow.update {
                    it.copy(running = false, error = "Synchronisation interrompue : Santé Connect ne répond pas.")
                }
            } catch (cancellation: kotlinx.coroutines.CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                SuiviLog.e(TAG, "échec de la synchronisation Health Connect", error)
                stateFlow.update {
                    it.copy(running = false, error = error.message ?: "Erreur de synchronisation")
                }
            }
        }
    }

    /** Journal des agrégats journaliers : une ligne par type et par journée. */
    private fun buildDailyRecords(stats: List<DailyStats>): List<SyncRecordEntity> {
        val zone = ZoneId.systemDefault()
        return stats.flatMap { day ->
            val dayIso = day.date.toString()
            val startMillis = day.date.atStartOfDay(zone).toInstant().toEpochMilli()
            val endMillis = day.date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            listOf(
                SyncRecordEntity(
                    uid = "STEPS|$dayIso",
                    type = SyncRecordType.STEPS.name,
                    day = dayIso,
                    startMillis = startMillis,
                    endMillis = endMillis,
                    valueText = "%,d pas".format(Locale.FRANCE, day.steps),
                    dataOrigin = AGGREGATE_ORIGIN,
                ),
                SyncRecordEntity(
                    uid = "DISTANCE|$dayIso",
                    type = SyncRecordType.DISTANCE.name,
                    day = dayIso,
                    startMillis = startMillis,
                    endMillis = endMillis,
                    valueText = "%.2f km".format(Locale.FRANCE, day.distanceKm),
                    dataOrigin = AGGREGATE_ORIGIN,
                ),
                SyncRecordEntity(
                    uid = "CALORIES|$dayIso",
                    type = SyncRecordType.CALORIES.name,
                    day = dayIso,
                    startMillis = startMillis,
                    endMillis = endMillis,
                    valueText = "%.0f kcal (total)".format(Locale.FRANCE, day.totalKcal),
                    dataOrigin = AGGREGATE_ORIGIN,
                ),
            )
        }
    }

    /** Journal des sessions : une ligne par session importée. */
    private fun buildSessionRecords(sessions: List<ActivitySessionEntity>): List<SyncRecordEntity> =
        sessions.map { session ->
            val type = runCatching { ActivityType.valueOf(session.typeName) }.getOrDefault(ActivityType.OTHER)
            val minutes = (session.endMillis - session.startMillis) / 60000
            SyncRecordEntity(
                uid = "SESSION|${session.id}",
                type = SyncRecordType.SESSION.name,
                day = session.day,
                startMillis = session.startMillis,
                endMillis = session.endMillis,
                valueText = type.label + (session.title.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "") +
                    " · $minutes min",
                dataOrigin = session.dataOrigin,
            )
        }

    /** Pré-remplit poids / taille / masse grasse depuis Health Connect si absents du profil. */
    private suspend fun prefillProfile() {
        val measurements = healthConnectRepository.readLatestBodyMeasurements() ?: return
        profileRepository.prefillFromHealthConnect(
            weightKg = measurements.weightKg,
            heightCm = measurements.heightCm,
            bodyFatPercent = measurements.bodyFatPercent,
        )
    }

    private companion object {
        const val TAG = "SyncManager"

        /** Durée maximale d'une synchro avant interruption explicite. */
        const val SYNC_TIMEOUT_MS = 60_000L

        /** Les agrégats journaliers mélangent toutes les provenances : origine générique tracée. */
        const val AGGREGATE_ORIGIN = "health-connect"
    }
}
