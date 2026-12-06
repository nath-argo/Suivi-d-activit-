package com.nathargo.suivi.ui.detail

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nathargo.suivi.domain.activity.ActivityType
import com.nathargo.suivi.domain.history.CalendarGrid
import com.nathargo.suivi.domain.history.Period
import com.nathargo.suivi.domain.history.StatMetric
import com.nathargo.suivi.domain.history.StatsAggregation
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Écran de détail dynamique (V0.2.3, style Google Fit) : périodes calendaires,
 * flèches précédent/suivant, sélecteur de date, drill-down au clic sur une
 * barre, vue calendrier du mois, totaux sous les graphiques et sources
 * conservées sous la vue Jour.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    onBack: () -> Unit,
    onOpenActivity: (String) -> Unit,
    viewModel: DetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showDatePicker by remember { mutableStateOf(false) }

    BackHandler(enabled = true) {
        if (!viewModel.popDrillDown()) onBack()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(metricTitle(state.metric), style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = { showDatePicker = true }) {
                    Icon(Icons.Filled.Event, contentDescription = "Choisir une date")
                }
            }
        }

        item { PeriodSelector(selected = state.period, onSelected = viewModel::setPeriod) }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { viewModel.shiftAnchor(-1) }) {
                    Icon(Icons.Filled.ChevronLeft, contentDescription = "Période précédente")
                }
                Text(
                    state.rangeLabel,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { viewModel.shiftAnchor(1) }) {
                    Icon(Icons.Filled.ChevronRight, contentDescription = "Période suivante")
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (state.isHourly) {
                        val hourly = state.dayDetail?.hourly.orEmpty()
                        BarChart(
                            buckets = hourly.map { slot ->
                                StatsAggregation.Bucket(
                                    label = slot.label,
                                    value = slot.value,
                                    days = 1,
                                    hasData = slot.hasData,
                                    anchorDate = state.anchor,
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp),
                        )
                        state.dayDetail?.hourlyNote?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        BarChart(
                            buckets = state.buckets,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp),
                            onBarClick = { index ->
                                viewModel.openDrillDown(state.buckets[index].anchorDate)
                            },
                            labels = state.period != Period.YEAR,
                        )
                    }
                    Text(
                        "Total : %s %s · Moyenne : %s %s".format(
                            Locale.FRANCE,
                            formatValue(state.total, state.metric),
                            state.metric.unitLabel,
                            formatValue(state.averagePerDay, state.metric),
                            state.metric.unitLabel,
                        ) + (if (state.period != Period.DAY) "/jour" else ""),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "Provenances : " + state.provenances.ifEmpty { setOf("aucune donnée") }.joinToString(", "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (state.canPopDrill) {
                        TextButton(onClick = { viewModel.popDrillDown() }) {
                            Text("↑ Revenir à la période parente")
                        }
                    }
                }
            }
        }

        state.calendarWeeks?.let { weeks ->
            item {
                MonthCalendarCard(
                    weeks = weeks,
                    values = state.calendarValues,
                    onDayClick = viewModel::openDrillDown,
                )
            }
        }

        state.caloriesBreakdown?.let { breakdown ->
            item { CaloriesBreakdownCard(breakdown) }
        }

        if (state.dayDetail != null) {
            item { DaySourcesCard(state = state, onOpenActivity = onOpenActivity) }
        } else if (state.dayRows.isNotEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            if (state.period == Period.YEAR) "Totaux par mois" else "Totaux par journée",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        state.dayRows.forEach { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.openDrillDown(row.drillDate) }
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    row.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (row.hasData) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    row.valueText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (row.hasData) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                        }
                    }
                }
            }
        }

        item {
            Text(
                "Astuce : cliquez sur une barre du graphique pour ouvrir la période correspondante " +
                    "(semaine → jour, année → mois). Les jours sans donnée comptent zéro dans la moyenne.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.anchor.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            viewModel.setAnchor(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                        }
                        showDatePicker = false
                    },
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Annuler") }
            },
        ) {
            DatePicker(state = pickerState)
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

/** Vue calendrier du mois (style Google Fit) : jours avec donnée surlignés, clic → vue jour. */
@Composable
private fun MonthCalendarCard(
    weeks: List<List<LocalDate?>>,
    values: Map<LocalDate, Double>,
    onDayClick: (LocalDate) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Calendrier", style = MaterialTheme.typography.titleMedium)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                CalendarGrid.weekDayHeaders().forEach { header ->
                    Text(
                        header,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            weeks.forEach { week ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    week.forEach { day ->
                        val hasData = day != null && (values[day] ?: 0.0) > 0.0
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            if (day != null) {
                                Text(
                                    "${day.dayOfMonth}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier
                                        .clickable { onDayClick(day) }
                                        .padding(4.dp),
                                    color = if (hasData) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (hasData) FontWeight.Bold else null,
                                )
                            }
                        }
                    }
                }
            }
            Text(
                "En couleur : jours avec données. Cliquez sur un jour pour ouvrir son détail.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Sources conservées sous la vue Jour : sessions / laps avec horaires et provenance. */
@Composable
private fun DaySourcesCard(
    state: DetailUiState,
    onOpenActivity: (String) -> Unit,
) {
    val dayDetail = state.dayDetail ?: return
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Sources des données", style = MaterialTheme.typography.titleMedium)

            when (state.metric) {
                StatMetric.STEPS -> {
                    if (dayDetail.laps.isEmpty()) {
                        Text(
                            "Aucun laps de pas connu pour ce jour (comptage continu du téléphone " +
                                "ou donnée indisponible).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    dayDetail.laps.forEach { lap ->
                        Text(
                            formatTimeRange(lap.startMillis, lap.endMillis) +
                                " · %,d pas".format(Locale.FRANCE, lap.steps) +
                                (if (lap.origin.isNotBlank()) " · ${originLabel(lap.origin)}" else ""),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                else -> {
                    dayDetail.sessions.forEach { session ->
                        SessionLine(
                            label = session.label,
                            detail = session.timeRangeText + " · " + session.valueText +
                                (if (session.steps > 0) " · %,d pas".format(Locale.FRANCE, session.steps) else "") +
                                (if (session.avgSpeedKmh > 0.0) " · %.1f km/h".format(Locale.FRANCE, session.avgSpeedKmh) else "") +
                                " · " + originLabel(session.origin),
                            clickable = session.sessionId != null && session.type != ActivityType.WALKING,
                            onClick = { session.sessionId?.let(onOpenActivity) },
                        )
                    }
                    dayDetail.phoneWalkText?.let {
                        SessionLine(
                            label = "Marche quotidienne",
                            detail = it,
                            clickable = false,
                            onClick = {},
                        )
                    }
                    if (dayDetail.sessions.isEmpty() && dayDetail.phoneWalkText == null) {
                        Text(
                            "Aucune source détaillée pour ce jour.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionLine(
    label: String,
    detail: String,
    clickable: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (clickable) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 6.dp, horizontal = 4.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(
            detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** dataOrigin Health Connect → libellé court (paquet final). */
internal fun originLabel(packageName: String): String {
    val trimmed = packageName.trim()
    if (trimmed.isEmpty()) return "inconnue"
    return trimmed.substringAfterLast('.', "").ifBlank { trimmed }
}

private fun formatTimeRange(startMillis: Long, endMillis: Long): String {
    val formatter = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)
    val zone = ZoneId.systemDefault()
    val start = Instant.ofEpochMilli(startMillis).atZone(zone)
    val end = Instant.ofEpochMilli(endMillis).atZone(zone)
    return if (start.toLocalDate() == end.toLocalDate()) {
        "${formatter.format(start)} → ${formatter.format(end)}"
    } else {
        "${formatter.format(start)} → ${formatter.format(end)} (+1 j)"
    }
}

@Composable
private fun CaloriesBreakdownCard(breakdown: CaloriesBreakdown) {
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
