package com.nathargo.suivi.ui.sources

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.health.connect.client.PermissionController
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Écran Sources : applications qui écrivent dans Santé Connect, totaux réels
 * par type (pas, distance, calories) sur les 30 derniers jours, dernière
 * écriture. Lecture seule, aucune hypothèse — seules les données présentes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourcesScreen(
    viewModel: SourcesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SourceMetricFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = state.filter == filter,
                        onClick = { viewModel.selectFilter(filter) },
                        label = { Text(filter.label) },
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { viewModel.shiftDay(-1) }) {
                    Icon(Icons.Filled.ChevronLeft, contentDescription = "Journée précédente")
                }
                Text(
                    state.dateLabel.ifEmpty { "Journée" },
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { viewModel.shiftDay(1) }) {
                    Icon(Icons.Filled.ChevronRight, contentDescription = "Journée suivante")
                }
            }
        }

        if (!state.isToday) {
            item {
                TextButton(onClick = { viewModel.backToToday() }) {
                    Text("Revenir à aujourd'hui")
                }
            }
        }

        item {
            Text(
                "Applications écrivant dans Santé Connect — totaux de la journée. " +
                    "Provenance réelle de chaque écriture (dataOrigin).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (state.loading) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(strokeWidth = 2.dp)
                }
            }
        } else if (!state.available) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Santé Connect indisponible ou non autorisée.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        state.error?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        TextButton(onClick = { viewModel.refresh() }) { Text("Réessayer") }
                    }
                }
            }
        } else if (state.rows.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Aucune source n'a écrit de données dans Santé Connect ce jour-là.",
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        } else {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.7f),
                    ),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        state.rows.forEachIndexed { index, row ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    row.appName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    viewModel.valueText(row, state.filter),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    "${row.recordCount} enregistrement(s) · dernière écriture ${row.lastWriteText}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (index < state.rows.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        item {
            TextButton(onClick = { viewModel.refresh() }) { Text("Rafraîchir") }
        }

        item { FusionProbeCard(viewModel) }
    }
}

/**
 * Test de fusion des pas (CDC D8) : écrit une sonde de pas chevauchant la
 * fenêtre la plus fournie du jour, relit le total, retire la sonde. Le
 * résultat décide de la stratégie d'écriture de V3 (addition vs fusion).
 */
@Composable
private fun FusionProbeCard(viewModel: SourcesViewModel) {
    val fusion by viewModel.fusionState.collectAsStateWithLifecycle()
    val writeLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract(),
    ) { granted -> viewModel.onStepsWritePermissionResult(granted) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "Test de fusion des pas (D8)",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                "Écrit 500 pas de test sur la fenêtre de pas la plus fournie du " +
                    "jour, relit le total Santé Connect, puis supprime la sonde. " +
                    "Révèle si les enregistrements qui se chevauchent s'additionnent " +
                    "ou fusionnent — décide de la stratégie d'écriture de V3.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = {
                    if (viewModel.onFusionProbeClick()) {
                        writeLauncher.launch(viewModel.stepsWritePermissions)
                    }
                },
                enabled = !fusion.running,
            ) {
                Text(if (fusion.running) "Test en cours…" else "Lancer le test")
            }
            fusion.error?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            fusion.result?.let { probe ->
                val timeFormatter = java.time.format.DateTimeFormatter.ofPattern("HH:mm")
                val window = timeFormatter.format(
                    java.time.Instant.ofEpochMilli(probe.windowStartMillis)
                        .atZone(java.time.ZoneId.systemDefault()),
                ) + " → " + timeFormatter.format(
                    java.time.Instant.ofEpochMilli(probe.windowEndMillis)
                        .atZone(java.time.ZoneId.systemDefault()),
                )
                Text(probe.interpretation, fontWeight = FontWeight.Bold)
                Text(
                    "Fenêtre : $window · avant : ${probe.stepsBefore} pas · " +
                        "sonde : ${probe.probeSteps} pas · après : ${probe.stepsAfter} pas",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    if (probe.cleanupOk) {
                        "Sonde retirée après lecture (totaux rétablis)."
                    } else {
                        "Attention : la sonde n'a pas pu être retirée — vérifier Santé Connect."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (probe.cleanupOk) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                )
                Text(
                    "À consigner dans docs/observations-sources.md (résultat réel du téléphone).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
