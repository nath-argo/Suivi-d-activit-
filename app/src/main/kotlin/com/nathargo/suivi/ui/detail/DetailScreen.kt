package com.nathargo.suivi.ui.detail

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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nathargo.suivi.domain.history.Period
import com.nathargo.suivi.domain.history.StatMetric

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
            PeriodSelector(
                selected = state.period,
                onSelected = viewModel::setPeriod,
            )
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                    )
                    Text(
                        "Total : %s %s · Moyenne : %s %s/jour".format(
                            java.util.Locale.FRANCE,
                            formatValue(state.total, state.metric),
                            state.metric.unitLabel,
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
            item { CaloriesBreakdownCard(breakdown) }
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

@Composable
private fun PeriodSelector(
    selected: Period,
    onSelected: (Period) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Period.entries.forEach { period ->
            FilterChip(
                selected = selected == period,
                onClick = { onSelected(period) },
                label = { Text(period.label) },
            )
        }
    }
}

@Composable
private fun CaloriesBreakdownCard(breakdown: CaloriesBreakdown) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Détail calories", style = MaterialTheme.typography.titleMedium)
            Text(
                "BMR (métabolisme de base) : %.0f kcal".format(java.util.Locale.FRANCE, breakdown.bmrKcal),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "Activité nette : %.0f kcal".format(java.util.Locale.FRANCE, breakdown.activeNetKcal),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "Activité brute : %.0f kcal".format(java.util.Locale.FRANCE, breakdown.activeGrossKcal),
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
