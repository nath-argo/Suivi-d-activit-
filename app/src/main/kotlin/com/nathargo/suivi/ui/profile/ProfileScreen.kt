package com.nathargo.suivi.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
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
import androidx.health.connect.client.PermissionController
import com.nathargo.suivi.data.db.BodyMeasurementEntity
import com.nathargo.suivi.domain.history.StatsAggregation
import com.nathargo.suivi.domain.model.Sex
import com.nathargo.suivi.log.SuiviLog
import com.nathargo.suivi.ui.detail.BarChart
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayFormat = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRANCE)
private val hourFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)
private val shortDayFormat = DateTimeFormatter.ofPattern("dd/MM", Locale.FRANCE)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val entryNote by viewModel.entryNote.collectAsStateWithLifecycle()

    val writeLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract(),
    ) { granted ->
        SuiviLog.i("Profile", "permissions écriture Santé Connect accordées : ${granted.size}")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Données corporelles", style = MaterialTheme.typography.headlineSmall)
        Text(
            "La dernière mesure alimente l'en-tête et les calculs (BMR). " +
                "Chaque mesure est conservée dans l'app et écrite dans Santé Connect " +
                "(poids, taille, masse grasse, masse osseuse).",
            style = MaterialTheme.typography.bodySmall,
        )

        Button(
            onClick = { viewModel.openDraft(null) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Text("  Ajouter une mesure")
        }

        OutlinedButton(
            onClick = { writeLauncher.launch(viewModel.bodyWritePermissions) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Autoriser l'écriture dans Santé Connect")
        }

        entryNote?.let { note ->
            Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }

        LatestMeasureHeader(entries.firstOrNull())

        WeightEvolutionChart(entries)

        HistorySection(
            entries = entries,
            onEdit = viewModel::openDraft,
            onDelete = viewModel::deleteEntry,
        )

        HorizontalDivider()

        ProfileSection(state = state, viewModel = viewModel)

        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        if (state.saved) {
            Text("Données enregistrées.", style = MaterialTheme.typography.bodySmall)
        }

        state.syncNote?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedButton(
            onClick = viewModel::syncFromHealthConnect,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Importer la dernière mesure de Santé Connect")
        }
    }

    draft?.let { current ->
        EntryDialog(
            draft = current,
            onDraftChange = viewModel::onDraftChange,
            onDismiss = viewModel::dismissDraft,
            onSave = viewModel::saveEntry,
        )
    }
}

/** En-tête compact : dernière mesure (remplacée à chaque nouvelle entrée). */
@Composable
private fun LatestMeasureHeader(latest: BodyMeasurementEntity?) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (latest == null) {
                Text("Aucune mesure enregistrée.", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Ajoutez une mesure (bouton +) : poids, taille, masse grasse…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                return@Column
            }
            val instant = Instant.ofEpochMilli(latest.timestampMillis).atZone(ZoneId.systemDefault())
            Text(
                "Dernière mesure — ${dayFormat.format(instant)} à ${hourFormat.format(instant)}",
                style = MaterialTheme.typography.titleSmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Metric("Poids", latest.weightKg?.fmt() ?: "—", "kg")
                Metric("Taille", latest.heightCm?.fmt() ?: "—", "cm")
                Metric("Masse grasse", latest.bodyFatPercent?.fmt() ?: "—", "%")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Metric("Muscle", latest.musclePercent?.fmt() ?: "—", "%")
                Metric("Os", latest.boneMassKg?.fmt() ?: "—", "kg")
                Metric("Eau", latest.waterPercent?.fmt() ?: "—", "%")
            }
            Text(
                if (latest.writtenToHealthConnect) {
                    "Provenance : saisi app · écrit dans Santé Connect"
                } else {
                    "Provenance : saisi app (local)"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Metric(label: String, value: String, unit: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "$value $unit",
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

/** Évolution du poids (type Basic-Fit) : une barre par mesure datée. */
@Composable
private fun WeightEvolutionChart(entries: List<BodyMeasurementEntity>) {
    val weighted = entries.filter { it.weightKg != null }.sortedBy { it.timestampMillis }
    if (weighted.size < 2) return
    val buckets = weighted.map { entity ->
        val date = Instant.ofEpochMilli(entity.timestampMillis).atZone(ZoneId.systemDefault()).toLocalDate()
        StatsAggregation.Bucket(
            label = shortDayFormat.format(date),
            value = entity.weightKg ?: 0.0,
            days = 1,
            hasData = true,
            anchorDate = date,
        )
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Évolution du poids", style = MaterialTheme.typography.titleSmall)
            BarChart(
                buckets = buckets,
                modifier = Modifier.fillMaxWidth(),
                labels = true,
            )
        }
    }
}

/** Historique : chaque ligne est éditable (tap) et supprimable. */
@Composable
private fun HistorySection(
    entries: List<BodyMeasurementEntity>,
    onEdit: (Long) -> Unit,
    onDelete: (Long) -> Unit,
) {
    if (entries.isEmpty()) return
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Historique", style = MaterialTheme.typography.titleSmall)
            entries.forEach { entity ->
                val instant = Instant.ofEpochMilli(entity.timestampMillis).atZone(ZoneId.systemDefault())
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 4.dp),
                    ) {
                        Text(
                            "${shortDayFormat.format(instant)} ${hourFormat.format(instant)}",
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Text(
                            buildString {
                                entity.weightKg?.let { append("${it.fmt()} kg · ") }
                                entity.bodyFatPercent?.let { append("MG ${it.fmt()} % · ") }
                                entity.musclePercent?.let { append("muscle ${it.fmt()} % · ") }
                                entity.boneMassKg?.let { append("os ${it.fmt()} kg · ") }
                                entity.waterPercent?.let { append("eau ${it.fmt()} % · ") }
                            }.removeSuffix(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { entity.id.let(onEdit) }) {
                        Icon(Icons.Filled.Event, contentDescription = "Modifier la mesure")
                    }
                    IconButton(onClick = { entity.id.let(onDelete) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Supprimer la mesure")
                    }
                }
            }
        }
    }
}

/** Section profil compacte : âge et sexe seulement (poids/taille viennent des mesures). */
@Composable
private fun ProfileSection(state: ProfileFormState, viewModel: ProfileViewModel) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Profil", style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(
                value = state.ageYears,
                onValueChange = viewModel::onAgeChange,
                label = { Text("Âge (années)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.sex == Sex.MALE,
                    onClick = { viewModel.onSexChange(Sex.MALE) },
                    label = { Text("Homme") },
                )
                FilterChip(
                    selected = state.sex == Sex.FEMALE,
                    onClick = { viewModel.onSexChange(Sex.FEMALE) },
                    label = { Text("Femme") },
                )
            }
            Button(onClick = viewModel::save, modifier = Modifier.fillMaxWidth()) {
                Text("Enregistrer le profil")
            }
        }
    }
}

/** Dialog d'ajout/édition : date et heure modifiables + mesures. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntryDialog(
    draft: EntryDraft,
    onDraftChange: ((EntryDraft) -> EntryDraft) -> Unit,
    onDismiss: () -> Unit,
    onSave: (EntryDraft) -> Unit,
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    val instant = Instant.ofEpochMilli(draft.timestampMillis).atZone(ZoneId.systemDefault())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (draft.id == null) "Nouvelle mesure" else "Modifier la mesure") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showDatePicker = true }) {
                        Icon(Icons.Filled.Event, contentDescription = null)
                        Text("  ${dayFormat.format(instant)}")
                    }
                    OutlinedButton(onClick = { showTimePicker = true }) {
                        Icon(Icons.Filled.Schedule, contentDescription = null)
                        Text("  ${hourFormat.format(instant)}")
                    }
                }
                OutlinedTextField(
                    value = draft.weightKg,
                    onValueChange = { value -> onDraftChange { it.copy(weightKg = value) } },
                    label = { Text("Poids (kg)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = draft.heightCm,
                    onValueChange = { value -> onDraftChange { it.copy(heightCm = value) } },
                    label = { Text("Taille (cm)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = draft.bodyFatPercent,
                    onValueChange = { value -> onDraftChange { it.copy(bodyFatPercent = value) } },
                    label = { Text("% de masse grasse") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = draft.musclePercent,
                    onValueChange = { value -> onDraftChange { it.copy(musclePercent = value) } },
                    label = { Text("% de masse musculaire") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = draft.boneMassKg,
                    onValueChange = { value -> onDraftChange { it.copy(boneMassKg = value) } },
                    label = { Text("Masse osseuse (kg)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = draft.waterPercent,
                    onValueChange = { value -> onDraftChange { it.copy(waterPercent = value) } },
                    label = { Text("% d'eau") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(draft) }) { Text("Enregistrer") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        },
    )

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = draft.timestampMillis,
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { selectedUtc ->
                            val zone = ZoneId.systemDefault()
                            val current = Instant.ofEpochMilli(draft.timestampMillis).atZone(zone)
                            val picked = Instant.ofEpochMilli(selectedUtc).atZone(ZoneId.of("UTC"))
                            val merged = current
                                .withYear(picked.year)
                                .withMonth(picked.monthValue)
                                .withDayOfMonth(picked.dayOfMonth)
                            onDraftChange {
                                it.copy(timestampMillis = merged.toInstant().toEpochMilli())
                            }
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

    if (showTimePicker) {
        val timeState = rememberTimePickerState(
            initialHour = instant.hour,
            initialMinute = instant.minute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Heure de la mesure") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val zone = ZoneId.systemDefault()
                        val merged = Instant.ofEpochMilli(draft.timestampMillis).atZone(zone)
                            .withHour(timeState.hour)
                            .withMinute(timeState.minute)
                        onDraftChange { it.copy(timestampMillis = merged.toInstant().toEpochMilli()) }
                        showTimePicker = false
                    },
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Annuler") }
            },
        )
    }
}

private fun Double.fmt(): String {
    val rounded = Math.round(this * 10.0) / 10.0
    return if (rounded == rounded.toLong().toDouble()) {
        rounded.toLong().toString()
    } else {
        String.format(Locale.FRANCE, "%.1f", rounded)
    }
}
