package com.nathargo.suivi.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nathargo.suivi.data.session.WalkSessionRepository
import com.nathargo.suivi.data.session.WalkSessionState
import com.nathargo.suivi.data.session.WalkSummary
import com.nathargo.suivi.data.profile.ProfileRepository
import com.nathargo.suivi.data.steps.DailyStepsRepository
import com.nathargo.suivi.data.steps.StepSensorState
import com.nathargo.suivi.domain.calories.Bmr
import com.nathargo.suivi.domain.model.Profile
import com.nathargo.suivi.domain.steps.StepMetrics
import com.nathargo.suivi.log.SuiviLog
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val profile: Profile? = null,
    val steps: Int = 0,
    val sensorState: StepSensorState = StepSensorState.Unavailable,
    val estimatedDistanceKm: Double = 0.0,
    val bmrKcalPerDay: Double? = null,
    val grossKcal: Double = 0.0,
    val netKcal: Double = 0.0,
    val sessionState: WalkSessionState = WalkSessionState.Idle,
    val summaries: List<WalkSummary> = emptyList(),
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    dailyStepsRepository: DailyStepsRepository,
    private val profileRepository: ProfileRepository,
    private val walkSessionRepository: WalkSessionRepository,
) : ViewModel() {

    private val refresh = MutableStateFlow(0)

    val uiState: StateFlow<HomeUiState> = combine(
        dailyStepsRepository.observe(),
        profileRepository.profile,
        walkSessionRepository.state,
        walkSessionRepository.todaySummaries,
        refresh,
    ) { stepsState, profile, sessionState, summaries, _ ->
        HomeUiState(
            profile = profile,
            steps = stepsState.steps,
            sensorState = stepsState.sensorState,
            estimatedDistanceKm = profile?.let {
                StepMetrics.distanceKm(stepsState.steps, it.heightCm)
            } ?: 0.0,
            bmrKcalPerDay = profile?.let { Bmr.daily(it) },
            grossKcal = summaries.sumOf { it.grossKcal },
            netKcal = summaries.sumOf { it.netKcal },
            sessionState = sessionState,
            summaries = summaries,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    fun startWalk() {
        viewModelScope.launch {
            val profile = profileRepository.profile.first()
            if (profile == null) {
                SuiviLog.w(TAG, "sortie impossible : profil non renseigné")
                return@launch
            }
            walkSessionRepository.start(profile)
        }
    }

    fun stopWalk() = walkSessionRepository.stop()

    private companion object {
        const val TAG = "HomeVM"
    }
}
