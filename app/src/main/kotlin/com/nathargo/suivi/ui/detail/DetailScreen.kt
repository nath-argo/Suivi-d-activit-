package com.nathargo.suivi.ui.detail

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nathargo.suivi.domain.activity.ActivityType
import com.nathargo.suivi.domain.history.CalendarGrid
import com.nathargo.suivi.domain.history.Period
import com.nathargo.suivi.domain.history.StatMetric
import com.nathargo.suivi.domain.history.StatsAggregation
import com.nathargo.suivi.ui.common.ActivityEditDialog
import com.nathargo.suivi.ui.common.SyncPullToRefresh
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

    SyncPullToRefresh(modifier = Modifier.fillMaxSize()) {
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
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = viewModel::goToday)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Undo,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Aujourd'hui",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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
                if (state.loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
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
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.7f),
                ),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val chartKey = ChartKey(state.metric, state.period, state.anchor)
                    // Swipe horizontal : période précédente / suivante (style pager).
                    Box(
                        modifier = Modifier.pointerInput(chartKey) {
                            var totalDrag = 0f
                            detectHorizontalDragGestures(
                                onDragStart = { totalDrag = 0f },
                                onDragEnd = {
                                    when {
                                        totalDrag > 110f -> viewModel.shiftAnchor(-1)
                                        totalDrag < -110f -> viewModel.shiftAnchor(1)
                                    }
                                },
                            ) { change, dragAmount ->
                                totalDrag += dragAmount
                                change.consume()
                            }
                        },
                    ) {
                        // Transition entre graphes : glissement vertical + fondu
                        // à chaque changement de métrique, de période ou de date
                        // (swipe, flèches, drill-down), style Google Health.
                        AnimatedContent(
                            targetState = chartKey,
                            transitionSpec = {
                                (fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 6 })
                                    .togetherWith(fadeOut(tween(160)))
                            },
                            label = "chart",
                        ) {
                            if (state.loading) {
                                LoadingChart(
                                    modifier = Modifier.fillMaxWidth(),
                                    barCount = if (state.isHourly) {
                                        48
                                    } else {
                                        state.buckets.size.coerceAtLeast(7)
                                    },
                                )
                            } else if (state.isHourly) {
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
                                    modifier = Modifier.fillMaxWidth(),
                                    timeAxis = true,
                                )
                            } else {
                                BarChart(
                                    buckets = state.buckets,
                                    modifier = Modifier.fillMaxWidth(),
                                    onBarClick = { index ->
                                        viewModel.openDrillDown(state.buckets[index].anchorDate)
                                    },
                                    labels = state.period != Period.YEAR,
                                )
                            }
                        }
                    }
                    state.dayDetail?.hourlyNote?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    // Total mis en valeur : pastille ronde colorée (valeur
                    // grande et en gras) + rappel texte et moyenne à côté.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(84.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    formatValue(state.total, state.metric),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    state.metric.unitLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                "Total : %s %s".format(
                                    Locale.FRANCE,
                                    formatValue(state.total, state.metric),
                                    state.metric.unitLabel,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                if (state.period == Period.DAY) {
                                    "Moyenne : %s %s/30 min".format(
                                        Locale.FRANCE,
                                        formatValue(state.total / 48.0, state.metric),
                                        state.metric.unitLabel,
                                    )
                                } else {
                                    "Moyenne : %s %s/jour".format(
                                        Locale.FRANCE,
                                        formatValue(state.averagePerDay, state.metric),
                                        state.metric.unitLabel,
                                    )
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Text(
                        "Provenances : " + state.provenances.ifEmpty { setOf("aucune donnée") }.joinToString(", "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    AnimatedVisibility(visible = state.canPopDrill) {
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
            item {
                DaySourcesCard(
                    state = state,
                    onOpenActivity = onOpenActivity,
                    onSaveOverride = viewModel::saveActivityOverride,
                    onClearOverride = viewModel::clearActivityOverride,
                )
            }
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
                                    fontWeight = FontWeight.Bold,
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

/**
 * Vue calendrier du mois (style Google Fit) : le jour est entouré d'une bulle
 * dont le diamètre grandit avec la valeur du jour (0 = pas de bulle).
 */
@Composable
private fun MonthCalendarCard(
    weeks: List<List<LocalDate?>>,
    values: Map<LocalDate, Double>,
    onDayClick: (LocalDate) -> Unit,
) {
    val maxValue = values.values.maxOrNull() ?: 0.0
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
                        val value = day?.let { values[it] ?: 0.0 } ?: 0.0
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            if (day != null) {
                                CalendarDayBubble(
                                    day = day,
                                    value = value,
                                    maxValue = maxValue,
                                    onClick = { onDayClick(day) },
                                )
                            }
                        }
                    }
                }
            }
            Text(
                "Taille de la bulle = valeur du jour. Cliquez sur un jour pour ouvrir son détail.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CalendarDayBubble(
    day: LocalDate,
    value: Double,
    maxValue: Double,
    onClick: () -> Unit,
) {
    val ratio = if (maxValue > 0.0 && value > 0.0) (value / maxValue).coerceIn(0.3, 1.0) else 0.0
    val bubbleSize = (20 + 24 * ratio).dp
    Box(
        modifier = Modifier
            .size(bubbleSize)
            .clip(CircleShape)
            .background(
                if (ratio > 0.0) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.25f + 0.35f * ratio.toFloat())
                } else {
                    Color.Transparent
                },
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "${day.dayOfMonth}",
            fontSize = 11.sp,
            color = if (ratio > 0.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (ratio > 0.0) FontWeight.Bold else null,
        )
    }
}

/** Sources conservées sous la vue Jour : sessions / laps avec horaires et provenance. */
@Composable
private fun DaySourcesCard(
    state: DetailUiState,
    onOpenActivity: (String) -> Unit,
    onSaveOverride: (uid: String, startMillis: Long, endMillis: Long, distanceKm: Double?) -> Unit,
    onClearOverride: (uid: String) -> Unit,
) {
    val dayDetail = state.dayDetail ?: return
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Détail de la journée", style = MaterialTheme.typography.titleMedium)
            // Total journalier en tête de liste, avant les lignes d'activités.
            Text(
                "Total du jour : " + formatValue(state.total, state.metric) + " " + state.metric.unitLabel,
                style = MaterialTheme.typography.titleSmall,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

            // Correction manuelle : une ligne à la fois (laps comme séances).
            var editingEntry by remember { mutableStateOf<DetailEntry?>(null) }

            when (state.metric) {
                StatMetric.STEPS -> {
                    // Une ligne par entrée, du plus récent au plus ancien :
                    // séances sportives (clic → fiche) et laps de marche
                    // quotidienne hors séances sportives, séparées par un trait.
                    val entries = buildList {
                        dayDetail.sessions.forEach { session ->
                            add(
                                DetailEntry(
                                    startMillis = session.startMillis,
                                    label = session.label,
                                    detail = session.timeRangeText + " · " + session.valueText,
                                    clickableId = session.sessionId,
                                    isSport = session.type.isSport,
                                    editUid = session.overrideUid,
                                    edited = session.edited,
                                    editStart = session.startMillis,
                                    editEnd = session.endMillis,
                                    editDistanceKm = session.distanceKm,
                                ),
                            )
                        }
                        dayDetail.laps
                            .filter { it.steps > 0 && it.linkedSessionId == null }
                            .forEach { lap ->
                                add(
                                    DetailEntry(
                                        startMillis = lap.startMillis,
                                        label = formatTimeRange(lap.startMillis, lap.endMillis),
                                        detail = "%,d pas".format(Locale.FRANCE, lap.steps),
                                        clickableId = lap.linkedSessionId,
                                        isSport = false,
                                        editUid = lap.overrideUid,
                                        edited = lap.edited,
                                        editStart = lap.startMillis,
                                        editEnd = lap.endMillis,
                                        editDistanceKm = lap.distanceKm,
                                    ),
                                )
                            }
                    }.sortedByDescending { it.startMillis }
                    if (entries.isEmpty()) {
                        Text(
                            "Aucun laps de pas connu pour ce jour (comptage continu du téléphone " +
                                "ou donnée indisponible).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    entries.forEachIndexed { index, entry ->
                        if (index > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                        }
                        SessionLine(
                            label = entry.label,
                            detail = entry.detail,
                            highlight = entry.isSport,
                            clickable = entry.clickableId != null,
                            onClick = { entry.clickableId?.let(onOpenActivity) },
                        )
                        entry.editUid?.let { uid ->
                            EditLine(
                                edited = entry.edited,
                                onClick = { editingEntry = entry },
                            )
                        }
                    }
                    if (entries.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                        Text(
                            "Distance et kcal nettes de chaque activité : fiche d'activité (au clic) ; " +
                                "kcal nettes = MET (vitesse réelle du lap) × poids × durée − BMR ; " +
                                "distance mesurée sinon estimée (foulée 0,413 × taille).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                else -> {
                    // Ligne de référence calculée par l'app, en tête de liste :
                    // BMR minuit → maintenant (énergie) ou marche du quotidien
                    // hors séances (distance).
                    val referenceText = when (state.metric) {
                        StatMetric.DISTANCE_KM -> dayDetail.walkLineText
                        StatMetric.CALORIES_TOTAL,
                        StatMetric.CALORIES_ACTIVE_NET,
                        StatMetric.CALORIES_ACTIVE_GROSS,
                        -> dayDetail.bmrLineText
                        else -> null
                    }
                    referenceText?.let {
                        SessionLine(
                            label = it.substringBefore(" · "),
                            detail = it.substringAfter(" · "),
                            highlight = false,
                            clickable = false,
                            onClick = {},
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    }
                    // Chaque donnée compilée conservée a sa ligne, du plus
                    // récent au plus ancien : séances sportives + laps de
                    // marche quotidienne portant la donnée de l'onglet
                    // (kcal nettes par lap en énergie, km par lap en distance).
                    val entries = buildList {
                        dayDetail.sessions.forEach { session ->
                            add(
                                DetailEntry(
                                    startMillis = session.startMillis,
                                    label = session.label,
                                    detail = session.timeRangeText + " · " + session.valueText,
                                    clickableId = session.sessionId,
                                    isSport = session.type.isSport,
                                    editUid = session.overrideUid,
                                    edited = session.edited,
                                    editStart = session.startMillis,
                                    editEnd = session.endMillis,
                                    editDistanceKm = session.distanceKm,
                                ),
                            )
                        }
                        dayDetail.laps
                            .filter {
                                val hasData = when (state.metric) {
                                    StatMetric.DISTANCE_KM -> it.distanceKm > 0.0
                                    else -> it.netKcal > 0.0
                                }
                                hasData && it.linkedSessionId == null
                            }
                            .forEach { lap ->
                                // Brut affiché à côté du net quand il diffère
                                // (règle R5.2 ; le brut contient le BMR).
                                val valueText = when (state.metric) {
                                    StatMetric.DISTANCE_KM ->
                                        "%.2f km".format(Locale.FRANCE, lap.distanceKm)
                                    else ->
                                        "%.0f kcal".format(Locale.FRANCE, lap.netKcal) +
                                            if (lap.grossKcal > lap.netKcal + 0.5) {
                                                " · brut %.0f".format(Locale.FRANCE, lap.grossKcal)
                                            } else {
                                                ""
                                            }
                                }
                                add(
                                    DetailEntry(
                                        startMillis = lap.startMillis,
                                        label = formatTimeRange(lap.startMillis, lap.endMillis),
                                        detail = valueText,
                                        clickableId = lap.linkedSessionId,
                                        isSport = false,
                                        editUid = lap.overrideUid,
                                        edited = lap.edited,
                                        editStart = lap.startMillis,
                                        editEnd = lap.endMillis,
                                        editDistanceKm = lap.distanceKm,
                                    ),
                                )
                            }
                    }.sortedByDescending { it.startMillis }
                    entries.forEachIndexed { index, entry ->
                        if (index > 0 || referenceText != null) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                        }
                        SessionLine(
                            label = entry.label,
                            detail = entry.detail,
                            highlight = entry.isSport,
                            clickable = entry.clickableId != null,
                            onClick = { entry.clickableId?.let(onOpenActivity) },
                        )
                        entry.editUid?.let { uid ->
                            EditLine(
                                edited = entry.edited,
                                onClick = { editingEntry = entry },
                            )
                        }
                    }
                    if (entries.isEmpty() && referenceText == null) {
                        Text(
                            "Aucune donnée détaillée pour ce jour.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (state.metric == StatMetric.DISTANCE_KM) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                        Text(
                            "Distance mesurée quand la source la fournit, sinon estimée " +
                                "(foulée 0,413 × taille) pour la marche du quotidien.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            editingEntry?.let { entry ->
                ActivityEditDialog(
                    title = entry.label,
                    initialStartMillis = entry.editStart,
                    initialEndMillis = entry.editEnd,
                    initialDistanceKm = entry.editDistanceKm,
                    hasOverride = entry.edited,
                    onSave = { startMillis, endMillis, distanceKm ->
                        entry.editUid?.let { uid ->
                            onSaveOverride(uid, startMillis, endMillis, distanceKm)
                        }
                        editingEntry = null
                    },
                    onDelete = {
                        entry.editUid?.let(onClearOverride)
                        editingEntry = null
                    },
                    onDismiss = { editingEntry = null },
                )
            }
        }
    }
}

/** Ligne fusionnée de la liste du jour : séance sportive ou lap de marche. */
private data class DetailEntry(
    val startMillis: Long,
    val label: String,
    val detail: String,
    val clickableId: String?,
    val isSport: Boolean,
    val editUid: String? = null,
    val edited: Boolean = false,
    val editStart: Long = 0L,
    val editEnd: Long = 0L,
    val editDistanceKm: Double = 0.0,
)

/** Accès à la correction manuelle d'une ligne (V1.20) ; état courant signalé. */
@Composable
private fun EditLine(edited: Boolean, onClick: () -> Unit) {
    Text(
        if (edited) "Corrigée — modifier" else "Corriger",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(top = 2.dp)
            .clickable(onClick = onClick),
    )
}

@Composable
private fun SessionLine(
    label: String,
    detail: String,
    clickable: Boolean,
    onClick: () -> Unit,
    highlight: Boolean = false,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (clickable) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 10.dp, horizontal = 4.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (highlight) FontWeight.Bold else null,
        )
        Text(
            detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** dataOrigin Health Connect → libellé d'application (cf. OriginLabels). */
internal fun originLabel(packageName: String): String =
    com.nathargo.suivi.ui.common.OriginLabels.label(packageName)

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
