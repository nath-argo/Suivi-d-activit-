package com.nathargo.suivi.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nathargo.suivi.data.stats.DailyStatsRepository
import com.nathargo.suivi.domain.history.DailyStats
import com.nathargo.suivi.domain.history.Period
import com.nathargo.suivi.domain.history.StatMetric
import com.nathargo.suivi.domain.history.StatsAggregation
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject

data class DetailUiState(
    val metric: StatMetric = StatMetric.STEPS,
    val period: Period = Period.WEEK,
    val buckets: List<StatsAggregation.Bucket> = emptyList(),
    val total: Double = 0.0,
    val averagePerDay: Double = 0.0,
    val rangeLabel: String = "",
    val caloriesBreakdown: CaloriesBreakdown? = null,
    val provenances: Set<String> = emptySet(),
)

data class CaloriesBreakdown(
    val bmrKcal: Double,
    val activeNetKcal: Double,
    val activeGrossKcal: Double,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    dailyStatsRepository: DailyStatsRepository,
) : ViewModel() {

    private val metric: StatMetric =
        runCatching { StatMetric.valueOf(savedStateHandle.get<String>("metric") ?: "STEPS") }
            .getOrDefault(StatMetric.STEPS)

    private val period = MutableStateFlow(Period.WEEK)

    fun setPeriod(value: Period) {
        period.value = value
    }

    private val uiStateFlow = period.flatMapLatest { selected ->
        val today = LocalDate.now()
        val range = selected.range(today)
        dailyStatsRepository.observeRange(range.start, range.endInclusive)
            .map { stats -> buildState(selected, today, stats) }
    }

    val uiState: StateFlow<DetailUiState> = uiStateFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DetailUiState(metric = metric),
    )

    private fun buildState(periodValue: Period, today: LocalDate, stats: List<DailyStats>): DetailUiState {
        val buckets = if (periodValue == Period.YEAR) {
            StatsAggregation.monthlyBuckets(stats, metric, today)
        } else {
            StatsAggregation.dailyBuckets(stats, metric, periodValue, today)
        }
        val range = periodValue.range(today)
        val formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
        val breakdown = if (metric == StatMetric.CALORIES_TOTAL && stats.isNotEmpty()) {
            CaloriesBreakdown(
                bmrKcal = stats.sumOf { it.bmrKcal },
                activeNetKcal = stats.sumOf { it.netKcal },
                activeGrossKcal = stats.sumOf { it.grossKcal },
            )
        } else {
            null
        }
        return DetailUiState(
            metric = metric,
            period = periodValue,
            buckets = buckets,
            total = StatsAggregation.total(buckets),
            averagePerDay = StatsAggregation.averagePerDay(buckets),
            rangeLabel = "${range.start.format(formatter)} → ${range.endInclusive.format(formatter)}",
            caloriesBreakdown = breakdown,
            provenances = stats.map { it.provenance.label }.toSet(),
        )
    }
}
