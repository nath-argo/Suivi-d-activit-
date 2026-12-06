package com.nathargo.suivi.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nathargo.suivi.data.healthconnect.HealthConnectRepository
import com.nathargo.suivi.data.profile.ProfileRepository
import com.nathargo.suivi.data.stats.DailyStatsRepository
import com.nathargo.suivi.data.steps.DailyStepsRepository
import com.nathargo.suivi.data.steps.StepSensorState
import com.nathargo.suivi.domain.history.DailyStats
import com.nathargo.suivi.domain.model.Profile
import com.nathargo.suivi.log.SuiviLog
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class HealthConnectState(
    val available: Boolean = false,
    val permissionsGranted: Boolean = false,
    val importing: Boolean = false,
    val importedDays: Int? = null,
    val error: String? = null,
)

data class HomeUiState(
    val profile: Profile? = null,
    val todayStats: DailyStats? = null,
    val sensorState: StepSensorState = StepSensorState.Unavailable,
    val healthConnect: HealthConnectState = HealthConnectState(),
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    dailyStatsRepository: DailyStatsRepository,
    dailyStepsRepository: DailyStepsRepository,
    private val statsRepository: DailyStatsRepository,
    private val healthConnectRepository: HealthConnectRepository,
) : ViewModel() {

    private val healthConnect = MutableStateFlow(HealthConnectState())

    val healthConnectPermissions: Set<String> = healthConnectRepository.requiredPermissions

    val uiState: StateFlow<HomeUiState> = combine(
        dailyStatsRepository.observeDay(LocalDate.now()),
        profileRepository.profile,
        dailyStepsRepository.observe(),
        healthConnect,
    ) { todayStats, profile, stepsState, hc ->
        HomeUiState(
            profile = profile,
            todayStats = todayStats.firstOrNull(),
            sensorState = stepsState.sensorState,
            healthConnect = hc,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    init {
        refreshHealthConnectState()
    }

    fun refreshHealthConnectState() {
        viewModelScope.launch {
            val available = healthConnectRepository.isAvailable()
            val granted = if (available) healthConnectRepository.hasAllPermissions() else false
            healthConnect.update { it.copy(available = available, permissionsGranted = granted) }
            if (available && granted) {
                refreshTodayFromHealthConnect()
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
            importHistory(days = 30)
        }
    }

    fun importHistory(days: Int = 30) {
        viewModelScope.launch {
            healthConnect.update { it.copy(importing = true, error = null, importedDays = null) }
            runCatching { statsRepository.importHealthConnectHistory(days) }
                .onSuccess { imported ->
                    healthConnect.update { it.copy(importing = false, importedDays = imported) }
                    prefillProfileFromHealthConnect()
                    refreshTodayFromHealthConnect()
                }
                .onFailure { error ->
                    SuiviLog.e(TAG, "échec d'import Health Connect", error)
                    healthConnect.update { it.copy(importing = false, error = error.message) }
                }
        }
    }

    /** Pré-remplit poids / taille / masse grasse depuis Health Connect si absents du profil. */
    private suspend fun prefillProfileFromHealthConnect() {
        val measurements = healthConnectRepository.readLatestBodyMeasurements() ?: return
        profileRepository.prefillFromHealthConnect(
            weightKg = measurements.weightKg,
            heightCm = measurements.heightCm,
            bodyFatPercent = measurements.bodyFatPercent,
        )
    }

    /**
     * Si le podomètre du téléphone est inaccessible (capteur absent ou permission
     * refusée), le jour courant est récupéré depuis Health Connect (les autres apps
     * comme Google Fit y écrivent leurs pas). Jamais d'écrasement d'une ligne
     * téléphone déjà alimentée (CDC §0 : idempotent, provenance conservée).
     */
    private suspend fun refreshTodayFromHealthConnect() {
        runCatching { statsRepository.refreshTodayFromHealthConnect() }
            .onFailure { SuiviLog.e(TAG, "récupération du jour via Health Connect impossible", it) }
    }

    private companion object {
        const val TAG = "HomeVM"
    }
}
