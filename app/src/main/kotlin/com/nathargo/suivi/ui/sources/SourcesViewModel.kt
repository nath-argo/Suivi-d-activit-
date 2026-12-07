package com.nathargo.suivi.ui.sources

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nathargo.suivi.data.healthconnect.HealthConnectRepository
import com.nathargo.suivi.ui.common.OriginLabels
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Métrique affichée dans la liste des sources. */
enum class SourceMetricFilter(val label: String) {
    ALL("Tous"),
    STEPS("Pas"),
    DISTANCE("Distance"),
    CALORIES("Calories"),
}

data class SourceRow(
    val dataOrigin: String,
    val appName: String,
    val steps: Long,
    val distanceKm: Double,
    val activeKcal: Double,
    val totalKcal: Double,
    val recordCount: Int,
    val lastWriteText: String,
)

data class SourcesUiState(
    val loading: Boolean = true,
    val available: Boolean = true,
    val filter: SourceMetricFilter = SourceMetricFilter.ALL,
    val rows: List<SourceRow> = emptyList(),
    /** Journée affichée : totaux alignés sur l'app Santé Connect (par jour). */
    val selectedDate: LocalDate = LocalDate.now(),
    val isToday: Boolean = true,
    val dateLabel: String = "",
    val error: String? = null,
)

/**
 * Écran Sources (CDC §4.6) : visualisation des applications qui écrivent dans
 * Santé Connect, avec les totaux réels par type sur la période choisie.
 */
@HiltViewModel
class SourcesViewModel @Inject constructor(
    private val healthConnectRepository: HealthConnectRepository,
) : ViewModel() {

    private val state = MutableStateFlow(SourcesUiState())
    val uiState: StateFlow<SourcesUiState> = state.asStateFlow()

    /** Compteur d'ordre des refresh : annule l'application d'une réponse périmée. */
    private var refreshRequest = 0

    init {
        refresh()
    }

    fun selectFilter(value: SourceMetricFilter) {
        state.update { it.copy(filter = value) }
    }

    fun selectDate(date: LocalDate) {
        state.update { it.copy(selectedDate = date) }
        refresh()
    }

    fun shiftDay(delta: Int) {
        selectDate(state.value.selectedDate.plusDays(delta.toLong()))
    }

    fun backToToday() {
        selectDate(LocalDate.now())
    }

    fun refresh() {
        viewModelScope.launch {
            val date = state.value.selectedDate
            // Garde anti-course : deux refresh rapides (double-clic flèche) peuvent
            // finir hors ordre ; seul le résultat de la demande la plus récente
            // est appliqué (sinon les totaux du mauvais jour s'affichent).
            val requestId = ++refreshRequest
            state.update { it.copy(loading = true, error = null) }
            runCatching { healthConnectRepository.readSourceTotalsForDay(date) }
                .onSuccess { totals ->
                    if (requestId != refreshRequest || state.value.selectedDate != date) return@onSuccess
                    val formatter = DateTimeFormatter.ofPattern("dd/MM HH:mm")
                    val dateLabel = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRANCE).format(date)
                    state.update {
                        it.copy(
                            loading = false,
                            available = true,
                            rows = totals.map { total ->
                                SourceRow(
                                    dataOrigin = total.dataOrigin,
                                    appName = OriginLabels.label(total.dataOrigin),
                                    steps = total.steps,
                                    distanceKm = total.distanceKm,
                                    activeKcal = total.activeKcal,
                                    totalKcal = total.totalKcal,
                                    recordCount = total.recordCount,
                                    lastWriteText = if (total.lastWriteMillis > 0L) {
                                        formatter.format(
                                            Instant.ofEpochMilli(total.lastWriteMillis)
                                                .atZone(ZoneId.systemDefault()),
                                        )
                                    } else {
                                        "—"
                                    },
                                )
                            },
                            selectedDate = date,
                            isToday = date == LocalDate.now(),
                            dateLabel = dateLabel,
                        )
                    }
                }
                .onFailure { failure ->
                    state.update {
                        it.copy(loading = false, available = false, error = failure.message)
                    }
                }
        }
    }

    /** Valeur affichée pour une ligne selon le filtre (jamais sans unité). */
    fun valueText(row: SourceRow, filter: SourceMetricFilter): String = when (filter) {
        SourceMetricFilter.ALL -> listOf(
            "%,d pas".format(Locale.FRANCE, row.steps),
            "%.2f km".format(Locale.FRANCE, row.distanceKm),
            "%.0f kcal".format(Locale.FRANCE, row.totalKcal.coerceAtLeast(row.activeKcal)),
        ).joinToString(" · ")
        SourceMetricFilter.STEPS -> "%,d pas".format(Locale.FRANCE, row.steps)
        SourceMetricFilter.DISTANCE -> "%.2f km".format(Locale.FRANCE, row.distanceKm)
        SourceMetricFilter.CALORIES ->
            "%.0f kcal totales (%.0f actives)".format(
                Locale.FRANCE,
                row.totalKcal,
                row.activeKcal,
            )
    }
}
