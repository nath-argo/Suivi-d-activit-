package com.nathargo.suivi.ui.activity

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nathargo.suivi.data.db.ActivitySessionEntity
import com.nathargo.suivi.data.healthconnect.HealthConnectRepository
import com.nathargo.suivi.data.sync.ActivitySessionRepository
import com.nathargo.suivi.domain.activity.ActivityType
import com.nathargo.suivi.domain.activity.Terrain
import com.nathargo.suivi.domain.history.TimedValue
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.mapLatest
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
    /** Cartes terrain affichées : sport, ou marche > 30 min. */
    val showTerrainCards: Boolean = false,
    /** Profil de vitesse (échantillons horodatés, km/h). */
    val speedSeries: List<TimedValue> = emptyList(),
    /** Tranches de dénivelé positif (m). */
    val elevationSlices: List<TimedValue> = emptyList(),
    /** Dénivelé positif total (m), 0 si inconnu. */
    val elevationGainM: Double = 0.0,
    val speedMaxKmh: Double = 0.0,
    val speedAvgKmh: Double = 0.0,
)

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class ActivityDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    activitySessionRepository: ActivitySessionRepository,
    private val healthConnectRepository: HealthConnectRepository,
) : ViewModel() {

    private val sessionId: String = savedStateHandle.get<String>("sessionId") ?: ""

    val uiState: StateFlow<ActivityDetailUiState> = activitySessionRepository.observeById(sessionId)
        .mapLatest { entity -> entity?.let { buildState(it) } ?: ActivityDetailUiState() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ActivityDetailUiState(),
        )

    /**
     * Cartes terrain (vitesse, dénivelé) : sport, ou marche longue (> 30 min).
     * Les séries sont lues dans Santé Connect sur la fenêtre de la session ;
     * en cas d'erreur ou d'absence de données, les listes restent vides et les
     * cartes n'affichent que ce qui existe (aucune hypothèse, CDC §2).
     */
    private suspend fun buildState(entity: ActivitySessionEntity): ActivityDetailUiState {
        val type = runCatching { ActivityType.valueOf(entity.typeName) }.getOrDefault(ActivityType.OTHER)
        val durationMinutes = (entity.endMillis - entity.startMillis) / 60000
        val showTerrainCards = type.isSport ||
            ((type == ActivityType.WALKING || type == ActivityType.HIKING) && durationMinutes > 30)

        var speedSeries: List<TimedValue> = emptyList()
        var elevationSlices: List<TimedValue> = emptyList()
        if (showTerrainCards) {
            val from = Instant.ofEpochMilli(entity.startMillis)
            val to = Instant.ofEpochMilli(entity.endMillis)
            speedSeries = healthConnectRepository.readSpeedSeries(from, to)
            elevationSlices = healthConnectRepository.readElevationSlices(from, to)
        }

        return ActivityDetailUiState(
            type = type,
            title = entity.title,
            origin = entity.dataOrigin,
            startMillis = entity.startMillis,
            endMillis = entity.endMillis,
            durationMinutes = durationMinutes,
            distanceKm = entity.distanceKm,
            activeKcal = entity.activeKcal,
            totalKcal = entity.totalKcal,
            steps = entity.steps,
            avgSpeedKmh = entity.avgSpeedKmh,
            showTerrainCards = showTerrainCards,
            speedSeries = speedSeries,
            elevationSlices = elevationSlices,
            elevationGainM = Terrain.elevationGainMeters(elevationSlices),
            speedMaxKmh = Terrain.maxSpeedKmh(speedSeries),
            speedAvgKmh = Terrain.avgSpeedKmh(speedSeries),
        )
    }
}
