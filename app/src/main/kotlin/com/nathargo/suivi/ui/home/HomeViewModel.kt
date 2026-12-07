package com.nathargo.suivi.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nathargo.suivi.data.db.ActivitySessionEntity
import com.nathargo.suivi.data.healthconnect.HealthConnectRepository
import com.nathargo.suivi.data.objectives.ObjectivesRepository
import com.nathargo.suivi.data.profile.ProfileRepository
import com.nathargo.suivi.data.results.DailyResultsRepository
import com.nathargo.suivi.data.steps.DailyStepsRepository
import com.nathargo.suivi.data.steps.StepSensorState
import com.nathargo.suivi.data.sync.ActivitySessionRepository
import com.nathargo.suivi.data.stats.DailyStatsRepository
import com.nathargo.suivi.data.sync.SyncManager
import com.nathargo.suivi.data.sync.SyncManager.SyncState
import com.nathargo.suivi.domain.activity.SportDays
import com.nathargo.suivi.domain.results.DailyResult
import com.nathargo.suivi.domain.steps.StepMetrics
import com.nathargo.suivi.domain.model.Profile
import com.nathargo.suivi.log.SuiviLog
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HealthConnectState(
    val available: Boolean = false,
    val permissionsGranted: Boolean = false,
    val error: String? = null,
)

data class HomeUiState(
    val profile: Profile? = null,
    val todayResult: DailyResult? = null,
    val sensorState: StepSensorState = StepSensorState.Unavailable,
    val healthConnect: HealthConnectState = HealthConnectState(),
    /** Jours de sport (hors marche / randonnée) de la semaine en cours, lundi → dimanche. */
    val sportDays: Int = 0,
    val sportDayLabels: List<String> = emptyList(),
    /** Activités de la journée (marche quotidienne incluse), sous les tuiles. */
    val todayActivities: List<TodayActivityRow> = emptyList(),
    /** Objectifs définis par l'utilisateur (rappel affiché dans les tuiles). */
    val objectives: ObjectivesState = ObjectivesState(),
)

/** Objectifs utilisés par les tuiles (0 = non défini, aucun rappel affiché). */
data class ObjectivesState(
    val dailySteps: Int = 0,
    val dailyDistanceKm: Double = 0.0,
    val dailyKcal: Double = 0.0,
    val weeklySportDays: Int = 0,
)

/**
 * Une ligne de la liste « Activités du jour » : soit une session importée
 * (course, vélo, muscu…), soit la marche quotidienne du téléphone (estimation).
 */
data class TodayActivityRow(
    val label: String,
    /** Nom du type d'activité (icône stable par sport). */
    val typeName: String,
    /** Id de session Health Connect pour ouvrir la fiche d'activité (null = marche). */
    /** « 07:32 → 08:15 » pour une session, « Journée » pour la marche quotidienne. */
    val sessionId: String?,
    val timeText: String,
    /** Durée (« 1 h 05 », « 42 min »), vide pour la marche quotidienne. */
    val durationText: String,
    val distanceKm: Double,
    val kcal: Double,
    val steps: Int?,
    val avgSpeedKmh: Double,
    val isSport: Boolean,
    /** Vrai si la ligne est une estimation téléphone (marche quotidienne). */
    val estimated: Boolean,
)

/**
 * Une séance sportive de la semaine (hors marche / randonnée) listée dans
 * la carte « Sport cette semaine » : type, jour, horaire, distance, calories.
 */
data class SportWeekRow(
    val sessionId: String,
    val label: String,
    /** Nom du type d'activité (icône stable par sport). */
    val typeName: String,
    val dayLabel: String,
    val timeText: String,
    val distanceKm: Double,
    val kcal: Double,
    val steps: Int,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    dailyResultsRepository: DailyResultsRepository,
    dailyStepsRepository: DailyStepsRepository,
    private val dailyStatsRepository: DailyStatsRepository,
    private val activitySessionRepository: ActivitySessionRepository,
    private val healthConnectRepository: HealthConnectRepository,
    private val objectivesRepository: ObjectivesRepository,
    private val syncManager: SyncManager,
) : ViewModel() {

    val healthConnectPermissions: Set<String> = healthConnectRepository.requiredPermissions

    val syncState: StateFlow<SyncState> = syncManager.state

    private val healthConnect = MutableStateFlow(HealthConnectState())

    /** Ancre du lundi de la semaine courante, recalculée chaque jour (minuit passé). */
    private val mondayAnchor = flow {
        while (true) {
            val today = LocalDate.now()
            emit(today.with(DayOfWeek.MONDAY))
            val nextDayStart = today.plusDays(1).atStartOfDay(ZoneId.systemDefault())
            val millis = Duration.between(ZonedDateTime.now(ZoneId.systemDefault()), nextDayStart)
                .toMillis()
                .coerceIn(60_000L, 24L * 60 * 60 * 1000)
            delay(millis)
        }
    }

    private val weekSessions = mondayAnchor.flatMapLatest { monday ->
        activitySessionRepository.observeBetweenDays(monday, monday.plusDays(6))
    }

    /**
     * Ancre du jour courant, réémise à chaque changement de jour (minuit local) :
     * sans elle, la tuile « aujourd'hui » continue d'afficher la veille si le
     * process vit après 00 h 00 (même mécanisme que mondayAnchor).
     */
    private val dayAnchor = flow {
        while (true) {
            val today = LocalDate.now()
            emit(today)
            val nextDayStart = today.plusDays(1).atStartOfDay(ZoneId.systemDefault())
            val millis = Duration.between(ZonedDateTime.now(ZoneId.systemDefault()), nextDayStart)
                .toMillis()
                .coerceIn(60_000L, 24L * 60 * 60 * 1000)
            delay(millis)
        }
    }

    private val todayResults = dayAnchor.flatMapLatest { day ->
        dailyResultsRepository.observeDay(day)
    }

    private val baseState: StateFlow<HomeUiState> = combine(
        todayResults,
        profileRepository.profile,
        dailyStepsRepository.observe(),
        healthConnect,
        weekSessions,
    ) { todayResult, profile, stepsState, hc, sessions ->
        val sessionDays = sessions.map { session ->
            SportDays.SessionDay(
                date = Instant.ofEpochMilli(session.startMillis)
                    .atZone(ZoneId.systemDefault()).toLocalDate(),
                type = activitySessionRepository.typeOf(session),
            )
        }
        val dayFormatter = DateTimeFormatter.ofPattern("EEE d", Locale.FRANCE)
        HomeUiState(
            todayActivities = buildTodayActivities(todayResult, profile, sessions),
            profile = profile,
            todayResult = todayResult,
            sensorState = stepsState.sensorState,
            healthConnect = hc,
            sportDays = SportDays.count(sessionDays),
            sportDayLabels = sessionDays
                .filter { it.type.isSport }
                .map { it.date }
                .distinct()
                .sorted()
                .map(dayFormatter::format),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    val uiState: StateFlow<HomeUiState> = combine(baseState, objectivesRepository.objectives) {
        base,
        objectives,
        ->
        base.copy(
            objectives = ObjectivesState(
                dailySteps = objectives.dailySteps,
                dailyDistanceKm = objectives.dailyDistanceKm,
                dailyKcal = objectives.dailyKcal,
                weeklySportDays = objectives.weeklySportDays,
            ),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    /**
     * Activités du jour : sessions importées (heure début-fin, distance,
     * calories) puis la marche quotidienne du téléphone, estimée (règle D4 :
     * les pas des sessions sportives ne sont pas recomptés dans la marche).
     */
    private fun buildTodayActivities(
        todayResult: DailyResult?,
        profile: Profile?,
        weekSessions: List<ActivitySessionEntity>,
    ): List<TodayActivityRow> {
        val today = LocalDate.now().toString()
        val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)
        val zone = ZoneId.systemDefault()

        // Du plus récent au plus ancien sur la journée.
        val sessionRows = weekSessions
            .filter { it.day == today }
            .sortedByDescending { it.startMillis }
            .map { session ->
                val type = activitySessionRepository.typeOf(session)
                val start = Instant.ofEpochMilli(session.startMillis).atZone(zone)
                val end = Instant.ofEpochMilli(session.endMillis).atZone(zone)
                TodayActivityRow(
                    label = session.title.takeIf { it.isNotBlank() } ?: type.label,
                    sessionId = session.id,
                    timeText = "%s → %s".format(
                        Locale.FRANCE,
                        timeFormatter.format(start),
                        timeFormatter.format(end),
                    ),
                    durationText = durationText(session.endMillis - session.startMillis),
                    distanceKm = session.distanceKm,
                    kcal = session.activeKcal.takeIf { it > 0.0 } ?: session.totalKcal,
                    steps = session.steps.takeIf { it > 0 },
                    avgSpeedKmh = session.avgSpeedKmh,
                    isSport = type.isSport,
                    estimated = false,
                    typeName = type.name,
                )
            }

        val result = todayResult ?: return sessionRows
        if (result.walkingSteps <= 0) return sessionRows

        val walkingDistanceKm = profile?.heightCm
            ?.takeIf { it > 0.0 }
            ?.let { StepMetrics.distanceKm(result.walkingSteps, it) }
            ?: 0.0
        // Calories de marche estimées : activité nette du jour moins les
        // sessions sportives (jamais comptées deux fois, règle C2/D4).
        val walkingKcal = (result.netKcal - result.sportKcal).coerceAtLeast(0.0)

        // La marche du quotidien est récapitulée en tête de liste, avant
        // les séances importées.
        return listOf(
            TodayActivityRow(
                label = "Marche (journée, hors séances)",
                typeName = "WALKING",
                sessionId = null,
                timeText = "Journée",
                durationText = "",
                distanceKm = walkingDistanceKm,
                kcal = walkingKcal,
                steps = result.walkingSteps,
                avgSpeedKmh = 0.0,
                isSport = false,
                estimated = true,
            ),
        ) + sessionRows
    }

    /** Durée lisible : « 1 h 05 » au-delà d'une heure, sinon « 42 min ». */
    private fun durationText(durationMillis: Long): String {
        val minutes = (durationMillis / 60_000L).coerceAtLeast(0L)
        return if (minutes >= 60L) {
            "%d h %02d".format(Locale.FRANCE, minutes / 60L, minutes % 60L)
        } else {
            "$minutes min"
        }
    }

    init {
        refreshHealthConnectState()
        // Rafraîchissement périodique du jour courant depuis Health Connect :
        // la priorité est donnée à l'import (une seule source de référence),
        // mais les sources publient le jour en cours avec du retard — sans ce
        // rafraîchissement, les tuiles restaient figées jusqu'à la prochaine
        // synchro manuelle (compteur « qui ne s'actualise plus »).
        viewModelScope.launch {
            while (true) {
                kotlinx.coroutines.delay(REFRESH_TODAY_INTERVAL_MS)
                runCatching { dailyStatsRepository.refreshTodayFromHealthConnect() }
                    .onFailure { SuiviLog.w(TAG, "rafraîchissement du jour impossible : ${it.message}") }
            }
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            runCatching { syncManager.syncNow() }
                .onFailure { SuiviLog.e(TAG, "synchro manuelle impossible", it) }
        }
    }

    fun refreshHealthConnectState() {
        viewModelScope.launch {
            val available = healthConnectRepository.isAvailable()
            val granted = if (available) healthConnectRepository.hasEssentialPermissions() else false
            healthConnect.update { it.copy(available = available, permissionsGranted = granted) }
            if (available && granted) {
                syncNow()
            }
        }
    }

    fun onHealthConnectPermissionsResult(granted: Set<String>) {
        viewModelScope.launch {
            val missingEssential = healthConnectRepository.essentialPermissions - granted
            if (missingEssential.isNotEmpty()) {
                SuiviLog.w(TAG, "permissions Health Connect essentielles manquantes : $missingEssential")
                healthConnect.update {
                    it.copy(permissionsGranted = false, error = "Autorisations Santé Connect essentielles manquantes")
                }
                return@launch
            }
            healthConnect.update { it.copy(permissionsGranted = true, error = null) }
            syncNow()
        }
    }

    private companion object {
        const val TAG = "HomeVM"

        /** Période entre deux rafraîchissements du jour courant (3 min). */
        const val REFRESH_TODAY_INTERVAL_MS = 3 * 60_000L
    }
}
