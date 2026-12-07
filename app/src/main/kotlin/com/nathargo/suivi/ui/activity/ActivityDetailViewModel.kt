package com.nathargo.suivi.ui.activity

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nathargo.suivi.data.db.ActivityOverrideEntity
import com.nathargo.suivi.data.db.ActivitySessionEntity
import com.nathargo.suivi.data.edits.ManualOverrideRepository
import com.nathargo.suivi.data.healthconnect.HealthConnectRepository
import com.nathargo.suivi.data.profile.ProfileRepository
import com.nathargo.suivi.data.results.DailyResultsRepository
import com.nathargo.suivi.data.sync.ActivitySessionRepository
import com.nathargo.suivi.domain.activity.ActivityType
import com.nathargo.suivi.domain.activity.Terrain
import com.nathargo.suivi.domain.calories.WalkingCalories
import com.nathargo.suivi.domain.history.TimedValue
import com.nathargo.suivi.domain.model.Profile
import com.nathargo.suivi.domain.results.Consolidation
import com.nathargo.suivi.domain.results.DailyResult
import com.nathargo.suivi.domain.steps.StepLaps
import com.nathargo.suivi.domain.steps.StepMetrics
import com.nathargo.suivi.log.SuiviLog
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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
    /** Kcal nettes d'activité affichées (règle R5.2 ; recalculées si corrigée). */
    val netKcal: Double = 0.0,
    /** Kcal brutes de la source (BMR inclus) ; 0 si inconnu. */
    val grossKcal: Double = 0.0,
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
    /** Uid de correction manuelle (session ou lap) ; null = non modifiable. */
    val overrideUid: String? = null,
    /** Vrai si une correction manuelle est appliquée (horaires / distance). */
    val edited: Boolean = false,
    /** Vrai si la fiche est un lap de marche quotidienne (pas une séance HC). */
    val isLap: Boolean = false,
)

/**
 * Détail d'une activité : séance Health Connect (`SESSION|<id>`) ou lap de
 * marche quotidienne (`LAP|<start>|<end>`). La correction manuelle (heure
 * début/fin, distance) vit ici, dans la fiche — les lignes des listes y
 * renvoient ; les kcal sont recalculées par les fonctions pures du domaine.
 */
@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class ActivityDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val activitySessionRepository: ActivitySessionRepository,
    private val manualOverrideRepository: ManualOverrideRepository,
    private val dailyResultsRepository: DailyResultsRepository,
    profileRepository: ProfileRepository,
    private val healthConnectRepository: HealthConnectRepository,
) : ViewModel() {

    private val sessionId: String = savedStateHandle.get<String>("sessionId") ?: ""

    private data class Inputs(
        val entity: ActivitySessionEntity?,
        val override: ActivityOverrideEntity?,
        val profile: Profile?,
        val dayResult: DailyResult?,
    )

    private val inputsFlow = flowOf(sessionId).flatMapLatest { id ->
        if (id.startsWith(LAP_PREFIX)) {
            val parsed = parseLapUid(id) ?: return@flatMapLatest flowOf(null)
            combine(
                manualOverrideRepository.observeDay(parsed.first),
                profileRepository.profile,
                dailyResultsRepository.observeDay(parsed.first),
            ) { overrides, profile, dayResult ->
                Inputs(null, overrides[id], profile, dayResult)
            }
        } else {
            activitySessionRepository.observeById(id).flatMapLatest { entity ->
                val day = entity?.let {
                    Instant.ofEpochMilli(it.startMillis).atZone(ZoneId.systemDefault()).toLocalDate()
                }
                combine(
                    day?.let { manualOverrideRepository.observeDay(it) } ?: flowOf(emptyMap()),
                    profileRepository.profile,
                    day?.let { dailyResultsRepository.observeDay(it) } ?: flowOf(null),
                ) { overrides, profile, dayResult ->
                    Inputs(entity, entity?.let { overrides["SESSION|${it.id}"] }, profile, dayResult)
                }
            }
        }
    }

    val uiState: StateFlow<ActivityDetailUiState> = inputsFlow
        .mapLatest { inputs -> inputs?.let { buildState(it) } ?: ActivityDetailUiState() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ActivityDetailUiState(),
        )

    /** Enregistre une correction : la fiche et les lignes sont recalculées. */
    fun saveActivityOverride(uid: String, startMillis: Long, endMillis: Long, distanceKm: Double?) {
        viewModelScope.launch {
            runCatching {
                val day = Instant.ofEpochMilli(startMillis)
                    .atZone(ZoneId.systemDefault()).toLocalDate()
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

    /** Supprime la correction : retour aux données importées. */
    fun clearActivityOverride(uid: String) {
        viewModelScope.launch {
            runCatching { manualOverrideRepository.delete(uid) }
                .onFailure { SuiviLog.e(TAG, "suppression de correction impossible", it) }
        }
    }

    private suspend fun buildState(inputs: Inputs): ActivityDetailUiState {
        val override = inputs.override
        val bmrPerHour = (inputs.dayResult?.bmrKcal ?: 0.0) / 24.0
        return if (sessionId.startsWith(LAP_PREFIX)) {
            buildLapState(override, inputs.profile, bmrPerHour)
        } else {
            inputs.entity?.let { buildSessionState(it, override, inputs.profile, bmrPerHour) }
                ?: ActivityDetailUiState()
        }
    }

    /** Fiche d'une séance importée : horaires et distance corrigés si override. */
    private suspend fun buildSessionState(
        entity: ActivitySessionEntity,
        override: ActivityOverrideEntity?,
        profile: Profile?,
        bmrPerHour: Double,
    ): ActivityDetailUiState {
        val type = runCatching { ActivityType.valueOf(entity.typeName) }.getOrDefault(ActivityType.OTHER)
        val startMillis = override?.startMillis ?: entity.startMillis
        val endMillis = override?.endMillis ?: entity.endMillis
        val durationMinutes = (endMillis - startMillis).coerceAtLeast(0L) / 60000
        val distanceKm = override?.distanceKm ?: entity.distanceKm
        val avgSpeedKmh = if (distanceKm > 0.0 && durationMinutes > 0) {
            distanceKm / (durationMinutes / 60.0)
        } else {
            entity.avgSpeedKmh
        }
        val display = Consolidation.sessionDisplayKcal(
            session = Consolidation.SessionInfo(
                startMillis = startMillis,
                endMillis = endMillis,
                type = type,
                steps = entity.steps,
                distanceKm = distanceKm,
                activeKcal = entity.activeKcal,
                totalKcal = entity.totalKcal,
                origin = entity.dataOrigin,
                avgSpeedKmh = avgSpeedKmh,
            ),
            weightKg = profile?.weightKg?.takeIf { it > 0.0 },
            bmrPerHour = bmrPerHour,
        )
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
            startMillis = startMillis,
            endMillis = endMillis,
            durationMinutes = durationMinutes,
            distanceKm = distanceKm,
            activeKcal = entity.activeKcal,
            totalKcal = entity.totalKcal,
            netKcal = display.first,
            grossKcal = display.second,
            steps = entity.steps,
            avgSpeedKmh = avgSpeedKmh,
            showTerrainCards = showTerrainCards,
            speedSeries = speedSeries,
            elevationSlices = elevationSlices,
            elevationGainM = Terrain.elevationGainMeters(elevationSlices),
            speedMaxKmh = Terrain.maxSpeedKmh(speedSeries),
            speedAvgKmh = Terrain.avgSpeedKmh(speedSeries),
            overrideUid = "SESSION|${entity.id}",
            edited = override != null,
            isLap = false,
        )
    }

    /**
     * Fiche d'un lap de marche quotidienne : reconstruit le lap depuis la
     * timeline du jour (même pipeline que les onglets, StepLaps), applique la
     * correction, recalcule brut et net. Aucune hypothèse : lap introuvable →
     * fenêtre corrigée seule (pas à 0, distance corrigée).
     */
    private suspend fun buildLapState(
        override: ActivityOverrideEntity?,
        profile: Profile?,
        bmrPerHour: Double,
    ): ActivityDetailUiState {
        val parsed = parseLapUid(sessionId) ?: return ActivityDetailUiState()
        val timeline = runCatching { healthConnectRepository.readDayTimeline(parsed.first) }
            .onFailure { SuiviLog.w(TAG, "timeline du lap indisponible : ${it.message}") }
            .getOrNull()
        val lap = timeline?.let {
            StepLaps.usefulLaps(
                it.stepSpans.map { span -> TimedValue(span.startMillis, span.endMillis, span.value, span.dataOrigin) },
                it.distanceSpans.map { span -> TimedValue(span.startMillis, span.endMillis, span.value, span.dataOrigin) },
            ).firstOrNull { candidate -> candidate.startMillis == parsed.second && candidate.endMillis == parsed.third }
        }
        val startMillis = override?.startMillis ?: parsed.second
        val endMillis = override?.endMillis ?: parsed.third
        val durationMinutes = (endMillis - startMillis).coerceAtLeast(0L) / 60_000.0
        val heightCm = profile?.heightCm?.takeIf { it > 0.0 }
        val weightKg = profile?.weightKg?.takeIf { it > 0.0 }
        val measured = override != null || (lap?.distanceKm ?: 0.0) > 0.0
        val distanceKm = when {
            override != null -> override.distanceKm
            measured -> lap?.distanceKm ?: 0.0
            heightCm != null -> StepMetrics.distanceKm(lap?.steps ?: 0, heightCm)
            else -> 0.0
        }
        val totals = if (weightKg != null && durationMinutes > 0.0) {
            WalkingCalories.lapTotals(
                steps = lap?.steps ?: 0,
                distanceKm = distanceKm,
                durationMinutes = durationMinutes,
                weightKg = weightKg,
                bmrPerHour = bmrPerHour,
            )
        } else {
            WalkingCalories.Totals(0.0, 0.0)
        }
        val avgSpeedKmh = if (distanceKm > 0.0 && durationMinutes > 0.0) distanceKm / (durationMinutes / 60.0) else 0.0
        return ActivityDetailUiState(
            type = ActivityType.WALKING,
            title = "Marche du quotidien",
            origin = lap?.origin ?: "",
            startMillis = startMillis,
            endMillis = endMillis,
            durationMinutes = durationMinutes.toLong(),
            distanceKm = distanceKm,
            netKcal = totals.netKcal,
            grossKcal = totals.grossKcal,
            steps = lap?.steps ?: 0,
            avgSpeedKmh = avgSpeedKmh,
            showTerrainCards = false,
            overrideUid = sessionId,
            edited = override != null,
            isLap = true,
        )
    }

    /** `LAP|<start>|<end>` → (jour, début, fin) ; null si l'uid est mal formé. */
    private fun parseLapUid(uid: String): Triple<LocalDate, Long, Long>? {
        val parts = uid.split("|")
        if (parts.size != 3) return null
        val start = parts[1].toLongOrNull() ?: return null
        val end = parts[2].toLongOrNull() ?: return null
        val day = Instant.ofEpochMilli(start).atZone(ZoneId.systemDefault()).toLocalDate()
        return Triple(day, start, end)
    }

    private companion object {
        const val TAG = "ActivityDetail"
        const val LAP_PREFIX = "LAP|"
    }
}
