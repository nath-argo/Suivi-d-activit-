package com.nathargo.suivi.ui.detail

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nathargo.suivi.domain.history.Period
import com.nathargo.suivi.domain.history.StatMetric
import com.nathargo.suivi.domain.history.StatsAggregation
import java.util.Locale

@Composable
fun DetailScreen(
    onBack: () -> Unit,
    viewModel: DetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onBack) { Text("← Retour") }
                Text(metricTitle(state.metric), style = MaterialTheme.typography.titleLarge)
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Period.entries.forEach { period ->
                    FilterChip(
                        selected = state.period == period,
                        onClick = { viewModel.setPeriod(period) },
                        label = { Text(period.label) },
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        state.rangeLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    BarChart(
                        buckets = state.buckets,
                        barColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                    )
                    Text(
                        "Total : %s %s · Moyenne : %s %s/jour".format(
                            Locale.FRANCE,
                            formatValue(state.total, state.metric),
                            formatValue(state.averagePerDay, state.metric),
                            state.metric.unitLabel,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "Provenances : " + state.provenances.ifEmpty { setOf("aucune donnée") }.joinToString(", "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        state.caloriesBreakdown?.let { breakdown ->
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Détail calories", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "BMR (métabolisme de base) : %.0f kcal".format(Locale.FRANCE, breakdown.bmrKcal),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "Activité nette : %.0f kcal".format(Locale.FRANCE, breakdown.activeNetKcal),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "Activité brute : %.0f kcal".format(Locale.FRANCE, breakdown.activeGrossKcal),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "Total affiché = BMR + activité nette (convention Google Fit).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item {
            Text(
                "Les jours sans donnée comptent zéro dans la moyenne. Jour courant : téléphone " +
                    "en continu ; jours passés : historique importé (Health Connect) ou zéro si absent.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun metricTitle(metric: StatMetric): String = when (metric) {
    StatMetric.STEPS -> "Pas"
    StatMetric.DISTANCE_KM -> "Distance"
    StatMetric.CALORIES_TOTAL -> "Calories"
    StatMetric.CALORIES_BMR -> "Calories — BMR"
    StatMetric.CALORIES_ACTIVE_NET -> "Calories — activité nette"
    StatMetric.CALORIES_ACTIVE_GROSS -> "Calories — activité brute"
}

private fun formatValue(value: Double, metric: StatMetric): String = when (metric) {
    StatMetric.STEPS -> "%,.0f".format(Locale.FRANCE, value)
    StatMetric.DISTANCE_KM -> "%.2f".format(Locale.FRANCE, value)
    else -> "%.0f".format(Locale.FRANCE, value)
}

@Composable
private fun BarChart(
    buckets: List<StatsAggregation.Bucket>,
    barColor: Color,
    modifier: Modifier = Modifier,
) {
    val averageColor = MaterialTheme.colorScheme.error
    val emptyColor = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier = modifier) {
        if (buckets.isEmpty()) return@Canvas
        val maxValue = buckets.maxOf { it.value }.coerceAtLeast(1e-6)
        val average = buckets.sumOf { it.value } / buckets.size
        val gap = 2.dp.toPx()
        val barWidth = (size.width - gap * (buckets.size - 1)) / buckets.size
        val baselineY = size.height
        val chartHeight = size.height * 0.95f

        buckets.forEachIndexed { index, bucket ->
            val barHeight = if (bucket.value <= 0.0) {
                0f
            } else {
                (bucket.value / maxValue * chartHeight).toFloat().coerceAtLeast(2f)
            }
            drawRoundRect(
                color = if (bucket.hasData) barColor else emptyColor,
                topLeft = Offset(x = index * (barWidth + gap), y = baselineY - barHeight),
                size = Size(barWidth, barHeight.coerceAtLeast(if (bucket.hasData) 2f else 1f)),
                cornerRadius = CornerRadius(3.dp.toPx()),
            )
        }

        val averageY = baselineY - (average / maxValue * chartHeight).toFloat()
        drawLine(
            color = averageColor,
            start = Offset(0f, averageY),
            end = Offset(size.width, averageY),
            strokeWidth = 2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
        )
    }
}
