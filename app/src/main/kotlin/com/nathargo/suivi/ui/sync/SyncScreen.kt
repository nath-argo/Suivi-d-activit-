package com.nathargo.suivi.ui.sync

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.health.connect.client.PermissionController
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nathargo.suivi.data.sync.SyncRecordType
import com.nathargo.suivi.ui.common.SyncPullToRefresh
import com.nathargo.suivi.ui.detail.originLabel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Historique de synchronisation (V0.2.3) : toutes les données synchronisées
 * depuis Health Connect, filtrables par type, par journée et par source
 * (dataOrigin), avec relance manuelle de la synchro.
 */
@Composable
fun SyncScreen(
    onOpenActivity: (String) -> Unit,
    viewModel: SyncViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRANCE)
    val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val permissionLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract(),
    ) { granted ->
        scope.launch { snackbarHostState.showSnackbar("Autorisations mises à jour") }
        viewModel.onPermissionsResult(granted)
    }

    // Fin de synchro : bulle « Déjà synchronisé à HH:mm » (réponse visible).
    var wasRunning by remember { mutableStateOf(false) }
    LaunchedEffect(state.syncState.running, state.syncState.lastSyncMillis) {
        if (wasRunning && !state.syncState.running) {
            val time = state.syncState.lastSyncMillis
                ?.let { " à " + timeFormatter.format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())) }
                ?: ""
            snackbarHostState.showSnackbar("Déjà synchronisé$time")
        }
        wasRunning = state.syncState.running
    }

    Box(modifier = Modifier.fillMaxSize()) {
    SyncPullToRefresh(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (state.syncState.running) {
                            CircularProgressIndicator(strokeWidth = 2.dp)
                            Text("Synchronisation en cours…", style = MaterialTheme.typography.bodyMedium)
                        } else {
                            Text(
                                state.syncState.lastSyncMillis?.let { last ->
                                    "Dernière synchro : " + DateTimeFormatter.ofPattern("dd/MM HH:mm")
                                        .format(Instant.ofEpochMilli(last).atZone(ZoneId.systemDefault()))
                                } ?: "Aucune synchro effectuée",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    Text(
                        listOfNotNull(
                            state.syncState.importedDays?.let { "$it jours d'agrégats" },
                            state.syncState.importedSessions?.let { "$it activités" },
                        ).joinToString(" · ").ifEmpty { null }
                            ?: "Lancez une synchro pour importer les données Santé Connect.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    state.syncState.error?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    if (!state.syncState.available) {
                        Text(
                            "Santé Connect n'est pas disponible sur cet appareil.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else if (!state.syncState.permissionsGranted) {
                        Text(
                            "Autorisations de lecture Santé Connect manquantes : la synchronisation est bloquée.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Button(onClick = {
                            scope.launch { snackbarHostState.showSnackbar("Ouverture des autorisations Santé Connect…") }
                            permissionLauncher.launch(viewModel.healthConnectPermissions)
                        }) { Text("Connecter Santé Connect") }
                    }
                    OutlinedButton(onClick = {
                        when {
                            !state.syncState.available ->
                                scope.launch { snackbarHostState.showSnackbar("Santé Connect indisponible sur cet appareil") }
                            !state.syncState.permissionsGranted ->
                                scope.launch { snackbarHostState.showSnackbar("Autorisations manquantes : connectez Santé Connect") }
                            else -> {
                                viewModel.syncNow()
                                scope.launch { snackbarHostState.showSnackbar("Synchronisation en cours…") }
                            }
                        }
                    }) { Text("Synchroniser maintenant") }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterDropdown(
                    label = state.filters.type?.label ?: "Type : tous",
                    options = SyncRecordType.entries.map { it.label },
                    selectedLabel = state.filters.type?.label,
                    onSelected = { index ->
                        viewModel.setFilters(
                            state.filters.copy(type = if (index == null) null else SyncRecordType.entries[index]),
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
                FilterDropdown(
                    label = state.filters.day?.let { day ->
                        runCatching { dateFormatter.format(LocalDate.parse(day)) }.getOrDefault(day)
                    } ?: "Journée : toutes",
                    options = state.days.map { day ->
                        runCatching { dateFormatter.format(LocalDate.parse(day)) }.getOrDefault(day)
                    },
                    selectedLabel = state.filters.day?.let { day ->
                        runCatching { dateFormatter.format(LocalDate.parse(day)) }.getOrDefault(day)
                    },
                    onSelected = { index ->
                        viewModel.setFilters(state.filters.copy(day = index?.let { state.days[it] }))
                    },
                    modifier = Modifier.weight(1f),
                )
                FilterDropdown(
                    label = state.filters.origin?.let(::originLabel) ?: "Source : toutes",
                    options = state.origins.map(::originLabel),
                    selectedLabel = state.filters.origin?.let(::originLabel),
                    onSelected = { index ->
                        viewModel.setFilters(state.filters.copy(origin = index?.let { state.origins[it] }))
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Text(
                "${state.records.size} enregistrement(s) affiché(s) — provenance conservée sur chaque ligne.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (state.records.isEmpty()) {
            item {
                Text(
                    "Aucun enregistrement pour ces filtres.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        items(count = state.records.size, key = { state.records[it].uid }) { index ->
            val record = state.records[index]
            val sessionId = viewModel.sessionIdOf(record)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (sessionId != null) Modifier.clickable { onOpenActivity(sessionId) } else Modifier)
                    .padding(vertical = 6.dp, horizontal = 4.dp),
            ) {
                Text(record.valueText, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "%s · %s · %s".format(
                        Locale.FRANCE,
                        runCatching { dateFormatter.format(LocalDate.parse(record.day)) }.getOrDefault(record.day),
                        timeFormatter.format(Instant.ofEpochMilli(record.startMillis).atZone(ZoneId.systemDefault())),
                        originLabel(record.dataOrigin),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            }
        }
    }
    }
    SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .alpha(0.95f),
    )
    }
}

/** Menu déroulant de filtre (type / journée / source). */
@Composable
private fun FilterDropdown(
    label: String,
    options: List<String>,
    selectedLabel: String?,
    onSelected: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        FilterChip(
            selected = selectedLabel != null,
            onClick = { expanded = true },
            label = { Text(label, maxLines = 1) },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Tous") }, onClick = { onSelected(null); expanded = false })
            options.forEachIndexed { index, option ->
                DropdownMenuItem(
                    text = { Text(option, maxLines = 1) },
                    onClick = { onSelected(index); expanded = false },
                )
            }
        }
    }
}
