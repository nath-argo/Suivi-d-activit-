package com.nathargo.suivi.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nathargo.suivi.data.healthconnect.HealthConnectRepository
import com.nathargo.suivi.data.profile.ProfileRepository
import com.nathargo.suivi.data.results.DailyResultsRepository
import com.nathargo.suivi.data.steps.DailyStepsRepository
import com.nathargo.suivi.data.steps.StepSensorState
import com.nathargo.suivi.data.sync.ActivitySessionRepository
import com.nathargo.suivi.data.sync.SyncManager
import com.nathargo.suivi.data.sync.SyncManager.SyncState
import com.nathargo.suivi.domain.activity.SportDays
import com.nathargo.suivi.domain.results.DailyResult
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
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    dailyResultsRepository: DailyResultsRepository,
    dailyStepsRepository: DailyStepsRepository,
    private val activitySessionRepository: ActivitySessionRepository,
    private val healthConnectRepository: HealthConnectRepository,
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

    val uiState: StateFlow<HomeUiState> = combine(
        dailyResultsRepository.observeDay(LocalDate.now()),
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

    init {
        refreshHealthConnectState()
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
            val granted = if (available) healthConnectRepository.hasAllPermissions() else false
            healthConnect.update { it.copy(available = available, permissionsGranted = granted) }
            if (available && granted) {
                syncNow()
            }
        }
    }

    fun onHealthConnectPermissionsResult(granted: Set<String>) {
        viewModelScope.launch {
            val missing = healthConnectPermissions - granted
            if (missing.isNotEmpty()) {
                SuiviLog.w(TAG, "permissions Health Connect manquantes : $missing")
                healthConnect.update {
                    it.copy(permissionsGranted = false, error = "Permissions Health Connect incomplètes")
                }
                return@launch
            }
            healthConnect.update { it.copy(permissionsGranted = true, error = null) }
            syncNow()
        }
    }

    private companion object {
        const val TAG = "HomeVM"
    }
}
