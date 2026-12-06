package com.nathargo.suivi.ui.activity

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nathargo.suivi.data.db.ActivitySessionEntity
import com.nathargo.suivi.data.sync.ActivitySessionRepository
import com.nathargo.suivi.domain.activity.ActivityType
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class ActivityDetailUiState(
    val type: ActivityType = ActivityType.OTHER,
    val title: String = "",
    val origin: String = "",
    val startMillis: Long = 0L,
    val endMillis: Long = 0L,
    val durationMinutes: Long = 0L,
    val distanceKm: Double = 0.0,
    val activeKcal: Double = 0.0,
    val totalKcal: Double = 0.0,
    val steps: Int = 0,
    val avgSpeedKmh: Double = 0.0,
)

@HiltViewModel
class ActivityDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    activitySessionRepository: ActivitySessionRepository,
) : ViewModel() {

    private val sessionId: String = savedStateHandle.get<String>("sessionId") ?: ""

    val uiState: StateFlow<ActivityDetailUiState> = activitySessionRepository.observeById(sessionId)
        .map { entity -> entity?.toUiState() ?: ActivityDetailUiState() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ActivityDetailUiState(),
        )

    private fun ActivitySessionEntity.toUiState() = ActivityDetailUiState(
        type = runCatching { ActivityType.valueOf(typeName) }.getOrDefault(ActivityType.OTHER),
        title = title,
        origin = dataOrigin,
        startMillis = startMillis,
        endMillis = endMillis,
        durationMinutes = (endMillis - startMillis) / 60000,
        distanceKm = distanceKm,
        activeKcal = activeKcal,
        totalKcal = totalKcal,
        steps = steps,
        avgSpeedKmh = avgSpeedKmh,
    )
}
