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
import com.nathargo.suivi.domain.activity.ActivityType
import com.nathargo.suivi.domain.calories.WalkingCalories
import com.nathargo.suivi.domain.history.TimedValue
import com.nathargo.suivi.domain.results.DailyResult
import com.nathargo.suivi.domain.model.Profile
import com.nathargo.suivi.domain.steps.StepLaps
import com.nathargo.suivi.domain.steps.StepMetrics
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
import kotlinx.coroutines.flow.firstOrNull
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
    /** Calories nettes d'activité (s'additionnent au BMR horaire). */
    val kcal: Double,
    val steps: Int?,
    val avgSpeedKmh: Double,
    val isSport: Boolean,
    /** Vrai si la ligne est une estimation téléphone (marche quotidienne). */
    val estimated: Boolean,
    /** Début de la période (tri de la liste du plus récent au plus ancien). */
    val startMillis: Long = 0L,
    /** Calories brutes de la source (BMR inclus) ; 0 si inconnu. */
    val kcalGross: Double = 0.0,
    /** Uid de la ligne pour la correction manuelle (null = non modifiable). */
    val overrideUid: String? = null,
    /** Fin de la période (pré-remplissage du dialogue de correction). */
    val endMillis: Long = 0L,
    /** Vrai si une correction manuelle est appliquée sur cette ligne. */
    val edited: Boolean = false,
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
    private val manualOverrideRepository: com.nathargo.suivi.data.edits.ManualOverrideRepository,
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

    /** Corrections manuelles du jour (horaire/distance), par uid de ligne. */
    private val todayOverrides = dayAnchor.flatMapLatest { day ->
        manualOverrideRepository.observeDay(day)
    }

    /**
     * Timeline du jour (laps de pas + distance mesurée) : relue à chaque
     * changement de jour et à chaque mise à jour des séances (donc après
     * chaque synchro). Découplée de l'état principal avec une valeur initiale
     * null : les tuiles et les totaux ne doivent JAMAIS attendre la lecture
     * Santé Connect pour s'afficher (un appel lent ou suspendu ne peut plus
     * bloquer l'émission de l'état — régression V1.16).
     */
    private val todayTimeline: StateFlow<HealthConnectRepository.DayTimeline?> =
        combine(dayAnchor, weekSessions) { day, _ -> day }
            .flatMapLatest { day ->
                flow {
                    val timeline = kotlinx.coroutines.withTimeoutOrNull(5_000L) {
                        runCatching { healthConnectRepository.readDayTimeline(day) }
                            .onFailure { SuiviLog.w("HomeVM", "timeline $day indisponible : ${it.message}") }
                            .getOrNull()
                    }
                    emit(timeline)
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = null,
            )

    private val baseState: StateFlow<HomeUiState> = combine(
        todayResults,
        profileRepository.profile,
        dailyStepsRepository.observe(),
        healthConnect,
        combine(weekSessions, todayTimeline, todayOverrides) { sessions, timeline, overrides ->
            Triple(sessions, timeline, overrides)
        },
    ) { todayResult, profile, stepsState, hc, (sessions, timeline, overrides) ->
        val sessionDays = sessions.map { session ->
            SportDays.SessionDay(
                date = Instant.ofEpochMilli(session.startMillis)
                    .atZone(ZoneId.systemDefault()).toLocalDate(),
                type = activitySessionRepository.typeOf(session),
            )
        }
        val dayFormatter = DateTimeFormatter.ofPattern("EEE d", Locale.FRANCE)
        HomeUiState(
            todayActivities = buildTodayActivities(todayResult, profile, sessions, timeline, overrides),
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
     * Activités du jour, sans aucun doublon ni superposition horaire :
     * 1. « Marche quotidienne total » (recap de la couche résultat : pas,
     *    distance, kcal nettes de tous les laps de marche) ;
     * 2. les activités ligne par ligne, du plus récent au plus ancien :
     *    chaque lap de marche (début-fin, pas, kcal, distance) et chaque
     *    séance importée (nom, début-fin, kcal, distance) — un lap couvert
     *    par une séance n'est jamais répété, la séance le représente.
     */
    private fun buildTodayActivities(
        todayResult: DailyResult?,
        profile: Profile?,
        weekSessions: List<ActivitySessionEntity>,
        timeline: HealthConnectRepository.DayTimeline?,
        overrides: Map<String, com.nathargo.suivi.data.db.ActivityOverrideEntity>,
    ): List<TodayActivityRow> = runCatching {
        buildTodayActivitiesInternal(todayResult, profile, weekSessions, timeline, overrides)
    }.getOrElse { failure ->
        // Repli : un cas limite de parsing des laps ne doit jamais priver
        // l'utilisateur des tuiles ni de la liste (séances seules).
        SuiviLog.e("HomeVM", "liste activités du jour en repli", failure)
        buildSessionRows(
            weekSessions.filter { it.day == LocalDate.now().toString() },
            profile,
            overrides,
            bmrPerHour(todayResult),
        )
    }

    /** BMR horaire du jour (calories nettes = brut − BMR de la période). */
    private fun bmrPerHour(todayResult: DailyResult?): Double =
        (todayResult?.bmrKcal ?: 0.0) / 24.0

    /**
     * Séances importées du jour (lignes de repli comme de liste normale).
     * Correction manuelle appliquée : horaire et distance remplacés, calories
     * recalculées (règle R5.2 : net + brut, D5 pour le sport).
     */
    private fun buildSessionRows(
        todaySessions: List<ActivitySessionEntity>,
        profile: Profile?,
        overrides: Map<String, com.nathargo.suivi.data.db.ActivityOverrideEntity>,
        bmrHour: Double = 0.0,
    ): List<TodayActivityRow> {
        val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)
        val zone = ZoneId.systemDefault()
        val weightKg = profile?.weightKg?.takeIf { it > 0.0 }

        // Séances importées du jour, du plus récent au plus ancien. Le pas
        // n'est affiché que pour la famille marche (marche, randonnée) : pour
        // les autres entraînements il doublonne le podomètre du téléphone.
        return todaySessions
            .sortedByDescending { it.startMillis }
            .map { session ->
                val type = activitySessionRepository.typeOf(session)
                val override = overrides["SESSION|${session.id}"]
                val startMillis = override?.startMillis ?: session.startMillis
                val endMillis = override?.endMillis ?: session.endMillis
                val distanceKm = override?.distanceKm ?: session.distanceKm
                val sessionInfo = com.nathargo.suivi.domain.results.Consolidation.SessionInfo(
                    startMillis = startMillis,
                    endMillis = endMillis,
                    type = type,
                    steps = session.steps,
                    distanceKm = distanceKm,
                    activeKcal = session.activeKcal,
                    totalKcal = session.totalKcal,
                    origin = session.dataOrigin,
                    avgSpeedKmh = session.avgSpeedKmh.takeIf { override == null } ?: 0.0,
                )
                val (net, brut) = com.nathargo.suivi.domain.results.Consolidation.sessionDisplayKcal(
                    sessionInfo,
                    weightKg,
                    bmrHour,
                )
                val start = Instant.ofEpochMilli(startMillis).atZone(zone)
                val end = Instant.ofEpochMilli(endMillis).atZone(zone)
                TodayActivityRow(
                    label = session.title.takeIf { it.isNotBlank() } ?: type.label,
                    sessionId = session.id,
                    timeText = "%s → %s".format(
                        Locale.FRANCE,
                        timeFormatter.format(start),
                        timeFormatter.format(end),
                    ),
                    durationText = durationText(endMillis - startMillis),
                    distanceKm = distanceKm,
                    kcal = net,
                    steps = session.steps.takeIf { it > 0 && type.isWalkingFamily() },
                    avgSpeedKmh = if (distanceKm > 0.0 && endMillis > startMillis) {
                        distanceKm / ((endMillis - startMillis) / 3_600_000.0)
                    } else {
                        session.avgSpeedKmh
                    },
                    isSport = type.isSport,
                    estimated = false,
                    typeName = type.name,
                    startMillis = startMillis,
                    kcalGross = brut,
                    overrideUid = "SESSION|${session.id}",
                    endMillis = endMillis,
                    edited = override != null,
                )
            }
    }

    private fun buildTodayActivitiesInternal(
        todayResult: DailyResult?,
        profile: Profile?,
        weekSessions: List<ActivitySessionEntity>,
        timeline: HealthConnectRepository.DayTimeline?,
        overrides: Map<String, com.nathargo.suivi.data.db.ActivityOverrideEntity>,
    ): List<TodayActivityRow> {
        val today = LocalDate.now().toString()
        val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)
        val zone = ZoneId.systemDefault()
        val todaySessions = weekSessions.filter { it.day == today }
        val bmrHour = bmrPerHour(todayResult)
        val sessionRows = buildSessionRows(todaySessions, profile, overrides, bmrHour)

        // Laps de marche quotidienne hors séances : aucun chevauchement avec
        // une ligne de séance (la séance couvrante représente la période).
        val stepTimed = timeline?.stepSpans.orEmpty().map {
            TimedValue(it.startMillis, it.endMillis, it.value, it.dataOrigin)
        }
        val distanceTimed = timeline?.distanceSpans.orEmpty().map {
            TimedValue(it.startMillis, it.endMillis, it.value, it.dataOrigin)
        }
        val heightCm = profile?.heightCm?.takeIf { it > 0.0 }
        val weightKg = profile?.weightKg?.takeIf { it > 0.0 }
        val lapRows = StepLaps.usefulLaps(stepTimed, distanceTimed)
            .mapNotNull { lap ->
                if (todaySessions.any { session ->
                        lap.startMillis < session.endMillis && lap.endMillis > session.startMillis
                    }
                ) {
                    return@mapNotNull null
                }
                // Correction manuelle : horaire et distance remplacés, kcal
                // recalculées par la formule (brut et net).
                val override = overrides["LAP|${lap.startMillis}|${lap.endMillis}"]
                val startMillis = override?.startMillis ?: lap.startMillis
                val endMillis = override?.endMillis ?: lap.endMillis
                val measured = override != null || lap.distanceKm > 0.0
                val distanceKm = when {
                    override != null -> override.distanceKm
                    measured -> lap.distanceKm
                    heightCm != null -> StepMetrics.distanceKm(lap.steps, heightCm)
                    else -> 0.0
                }
                val durationMinutes = (endMillis - startMillis).coerceAtLeast(0L) / 60_000.0
                val totals = if (weightKg != null && durationMinutes > 0.0) {
                    WalkingCalories.lapTotals(
                        steps = lap.steps,
                        distanceKm = distanceKm,
                        durationMinutes = durationMinutes,
                        weightKg = weightKg,
                        bmrPerHour = bmrHour,
                    )
                } else {
                    WalkingCalories.Totals(0.0, 0.0)
                }
                if (lap.steps <= 0 && distanceKm <= 0.0 && totals.netKcal <= 0.0) return@mapNotNull null
                TodayActivityRow(
                    label = "Marche",
                    typeName = "WALKING",
                    sessionId = null,
                    timeText = "%s → %s".format(
                        Locale.FRANCE,
                        timeFormatter.format(Instant.ofEpochMilli(startMillis).atZone(zone)),
                        timeFormatter.format(Instant.ofEpochMilli(endMillis).atZone(zone)),
                    ),
                    durationText = durationText(endMillis - startMillis),
                    distanceKm = distanceKm,
                    kcal = totals.netKcal,
                    steps = lap.steps.takeIf { it > 0 },
                    avgSpeedKmh = 0.0,
                    isSport = false,
                    estimated = true,
                    startMillis = startMillis,
                    kcalGross = totals.grossKcal,
                    overrideUid = "LAP|${lap.startMillis}|${lap.endMillis}",
                    endMillis = endMillis,
                    edited = override != null,
                )
            }

        // Recap « Marche quotidienne total » en tête de liste : regroupe les
        // valeurs de tous les laps de marche (couche résultat, règle D4).
        val recap = todayResult
            ?.takeIf { it.walkingSteps > 0 }
            ?.let { result ->
                TodayActivityRow(
                    label = "Marche quotidienne total",
                    typeName = "WALKING",
                    sessionId = null,
                    timeText = "Journée",
                    durationText = "",
                    distanceKm = result.walkingDistanceKm,
                    kcal = (result.netKcal - result.sportKcal).coerceAtLeast(0.0),
                    steps = result.walkingSteps,
                    avgSpeedKmh = 0.0,
                    isSport = false,
                    estimated = true,
                )
            }

        return listOfNotNull(recap) +
            (lapRows + sessionRows).sortedByDescending { it.startMillis }
    }

    /** Famille marche : le pas y est un indicateur fiable, hors doublon. */
    private fun ActivityType.isWalkingFamily(): Boolean =
        this == ActivityType.WALKING || this == ActivityType.HIKING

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

    /** Enregistre une correction manuelle : la ligne est recalculée par la formule. */
    fun saveActivityOverride(uid: String, startMillis: Long, endMillis: Long, distanceKm: Double?) {
        viewModelScope.launch {
            runCatching {
                val day = Instant.ofEpochMilli(startMillis).atZone(ZoneId.systemDefault()).toLocalDate()
                val existing = manualOverrideRepository.observeDay(day).firstOrNull()?.get(uid)
                manualOverrideRepository.save(
                    uid = uid,
                    day = day,
                    startMillis = startMillis,
                    endMillis = endMillis,
                    distanceKm = distanceKm ?: existing?.distanceKm ?: 0.0,
                )
            }.onFailure { SuiviLog.e(TAG, "correction d'activité impossible", it) }
        }
    }

    /** Supprime la correction : la ligne revient aux données importées. */
    fun clearActivityOverride(uid: String) {
        viewModelScope.launch {
            runCatching { manualOverrideRepository.delete(uid) }
                .onFailure { SuiviLog.e(TAG, "suppression de correction impossible", it) }
        }
    }

    fun refreshHealthConnectState() {
        viewModelScope.launch {
            // État seul : pas de synchro automatique ici — le démarrage de
            // l'application lance déjà la synchro complète, et une synchro par
            // page ouverte donnait l'impression d'une boucle. Le résultat des
            // permissions déclenche explicitement la sienne.
            val available = healthConnectRepository.isAvailable()
            val granted = if (available) healthConnectRepository.hasEssentialPermissions() else false
            healthConnect.update { it.copy(available = available, permissionsGranted = granted) }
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
