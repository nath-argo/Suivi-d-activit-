package com.nathargo.suivi.ui.activity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nathargo.suivi.domain.activity.ActivityType
import com.nathargo.suivi.domain.activity.Terrain
import com.nathargo.suivi.ui.common.ActivityEditDialog
import com.nathargo.suivi.ui.common.IndicatorIcons
import com.nathargo.suivi.ui.common.SyncPullToRefresh
import com.nathargo.suivi.ui.detail.originLabel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Détail d'une activité importée (format Health Connect, CDC §4.5) : horaires,
 * durée, distance, calories, pas, vitesse moyenne, provenance conservée.
 */
@Composable
fun ActivityDetailScreen(
    viewModel: ActivityDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val zone = ZoneId.systemDefault()
    val dateFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRANCE)
    val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)

    // Correction manuelle : ouverte depuis la fiche (une seule à la fois).
    var editing by remember { mutableStateOf(false) }

    SyncPullToRefresh(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    IndicatorIcons.activityTypeIcon(state.type),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column {
                    Text(
                        state.title.ifBlank { state.type.label },
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        state.type.label + " · " + originLabel(state.origin),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        if (state.isLap) "Lap de marche" else "Session",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    MetricRow(
                        "Date",
                        dateFormatter.format(Instant.ofEpochMilli(state.startMillis).atZone(zone)),
                    )
                    MetricRow(
                        "Horaires",
                        "${timeFormatter.format(Instant.ofEpochMilli(state.startMillis).atZone(zone))} → " +
                            timeFormatter.format(Instant.ofEpochMilli(state.endMillis).atZone(zone)),
                    )
                    MetricRow("Durée", "%d min".format(Locale.FRANCE, state.durationMinutes))
                    if (state.origin.isNotBlank()) {
                        MetricRow("Source", originLabel(state.origin))
                    }
                    if (state.edited) {
                        Text(
                            "Données corrigées manuellement",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    // Correction manuelle : ici, dans la fiche (les listes y
                    // renvoient) ; l'app recalcule les kcal avec la formule.
                    state.overrideUid?.let { uid ->
                        TextButton(onClick = { editing = true }) {
                            Text(if (state.edited) "Corrigée — modifier" else "Corriger")
                        }
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Mesures", style = MaterialTheme.typography.titleMedium)
                    MetricRow("Distance", "%.2f km".format(Locale.FRANCE, state.distanceKm))
                    MetricRow("Calories nettes", "%.0f kcal".format(Locale.FRANCE, state.netKcal))
                    if (state.grossKcal > state.netKcal + 0.5) {
                        MetricRow("Calories brutes", "%.0f kcal".format(Locale.FRANCE, state.grossKcal))
                    }
                    MetricRow("Calories totales (source)", "%.0f kcal".format(Locale.FRANCE, state.totalKcal))
                    MetricRow("Calories actives (source)", "%.0f kcal".format(Locale.FRANCE, state.activeKcal))
                    // Pas uniquement pour la famille marche : pour les autres
                    // entraînements, le comptage doublonne le podomètre du
                    // téléphone et est moins fiable que distance / vitesse.
                    if (state.type == ActivityType.WALKING || state.type == ActivityType.HIKING) {
                        MetricRow("Pas", "%,d".format(Locale.FRANCE, state.steps))
                    }
                    MetricRow("Vitesse moyenne", "%.1f km/h".format(Locale.FRANCE, state.avgSpeedKmh))
                    if (state.avgSpeedKmh > 0.0) {
                        val paceMinutes = 60.0 / state.avgSpeedKmh
                        val minutes = paceMinutes.toInt()
                        val seconds = ((paceMinutes - minutes) * 60).toInt()
                        MetricRow("Allure", "%d'%02d\" /km".format(Locale.FRANCE, minutes, seconds))
                    }
                }
            }
        }

        if (state.showTerrainCards) {
            item {
                LineChartCard(
                    title = "Vitesse",
                    series = state.speedSeries,
                    unitLabel = "km/h",
                    valueText = "Moy. %.1f · Max %.1f km/h".format(
                        Locale.FRANCE,
                        state.speedAvgKmh,
                        state.speedMaxKmh,
                    ),
                )
            }
            item {
                LineChartCard(
                    title = "Dénivelé",
                    series = Terrain.usefulSlices(state.elevationSlices),
                    unitLabel = "m (D+ par tranche)",
                    valueText = "D+ : %.0f m".format(Locale.FRANCE, state.elevationGainM),
                    emptyText = "Aucune donnée de dénivelé pour cette session " +
                        "(altitude continue indisponible — SDK Santé Connect 1.1.0).",
                )
            }
        }

        item {
            Text(
                "Données importées depuis Santé Connect, provenance d'origine conservée (CDC §0.1). " +
                    "Une correction (horaires, distance) est réversible : l'app recalcule les kcal " +
                    "avec sa formule et les listes reflètent les valeurs corrigées.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    }

    if (editing) {
        state.overrideUid?.let { uid ->
            ActivityEditDialog(
                title = state.title.ifBlank { state.type.label },
                initialStartMillis = state.startMillis,
                initialEndMillis = state.endMillis,
                initialDistanceKm = state.distanceKm,
                hasOverride = state.edited,
                onSave = { start, end, distance ->
                    viewModel.saveActivityOverride(uid, start, end, distance)
                },
                onDelete = { viewModel.clearActivityOverride(uid) },
                onDismiss = { editing = false },
            )
        }
    }
}

@Composable
private fun MetricRow(label: String, value: String) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
    }
}
